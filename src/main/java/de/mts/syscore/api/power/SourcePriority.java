package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;

/** Fixed solver priority of feeding blocks (lower value is served first). */
@ApiStatus.Stable
public enum SourcePriority {
    BASE_GENERATION(1),
    SYNCHRONOUS_DROOP(2),
    BESS_PEAK_SHAVING(3),
    FE_INFEED(4),
    UPS_BACKUP(5);

    private final int rank;

    SourcePriority(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }
}
