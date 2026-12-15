package de.mts.syscore.core.data;

import de.mts.syscore.core.api.LockoutReason;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable snapshot of data network visibility, bandwidth saturation, latency, and faults.
 */
public record DataSolveResult(
        Set<String> visibleDeviceIds,
        Map<String, LockoutReason> droppedDevices,
        Map<String, Double> edgeLoadMbps,
        Map<String, Double> edgeCapacityMbps,
        Map<String, Double> deviceLatencyMs,
        LockoutReason globalError
) {
    public DataSolveResult {
        Objects.requireNonNull(globalError, "globalError");
        visibleDeviceIds = visibleDeviceIds == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(visibleDeviceIds));
        droppedDevices = droppedDevices == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(droppedDevices));
        edgeLoadMbps = edgeLoadMbps == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(edgeLoadMbps));
        edgeCapacityMbps = edgeCapacityMbps == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(edgeCapacityMbps));
        deviceLatencyMs = deviceLatencyMs == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(deviceLatencyMs));
    }
}
