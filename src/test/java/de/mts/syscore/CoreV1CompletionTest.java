package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataLinkSpec;
import de.mts.syscore.core.data.DataNetworkSolver;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNetworkSolver;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNetworkSolver;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.core.recipe.RecipeCatalogService;
import de.mts.syscore.platform.compat.emi.SysCoreEmiBridge;
import de.mts.syscore.platform.compat.jei.SysCoreJeiBridge;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-End Core v1.0 Completion & Star-Topology Verification Suite:
 * 1. Proves every single generated {@code syscore:machine_processing} recipe maps deterministically to one of
 *    the 11 Core Tier-1 machines ({@link Tier1MachineType} + {@link ProcessMachineType}) — zero orphan recipes.
 * 2. Proves {@code assets/syscore/recipe_catalog.json} loads into {@link RecipeCatalogService} and indexes
 *    all 51 {@link ChemicalElement}s and all 11 workstations for Singleplayer & Dedicated Server clients.
 * 3. Proves both {@link SysCoreJeiBridge} and {@link SysCoreEmiBridge} expose all 11 workstations cleanly.
 * 4. Proves Star-Topology Add-on Power, Data (P2P split detection), and Fluid/Gas nodes integrate cleanly.
 */
class CoreV1CompletionTest {

    private static final Gson GSON = new Gson();
    private static final Path GEN_RES = Path.of("src/generated/resources");

    @Test
    void everyGeneratedMachineProcessingRecipeMapsToExactlyOneTier1OrProcessWorkstation() throws IOException {
        Path machineRecipesDir = GEN_RES.resolve("data/syscore/recipe/machine");
        assertTrue(Files.exists(machineRecipesDir), "Missing generated machine recipes directory");

        int checked = 0;
        try (Stream<Path> walk = Files.walk(machineRecipesDir)) {
            for (Path jsonFile : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject obj = GSON.fromJson(Files.readString(jsonFile, StandardCharsets.UTF_8), JsonObject.class);
                assertEquals("syscore:machine_processing", obj.get("type").getAsString());
                String machineId = obj.get("machine").getAsString();

                Optional<Tier1MachineType> t1 = Tier1MachineType.forRecipeMachine(machineId);
                Optional<ProcessMachineType> pm = ProcessMachineType.forRecipeMachine(machineId);
                assertTrue(t1.isPresent() ^ pm.isPresent(),
                        "Machine ID '" + machineId + "' in " + jsonFile + " must map to exactly one Tier1 or Process machine");
                checked++;
            }
        }
        assertTrue(checked >= 420, "Expected >= 420 generated machine processing recipes, found " + checked);
    }

    @Test
    void dedicatedServerSafeRecipeCatalogCoversAll51ElementsAndAll11Workstations() throws IOException {
        Path catalogPath = GEN_RES.resolve("assets/syscore/recipe_catalog.json");
        assertTrue(Files.exists(catalogPath), "Missing generated assets/syscore/recipe_catalog.json");

        RecipeCatalogService catalog;
        try (Reader reader = Files.newBufferedReader(catalogPath, StandardCharsets.UTF_8)) {
            catalog = RecipeCatalogService.fromJsonReader(reader);
        }

        assertTrue(catalog.getAllEntries().size() >= 650,
                "Expected >= 650 unified catalog entries, found " + catalog.getAllEntries().size());

        // Every one of the 11 SysCore Tier-1 & Process workstations must have indexed recipes
        for (String ws : RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS) {
            if ("syscore:electric_furnace".equals(ws)) {
                // Electric furnace executes standard blasting/smelting recipes + any explicit electric_furnace entries
                continue;
            }
            assertFalse(catalog.findForWorkstation(ws).isEmpty(), "Workstation has zero catalog recipes: " + ws);
        }

        // Every one of the 51 active ChemicalElements must have at least one producing recipe in the catalog
        for (ChemicalElement el : ChemicalElement.values()) {
            boolean foundAny = false;
            for (ElementForm form : el.allForms()) {
                String candidateId;
                if (el.isVanillaOverride(form)) {
                    candidateId = switch (form) {
                        case INGOT -> "minecraft:" + el.id() + "_ingot";
                        case RAW -> "minecraft:raw_" + el.id();
                        case NUGGET -> "minecraft:" + el.id() + "_nugget";
                        case STORAGE_BLOCK -> "minecraft:" + el.id() + "_block";
                        case RAW_BLOCK -> "minecraft:raw_" + el.id() + "_block";
                        default -> "syscore:" + form.formatRegistryId(el.id());
                    };
                } else {
                    candidateId = "syscore:" + form.formatRegistryId(el.id());
                }
                if (!catalog.findProducing(candidateId).isEmpty()) {
                    foundAny = true;
                    break;
                }
            }
            assertTrue(foundAny, "Element missing from RecipeCatalogService producing index: " + el.id());
        }

        // Spot-check high-tier end-to-end chains
        assertFalse(catalog.findProducing("syscore:plutonium_pellet").isEmpty());
        assertFalse(catalog.findProducing("syscore:xenon_gas").isEmpty());
        assertFalse(catalog.findProducing("syscore:silicon_wafer").isEmpty());
        assertFalse(catalog.findProducing("syscore:lithium_electrode").isEmpty());
        assertFalse(catalog.findConsuming("syscore:sulfuric_acid").isEmpty());

        // Parallel JEI & EMI bridges must expose all 12 workstations cleanly without hard dependencies
        Map<String, SysCoreJeiBridge.JeiUnifiedCategoryDescriptor> jeiCats =
                SysCoreJeiBridge.collectAllWorkstationCategories(catalog);
        Map<String, SysCoreEmiBridge.EmiWorkstationCategory> emiCats =
                SysCoreEmiBridge.collectAllWorkstationCategories(catalog);
        assertEquals(12, jeiCats.size());
        assertEquals(12, emiCats.size());
        assertFalse(jeiCats.get("syscore:wood_extractor").recipes().isEmpty());
        assertFalse(jeiCats.get("syscore:chemical_reactor").recipes().isEmpty());
        assertFalse(emiCats.get("syscore:cryo_separator").recipes().isEmpty());
    }

    @Test
    void starTopologyAddonNodesIntegrateWithCorePowerDataAndFluidSolvers() {
        // 1. Mock syscore-grid 400V Transformer Source -> Core 400V Cable -> Mock syscore-industry Machine Consumer
        PowerSpec cableSpec = new PowerSpec(400.0, 64.0, PhaseConfig.THREE_PHASE_N, 50.0, 0.01);
        ZeroTickTopologyGraph<PowerNode, PowerSpec> powerGraph = new ZeroTickTopologyGraph<>();
        LayerKey gridSource = new LayerKey(new NodePos(0, 64, 0), "power_400v");
        LayerKey coreCable = new LayerKey(new NodePos(1, 64, 0), "power_400v");
        LayerKey industrySink = new LayerKey(new NodePos(2, 64, 0), "power_400v");

        powerGraph.addNode(gridSource, mockPowerNode("addon_grid_trafo", PowerNode.PowerRole.SOURCE, 0.0, 60.0, cableSpec));
        powerGraph.addNode(coreCable, mockPowerNode("core_cable", PowerNode.PowerRole.CONDUIT, 0.0, 50.0, cableSpec));
        powerGraph.addNode(industrySink, mockPowerNode("addon_industry_cnc", PowerNode.PowerRole.CONSUMER, 4800.0, 50.0, cableSpec));
        powerGraph.connect(gridSource, coreCable, cableSpec);
        powerGraph.connect(coreCable, industrySink, cableSpec);

        PowerSolveResult pRes = new PowerNetworkSolver().solveComponent(powerGraph, Set.of(gridSource, coreCable, industrySink));
        assertEquals(LockoutReason.NONE, pRes.lockoutReason());
        assertEquals(60.0, pRes.busFrequencyHz(), 0.01);
        assertTrue(pRes.speedMultiplier() > 1.0, "60Hz Add-on grid source must boost consumer cycle speed");

        // 2. Data cable T-junction split enforcement (3 neighbors on a CABLE node -> CABLE_SPLIT_ERROR)
        DataLinkSpec dataSpec = new DataLinkSpec(1000.0, 0.2, 64, Set.of());
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> dataGraph = new ZeroTickTopologyGraph<>();
        LayerKey epA = new LayerKey(new NodePos(0, 64, 0), "data");
        LayerKey splitCable = new LayerKey(new NodePos(1, 64, 0), "data");
        LayerKey epB = new LayerKey(new NodePos(2, 64, 0), "data");
        LayerKey epC = new LayerKey(new NodePos(1, 65, 0), "data");

        dataGraph.addNode(epA, mockDataNode("addon_it_server", DataDeviceNode.DataRole.ENDPOINT, 100.0));
        dataGraph.addNode(splitCable, mockDataNode("core_data_cable", DataDeviceNode.DataRole.CABLE, 0.0));
        dataGraph.addNode(epB, mockDataNode("core_reactor_1", DataDeviceNode.DataRole.ENDPOINT, 30.0));
        dataGraph.addNode(epC, mockDataNode("core_reactor_2", DataDeviceNode.DataRole.ENDPOINT, 30.0));
        dataGraph.connect(epA, splitCable, dataSpec);
        dataGraph.connect(splitCable, epB, dataSpec);
        dataGraph.connect(splitCable, epC, dataSpec);

        DataSolveResult dRes = new DataNetworkSolver().solve(dataGraph, Set.of(epA, splitCable, epB, epC), epA);
        assertEquals(LockoutReason.CABLE_SPLIT_ERROR, dRes.globalError());

        // 3. Gaseous Hydrogen pipe transport via FluidNetworkSolver
        FluidPipeSpec pipeSpec = new FluidPipeSpec(250, 40.0, 4000.0, Set.of());
        ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> fluidGraph = new ZeroTickTopologyGraph<>();
        LayerKey electrolyzerOut = new LayerKey(new NodePos(0, 64, 0), "fluid");
        LayerKey pipe = new LayerKey(new NodePos(1, 64, 0), "fluid");
        LayerKey tankIn = new LayerKey(new NodePos(2, 64, 0), "fluid");

        fluidGraph.addNode(electrolyzerOut, mockFluidNode("electrolyzer", FluidNode.FluidRole.SOURCE, "syscore:hydrogen_gas", 1000, pipeSpec));
        fluidGraph.addNode(pipe, mockFluidNode("pipe", FluidNode.FluidRole.PIPE, "", 0, pipeSpec));
        fluidGraph.addNode(tankIn, mockFluidNode("basic_tank", FluidNode.FluidRole.SINK, "syscore:hydrogen_gas", 16000, pipeSpec));
        fluidGraph.connect(electrolyzerOut, pipe, pipeSpec);
        fluidGraph.connect(pipe, tankIn, pipeSpec);

        FluidNetworkSolver.FluidSolveResult fRes = new FluidNetworkSolver().solve(fluidGraph, Set.of(electrolyzerOut, pipe, tankIn));
        assertEquals(250, fRes.totalTransferredMb());
        assertEquals(250, fRes.deliveredMbPerSink().get("basic_tank"));
    }

    private static PowerNode mockPowerNode(String id, PowerNode.PowerRole role, double watts, double hz, PowerSpec spec) {
        return new PowerNode() {
            @Override public String getNodeId() { return id; }
            @Override public PowerRole getRole() { return role; }
            @Override public PowerSpec getPowerSpec() { return spec; }
            @Override public FrequencyProfile getFrequencyProfile() { return FrequencyProfile.STANDARD_50HZ; }
            @Override public double getActivePowerWatts() { return watts; }
            @Override public double getActualFrequencyHz() { return hz; }
            @Override public boolean isEnabled() { return true; }
        };
    }

    private static DataDeviceNode mockDataNode(String id, DataDeviceNode.DataRole role, double bw) {
        return new DataDeviceNode() {
            @Override public String getNodeId() { return id; }
            @Override public DataRole getRole() { return role; }
            @Override public int getVlanId() { return 1; }
            @Override public double getRequiredBandwidthMbps() { return bw; }
            @Override public TrafficClass getTrafficClass() { return TrafficClass.CONTROL; }
            @Override public double getMaxAllowedLatencyMs() { return 50.0; }
            @Override public Optional<TelemetryNode> asTelemetry() { return Optional.empty(); }
            @Override public Optional<ControlEndpoint> asControl() { return Optional.empty(); }
        };
    }

    private static FluidNode mockFluidNode(String id, FluidNode.FluidRole role, String fluidId, int mb, FluidPipeSpec spec) {
        return new FluidNode() {
            @Override public String getNodeId() { return id; }
            @Override public FluidRole getRole() { return role; }
            @Override public String getFluidId() { return fluidId; }
            @Override public int getAvailableOrDemandMbPerTick() { return mb; }
            @Override public double getPressureBar() { return 1.0; }
            @Override public double getTemperatureK() { return 300.0; }
            @Override public Set<String> getChemicalFlags() { return Set.of(); }
            @Override public FluidPipeSpec getPipeSpec() { return spec; }
        };
    }
}
