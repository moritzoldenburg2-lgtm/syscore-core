package de.mts.syscore.core.fluid;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FluidNetworkSolverTest {

    private record SimpleFluidNode(
            String nodeId,
            FluidRole role,
            String fluidId,
            int availableOrDemandMbPerTick,
            double pressureBar,
            double temperatureK,
            Set<String> chemicalFlags,
            FluidPipeSpec pipeSpec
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
    void sourceToSinkCappedByPipeBottleneck() {
        ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> graph = new ZeroTickTopologyGraph<>();
        FluidPipeSpec widePipe = new FluidPipeSpec(SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK, 10.0, 400.0, Collections.emptySet());
        FluidPipeSpec narrowPipe = new FluidPipeSpec(250, 10.0, 400.0, Collections.emptySet());

        LayerKey src = new LayerKey(new NodePos(0, 0, 0), "fluid");
        LayerKey pipe = new LayerKey(new NodePos(1, 0, 0), "fluid");
        LayerKey sink = new LayerKey(new NodePos(2, 0, 0), "fluid");

        graph.addNode(src, new SimpleFluidNode("pump", FluidNode.FluidRole.SOURCE, "minecraft:water", 1000, 2.0, 300.0, Collections.emptySet(), widePipe));
        graph.addNode(pipe, new SimpleFluidNode("pipe1", FluidNode.FluidRole.PIPE, "minecraft:water", 0, 2.0, 300.0, Collections.emptySet(), narrowPipe));
        graph.addNode(sink, new SimpleFluidNode("boiler", FluidNode.FluidRole.SINK, "minecraft:water", 800, 2.0, 300.0, Collections.emptySet(), widePipe));

        graph.connect(src, pipe, widePipe);
        graph.connect(pipe, sink, narrowPipe);

        FluidNetworkSolver.FluidSolveResult result = new FluidNetworkSolver().solve(graph, graph.getConnectedComponents().get(0));
        assertEquals(250, result.bottleneckFlowLimitMb());
        assertEquals(250, result.totalTransferredMb());
        assertEquals(250, result.deliveredMbPerSink().get("boiler"));
    }

    @Test
    void multipleSinksShareLimitedSupplyDeterministically() {
        ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> graph = new ZeroTickTopologyGraph<>();
        FluidPipeSpec pipeSpec = new FluidPipeSpec(1000, 10.0, 400.0, Collections.emptySet());

        LayerKey src = new LayerKey(new NodePos(0, 0, 0), "fluid");
        LayerKey pipe = new LayerKey(new NodePos(1, 0, 0), "fluid");
        LayerKey sinkA = new LayerKey(new NodePos(2, 0, 0), "fluid");
        LayerKey sinkB = new LayerKey(new NodePos(1, 0, 1), "fluid");

        graph.addNode(src, new SimpleFluidNode("pump", FluidNode.FluidRole.SOURCE, "minecraft:water", 600, 2.0, 300.0, Collections.emptySet(), pipeSpec));
        graph.addNode(pipe, new SimpleFluidNode("manifold", FluidNode.FluidRole.PIPE, "minecraft:water", 0, 2.0, 300.0, Collections.emptySet(), pipeSpec));
        graph.addNode(sinkA, new SimpleFluidNode("sinkA", FluidNode.FluidRole.SINK, "minecraft:water", 500, 2.0, 300.0, Collections.emptySet(), pipeSpec));
        graph.addNode(sinkB, new SimpleFluidNode("sinkB", FluidNode.FluidRole.SINK, "minecraft:water", 500, 2.0, 300.0, Collections.emptySet(), pipeSpec));

        graph.connect(src, pipe, pipeSpec);
        graph.connect(pipe, sinkA, pipeSpec);
        graph.connect(pipe, sinkB, pipeSpec);

        FluidNetworkSolver.FluidSolveResult result = new FluidNetworkSolver().solve(graph, graph.getConnectedComponents().get(0));
        assertEquals(600, result.totalTransferredMb());
        assertEquals(300, result.deliveredMbPerSink().get("sinkA"));
        assertEquals(300, result.deliveredMbPerSink().get("sinkB"));
    }
}
