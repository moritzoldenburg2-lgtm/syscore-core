package de.mts.syscore.core.data;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Pure-Java Zero-Tick Data Network Solver enforcing point-to-point cables, VLAN routing,
 * Dijkstra latency computation, and hard-drop bandwidth/switch-backplane overload protection.
 */
public class DataNetworkSolver {

    private record PathStep(LayerKey key, double latencyMs) {
    }

    public DataSolveResult solve(
            ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph,
            Set<LayerKey> component,
            LayerKey observerKey
    ) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(observerKey, "observerKey");

        Optional<DataDeviceNode> observerOpt = graph.getNode(observerKey);
        if (observerOpt.isEmpty() || !component.contains(observerKey)) {
            return new DataSolveResult(
                    Collections.emptySet(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    LockoutReason.NONE
            );
        }

        // a) Point-to-Point cable enforcement: any CABLE node with degree > 2 triggers CABLE_SPLIT_ERROR
        for (LayerKey key : component) {
            Optional<DataDeviceNode> nodeOpt = graph.getNode(key);
            if (nodeOpt.isPresent() && nodeOpt.get().getRole() == DataDeviceNode.DataRole.CABLE) {
                int degree = 0;
                for (LayerKey neighbor : graph.getNeighbors(key)) {
                    if (component.contains(neighbor)) {
                        degree++;
                    }
                }
                if (degree > 2) {
                    Map<String, LockoutReason> dropped = new LinkedHashMap<>();
                    dropped.put(nodeOpt.get().getNodeId(), LockoutReason.CABLE_SPLIT_ERROR);
                    return new DataSolveResult(
                            Collections.emptySet(),
                            dropped,
                            Collections.emptyMap(),
                            Collections.emptyMap(),
                            Collections.emptyMap(),
                            LockoutReason.CABLE_SPLIT_ERROR
                    );
                }
            }
        }

        DataDeviceNode observer = observerOpt.get();
        int observerVlan = observer.getVlanId();

        // b) Dijkstra from observerKey minimizing cumulative latency
        Map<LayerKey, Double> dist = new HashMap<>();
        Map<LayerKey, LayerKey> prev = new HashMap<>();
        PriorityQueue<PathStep> pq = new PriorityQueue<>(Comparator.comparingDouble(PathStep::latencyMs));

        dist.put(observerKey, 0.0);
        pq.add(new PathStep(observerKey, 0.0));

        while (!pq.isEmpty()) {
            PathStep cur = pq.poll();
            if (cur.latencyMs() > dist.getOrDefault(cur.key(), Double.POSITIVE_INFINITY)) {
                continue;
            }
            for (LayerKey neighbor : graph.getNeighbors(cur.key())) {
                if (!component.contains(neighbor)) {
                    continue;
                }
                Optional<DataDeviceNode> neighborNodeOpt = graph.getNode(neighbor);
                Optional<DataLinkSpec> edgeSpecOpt = graph.getEdge(cur.key(), neighbor);
                if (neighborNodeOpt.isEmpty() || edgeSpecOpt.isEmpty()) {
                    continue;
                }
                DataDeviceNode neighborNode = neighborNodeOpt.get();
                DataLinkSpec edgeSpec = edgeSpecOpt.get();

                double stepLatency = edgeSpec.latencyMsPerBlock();
                if (neighborNode instanceof SwitchNode sw) {
                    stepLatency += sw.getHopLatencyMs();
                } else if (neighborNode instanceof RouterNode router) {
                    stepLatency += router.getHopLatencyMs();
                }

                double nextLatency = cur.latencyMs() + stepLatency;
                if (nextLatency < dist.getOrDefault(neighbor, Double.POSITIVE_INFINITY)) {
                    dist.put(neighbor, nextLatency);
                    prev.put(neighbor, cur.key());
                    pq.add(new PathStep(neighbor, nextLatency));
                }
            }
        }

        // Collect paths for reachable ENDPOINT nodes that pass VLAN visibility
        Map<String, Double> edgeLoadMbps = new LinkedHashMap<>();
        Map<String, Double> edgeCapacityMbps = new LinkedHashMap<>();
        Map<String, Double> switchLoadMbps = new LinkedHashMap<>();
        Map<String, Double> deviceLatencyMs = new LinkedHashMap<>();
        Map<String, LockoutReason> droppedDevices = new LinkedHashMap<>();

        // Pre-populate capacities for all edges in the component
        for (LayerKey u : component) {
            for (LayerKey v : graph.getNeighbors(u)) {
                if (!component.contains(v)) {
                    continue;
                }
                String edgeId = canonicalEdgeId(u, v);
                if (!edgeCapacityMbps.containsKey(edgeId)) {
                    graph.getEdge(u, v).ifPresent(spec -> {
                        edgeCapacityMbps.put(edgeId, spec.maxBandwidthMbps());
                        edgeLoadMbps.putIfAbsent(edgeId, 0.0);
                    });
                }
            }
        }

        Map<LayerKey, List<LayerKey>> endpointPaths = new LinkedHashMap<>();
        for (LayerKey key : component) {
            if (key.equals(observerKey)) {
                continue;
            }
            Optional<DataDeviceNode> nodeOpt = graph.getNode(key);
            if (nodeOpt.isEmpty()) {
                continue;
            }
            DataDeviceNode node = nodeOpt.get();
            if (node.getRole() != DataDeviceNode.DataRole.ENDPOINT) {
                continue;
            }
            if (!dist.containsKey(key)) {
                continue;
            }

            List<LayerKey> path = reconstructPath(observerKey, key, prev);
            if (!isVlanPathAllowed(graph, path, observerVlan, node)) {
                continue;
            }

            endpointPaths.put(key, path);
            deviceLatencyMs.put(node.getNodeId(), dist.get(key));

            double bw = Math.max(0.0, node.getRequiredBandwidthMbps());
            // Accumulate bandwidth along all traversed edges and switches
            for (int i = 0; i < path.size() - 1; i++) {
                LayerKey u = path.get(i);
                LayerKey v = path.get(i + 1);
                String edgeId = canonicalEdgeId(u, v);
                edgeLoadMbps.merge(edgeId, bw, Double::sum);
            }
            for (LayerKey hop : path) {
                graph.getNode(hop).ifPresent(hopNode -> {
                    if (hopNode instanceof SwitchNode sw) {
                        switchLoadMbps.merge(sw.getNodeId(), bw, Double::sum);
                    }
                });
            }
        }

        // c) Evaluate overloads and build visibleDeviceIds / droppedDevices
        Set<String> visibleDeviceIds = new LinkedHashSet<>();
        Map<SwitchNode, List<SwitchNode.PortTableEntry>> switchTables = new LinkedHashMap<>();

        for (Map.Entry<LayerKey, List<LayerKey>> entry : endpointPaths.entrySet()) {
            LayerKey endpointKey = entry.getKey();
            List<LayerKey> path = entry.getValue();
            DataDeviceNode endpoint = graph.getNode(endpointKey).orElseThrow();
            String deviceId = endpoint.getNodeId();
            double latency = dist.get(endpointKey);

            LockoutReason dropReason = LockoutReason.NONE;

            // Check link bandwidth saturation along path
            for (int i = 0; i < path.size() - 1; i++) {
                String edgeId = canonicalEdgeId(path.get(i), path.get(i + 1));
                double load = edgeLoadMbps.getOrDefault(edgeId, 0.0);
                double cap = edgeCapacityMbps.getOrDefault(edgeId, Double.POSITIVE_INFINITY);
                if (load > cap) {
                    dropReason = LockoutReason.BANDWIDTH_OVERLOAD;
                    break;
                }
            }

            // Check switch backplane saturation along path
            if (dropReason == LockoutReason.NONE) {
                for (LayerKey hop : path) {
                    Optional<DataDeviceNode> hopNodeOpt = graph.getNode(hop);
                    if (hopNodeOpt.isPresent() && hopNodeOpt.get() instanceof SwitchNode sw) {
                        double swLoad = switchLoadMbps.getOrDefault(sw.getNodeId(), 0.0);
                        if (swLoad > sw.getBackplaneCapacityMbps()) {
                            dropReason = LockoutReason.SWITCH_OVERLOAD;
                            break;
                        }
                    }
                }
            }

            // Check latency threshold
            if (dropReason == LockoutReason.NONE && latency > endpoint.getMaxAllowedLatencyMs()) {
                dropReason = LockoutReason.HIGH_LATENCY;
            }

            if (dropReason == LockoutReason.NONE) {
                visibleDeviceIds.add(deviceId);
            } else {
                droppedDevices.put(deviceId, dropReason);
            }

            // Record switch port table entries for switches traversed by this endpoint
            for (LayerKey hop : path) {
                Optional<DataDeviceNode> hopNodeOpt = graph.getNode(hop);
                if (hopNodeOpt.isPresent() && hopNodeOpt.get() instanceof SwitchNode sw) {
                    switchTables.computeIfAbsent(sw, k -> new ArrayList<>()).add(
                            new SwitchNode.PortTableEntry(
                                    hop.pos().toString(),
                                    deviceId,
                                    endpoint.getVlanId(),
                                    endpoint.getRequiredBandwidthMbps(),
                                    latency,
                                    dropReason
                            )
                    );
                }
            }
        }

        // Update port tables on all switches in component
        for (LayerKey key : component) {
            graph.getNode(key).ifPresent(n -> {
                if (n instanceof SwitchNode sw) {
                    sw.updatePortTable(switchTables.getOrDefault(sw, Collections.emptyList()));
                }
            });
        }

        return new DataSolveResult(
                visibleDeviceIds,
                droppedDevices,
                edgeLoadMbps,
                edgeCapacityMbps,
                deviceLatencyMs,
                LockoutReason.NONE
        );
    }

    private static List<LayerKey> reconstructPath(LayerKey start, LayerKey end, Map<LayerKey, LayerKey> prev) {
        List<LayerKey> path = new ArrayList<>();
        LayerKey cur = end;
        while (cur != null) {
            path.add(cur);
            if (cur.equals(start)) {
                break;
            }
            cur = prev.get(cur);
        }
        Collections.reverse(path);
        return path;
    }

    private static boolean isVlanPathAllowed(
            ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph,
            List<LayerKey> path,
            int observerVlan,
            DataDeviceNode target
    ) {
        int targetVlan = target.getVlanId();
        boolean needsRouter = observerVlan != targetVlan;
        boolean routerPermitted = !needsRouter;

        for (int i = 0; i < path.size() - 1; i++) {
            Optional<DataLinkSpec> edgeOpt = graph.getEdge(path.get(i), path.get(i + 1));
            if (edgeOpt.isEmpty()) {
                return false;
            }
            DataLinkSpec spec = edgeOpt.get();
            // Edge must allow at least the active VLAN segment (either observerVlan or targetVlan)
            if (!spec.allowsVlan(observerVlan) && !spec.allowsVlan(targetVlan)) {
                return false;
            }
        }

        if (needsRouter) {
            for (LayerKey hop : path) {
                Optional<DataDeviceNode> hopOpt = graph.getNode(hop);
                if (hopOpt.isPresent() && hopOpt.get() instanceof RouterNode router) {
                    boolean allowed = (target.getTrafficClass() == TrafficClass.CONTROL)
                            ? router.canControl(observerVlan, targetVlan)
                            : router.canRead(observerVlan, targetVlan);
                    if (allowed) {
                        routerPermitted = true;
                        break;
                    }
                }
            }
        }
        return routerPermitted;
    }

    public static String canonicalEdgeId(LayerKey a, LayerKey b) {
        String sa = a.pos().x() + "," + a.pos().y() + "," + a.pos().z() + ":" + a.layerId();
        String sb = b.pos().x() + "," + b.pos().y() + "," + b.pos().z() + ":" + b.layerId();
        return sa.compareTo(sb) <= 0 ? (sa + "<->" + sb) : (sb + "<->" + sa);
    }
}
