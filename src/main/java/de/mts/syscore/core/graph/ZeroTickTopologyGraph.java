package de.mts.syscore.core.graph;

import de.mts.syscore.core.api.NodePos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pure-Java multi-layer Zero-Tick topology graph.
 * <p>
 * Structural mutations increment {@code topologyVersion}, invalidate the cached connected components,
 * and notify registered listeners. Read paths perform no per-tick polling and avoid unnecessary allocations.
 */
public class ZeroTickTopologyGraph<N, E> {

    /**
     * Logical layer key allowing multiple independent networks to coexist at the same physical {@link NodePos}.
     */
    public record LayerKey(NodePos pos, String layerId) {
        public LayerKey {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(layerId, "layerId");
            if (layerId.isBlank()) {
                throw new IllegalArgumentException("layerId must not be blank");
            }
        }
    }

    private final Map<LayerKey, N> nodes = new LinkedHashMap<>();
    private final Map<LayerKey, Map<LayerKey, E>> adjacency = new HashMap<>();
    private final Map<LayerKey, Set<LayerKey>> unmodifiableNeighborViews = new HashMap<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private long topologyVersion = 0L;
    private List<Set<LayerKey>> cachedComponents = null;

    public void addNode(LayerKey key, N node) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(node, "node");
        N previous = nodes.put(key, node);
        if (previous == null) {
            Map<LayerKey, E> neighbors = new LinkedHashMap<>();
            adjacency.put(key, neighbors);
            unmodifiableNeighborViews.put(key, Collections.unmodifiableSet(neighbors.keySet()));
            onTopologyMutated();
        } else if (previous != node) {
            onTopologyMutated();
        }
    }

    public void removeNode(LayerKey key) {
        Objects.requireNonNull(key, "key");
        if (!nodes.containsKey(key)) {
            return;
        }
        nodes.remove(key);
        Map<LayerKey, E> removedNeighbors = adjacency.remove(key);
        unmodifiableNeighborViews.remove(key);
        if (removedNeighbors != null) {
            for (LayerKey neighbor : removedNeighbors.keySet()) {
                Map<LayerKey, E> neighborAdj = adjacency.get(neighbor);
                if (neighborAdj != null) {
                    neighborAdj.remove(key);
                }
            }
        }
        onTopologyMutated();
    }

    public void connect(LayerKey a, LayerKey b, E edgeData) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Objects.requireNonNull(edgeData, "edgeData");
        if (a.equals(b)) {
            throw new IllegalArgumentException("Cannot connect node to itself: " + a);
        }
        if (!nodes.containsKey(a) || !nodes.containsKey(b)) {
            throw new IllegalArgumentException("Both endpoints must be registered in the graph before connecting: " + a + ", " + b);
        }
        Map<LayerKey, E> adjA = adjacency.get(a);
        Map<LayerKey, E> adjB = adjacency.get(b);
        E prevA = adjA.put(b, edgeData);
        adjB.put(a, edgeData);
        if (!Objects.equals(prevA, edgeData)) {
            onTopologyMutated();
        }
    }

    public void disconnect(LayerKey a, LayerKey b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Map<LayerKey, E> adjA = adjacency.get(a);
        Map<LayerKey, E> adjB = adjacency.get(b);
        boolean removed = false;
        if (adjA != null && adjA.remove(b) != null) {
            removed = true;
        }
        if (adjB != null && adjB.remove(a) != null) {
            removed = true;
        }
        if (removed) {
            onTopologyMutated();
        }
    }

    public Optional<N> getNode(LayerKey key) {
        Objects.requireNonNull(key, "key");
        return Optional.ofNullable(nodes.get(key));
    }

    public Set<LayerKey> getNeighbors(LayerKey key) {
        Objects.requireNonNull(key, "key");
        Set<LayerKey> view = unmodifiableNeighborViews.get(key);
        return view != null ? view : Collections.emptySet();
    }

    public Optional<E> getEdge(LayerKey a, LayerKey b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Map<LayerKey, E> adjA = adjacency.get(a);
        if (adjA == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(adjA.get(b));
    }

    public List<Set<LayerKey>> getConnectedComponents() {
        if (cachedComponents != null) {
            return cachedComponents;
        }
        if (nodes.isEmpty()) {
            cachedComponents = Collections.emptyList();
            return cachedComponents;
        }
        Set<LayerKey> visited = new HashSet<>(nodes.size() * 2);
        List<Set<LayerKey>> components = new ArrayList<>();
        Queue<LayerKey> queue = new ArrayDeque<>();

        for (LayerKey start : nodes.keySet()) {
            if (!visited.add(start)) {
                continue;
            }
            Set<LayerKey> component = new LinkedHashSet<>();
            queue.add(start);
            while (!queue.isEmpty()) {
                LayerKey current = queue.poll();
                component.add(current);
                Map<LayerKey, E> neighbors = adjacency.get(current);
                if (neighbors != null) {
                    for (LayerKey neighbor : neighbors.keySet()) {
                        if (visited.add(neighbor)) {
                            queue.add(neighbor);
                        }
                    }
                }
            }
            components.add(Collections.unmodifiableSet(component));
        }

        cachedComponents = Collections.unmodifiableList(components);
        return cachedComponents;
    }

    public Set<LayerKey> getAllKeys() {
        return Collections.unmodifiableSet(nodes.keySet());
    }

    public long getTopologyVersion() {
        return topologyVersion;
    }

    public void addTopologyListener(Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.add(listener);
    }

    public void removeTopologyListener(Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.remove(listener);
    }

    private void onTopologyMutated() {
        topologyVersion++;
        cachedComponents = null;
        for (Runnable listener : listeners) {
            listener.run();
        }
    }
}
