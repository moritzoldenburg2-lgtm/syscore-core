package de.mts.syscore.core.power;

import de.mts.syscore.api.power.PhaseConfig;
import de.mts.syscore.api.power.PowerSpec;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure-Java Zero-Tick electrical solver handling synchronization, voltage compatibility,
 * frequency speed/efficiency physics, 3-phase vectorial neutral current, cable ampacity,
 * and BusbarNode middleware evaluation.
 */
public class PowerNetworkSolver {

    private static final double SQRT_3 = Math.sqrt(3.0);
    private static final double SINGLE_PHASE_VOLTAGE_V = 230.0;
    private static final double VOLTAGE_TOLERANCE_RATIO = 0.10;
    private static final double NEUTRAL_IMBALANCE_RATIO = 0.60;

    public PowerSolveResult solveComponent(
            ZeroTickTopologyGraph<PowerNode, PowerSpec> graph,
            Set<LayerKey> component
    ) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(component, "component");

        if (component.isEmpty()) {
            return new PowerSolveResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, LockoutReason.NONE, Collections.emptyMap());
        }

        List<PowerNode> sources = new ArrayList<>();
        List<PowerNode> consumers = new ArrayList<>();
        List<PowerNode> conduits = new ArrayList<>();
        List<BusbarNode> busbars = new ArrayList<>();
        Map<String, LockoutReason> nodeLockouts = new LinkedHashMap<>();

        for (LayerKey key : component) {
            Optional<PowerNode> maybeNode = graph.getNode(key);
            if (maybeNode.isEmpty()) {
                continue;
            }
            PowerNode node = maybeNode.get();
            if (!node.isEnabled()) {
                continue;
            }
            switch (node.getRole()) {
                case SOURCE -> sources.add(node);
                case CONSUMER -> consumers.add(node);
                case CONDUIT -> conduits.add(node);
                case BUSBAR -> {
                    if (node instanceof BusbarNode busbar) {
                        busbars.add(busbar);
                    }
                }
            }
        }

        if (sources.isEmpty()) {
            return new PowerSolveResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, LockoutReason.NONE, nodeLockouts);
        }

        // a) Synchronisation check across active sources
        PowerNode primarySource = sources.get(0);
        boolean primaryIsDc = primarySource.getPowerSpec().phaseConfig().isDc();
        double minSourceFreq = primarySource.getActualFrequencyHz();
        double maxSourceFreq = primarySource.getActualFrequencyHz();
        double busVoltageV = primarySource.getPowerSpec().nominalVoltageV();

        for (int i = 1; i < sources.size(); i++) {
            PowerNode src = sources.get(i);
            if (src.getPowerSpec().phaseConfig().isDc() != primaryIsDc) {
                markAll(sources, nodeLockouts, LockoutReason.SYNC_MISMATCH);
                updateBusbars(busbars, busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, LockoutReason.SYNC_MISMATCH);
                return new PowerSolveResult(busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, 0, 0, 0, LockoutReason.SYNC_MISMATCH, nodeLockouts);
            }
            double srcFreq = src.getActualFrequencyHz();
            minSourceFreq = Math.min(minSourceFreq, srcFreq);
            maxSourceFreq = Math.max(maxSourceFreq, srcFreq);
            if (!primaryIsDc && (maxSourceFreq - minSourceFreq) > SysCoreConstants.SYNC_TOLERANCE_HZ) {
                markAll(sources, nodeLockouts, LockoutReason.SYNC_MISMATCH);
                updateBusbars(busbars, busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, LockoutReason.SYNC_MISMATCH);
                return new PowerSolveResult(busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, 0, 0, 0, LockoutReason.SYNC_MISMATCH, nodeLockouts);
            }
            if (isVoltageMismatch(busVoltageV, src.getPowerSpec().nominalVoltageV())) {
                nodeLockouts.put(src.getNodeId(), LockoutReason.VOLTAGE_MISMATCH);
                updateBusbars(busbars, busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, LockoutReason.VOLTAGE_MISMATCH);
                return new PowerSolveResult(busVoltageV, primarySource.getActualFrequencyHz(), 0, 0, 0, 0, 0, 0, LockoutReason.VOLTAGE_MISMATCH, nodeLockouts);
            }
        }

        double busFrequencyHz = primaryIsDc ? 0.0 : (minSourceFreq + maxSourceFreq) * 0.5;
        LockoutReason globalLockout = LockoutReason.NONE;

        // Determine minimum cable/conduit ampacity in component (nodes + edges)
        double minCableMaxAmps = Double.POSITIVE_INFINITY;
        boolean hasThreePhaseNetwork = primarySource.getPowerSpec().phaseConfig().isThreePhase();

        for (PowerNode conduit : conduits) {
            if (isVoltageMismatch(busVoltageV, conduit.getPowerSpec().nominalVoltageV())) {
                nodeLockouts.put(conduit.getNodeId(), LockoutReason.VOLTAGE_MISMATCH);
                if (globalLockout == LockoutReason.NONE) {
                    globalLockout = LockoutReason.VOLTAGE_MISMATCH;
                }
            }
            if (conduit.getPowerSpec().maxCurrentA() > 0.0) {
                minCableMaxAmps = Math.min(minCableMaxAmps, conduit.getPowerSpec().maxCurrentA());
            }
            if (conduit.getPowerSpec().phaseConfig().isThreePhase()) {
                hasThreePhaseNetwork = true;
            }
        }

        for (LayerKey key : component) {
            for (LayerKey neighbor : graph.getNeighbors(key)) {
                if (!component.contains(neighbor)) {
                    continue;
                }
                Optional<PowerSpec> edgeSpecOpt = graph.getEdge(key, neighbor);
                if (edgeSpecOpt.isPresent()) {
                    PowerSpec edgeSpec = edgeSpecOpt.get();
                    if (isVoltageMismatch(busVoltageV, edgeSpec.nominalVoltageV())) {
                        if (globalLockout == LockoutReason.NONE) {
                            globalLockout = LockoutReason.VOLTAGE_MISMATCH;
                        }
                    }
                    if (edgeSpec.maxCurrentA() > 0.0) {
                        minCableMaxAmps = Math.min(minCableMaxAmps, edgeSpec.maxCurrentA());
                    }
                    if (edgeSpec.phaseConfig().isThreePhase()) {
                        hasThreePhaseNetwork = true;
                    }
                }
            }
        }

        for (BusbarNode busbar : busbars) {
            if (isVoltageMismatch(busVoltageV, busbar.getPowerSpec().nominalVoltageV())) {
                nodeLockouts.put(busbar.getNodeId(), LockoutReason.VOLTAGE_MISMATCH);
                if (globalLockout == LockoutReason.NONE) {
                    globalLockout = LockoutReason.VOLTAGE_MISMATCH;
                }
            }
            if (busbar.getPowerSpec().maxCurrentA() > 0.0) {
                minCableMaxAmps = Math.min(minCableMaxAmps, busbar.getPowerSpec().maxCurrentA());
            }
            if (busbar.getPowerSpec().phaseConfig().isThreePhase()) {
                hasThreePhaseNetwork = true;
            }
        }

        if (!Double.isFinite(minCableMaxAmps)) {
            minCableMaxAmps = primarySource.getPowerSpec().maxCurrentA() > 0.0
                    ? primarySource.getPowerSpec().maxCurrentA()
                    : SysCoreConstants.CORE_CABLE_MAX_AMPS;
        }

        // b) & c) Voltage and Frequency checks on consumers + d) 3-Phase current accumulation
        double ampsL1 = 0.0;
        double ampsL2 = 0.0;
        double ampsL3 = 0.0;
        double speedSum = 0.0;
        double effSum = 0.0;
        int freqSamples = 0;

        for (PowerNode consumer : consumers) {
            PowerSpec cSpec = consumer.getPowerSpec();
            if (isVoltageMismatch(busVoltageV, cSpec.nominalVoltageV())) {
                nodeLockouts.put(consumer.getNodeId(), LockoutReason.VOLTAGE_MISMATCH);
                if (globalLockout == LockoutReason.NONE) {
                    globalLockout = LockoutReason.VOLTAGE_MISMATCH;
                }
                continue;
            }

            double speedMult = 1.0;
            double effFactor = 1.0;
            if (!primaryIsDc) {
                FrequencyProfile profile = consumer.getFrequencyProfile();
                if (!profile.isInOperatingRange(busFrequencyHz)) {
                    nodeLockouts.put(consumer.getNodeId(), LockoutReason.FREQ_OUT_OF_RANGE);
                    if (globalLockout == LockoutReason.NONE) {
                        globalLockout = LockoutReason.FREQ_OUT_OF_RANGE;
                    }
                    continue;
                }
                speedMult = profile.computeSpeedMultiplier(busFrequencyHz);
                effFactor = profile.computeEfficiencyFactor(busFrequencyHz);
            }

            speedSum += speedMult;
            effSum += effFactor;
            freqSamples++;

            double effectiveWatts = consumer.getActivePowerWatts() / Math.max(effFactor, 1e-6);
            PhaseConfig phase = cSpec.phaseConfig();
            double singlePhaseV = (hasThreePhaseNetwork && busVoltageV > 300.0)
                    ? (busVoltageV / SQRT_3)
                    : (busVoltageV > 0.0 ? busVoltageV : SINGLE_PHASE_VOLTAGE_V);
            if (phase == PhaseConfig.THREE_PHASE_N) {
                if (hasThreePhaseNetwork) {
                    double phaseCurrent = (busVoltageV > 0.0) ? effectiveWatts / (SQRT_3 * busVoltageV) : 0.0;
                    ampsL1 += phaseCurrent;
                    ampsL2 += phaseCurrent;
                    ampsL3 += phaseCurrent;
                } else {
                    ampsL1 += (busVoltageV > 0.0) ? (effectiveWatts / busVoltageV) : 0.0;
                }
            } else if (phase == PhaseConfig.L1) {
                ampsL1 += effectiveWatts / singlePhaseV;
            } else if (phase == PhaseConfig.L2) {
                ampsL2 += effectiveWatts / singlePhaseV;
            } else if (phase == PhaseConfig.L3) {
                ampsL3 += effectiveWatts / singlePhaseV;
            } else if (phase == PhaseConfig.DC) {
                ampsL1 += (busVoltageV > 0.0) ? (effectiveWatts / busVoltageV) : 0.0;
            }
        }

        double speedMultiplier;
        double efficiencyFactor;
        if (freqSamples > 0) {
            speedMultiplier = speedSum / freqSamples;
            efficiencyFactor = effSum / freqSamples;
        } else if (primaryIsDc) {
            speedMultiplier = 1.0;
            efficiencyFactor = 1.0;
        } else if (globalLockout == LockoutReason.FREQ_OUT_OF_RANGE) {
            speedMultiplier = 0.0;
            efficiencyFactor = 0.0;
        } else {
            FrequencyProfile sourceProfile = primarySource.getFrequencyProfile();
            speedMultiplier = sourceProfile.computeSpeedMultiplier(busFrequencyHz);
            efficiencyFactor = sourceProfile.computeEfficiencyFactor(busFrequencyHz);
        }

        // Vectorial neutral current for 120-degree 3-phase system:
        // In = sqrt(L1^2 + L2^2 + L3^2 - L1*L2 - L2*L3 - L3*L1)
        double neutralRadicand = (ampsL1 * ampsL1) + (ampsL2 * ampsL2) + (ampsL3 * ampsL3)
                - (ampsL1 * ampsL2) - (ampsL2 * ampsL3) - (ampsL3 * ampsL1);
        double ampsNeutral = primaryIsDc ? 0.0 : Math.sqrt(Math.max(0.0, neutralRadicand));

        double totalSourceMaxAmps = 0.0;
        for (PowerNode src : sources) {
            if (src.getPowerSpec().maxCurrentA() > 0.0) {
                totalSourceMaxAmps += src.getPowerSpec().maxCurrentA();
            }
        }

        double maxPhaseCurrent = Math.max(ampsL1, Math.max(ampsL2, ampsL3));
        boolean cableOverload = maxPhaseCurrent > minCableMaxAmps;
        boolean sourceOverload = totalSourceMaxAmps > 0.0 && maxPhaseCurrent > totalSourceMaxAmps;
        if (cableOverload || sourceOverload) {
            if (globalLockout == LockoutReason.NONE) {
                globalLockout = LockoutReason.OVERCURRENT;
            }
            if (cableOverload) {
                for (PowerNode conduit : conduits) {
                    if (maxPhaseCurrent > conduit.getPowerSpec().maxCurrentA()) {
                        nodeLockouts.put(conduit.getNodeId(), LockoutReason.OVERCURRENT);
                    }
                }
            }
            if (sourceOverload) {
                for (PowerNode src : sources) {
                    nodeLockouts.put(src.getNodeId(), LockoutReason.OVERCURRENT);
                }
            }
        } else if (hasThreePhaseNetwork && !primaryIsDc && ampsNeutral > (NEUTRAL_IMBALANCE_RATIO * minCableMaxAmps)) {
            if (globalLockout == LockoutReason.NONE) {
                globalLockout = LockoutReason.PHASE_IMBALANCE;
            }
        }

        // e) Evaluate all BusbarNode middlewares
        for (BusbarNode busbar : busbars) {
            LockoutReason mwReason = busbar.evaluateMiddlewares(busVoltageV, ampsL1, ampsL2, ampsL3);
            if (mwReason != LockoutReason.NONE) {
                nodeLockouts.put(busbar.getNodeId(), mwReason);
                if (globalLockout == LockoutReason.NONE) {
                    globalLockout = mwReason;
                }
            }
            busbar.updateTelemetry(busVoltageV, busFrequencyHz, ampsL1, ampsL2, ampsL3,
                    mwReason != LockoutReason.NONE ? mwReason : globalLockout);
        }

        if (globalLockout != LockoutReason.NONE) {
            speedMultiplier = 0.0;
        }

        return new PowerSolveResult(
                busVoltageV,
                busFrequencyHz,
                ampsL1,
                ampsL2,
                ampsL3,
                ampsNeutral,
                speedMultiplier,
                efficiencyFactor,
                globalLockout,
                nodeLockouts
        );
    }

    private static boolean isVoltageMismatch(double sourceVoltageV, double targetVoltageV) {
        if (sourceVoltageV <= 0.0 || targetVoltageV <= 0.0) {
            return false;
        }
        return Math.abs(targetVoltageV - sourceVoltageV) / sourceVoltageV > VOLTAGE_TOLERANCE_RATIO;
    }

    private static void markAll(List<PowerNode> nodes, Map<String, LockoutReason> lockouts, LockoutReason reason) {
        for (PowerNode node : nodes) {
            lockouts.put(node.getNodeId(), reason);
        }
    }

    private static void updateBusbars(
            List<BusbarNode> busbars,
            double voltageV,
            double frequencyHz,
            double l1,
            double l2,
            double l3,
            LockoutReason reason
    ) {
        for (BusbarNode busbar : busbars) {
            busbar.updateTelemetry(voltageV, frequencyHz, l1, l2, l3, reason);
        }
    }
}
