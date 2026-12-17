package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;

/**
 * The six main grid levels of SysCore (230V AC up to 380 kV EHV) plus the purely local {@link #EXOTIC_48V}
 * flag (no distribution network). {@link #AC_230V} is the electrical bridge to SysCore IT.
 * There is deliberately no 120V level.
 */
@ApiStatus.Stable
public enum VoltageTier {
    EXOTIC_48V(48, "48V", 0x8A6BA8, false, true, 100, 8.0, true, 3, PhaseConfig.DC, 0.0),
    AC_230V(230, "230V AC", 0xC87A42, true, false, 32, 4.5, true, 3, PhaseConfig.L1, 50.0),
    AC_600V_3P(600, "600V 3P", 0x3B9E9C, false, false, 100, 2.2, true, 4, PhaseConfig.THREE_PHASE_N, 50.0),
    LV_1KV(1_000, "1 kV LV", 0xD6A832, false, false, 250, 1.0, true, 4, PhaseConfig.THREE_PHASE_N, 50.0),
    MV_20KV(20_000, "20 kV MV", 0xD96B27, false, false, 150, 0.6, false, 6, PhaseConfig.THREE_PHASE_N, 50.0),
    HV_110KV(110_000, "110 kV HV", 0xC93B3B, false, false, 250, 0.35, false, 7, PhaseConfig.THREE_PHASE_N, 50.0),
    EHV_380KV(380_000, "380 kV EHV", 0xDDE5EE, false, false, 500, 0.20, false, 8, PhaseConfig.THREE_PHASE_N, 50.0);

    private static final VoltageTier[] VALUES = values();

    private final int nominalVolts;
    private final String shortLabel;
    private final int accentColorRgb;
    private final boolean itBridge;
    private final boolean exotic;
    private final int maxAmps;
    private final double milliohmsPerMeter;
    private final boolean allowsDataBundling;
    private final int thicknessPx;
    private final PhaseConfig defaultPhaseConfig;
    private final double nominalFrequencyHz;

    VoltageTier(int nominalVolts, String shortLabel, int accentColorRgb, boolean itBridge, boolean exotic,
                int maxAmps, double milliohmsPerMeter, boolean allowsDataBundling, int thicknessPx,
                PhaseConfig defaultPhaseConfig, double nominalFrequencyHz) {
        this.nominalVolts = nominalVolts;
        this.shortLabel = shortLabel;
        this.accentColorRgb = accentColorRgb;
        this.itBridge = itBridge;
        this.exotic = exotic;
        this.maxAmps = maxAmps;
        this.milliohmsPerMeter = milliohmsPerMeter;
        this.allowsDataBundling = allowsDataBundling;
        this.thicknessPx = thicknessPx;
        this.defaultPhaseConfig = defaultPhaseConfig;
        this.nominalFrequencyHz = nominalFrequencyHz;
    }

    public int nominalVolts() { return nominalVolts; }
    public String shortLabel() { return shortLabel; }
    /** Alias of {@link #shortLabel()} kept for UI code. */
    public String displayLabel() { return shortLabel; }
    public int accentColorRgb() { return accentColorRgb; }
    public boolean isItBridge() { return itBridge; }
    public boolean isExotic() { return exotic; }
    public boolean isHalfBlockCabinetClass() { return nominalVolts <= 1_000; }

    public int maxAmps() { return maxAmps; }
    public long maxWatts() { return (long) nominalVolts * (long) maxAmps; }
    public double milliohmsPerMeter() { return milliohmsPerMeter; }
    public boolean allowsDataBundling() { return allowsDataBundling; }
    public int thicknessPx() { return thicknessPx; }
    public PhaseConfig defaultPhaseConfig() { return defaultPhaseConfig; }
    public double nominalFrequencyHz() { return nominalFrequencyHz; }

    public PowerSpec toPowerSpec() {
        return new PowerSpec(nominalVolts, maxAmps, defaultPhaseConfig, nominalFrequencyHz, milliohmsPerMeter / 1000.0);
    }

    /** Stable persistence code (1-based ordinal). */
    public int toCode() { return ordinal() + 1; }

    public static VoltageTier fromCode(int code) {
        return code < 1 || code > VALUES.length ? null : VALUES[code - 1];
    }
}
