package de.mts.syscore.core.graph;

import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ZeroTickTopologyGraphTest {

    @Test
    void addRemoveAndMultiLayerCoexistence() {
        ZeroTickTopologyGraph<String, String> graph = new ZeroTickTopologyGraph<>();
        NodePos sharedPos = new NodePos(10, 64, -5);
        LayerKey powerKey = new LayerKey(sharedPos, "power");
        LayerKey dataKey = new LayerKey(sharedPos, "data");
        LayerKey fluidKey = new LayerKey(sharedPos, "fluid");

        graph.addNode(powerKey, "400v_bus");
        graph.addNode(dataKey, "eth_port");
        graph.addNode(fluidKey, "coolant_pipe");

        assertEquals("400v_bus", graph.getNode(powerKey).orElseThrow());
        assertEquals("eth_port", graph.getNode(dataKey).orElseThrow());
        assertEquals("coolant_pipe", graph.getNode(fluidKey).orElseThrow());
        assertEquals(3, graph.getConnectedComponents().size());

        graph.removeNode(dataKey);
        assertTrue(graph.getNode(dataKey).isEmpty());
        assertTrue(graph.getNode(powerKey).isPresent());
        assertTrue(graph.getNode(fluidKey).isPresent());
        assertEquals(2, graph.getConnectedComponents().size());
    }

    @Test
    void componentMergeOnConnectAndSplitOnNodeRemoval() {
        ZeroTickTopologyGraph<String, Integer> graph = new ZeroTickTopologyGraph<>();
        LayerKey a = new LayerKey(new NodePos(0, 0, 0), "power");
        LayerKey b = new LayerKey(new NodePos(1, 0, 0), "power");
        LayerKey c = new LayerKey(new NodePos(2, 0, 0), "power");

        graph.addNode(a, "A");
        graph.addNode(b, "B");
        graph.addNode(c, "C");
        assertEquals(3, graph.getConnectedComponents().size());

        graph.connect(a, b, 63);
        graph.connect(b, c, 63);
        List<Set<LayerKey>> merged = graph.getConnectedComponents();
        assertEquals(1, merged.size());
        assertEquals(Set.of(a, b, c), merged.get(0));
        assertEquals(63, graph.getEdge(a, b).orElseThrow());
        assertEquals(63, graph.getEdge(b, a).orElseThrow());

        graph.removeNode(b);
        List<Set<LayerKey>> split = graph.getConnectedComponents();
        assertEquals(2, split.size());
        assertTrue(graph.getNeighbors(a).isEmpty());
        assertTrue(graph.getNeighbors(c).isEmpty());
    }

    @Test
    void cachedComponentsReusedAndListenersFireOnlyOnMutation() {
        ZeroTickTopologyGraph<String, String> graph = new ZeroTickTopologyGraph<>();
        AtomicInteger notifications = new AtomicInteger(0);
        graph.addTopologyListener(notifications::incrementAndGet);

        LayerKey a = new LayerKey(new NodePos(0, 0, 0), "data");
        LayerKey b = new LayerKey(new NodePos(1, 0, 0), "data");

        graph.addNode(a, "A");
        graph.addNode(b, "B");
        assertEquals(2, notifications.get());
        long versionAfterAdds = graph.getTopologyVersion();

        List<Set<LayerKey>> firstRead = graph.getConnectedComponents();
        List<Set<LayerKey>> secondRead = graph.getConnectedComponents();
        assertSame(firstRead, secondRead, "Connected components cache should be reused when topology is unchanged");
        assertEquals(versionAfterAdds, graph.getTopologyVersion());
        assertEquals(2, notifications.get());

        // Removing a non-existent node or disconnecting non-existent edge must not fire listeners
        graph.removeNode(new LayerKey(new NodePos(99, 99, 99), "data"));
        graph.disconnect(a, b);
        assertEquals(versionAfterAdds, graph.getTopologyVersion());
        assertEquals(2, notifications.get());

        graph.connect(a, b, "1000mbps");
        assertEquals(versionAfterAdds + 1, graph.getTopologyVersion());
        assertEquals(3, notifications.get());
        assertNotSame(firstRead, graph.getConnectedComponents());
    }
}
