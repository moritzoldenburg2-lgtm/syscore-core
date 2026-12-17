package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.MediumType;
import de.mts.syscore.api.key.Key;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Zero-tick route/graph cache. Routes of a medium (power, data, fluid, add-on media) are computed lazily and
 * recomputed only after the topology of that (dimension, medium) changed, which is signalled by
 * {@link DirtyIndex#markDirty}. Pure Java: dimensions are plain strings.
 */
@ApiStatus.Stable
public final class GridTopologyService {

    private static final GridTopologyService INSTANCE = new GridTopologyService();

    private record Domain(String dimension, MediumType medium) {
    }

    private record CacheKey(Domain domain, Key routeKey) {
    }

    private record Cached(long version, Object value) {
    }

    private final Map<Domain, Long> versions = new HashMap<>();
    private final Map<CacheKey, Cached> cache = new HashMap<>();
    private int recomputations;

    public static GridTopologyService instance() {
        return INSTANCE;
    }

    public GridTopologyService() {
    }

    public synchronized void markDirty(String dimension, MediumType medium) {
        versions.merge(new Domain(dimension, medium), 1L, Long::sum);
    }

    public synchronized long version(String dimension, MediumType medium) {
        return versions.getOrDefault(new Domain(dimension, medium), 0L);
    }

    /** Returns the cached value, recomputing it only if the domain topology changed since the last call. */
    @SuppressWarnings("unchecked")
    public synchronized <T> T route(String dimension, MediumType medium, Key routeKey, Supplier<T> compute) {
        Objects.requireNonNull(compute, "compute");
        Domain domain = new Domain(dimension, medium);
        long current = versions.getOrDefault(domain, 0L);
        CacheKey key = new CacheKey(domain, routeKey);
        Cached cached = cache.get(key);
        if (cached != null && cached.version() == current) {
            return (T) cached.value();
        }
        T value = compute.get();
        recomputations++;
        cache.put(key, new Cached(current, value));
        return value;
    }

    public synchronized int recomputationCount() {
        return recomputations;
    }

    /** Drops all cached routes of a dimension (e.g. on level unload). */
    public synchronized void invalidateDimension(String dimension) {
        versions.keySet().removeIf(d -> d.dimension().equals(dimension));
        cache.keySet().removeIf(k -> k.domain().dimension().equals(dimension));
    }
}
