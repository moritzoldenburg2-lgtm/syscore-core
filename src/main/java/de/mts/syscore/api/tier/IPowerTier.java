package de.mts.syscore.api.tier;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.VoltageTier;

/** Open power tier definition (PT1..PT8 by default, open for PT9+). */
@ApiStatus.Stable
public interface IPowerTier {

    /** 1..8 (open for 9+). */
    int tierLevel();

    /** e.g. {@code "PT1"} .. {@code "PT8"}. */
    String code();

    /** Mapping onto the core tech tiers T1..T4. */
    int coreTechTier();

    /** True for PT2, PT5, PT8: controls the double underline of the CI name plate. */
    boolean isHeavyVariant();

    /** 15_000 .. 1_000_000_000. */
    long nominalWatts();

    VoltageTier defaultVoltage();

    /** CI axis 1: frame alloy colour (RGB). */
    int frameAccentColorRgb();
}
