package de.mts.syscore.core.data;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Physical and logical characteristics of a data link edge.
 */
public record DataLinkSpec(
        double maxBandwidthMbps,
        double latencyMsPerBlock,
        int maxLengthBlocks,
        Set<Integer> allowedVlans
) {
    public DataLinkSpec {
        if (maxBandwidthMbps <= 0.0) {
            throw new IllegalArgumentException("maxBandwidthMbps must be > 0");
        }
        if (latencyMsPerBlock < 0.0) {
            throw new IllegalArgumentException("latencyMsPerBlock must be >= 0");
        }
        if (maxLengthBlocks <= 0) {
            throw new IllegalArgumentException("maxLengthBlocks must be > 0");
        }
        allowedVlans = (allowedVlans == null || allowedVlans.isEmpty())
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(allowedVlans));
    }

    /**
     * Empty {@code allowedVlans} acts as a trunk allowing VLANs 1..4094.
     */
    public boolean allowsVlan(int vlanId) {
        if (vlanId < 1 || vlanId > 4094) {
            return false;
        }
        return allowedVlans.isEmpty() || allowedVlans.contains(vlanId);
    }
}
