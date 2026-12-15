package de.mts.syscore.core.power;

import java.util.Objects;

/**
 * Rated electrical specification of a power node or conduit edge.
 */
public record PowerSpec(
        double nominalVoltageV,
        double maxCurrentA,
        PhaseConfig phaseConfig,
        double nominalFrequencyHz,
        double resistanceOhmPerBlock
) {
    public PowerSpec {
        Objects.requireNonNull(phaseConfig, "phaseConfig");
        if (nominalVoltageV < 0.0) {
            throw new IllegalArgumentException("nominalVoltageV must be >= 0");
        }
        if (maxCurrentA < 0.0) {
            throw new IllegalArgumentException("maxCurrentA must be >= 0");
        }
        if (nominalFrequencyHz < 0.0) {
            throw new IllegalArgumentException("nominalFrequencyHz must be >= 0");
        }
        if (resistanceOhmPerBlock < 0.0) {
            throw new IllegalArgumentException("resistanceOhmPerBlock must be >= 0");
        }
    }
}
