package de.mts.syscore.core.data;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DataNetworkSolverTest {

    private record SimpleDataNode(
            String nodeId,
            DataRole role,
            int vlanId,
            double requiredBandwidthMbps,
            TrafficClass trafficClass,
            double maxAllowedLatencyMs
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

    private static DataLinkSpec copper1G() {
        return new DataLinkSpec(SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS, 0.2, 64, Collections.emptySet());
    }

    @Test
    void validPointToPointConnection() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey cable = new LayerKey(new NodePos(1, 0, 0), "data");
        LayerKey sensor = new LayerKey(new NodePos(2, 0, 0), "data");

        graph.addNode(obs, new SimpleDataNode("terminal", DataDeviceNode.DataRole.ENDPOINT, 10, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(cable, new SimpleDataNode("c1", DataDeviceNode.DataRole.CABLE, 10, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(sensor, new SimpleDataNode("crusher", DataDeviceNode.DataRole.ENDPOINT, 10, 120.0, TrafficClass.TELEMETRY, 50.0));
        graph.connect(obs, cable, copper1G());
        graph.connect(cable, sensor, copper1G());

        DataSolveResult result = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertEquals(LockoutReason.NONE, result.globalError());
        assertTrue(result.visibleDeviceIds().contains("crusher"));
        assertTrue(result.droppedDevices().isEmpty());
    }

    @Test
    void tJunctionCableTriggersCableSplitError() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey cable = new LayerKey(new NodePos(1, 0, 0), "data");
        LayerKey devA = new LayerKey(new NodePos(2, 0, 0), "data");
        LayerKey devB = new LayerKey(new NodePos(1, 0, 1), "data");

        graph.addNode(obs, new SimpleDataNode("obs", DataDeviceNode.DataRole.ENDPOINT, 1, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(cable, new SimpleDataNode("t_cable", DataDeviceNode.DataRole.CABLE, 1, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(devA, new SimpleDataNode("devA", DataDeviceNode.DataRole.ENDPOINT, 1, 50, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(devB, new SimpleDataNode("devB", DataDeviceNode.DataRole.ENDPOINT, 1, 50, TrafficClass.TELEMETRY, 50.0));
        graph.connect(obs, cable, copper1G());
        graph.connect(cable, devA, copper1G());
        graph.connect(cable, devB, copper1G());

        DataSolveResult result = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertEquals(LockoutReason.CABLE_SPLIT_ERROR, result.globalError());
        assertTrue(result.visibleDeviceIds().isEmpty());
    }

    @Test
    void switchFansOutFourDevicesAndDetectsBandwidthOverload() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey swKey = new LayerKey(new NodePos(1, 0, 0), "data");
        SwitchNode sw = new SwitchNode("sw1", 4000.0, 0.5, 10);

        graph.addNode(obs, new SimpleDataNode("obs", DataDeviceNode.DataRole.ENDPOINT, 10, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(swKey, sw);
        graph.connect(obs, swKey, copper1G());

        for (int i = 1; i <= 4; i++) {
            LayerKey devKey = new LayerKey(new NodePos(2, 0, i), "data");
            graph.addNode(devKey, new SimpleDataNode("dev" + i, DataDeviceNode.DataRole.ENDPOINT, 10, 200.0, TrafficClass.TELEMETRY, 50.0));
            graph.connect(swKey, devKey, copper1G());
        }

        // 4 * 200 = 800 Mbit/s <= 1000 Mbit/s uplink -> all 4 visible
        DataSolveResult ok = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertEquals(LockoutReason.NONE, ok.globalError());
        assertEquals(4, ok.visibleDeviceIds().size());

        // Add a 5th device pushing uplink to 1200 Mbit/s > 1000 Mbit/s -> BANDWIDTH_OVERLOAD
        LayerKey dev5 = new LayerKey(new NodePos(2, 0, 5), "data");
        graph.addNode(dev5, new SimpleDataNode("dev5", DataDeviceNode.DataRole.ENDPOINT, 10, 400.0, TrafficClass.BULK_STREAM, 50.0));
        graph.connect(swKey, dev5, copper1G());

        DataSolveResult overloaded = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertTrue(overloaded.visibleDeviceIds().isEmpty());
        assertEquals(LockoutReason.BANDWIDTH_OVERLOAD, overloaded.droppedDevices().get("dev5"));
        String uplinkId = DataNetworkSolver.canonicalEdgeId(obs, swKey);
        assertTrue(overloaded.edgeLoadMbps().get(uplinkId) > overloaded.edgeCapacityMbps().get(uplinkId));
    }

    @Test
    void switchBackplaneOverloadDropsDevices() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey swKey = new LayerKey(new NodePos(1, 0, 0), "data");
        LayerKey devKey = new LayerKey(new NodePos(2, 0, 0), "data");

        DataLinkSpec fiber10G = new DataLinkSpec(10000.0, 0.05, 128, Collections.emptySet());
        graph.addNode(obs, new SimpleDataNode("obs", DataDeviceNode.DataRole.ENDPOINT, 1, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(swKey, new SwitchNode("small_sw", 500.0, 0.5, 1));
        graph.addNode(devKey, new SimpleDataNode("heavy_stream", DataDeviceNode.DataRole.ENDPOINT, 1, 800.0, TrafficClass.BULK_STREAM, 50.0));
        graph.connect(obs, swKey, fiber10G);
        graph.connect(swKey, devKey, fiber10G);

        DataSolveResult result = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertFalse(result.visibleDeviceIds().contains("heavy_stream"));
        assertEquals(LockoutReason.SWITCH_OVERLOAD, result.droppedDevices().get("heavy_stream"));
    }

    @Test
    void routerIsolatesAndBridgesVlansWithReadControlSeparation() {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        LayerKey obs = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey routerKey = new LayerKey(new NodePos(1, 0, 0), "data");
        LayerKey telemetryDev = new LayerKey(new NodePos(2, 0, 0), "data");
        LayerKey controlDev = new LayerKey(new NodePos(2, 0, 1), "data");

        RouterNode router = new RouterNode("r1", 1.5, 1);
        graph.addNode(obs, new SimpleDataNode("obs_v10", DataDeviceNode.DataRole.ENDPOINT, 10, 0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(routerKey, router);
        graph.addNode(telemetryDev, new SimpleDataNode("sensor_v20", DataDeviceNode.DataRole.ENDPOINT, 20, 50.0, TrafficClass.TELEMETRY, 50.0));
        graph.addNode(controlDev, new SimpleDataNode("actuator_v20", DataDeviceNode.DataRole.ENDPOINT, 20, 50.0, TrafficClass.CONTROL, 50.0));

        graph.connect(obs, routerKey, copper1G());
        graph.connect(routerKey, telemetryDev, copper1G());
        graph.connect(routerKey, controlDev, copper1G());

        // Without rule: VLAN 20 devices are isolated from VLAN 10 observer
        DataSolveResult isolated = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertTrue(isolated.visibleDeviceIds().isEmpty());

        // Allow telemetry read only (10 -> 20), block control write
        router.addRule(new RouterNode.VlanRouteRule(10, 20, true, false));
        DataSolveResult readOnly = new DataNetworkSolver().solve(graph, graph.getConnectedComponents().get(0), obs);
        assertTrue(readOnly.visibleDeviceIds().contains("sensor_v20"));
        assertFalse(readOnly.visibleDeviceIds().contains("actuator_v20"));
        assertTrue(router.canRead(10, 20));
        assertFalse(router.canControl(10, 20));
    }
}
