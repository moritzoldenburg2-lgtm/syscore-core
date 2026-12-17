package de.mts.syscore.core.power;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PowerNetworkSolverTest {

    private record SimplePowerNode(
            String nodeId,
            PowerRole role,
            PowerSpec powerSpec,
            FrequencyProfile frequencyProfile,
            double activePowerWatts,
            double actualFrequencyHz,
            boolean enabled
    ) implements PowerNode {
        @Override public String getNodeId() { return nodeId; }
        @Override public PowerRole getRole() { return role; }
        @Override public PowerSpec getPowerSpec() { return powerSpec; }
        @Override public FrequencyProfile getFrequencyProfile() { return frequencyProfile; }
        @Override public double getActivePowerWatts() { return activePowerWatts; }
        @Override public double getActualFrequencyHz() { return actualFrequencyHz; }
        @Override public boolean isEnabled() { return enabled; }
    }

    private static PowerSpec cable400V63A() {
        return new PowerSpec(400.0, 63.0, PhaseConfig.THREE_PHASE_N, SysCoreConstants.NOMINAL_FREQUENCY_HZ, 0.01);
    }

    @Test
    void singlePhase230V32ACoreOperation() {
        PowerSpec core230 = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey loadKey = new LayerKey(new NodePos(1, 0, 0), "power");

        graph.addNode(srcKey, new SimplePowerNode("gen230", PowerNode.PowerRole.SOURCE, core230,
                FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        graph.addNode(loadKey, new SimplePowerNode("crusher1", PowerNode.PowerRole.CONSUMER, core230,
                FrequencyProfile.STANDARD_50HZ, 2300.0, 50.0, true));
        graph.connect(srcKey, loadKey, core230);

        PowerSolveResult result = new PowerNetworkSolver().solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.NONE, result.lockoutReason());
        assertEquals(230.0, result.busVoltageV(), 0.01);
        assertEquals(10.0, result.ampsL1(), 0.05);
    }

    @Test
    void balanced400V50HzThreePhaseOperation() {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey loadKey = new LayerKey(new NodePos(1, 0, 0), "power");

        PowerNode source = new SimplePowerNode("src1", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true);
        PowerNode consumer = new SimplePowerNode("crusher1", PowerNode.PowerRole.CONSUMER, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 6928.2, 50.0, true);

        graph.addNode(srcKey, source);
        graph.addNode(loadKey, consumer);
        graph.connect(srcKey, loadKey, cable400V63A());

        PowerSolveResult result = new PowerNetworkSolver().solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.NONE, result.lockoutReason());
        assertEquals(400.0, result.busVoltageV(), 0.01);
        assertEquals(50.0, result.busFrequencyHz(), 0.01);
        assertEquals(1.0, result.speedMultiplier(), 1e-4);
        assertEquals(1.0, result.efficiencyFactor(), 1e-4);
        assertEquals(10.0, result.ampsL1(), 0.05);
        assertEquals(10.0, result.ampsL2(), 0.05);
        assertEquals(10.0, result.ampsL3(), 0.05);
        assertEquals(0.0, result.ampsNeutral(), 1e-4);
    }

    @Test
    void frequencySpeedUpSlowDownAndOutOfRangeLockout() {
        PowerNetworkSolver solver = new PowerNetworkSolver();

        // 60 Hz: faster speed (1.2x), reduced efficiency (< 1.0)
        PowerSolveResult at60 = solveSingleConsumerAtFrequency(solver, 60.0);
        assertEquals(LockoutReason.NONE, at60.lockoutReason());
        assertEquals(1.2, at60.speedMultiplier(), 1e-4);
        assertTrue(at60.efficiencyFactor() < 1.0 && at60.efficiencyFactor() > 0.0);

        // 45 Hz: slower speed (0.9x), slightly reduced efficiency
        PowerSolveResult at45 = solveSingleConsumerAtFrequency(solver, 45.0);
        assertEquals(LockoutReason.NONE, at45.lockoutReason());
        assertEquals(0.9, at45.speedMultiplier(), 1e-4);
        assertTrue(at45.efficiencyFactor() < 1.0 && at45.efficiencyFactor() > at60.efficiencyFactor());

        // 75 Hz: out of operating range (40..65 Hz) -> FREQ_OUT_OF_RANGE
        PowerSolveResult at75 = solveSingleConsumerAtFrequency(solver, 75.0);
        assertEquals(LockoutReason.FREQ_OUT_OF_RANGE, at75.lockoutReason());
        assertEquals(0.0, at75.speedMultiplier(), 1e-6);
    }

    private PowerSolveResult solveSingleConsumerAtFrequency(PowerNetworkSolver solver, double freqHz) {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey loadKey = new LayerKey(new NodePos(1, 0, 0), "power");

        graph.addNode(srcKey, new SimplePowerNode("src", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, freqHz, true));
        graph.addNode(loadKey, new SimplePowerNode("load", PowerNode.PowerRole.CONSUMER, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 4000.0, freqHz, true));
        graph.connect(srcKey, loadKey, cable400V63A());
        return solver.solveComponent(graph, graph.getConnectedComponents().get(0));
    }

    @Test
    void unsynchronizedSourcesTriggerSyncMismatch() {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey s1 = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey s2 = new LayerKey(new NodePos(1, 0, 0), "power");

        graph.addNode(s1, new SimplePowerNode("s1", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        graph.addNode(s2, new SimplePowerNode("s2", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, 51.2, true));
        graph.connect(s1, s2, cable400V63A());

        PowerSolveResult result = new PowerNetworkSolver().solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.SYNC_MISMATCH, result.lockoutReason());
    }

    @Test
    void singlePhaseLoadTriggersPhaseImbalanceOnL1() {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey loadKey = new LayerKey(new NodePos(1, 0, 0), "power");

        PowerSpec l1Spec = new PowerSpec(400.0, 63.0, PhaseConfig.L1, 50.0, 0.01);
        graph.addNode(srcKey, new SimplePowerNode("src", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        // 45A on L1 alone: below 63A cable limit, but In = 45A > 0.6 * 63A (37.8A) -> PHASE_IMBALANCE
        graph.addNode(loadKey, new SimplePowerNode("l1_heater", PowerNode.PowerRole.CONSUMER, l1Spec,
                FrequencyProfile.STANDARD_50HZ, 45.0 * 230.0, 50.0, true));
        graph.connect(srcKey, loadKey, cable400V63A());

        PowerSolveResult result = new PowerNetworkSolver().solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(45.0, result.ampsL1(), 0.25);
        assertEquals(45.0, result.ampsNeutral(), 0.25);
        assertEquals(LockoutReason.PHASE_IMBALANCE, result.lockoutReason());
    }

    @Test
    void busbarBreakerTripAndReset() {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey busKey = new LayerKey(new NodePos(1, 0, 0), "power");
        LayerKey loadKey = new LayerKey(new NodePos(2, 0, 0), "power");

        BusbarNode busbar = new BusbarNode("bus1", cable400V63A(), FrequencyProfile.STANDARD_50HZ, 8);
        BreakerMiddleware breaker = new BreakerMiddleware("cb16", 16.0);
        busbar.addInputPort("in0");
        busbar.configureOutputPort("out0", PhaseConfig.THREE_PHASE_N);
        busbar.addOutputMiddleware("out0", breaker);

        // ~20A per phase exceeds 16A breaker
        PowerNode heavyLoad = new SimplePowerNode("heavy", PowerNode.PowerRole.CONSUMER, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 14000.0, 50.0, true);

        graph.addNode(srcKey, new SimplePowerNode("src", PowerNode.PowerRole.SOURCE, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        graph.addNode(busKey, busbar);
        graph.addNode(loadKey, heavyLoad);
        graph.connect(srcKey, busKey, cable400V63A());
        graph.connect(busKey, loadKey, cable400V63A());

        PowerNetworkSolver solver = new PowerNetworkSolver();
        PowerSolveResult tripped = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.OVERCURRENT, tripped.lockoutReason());
        assertTrue(breaker.isTripped());

        // Replace heavy load with light load (~5A); breaker must stay tripped until reset()
        PowerNode lightLoad = new SimplePowerNode("light", PowerNode.PowerRole.CONSUMER, cable400V63A(),
                FrequencyProfile.STANDARD_50HZ, 3500.0, 50.0, true);
        graph.addNode(loadKey, lightLoad);
        PowerSolveResult stillTripped = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.OVERCURRENT, stillTripped.lockoutReason());

        // Manual reset clears lockout
        assertTrue(busbar.resetLockout());
        assertFalse(breaker.isTripped());
        PowerSolveResult recovered = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.NONE, recovered.lockoutReason());
    }

    // ---- Parallel alternator ampacity (sources sum their rated currents) ----

    private static PowerSpec alternator230V16A() {
        PowerSpec core = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();
        return new PowerSpec(core.nominalVoltageV(), 16.0, core.phaseConfig(), core.nominalFrequencyHz(), 0.01);
    }

    /** Cable far above the summed alternator rating so only the source ampacity can trip. */
    private static PowerSpec heavyCable230V() {
        PowerSpec core = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();
        return new PowerSpec(core.nominalVoltageV(), 200.0, core.phaseConfig(), core.nominalFrequencyHz(), 0.01);
    }

    private PowerSolveResult solveAlternators(int alternators, double loadWatts) {
        PowerSpec load = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey loadKey = new LayerKey(new NodePos(0, 0, 0), "power");
        graph.addNode(loadKey, new SimplePowerNode("load", PowerNode.PowerRole.CONSUMER, load,
                FrequencyProfile.STANDARD_50HZ, loadWatts, 50.0, true));
        for (int i = 0; i < alternators; i++) {
            LayerKey key = new LayerKey(new NodePos(i + 1, 0, 0), "power");
            graph.addNode(key, new SimplePowerNode("alt" + i, PowerNode.PowerRole.SOURCE, alternator230V16A(),
                    FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
            graph.connect(key, loadKey, heavyCable230V());
        }
        return new PowerNetworkSolver().solveComponent(graph, graph.getConnectedComponents().get(0));
    }

    @Test
    void singleAlternatorOverloadsAtMoreThanItsRatedCurrent() {
        // 5000 W / 230 V = ~21.7 A > 16 A
        PowerSolveResult result = solveAlternators(1, 5000.0);
        assertEquals(LockoutReason.OVERCURRENT, result.lockoutReason());
        assertEquals(LockoutReason.OVERCURRENT, result.nodeLockouts().get("alt0"));
    }

    @Test
    void parallelAlternatorsSumTheirRatedCurrent() {
        // Same 21.7 A load is fine with two (32 A) or three (48 A) alternators in parallel
        assertEquals(LockoutReason.NONE, solveAlternators(2, 5000.0).lockoutReason());
        assertEquals(LockoutReason.NONE, solveAlternators(3, 5000.0).lockoutReason());
    }

    @Test
    void parallelAlternatorsStillLockOutWhenSummedCurrentIsExceeded() {
        // 8000 W / 230 V = ~34.8 A > 2 x 16 A
        PowerSolveResult result = solveAlternators(2, 8000.0);
        assertEquals(LockoutReason.OVERCURRENT, result.lockoutReason());
        assertEquals(LockoutReason.OVERCURRENT, result.nodeLockouts().get("alt0"));
        assertEquals(LockoutReason.OVERCURRENT, result.nodeLockouts().get("alt1"));
        // ... but three in parallel (48 A) carry it
        assertEquals(LockoutReason.NONE, solveAlternators(3, 8000.0).lockoutReason());
    }

    @Test
    void parallelAlternatorsAtExactlyRatedSumDoNotTrip() {
        // 32 A * 230 V = 7360 W exactly
        assertEquals(LockoutReason.NONE, solveAlternators(2, 7360.0).lockoutReason());
    }
}
