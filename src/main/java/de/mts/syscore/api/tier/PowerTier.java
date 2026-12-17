package de.mts.syscore.api.tier;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.VoltageTier;

import java.util.Objects;

/** Plain value implementation of {@link IPowerTier}. */
@ApiStatus.Stable
public record PowerTier(int tierLevel, String code, int coreTechTier, boolean isHeavyVariant, long nominalWatts,
                        VoltageTier defaultVoltage, int frameAccentColorRgb) implements IPowerTier {

    public PowerTier {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(defaultVoltage, "defaultVoltage");
        if (tierLevel < 1) {
            throw new IllegalArgumentException("tierLevel must be >= 1");
        }
        if (nominalWatts <= 0) {
            throw new IllegalArgumentException("nominalWatts must be > 0");
        }
    }
}
