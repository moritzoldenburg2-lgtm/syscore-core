package de.mts.syscore.core.power;

/**
 * Electrical phase wiring configuration for power sources, conduits, busbars, and consumers.
 */
public enum PhaseConfig {
    DC,
    L1,
    L2,
    L3,
    THREE_PHASE_N;

    public boolean isThreePhase() {
        return this == THREE_PHASE_N;
    }

    public boolean isDc() {
        return this == DC;
    }
}
