package de.mts.syscore.core.fluid;

import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Pure-Java Zero-Tick Fluid Network Solver computing deterministic source-to-sink allocation
 * bounded by minimum pipe maxFlowMbPerTick along valid fluid-compatible paths.
 */
public class FluidNetworkSolver {

    public record FluidSolveResult(
            Map<String, Integer> deliveredMbPerSink,
            int totalTransferredMb,
            int bottleneckFlowLimitMb
    ) {
        public FluidSolveResult {
            deliveredMbPerSink = deliveredMbPerSink == null
                    ? Collections.emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(deliveredMbPerSink));
        }
    }

    public FluidSolveResult solve(
            ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> graph,
            Set<LayerKey> component
    ) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(component, "component");

        if (component.isEmpty()) {
            return new FluidSolveResult(Collections.emptyMap(), 0, 0);
        }

        List<LayerKey> sourceKeys = new ArrayList<>();
        List<LayerKey> sinkKeys = new ArrayList<>();
        for (LayerKey key : component) {
            Optional<FluidNode> nodeOpt = graph.getNode(key);
            if (nodeOpt.isEmpty()) {
                continue;
            }
            FluidNode node = nodeOpt.get();
            if (node.getRole() == FluidNode.FluidRole.SOURCE && node.getAvailableOrDemandMbPerTick() > 0) {
                sourceKeys.add(key);
            } else if (node.getRole() == FluidNode.FluidRole.SINK && node.getAvailableOrDemandMbPerTick() > 0) {
                sinkKeys.add(key);
            }
        }

        if (sourceKeys.isEmpty() || sinkKeys.isEmpty()) {
            return new FluidSolveResult(Collections.emptyMap(), 0, 0);
        }

        Map<String, Integer> deliveredPerSink = new LinkedHashMap<>();
        int totalTransferred = 0;
        int overallBottleneck = Integer.MAX_VALUE;

        // Track remaining demand per sink key
        Map<LayerKey, Integer> remainingDemand = new LinkedHashMap<>();
        for (LayerKey sinkKey : sinkKeys) {
            FluidNode sink = graph.getNode(sinkKey).orElseThrow();
            remainingDemand.put(sinkKey, sink.getAvailableOrDemandMbPerTick());
            deliveredPerSink.put(sink.getNodeId(), 0);
        }

        for (LayerKey sourceKey : sourceKeys) {
            FluidNode source = graph.getNode(sourceKey).orElseThrow();
            String fluidId = source.getFluidId();
            if (fluidId == null || fluidId.isBlank()) {
                continue;
            }
            int remainingSupply = source.getAvailableOrDemandMbPerTick();
            if (remainingSupply <= 0) {
                continue;
            }

            // Compute maximum bottleneck flow from this source to every reachable compatible node
            Map<LayerKey, Integer> maxFlowToNode = computeReachableBottlenecks(graph, component, sourceKey, source);

            // Collect reachable matching sinks
            List<LayerKey> reachableSinks = new ArrayList<>();
            int totalReachableDemand = 0;
            int minSinkPathBottleneck = Integer.MAX_VALUE;

            for (LayerKey sinkKey : sinkKeys) {
                FluidNode sink = graph.getNode(sinkKey).orElseThrow();
                if (!fluidId.equals(sink.getFluidId())) {
                    continue;
                }
                int demand = remainingDemand.getOrDefault(sinkKey, 0);
                int pathCap = maxFlowToNode.getOrDefault(sinkKey, 0);
                if (demand > 0 && pathCap > 0) {
                    reachableSinks.add(sinkKey);
                    totalReachableDemand += Math.min(demand, pathCap);
                    minSinkPathBottleneck = Math.min(minSinkPathBottleneck, pathCap);
                }
            }

            if (reachableSinks.isEmpty() || totalReachableDemand <= 0) {
                continue;
            }

            int effectiveSupply = Math.min(remainingSupply, minSinkPathBottleneck);
            overallBottleneck = Math.min(overallBottleneck, minSinkPathBottleneck);

            // Proportional deterministic distribution across reachable sinks
            int allocatedFromSource = 0;
            for (int i = 0; i < reachableSinks.size(); i++) {
                LayerKey sinkKey = reachableSinks.get(i);
                FluidNode sink = graph.getNode(sinkKey).orElseThrow();
                int demand = remainingDemand.getOrDefault(sinkKey, 0);
                int pathCap = maxFlowToNode.getOrDefault(sinkKey, 0);
                int maxForSink = Math.min(demand, pathCap);

                int share;
                if (effectiveSupply >= totalReachableDemand) {
                    share = maxForSink;
                } else {
                    share = (int) ((long) effectiveSupply * maxForSink / totalReachableDemand);
                }
                share = Math.min(share, effectiveSupply - allocatedFromSource);
                if (share > 0) {
                    deliveredPerSink.merge(sink.getNodeId(), share, Integer::sum);
                    remainingDemand.put(sinkKey, demand - share);
                    allocatedFromSource += share;
                    totalTransferred += share;
                }
            }

            // Distribute any integer-division remainder deterministically in sink order
            int leftover = Math.min(effectiveSupply, totalReachableDemand) - allocatedFromSource;
            for (LayerKey sinkKey : reachableSinks) {
                if (leftover <= 0) {
                    break;
                }
                FluidNode sink = graph.getNode(sinkKey).orElseThrow();
                int demand = remainingDemand.getOrDefault(sinkKey, 0);
                int pathCap = maxFlowToNode.getOrDefault(sinkKey, 0);
                int alreadyGiven = deliveredPerSink.getOrDefault(sink.getNodeId(), 0);
                int headroom = Math.min(demand, Math.max(0, pathCap - alreadyGiven));
                if (headroom > 0) {
                    int extra = Math.min(leftover, headroom);
                    deliveredPerSink.merge(sink.getNodeId(), extra, Integer::sum);
                    remainingDemand.put(sinkKey, demand - extra);
                    leftover -= extra;
                    totalTransferred += extra;
                }
            }
        }

        int finalBottleneck = (overallBottleneck == Integer.MAX_VALUE) ? 0 : overallBottleneck;
        return new FluidSolveResult(deliveredPerSink, totalTransferred, finalBottleneck);
    }

    private static Map<LayerKey, Integer> computeReachableBottlenecks(
            ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> graph,
            Set<LayerKey> component,
            LayerKey sourceKey,
            FluidNode source
    ) {
        Map<LayerKey, Integer> bestCap = new HashMap<>();
        Queue<LayerKey> queue = new ArrayDeque<>();

        int startCap = source.getPipeSpec() != null && source.getPipeSpec().maxFlowMbPerTick() > 0
                ? source.getPipeSpec().maxFlowMbPerTick()
                : Integer.MAX_VALUE;
        bestCap.put(sourceKey, startCap);
        queue.add(sourceKey);

        while (!queue.isEmpty()) {
            LayerKey cur = queue.poll();
            int curCap = bestCap.get(cur);

            for (LayerKey neighbor : graph.getNeighbors(cur)) {
                if (!component.contains(neighbor)) {
                    continue;
                }
                Optional<FluidNode> neighborOpt = graph.getNode(neighbor);
                Optional<FluidPipeSpec> edgeSpecOpt = graph.getEdge(cur, neighbor);
                if (neighborOpt.isEmpty() || edgeSpecOpt.isEmpty()) {
                    continue;
                }
                FluidPipeSpec edgeSpec = edgeSpecOpt.get();
                if (!edgeSpec.supportsFluid(source.getPressureBar(), source.getTemperatureK(), source.getChemicalFlags())) {
                    continue;
                }
                FluidNode neighborNode = neighborOpt.get();
                if (neighborNode.getRole() == FluidNode.FluidRole.PIPE) {
                    FluidPipeSpec nodeSpec = neighborNode.getPipeSpec();
                    if (nodeSpec != null && !nodeSpec.supportsFluid(source.getPressureBar(), source.getTemperatureK(), source.getChemicalFlags())) {
                        continue;
                    }
                }

                int nextCap = Math.min(curCap, edgeSpec.maxFlowMbPerTick());
                if (neighborNode.getPipeSpec() != null && neighborNode.getPipeSpec().maxFlowMbPerTick() > 0) {
                    nextCap = Math.min(nextCap, neighborNode.getPipeSpec().maxFlowMbPerTick());
                }

                if (nextCap > bestCap.getOrDefault(neighbor, 0)) {
                    bestCap.put(neighbor, nextCap);
                    // Only traverse through PIPE nodes (or source)
                    if (neighborNode.getRole() == FluidNode.FluidRole.PIPE) {
                        queue.add(neighbor);
                    }
                }
            }
        }
        return bestCap;
    }
}
