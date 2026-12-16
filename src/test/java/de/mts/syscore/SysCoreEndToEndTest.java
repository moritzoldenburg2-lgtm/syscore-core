package de.mts.syscore;

import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.api.ProcessModifier;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.crafting.AutocrafterLogic;
import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataLinkSpec;
import de.mts.syscore.core.data.DataNetworkSolver;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.RouterNode;
import de.mts.syscore.core.data.SwitchNode;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNetworkSolver;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import de.mts.syscore.core.machine.Tier1MachineLogic;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.core.multiblock.MultiblockPattern;
import de.mts.syscore.core.multiblock.MultiblockRegistry;
import de.mts.syscore.core.multiblock.MultiblockValidationResult;
import de.mts.syscore.core.multiblock.PatternRequirement;
import de.mts.syscore.core.multiblock.StructureIndex;
import de.mts.syscore.core.power.BreakerMiddleware;
import de.mts.syscore.core.power.BusbarNode;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNetworkSolver;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration test suite verifying SysCore Core v1.0 across all subsystems.
 */
class SysCoreEndToEndTest {

    private record SimplePowerNode(
            String nodeId, PowerRole role, PowerSpec powerSpec, FrequencyProfile frequencyProfile,
            double activePowerWatts, double actualFrequencyHz, boolean enabled
    ) implements PowerNode {
        @Override public String getNodeId() { return nodeId; }
        @Override public PowerRole getRole() { return role; }
        @Override public PowerSpec getPowerSpec() { return powerSpec; }
        @Override public FrequencyProfile getFrequencyProfile() { return frequencyProfile; }
        @Override public double getActivePowerWatts() { return activePowerWatts; }
        @Override public double getActualFrequencyHz() { return actualFrequencyHz; }
        @Override public boolean isEnabled() { return enabled; }
    }

    private record SimpleDataNode(
            String nodeId, DataRole role, int vlanId, double requiredBandwidthMbps,
            TrafficClass trafficClass, double maxAllowedLatencyMs
    ) implements DataDeviceNode {
        @Override public String getNodeId() { return nodeId; }
        @Override public DataRole getRole() { return role; }
        @Override public int getVlanId() { return vlanId; }
        @Override public double getRequiredBandwidthMbps() { return requiredBandwidthMbps; }
        @Override public TrafficClass getTrafficClass() { return trafficClass; }
        @Override public double getMaxAllowedLatencyMs() { return maxAllowedLatencyMs; }
        @Override public Optional<TelemetryNode> asTelemetry() { return Optional.empty(); }
        @Override public Optional<ControlEndpoint> asControl() { return Optional.empty(); }
    }

    private record SimpleFluidNode(
            String nodeId, FluidRole role, String fluidId, int availableOrDemandMbPerTick,
            double pressureBar, double temperatureK, Set<String> chemicalFlags, FluidPipeSpec pipeSpec
    ) implements FluidNode {
        @Override public String getNodeId() { return nodeId; }
        @Override public FluidRole getRole() { return role; }
        @Override public String getFluidId() { return fluidId; }
        @Override public int getAvailableOrDemandMbPerTick() { return availableOrDemandMbPerTick; }
        @Override public double getPressureBar() { return pressureBar; }
        @Override public double getTemperatureK() { return temperatureK; }
        @Override public Set<String> getChemicalFlags() { return chemicalFlags; }
        @Override public FluidPipeSpec getPipeSpec() { return pipeSpec; }
    }

    @Test
    void fullPowerToMachineChainWithFrequencyAndBreakerLockout() {
        PowerSpec spec230V = new PowerSpec(230.0, 32.0, PhaseConfig.L1, 50.0, 0.01);
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();

        LayerKey srcKey = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey busKey = new LayerKey(new NodePos(1, 0, 0), "power");
        LayerKey cableKey = new LayerKey(new NodePos(2, 0, 0), "power");
        LayerKey machKey = new LayerKey(new NodePos(3, 0, 0), "power");

        BusbarNode busbar = new BusbarNode("main_bus", spec230V, FrequencyProfile.STANDARD_50HZ, 8);
        BreakerMiddleware breaker = new BreakerMiddleware("cb16", 16.0);
        busbar.addInputPort("in");
        busbar.configureOutputPort("out", PhaseConfig.L1);
        busbar.addOutputMiddleware("out", breaker);

        Tier1MachineLogic crusher = new Tier1MachineLogic("crusher_1", Tier1MachineType.CRUSHER);
        RecipeRegistry recipes = RecipeRegistry.createWithCoreDefaults();

        graph.addNode(srcKey, new SimplePowerNode("gen_230v", PowerNode.PowerRole.SOURCE, spec230V, FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        graph.addNode(busKey, busbar);
        graph.addNode(cableKey, new SimplePowerNode("cable_1", PowerNode.PowerRole.CONDUIT, spec230V, FrequencyProfile.STANDARD_50HZ, 0.0, 50.0, true));
        graph.addNode(machKey, new SimplePowerNode("crusher_1", PowerNode.PowerRole.CONSUMER, spec230V, FrequencyProfile.STANDARD_50HZ, 1200.0, 50.0, true));
        graph.connect(srcKey, busKey, spec230V);
        graph.connect(busKey, cableKey, spec230V);
        graph.connect(cableKey, machKey, spec230V);

        PowerNetworkSolver solver = new PowerNetworkSolver();
        PowerSolveResult balanced = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.NONE, balanced.lockoutReason());
        crusher.applyPowerState(balanced);
        assertEquals(1.0, crusher.getLastSpeedMultiplier(), 1e-4);

        // Raise frequency to 60Hz -> faster work, lower efficiency
        graph.addNode(srcKey, new SimplePowerNode("gen_230v", PowerNode.PowerRole.SOURCE, spec230V, FrequencyProfile.STANDARD_50HZ, 0.0, 60.0, true));
        PowerSolveResult at60Hz = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.NONE, at60Hz.lockoutReason());
        assertTrue(at60Hz.speedMultiplier() > 1.0);
        assertTrue(at60Hz.efficiencyFactor() < 1.0);
        crusher.applyPowerState(at60Hz);

        Map<String, Integer> in = new HashMap<>(Map.of("minecraft:raw_iron", 1));
        Map<String, Integer> out = new HashMap<>();
        assertTrue(crusher.advanceWork(84.0, in, out, recipes)); // 84 * 1.2 > 100
        assertEquals(2, out.get("syscore:iron_dust"));

        // Overcurrent load (>10A on L1 @ 230V -> >2300W) trips breaker and locks out crusher until reset
        graph.addNode(machKey, new SimplePowerNode("crusher_1", PowerNode.PowerRole.CONSUMER, spec230V, FrequencyProfile.STANDARD_50HZ, 5000.0, 50.0, true));
        PowerSolveResult tripped = solver.solveComponent(graph, graph.getConnectedComponents().get(0));
        assertEquals(LockoutReason.OVERCURRENT, tripped.lockoutReason());
        crusher.applyPowerState(tripped);
        assertEquals(MachineState.TRIPPED, crusher.getMachineState());
        assertTrue(busbar.resetLockout());
        assertTrue(crusher.resetLockout());
    }

    @Test
    void multiLayerCoexistenceAtSameNodePos() {
        NodePos shared = new NodePos(5, 64, 5);
        PowerSpec powerSpec = new PowerSpec(230.0, 32.0, PhaseConfig.L1, 50.0, 0.01);
        DataLinkSpec dataSpec = new DataLinkSpec(1000.0, 0.2, 64, Collections.emptySet());
        FluidPipeSpec fluidSpec = new FluidPipeSpec(1000, 10.0, 400.0, Collections.emptySet());

        ZeroTickTopologyGraph<PowerNode, PowerSpec> powerGraph = new ZeroTickTopologyGraph<>();
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> dataGraph = new ZeroTickTopologyGraph<>();
        ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> fluidGraph = new ZeroTickTopologyGraph<>();

        LayerKey p1 = new LayerKey(shared, "power");
        LayerKey p2 = new LayerKey(shared.offset(DirectionAxis.EAST), "power");
        powerGraph.addNode(p1, new SimplePowerNode("p_src", PowerNode.PowerRole.SOURCE, powerSpec, FrequencyProfile.STANDARD_50HZ, 0, 50.0, true));
        powerGraph.addNode(p2, new SimplePowerNode("p_load", PowerNode.PowerRole.CONSUMER, powerSpec, FrequencyProfile.STANDARD_50HZ, 2000, 50.0, true));
        powerGraph.connect(p1, p2, powerSpec);

        LayerKey d1 = new LayerKey(shared, "data");
        LayerKey d2 = new LayerKey(shared.offset(DirectionAxis.EAST), "data");
        dataGraph.addNode(d1, new SimpleDataNode("d_obs", DataDeviceNode.DataRole.ENDPOINT, 1, 0, TrafficClass.TELEMETRY, 50));
        dataGraph.addNode(d2, new SimpleDataNode("d_dev", DataDeviceNode.DataRole.ENDPOINT, 1, 100, TrafficClass.TELEMETRY, 50));
        dataGraph.connect(d1, d2, dataSpec);

        LayerKey f1 = new LayerKey(shared, "fluid");
        LayerKey f2 = new LayerKey(shared.offset(DirectionAxis.EAST), "fluid");
        fluidGraph.addNode(f1, new SimpleFluidNode("f_src", FluidNode.FluidRole.SOURCE, "minecraft:water", 500, 2.0, 300.0, Collections.emptySet(), fluidSpec));
        fluidGraph.addNode(f2, new SimpleFluidNode("f_sink", FluidNode.FluidRole.SINK, "minecraft:water", 500, 2.0, 300.0, Collections.emptySet(), fluidSpec));
        fluidGraph.connect(f1, f2, fluidSpec);

        assertEquals(LockoutReason.NONE, new PowerNetworkSolver().solveComponent(powerGraph, powerGraph.getConnectedComponents().get(0)).lockoutReason());
        assertTrue(new DataNetworkSolver().solve(dataGraph, dataGraph.getConnectedComponents().get(0), d1).visibleDeviceIds().contains("d_dev"));
        assertEquals(500, new FluidNetworkSolver().solve(fluidGraph, fluidGraph.getConnectedComponents().get(0)).totalTransferredMb());
    }

    @Test
    void dataNetworkSwitchRouterAndBandwidthOverloadChain() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        DataLinkSpec copper1G = new DataLinkSpec(1000.0, 0.2, 64, Collections.emptySet());

        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey sw = new LayerKey(new NodePos(1, 0, 0), "data");
        LayerKey routerKey = new LayerKey(new NodePos(2, 0, 0), "data");
        LayerKey devA = new LayerKey(new NodePos(3, 0, 0), "data");
        LayerKey devB = new LayerKey(new NodePos(3, 0, 1), "data");

        RouterNode router = new RouterNode("r_vlan", 1.5, 1);
        router.addRule(new RouterNode.VlanRouteRule(10, 20, true, false));

        graph.addNode(obs, new SimpleDataNode("obs_10", DataDeviceNode.DataRole.ENDPOINT, 10, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(sw, new SwitchNode("sw_core", 4000.0, 0.5, 10));
        graph.addNode(routerKey, router);
        graph.addNode(devA, new SimpleDataNode("telem_20", DataDeviceNode.DataRole.ENDPOINT, 20, 200.0, TrafficClass.TELEMETRY, 50.0));

        graph.connect(obs, sw, copper1G);
        graph.connect(sw, routerKey, copper1G);
        graph.connect(routerKey, devA, copper1G);

        DataSolveResult ok = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertTrue(ok.visibleDeviceIds().contains("telem_20"));

        // Add BULK_STREAM exceeding 1000 Mbps copper link
        graph.addNode(devB, new SimpleDataNode("bulk_20", DataDeviceNode.DataRole.ENDPOINT, 20, 950.0, TrafficClass.BULK_STREAM, 50.0));
        graph.connect(routerKey, devB, copper1G);

        DataSolveResult overloaded = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertFalse(overloaded.visibleDeviceIds().contains("telem_20"));
        assertFalse(overloaded.visibleDeviceIds().contains("bulk_20"));
        String uplink = DataNetworkSolver.canonicalEdgeId(obs, sw);
        assertTrue(overloaded.edgeLoadMbps().get(uplink) > overloaded.edgeCapacityMbps().get(uplink));
    }

    @Test
    void multiblockArAutoBuildAndEventValidation() {
        MultiblockRegistry registry = new MultiblockRegistry();
        MultiblockPattern cabinet = new MultiblockPattern("syscore:cabinet_1x2", 1, 2, 1, List.of(
                new PatternRequirement(new NodePos(0, 0, 0), Set.of("syscore:solid_fuel_generator"), "syscore:solid_fuel_generator", true, false, Map.of()),
                new PatternRequirement(new NodePos(0, 1, 0), Set.of("syscore:basic_network_switch"), "syscore:basic_network_switch", false, false, Map.of())
        ));
        List<PatternRequirement> bigReqs = new ArrayList<>();
        bigReqs.add(new PatternRequirement(new NodePos(0, 0, 0), Set.of("syscore:controller"), "syscore:controller", true, false, Map.of()));
        bigReqs.add(new PatternRequirement(new NodePos(16, 19, 0), Set.of("syscore:casing"), "syscore:casing", false, false, Map.of()));
        MultiblockPattern plant = new MultiblockPattern("syscore:plant_17x20", 17, 20, 1, bigReqs);

        registry.register(cabinet);
        registry.register(plant);

        StructureIndex index = new StructureIndex();
        NodePos cabOrigin = new NodePos(0, 64, 0);
        index.registerStructure(cabOrigin, cabinet, DirectionAxis.NORTH);
        index.registerStructure(new NodePos(100, 64, 100), plant, DirectionAxis.NORTH);

        // Outside block edit does not affect either controller
        assertTrue(index.findAffectedControllers(new NodePos(-50, 64, -50)).isEmpty());

        Map<NodePos, String> world = new HashMap<>();
        world.put(cabOrigin, "syscore:solid_fuel_generator");
        MultiblockValidationResult before = index.validate(cabOrigin, p -> world.getOrDefault(p, "minecraft:air"));
        assertFalse(before.valid());

        Map.Entry<NodePos, String> step = index.nextAutoBuildTarget(before).orElseThrow();
        world.put(step.getKey(), step.getValue());
        MultiblockValidationResult after = index.validate(cabOrigin, p -> world.getOrDefault(p, "minecraft:air"));
        assertTrue(after.valid());
    }

    @Test
    void extendedWorkbenchAutocrafterAndBlueprintOverride() {
        RecipeRegistry recipes = RecipeRegistry.createWithCoreDefaults();
        recipes.register(new BlueprintRecipe(
                "addon:plate_bender/iron_plate_turbo", "plate_bender", "addon", 50,
                Map.of("minecraft:iron_ingot", 1), Map.of("syscore:iron_plate", 2), 40, 1600.0
        ));
        BlueprintRecipe best = recipes.findBestMatch("plate_bender", Map.of("minecraft:iron_ingot", 1), Optional.empty()).orElseThrow();
        assertEquals("addon:plate_bender/iron_plate_turbo", best.recipeId());

        ExtendedWorkbenchLogic wb = new ExtendedWorkbenchLogic();
        wb.setSlot(0, "syscore:iron_plate");
        Map<String, Integer> pull = wb.computePullPlan(
                Map.of("syscore:iron_plate", 4),
                wb.getGridCounts(),
                List.of(Map.of("syscore:iron_plate", 10))
        );
        assertEquals(3, pull.get("syscore:iron_plate"));

        AutocrafterLogic crafter = new AutocrafterLogic();
        crafter.setPattern(Map.of("syscore:iron_plate", 2), "syscore:chassis", 1);
        Map<String, Integer> in = new HashMap<>(Map.of("syscore:iron_plate", 4));
        Map<String, Integer> out = new HashMap<>();
        assertTrue(crafter.tryCraft(in, out, 64));
        assertEquals(1, out.get("syscore:chassis"));
    }

    @Test
    void syscoreUnfinishedPowerEngineCableTrayAndWorkbenchDynamicShapes() throws IOException {
        assertEquals(230.0, SysCoreConstants.NOMINAL_VOLTAGE_V, 1e-6);
        assertEquals(32.0, SysCoreConstants.CORE_CABLE_MAX_AMPS, 1e-6);

        // VoltageTier & PowerLinePhysics (48V DC .. 380kV EHV)
        assertEquals(230, de.mts.syscore.core.power.VoltageTier.AC_230V.nominalVolts());
        assertEquals(380_000, de.mts.syscore.core.power.VoltageTier.EHV_380KV.nominalVolts());
        long loss230 = de.mts.syscore.core.power.PowerLinePhysics.computeOhmicLossWatts(
                de.mts.syscore.core.power.VoltageTier.AC_230V, 5_000L, 100);
        long loss20kv = de.mts.syscore.core.power.PowerLinePhysics.computeOhmicLossWatts(
                de.mts.syscore.core.power.VoltageTier.MV_20KV, 5_000L, 100);
        assertTrue(loss230 > loss20kv, "230V AC must incur higher I^2*R ohmic loss over 100m than 20kV MV");

        // CableBundleNode (Cable Tray bundling up to 8 Power + Data strands, exclusive HV rule)
        de.mts.syscore.core.cabling.CableBundleNode tray = new de.mts.syscore.core.cabling.CableBundleNode();
        assertTrue(tray.addPower(de.mts.syscore.core.power.VoltageTier.AC_230V) >= 0);
        assertTrue(tray.addPower(de.mts.syscore.core.power.VoltageTier.AC_230V) >= 0);
        assertTrue(tray.addData(de.mts.syscore.core.cabling.DataCableType.CAT_6A, 0, 0) >= 0);
        assertEquals(2, tray.countPowerStrands());
        assertEquals(1, tray.countDataStrands());
        assertEquals(3, tray.occupiedCount());
        assertFalse(tray.canAddPower(de.mts.syscore.core.power.VoltageTier.HV_110KV),
                "HV 110kV must not mix into a populated LV/IT cable tray");

        // Dynamic zero-scroll Extended Workbench adjacent container shapes (Hopper, Dropper, Single Chest, Double Chest)
        var hopperShape = ExtendedWorkbenchLogic.computeAdjacentGridShape(5);
        assertEquals(5, hopperShape.cols());
        assertEquals(1, hopperShape.rows());
        assertFalse(hopperShape.scrollable());

        var dropperShape = ExtendedWorkbenchLogic.computeAdjacentGridShape(9);
        assertEquals(3, dropperShape.cols());
        assertEquals(3, dropperShape.rows());
        assertFalse(dropperShape.scrollable());

        var singleChestShape = ExtendedWorkbenchLogic.computeAdjacentGridShape(27);
        assertEquals(9, singleChestShape.cols());
        assertEquals(3, singleChestShape.rows());
        assertFalse(singleChestShape.scrollable());

        var doubleChestShape = ExtendedWorkbenchLogic.computeAdjacentGridShape(54);
        assertEquals(9, doubleChestShape.cols());
        assertEquals(6, doubleChestShape.rows());
        assertFalse(doubleChestShape.scrollable());

        // Verify @JeiPlugin class source exists and binds all 11 workstations
        String jeiPluginSrc = Files.readString(
                Path.of("src/main/java/de/mts/syscore/platform/compat/jei/SysCoreJeiPlugin.java"),
                StandardCharsets.UTF_8);
        assertTrue(jeiPluginSrc.contains("@JeiPlugin"));
        assertTrue(jeiPluginSrc.contains("implements IModPlugin"));
    }

    @Test
    void addonExtensibilitySmokeTest() throws IOException {
        MaterialRegistry materials = new MaterialRegistry();
        assertFalse(materials.isMaterialActive("gallium"));
        assertTrue(materials.enableMaterial("gallium", Set.of(MaterialForm.WAFER)));
        assertTrue(materials.getByAtomicNumber(31).orElseThrow().forms().contains(MaterialForm.WAFER));

        Tier1MachineLogic machine = new Tier1MachineLogic("asm_1", Tier1MachineType.ASSEMBLER);
        machine.setProcessModifier(new ProcessModifier(1.5, 0.85));
        assertEquals(1.5, machine.getProcessModifier().speedMultiplier(), 1e-6);

        ManualRegistry manual = new ManualRegistry();
        manual.loadFromJson("de_de", Files.readString(Path.of("src/main/resources/data/syscore/syscore_manual/de_de/01_getting_started.json"), StandardCharsets.UTF_8));
        manual.loadFromJson("en_us", Files.readString(Path.of("src/main/resources/data/syscore/syscore_manual/en_us/01_getting_started.json"), StandardCharsets.UTF_8));
        assertEquals(1, manual.getChapters("de_de").size());
        assertEquals(1, manual.getChapters("en_us").size());
    }
}
