package de.mts.syscore.api.conduit;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.VoltageTier;

import java.util.Objects;

/**
 * Electrical and visual specification of a power cable item placeable in cable trays.
 *
 * @param lossPerBlock         fractional power loss per block of length (0..1)
 * @param isHeavyDoubleStripe  heavy 20 kV / 380 kV variants render with a double stripe
 */
@ApiStatus.Stable
public record PowerCableSpec(VoltageTier voltageTier, long maxWatts, double lossPerBlock, int renderColorRgb,
                             boolean isHeavyDoubleStripe) {

    public PowerCableSpec {
        Objects.requireNonNull(voltageTier, "voltageTier");
        if (maxWatts <= 0) {
            throw new IllegalArgumentException("maxWatts must be > 0");
        }
        if (lossPerBlock < 0.0 || lossPerBlock > 1.0) {
            throw new IllegalArgumentException("lossPerBlock must be in 0..1");
        }
    }
}
