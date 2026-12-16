package de.mts.syscore;

import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.TrayStrand;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataLinkSpec;
import de.mts.syscore.core.data.DataNetworkSolver;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive regression tests for Tickets T-01 through T-05 from the SysCore In-Game Mod Review.
 */
class ModReviewFixesTest {

    private record SimpleEndpointDataNode(String id) implements DataDeviceNode {
        @Override public String getNodeId() { return id; }
        @Override public DataRole getRole() { return DataRole.ENDPOINT; }
        @Override public int getVlanId() { return 1; }
        @Override public double getRequiredBandwidthMbps() { return 50.0; }
        @Override public TrafficClass getTrafficClass() { return TrafficClass.TELEMETRY; }
        @Override public double getMaxAllowedLatencyMs() { return 50.0; }
        @Override public Optional<TelemetryNode> asTelemetry() { return Optional.empty(); }
        @Override public Optional<ControlEndpoint> asControl() { return Optional.empty(); }
    }

    @Test
    void t01EightParallelDataCablesInSharedTrayRemainCompletelyIsolated() {
        CableBundleNode tray = new CableBundleNode();
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        DataLinkSpec spec = new DataLinkSpec(1000.0, 0.2, 64, Set.of());
        NodePos trayPos = new NodePos(10, 64, 10);

        // Route 8 distinct copper data strands (N <-> S, dir 2 <-> dir 3) through the exact same CableTray block
        for (int lane = 0; lane < CableBundleNode.MAX_SLOTS; lane++) {
            TrayStrand strand = TrayStrand.createIsolated(CableMedia.DATA_COPPER)
                    .withConnection(2, lane) // NORTH -> paired to lane in north tray
                    .withConnection(3, lane); // SOUTH -> paired to lane in south tray
            assertEquals(2, strand.degree());
            assertFalse(strand.canAcceptNewConnection(), "Point-to-point data strand at degree=2 must reject T-branches");
            assertFalse(strand.isExternalExit(2), "Tray-to-tray paired link must not trigger external Blackbox gland");
            tray.setStrand(lane, strand);

            LayerKey startEndpoint = new LayerKey(new NodePos(10, 64, 9), "endpoint_north_" + lane);
            LayerKey trayVertex = new LayerKey(trayPos, "data_1gbps#" + lane);
            LayerKey endEndpoint = new LayerKey(new NodePos(10, 64, 11), "endpoint_south_" + lane);

            graph.addNode(startEndpoint, new SimpleEndpointDataNode("src_" + lane));
            graph.addNode(trayVertex, new SimpleEndpointDataNode("tray_lane_" + lane));
            graph.addNode(endEndpoint, new SimpleEndpointDataNode("dst_" + lane));

            graph.connect(startEndpoint, trayVertex, spec);
            graph.connect(trayVertex, endEndpoint, spec);
        }

        assertEquals(8, tray.countDataStrands());
        List<Set<LayerKey>> components = graph.getConnectedComponents();
        assertEquals(8, components.size(), "8 data cables in one CableTray must form 8 completely isolated network components");

        DataNetworkSolver solver = new DataNetworkSolver();
        for (int lane = 0; lane < CableBundleNode.MAX_SLOTS; lane++) {
            LayerKey obs = new LayerKey(new NodePos(10, 64, 9), "endpoint_north_" + lane);
            final int targetLane = lane;
            Set<LayerKey> comp = components.stream().filter(c -> c.contains(obs)).findFirst().orElseThrow();
            DataSolveResult res = solver.solve(graph, comp, obs);
            assertTrue(res.visibleDeviceIds().contains("dst_" + targetLane));
            for (int other = 0; other < CableBundleNode.MAX_SLOTS; other++) {
                if (other != targetLane) {
                    assertFalse(res.visibleDeviceIds().contains("dst_" + other),
                            "Lane " + targetLane + " must never cross-talk with lane " + other);
                }
            }
        }
    }

    @Test
    void t01MuffeEnforcesPowerOnlyAndUnlocksBranchesWhileExternalExitIsDetected() {
        // Without Muffe, Power strand is strictly capped at degree <= 2
        TrayStrand powerNoMuffe = TrayStrand.createIsolated(CableMedia.POWER_230V)
                .withConnection(2, 0)
                .withConnection(3, 0);
        assertEquals(2, powerNoMuffe.degree());
        assertFalse(powerNoMuffe.canAcceptNewConnection());
        TrayStrand rejectedThird = powerNoMuffe.withConnection(4, -1);
        assertEquals(2, rejectedThird.degree(), "Without Muffe, 3rd branch on Power strand must be rejected");

        // Installing Muffe on Power strand unlocks T-junctions & external Blackbox exit (neighborSlot = -1)
        TrayStrand powerWithMuffe = powerNoMuffe.withMuffe(true).withConnection(4, -1);
        assertTrue(powerWithMuffe.hasMuffe());
        assertEquals(3, powerWithMuffe.degree());
        assertTrue(powerWithMuffe.isExternalExit(4), "External cable connection (neighborSlot == -1) must flag Blackbox gland");
        assertFalse(powerWithMuffe.isExternalExit(2), "Internal tray lane connection (neighborSlot == 0) must not flag Blackbox gland");

        // Data strand strictly forbids Muffe even if withMuffe(true) is called
        TrayStrand dataAttempt = TrayStrand.createIsolated(CableMedia.DATA_COPPER)
                .withMuffe(true)
                .withConnection(2, 1)
                .withConnection(3, 1)
                .withConnection(4, -1);
        assertFalse(dataAttempt.hasMuffe(), "Data cables must never accept a Power Splice Muffe");
        assertEquals(2, dataAttempt.degree(), "Data cables must never exceed degree 2");
    }

    @Test
    void t02FluidRolesDistinguishPassiveTanksFromActiveMachinePorts() {
        assertNotNull(FluidNode.FluidRole.valueOf("PASSIVE_STORAGE"));
        assertNotNull(FluidNode.FluidRole.valueOf("ACTIVE_IO"));
        assertNotNull(FluidNode.FluidRole.valueOf("SOURCE"));
        assertNotNull(FluidNode.FluidRole.valueOf("SINK"));
    }

    @Test
    void t03AndT04SourceInvariantsForGhostSlotsAndWorkbenchUi() throws IOException {
        String autocrafterMenuSrc = Files.readString(
                Path.of("src/main/java/de/mts/syscore/platform/menu/AutocrafterMenu.java"), StandardCharsets.UTF_8);
        assertTrue(autocrafterMenuSrc.contains("class GhostSlot extends ResourceHandlerSlot"),
                "AutocrafterMenu must use dedicated non-consuming GhostSlot for 1. Pattern");
        assertTrue(autocrafterMenuSrc.contains("copyWithCount(1)"),
                "Autocrafter GhostSlot must copy template with count 1 without consuming carried items");

        String autocrafterBeSrc = Files.readString(
                Path.of("src/main/java/de/mts/syscore/platform/blockentity/AutocrafterBlockEntity.java"), StandardCharsets.UTF_8);
        assertFalse(autocrafterBeSrc.contains("dropResourceHandlerContents(pos, patternSlots)"),
                "Autocrafter must never drop ghost pattern items when broken");

        String wbScreenSrc = Files.readString(
                Path.of("src/main/java/de/mts/syscore/platform/client/screen/ExtendedWorkbenchScreen.java"), StandardCharsets.UTF_8);
        assertFalse(wbScreenSrc.contains("ui.syscore.workbench.load_hint"),
                "Overflowing hint text next to Save button in ExtendedWorkbenchScreen must be removed");
    }

    @Test
    void t05RemovedBlocksHaveZeroResidualReferencesInMainOrGeneratedResources() throws IOException {
        List<String> forbiddenTokens = List.of(
                "solid_fuel_generator",
                "basic_network_switch",
                "reference_cabinet_1x2"
        );

        for (Path root : List.of(Path.of("src/main/resources"), Path.of("src/generated/resources"))) {
            if (!Files.exists(root)) {
                continue;
            }
            try (var walk = Files.walk(root)) {
                for (Path p : walk.filter(Files::isRegularFile).toList()) {
                    String fileName = p.getFileName().toString();
                    for (String token : forbiddenTokens) {
                        assertFalse(fileName.contains(token), "Residual file for removed block found: " + p);
                    }
                    if (fileName.endsWith(".json")) {
                        String content = Files.readString(p, StandardCharsets.UTF_8);
                        for (String token : forbiddenTokens) {
                            assertFalse(content.contains(token),
                                    "Residual JSON reference to '" + token + "' found in " + p);
                        }
                    }
                }
            }
        }
    }
}
