package de.mts.syscore.core.power;

/**
 * Canonical SysCore electrical voltage tiers from 48V DC up to 380 kV EHV (ported from Syscore-unfinished-).
 * In {@code syscore-core}, {@link #AC_230V} is the active physical single-block cable & Tier-1 machine tier;
 * all other tiers are ready in the Core engine for {@code syscore-grid} and {@code syscore-it}.
 */
public enum VoltageTier {
    DC_48V(48, 100, 8.0, true, 3, PhaseConfig.DC, 0.0, "48V DC"),
    AC_230V(230, 32, 4.5, true, 3, PhaseConfig.L1, 50.0, "230V AC"),
    AC_600V_3P(600, 100, 2.2, true, 4, PhaseConfig.THREE_PHASE_N, 50.0, "600V 3~"),
    LV_1KV(1_000, 250, 1.0, true, 4, PhaseConfig.THREE_PHASE_N, 50.0, "1 kV LV"),
    MV_20KV(20_000, 150, 0.6, false, 6, PhaseConfig.THREE_PHASE_N, 50.0, "20 kV MV"),
    HV_110KV(110_000, 250, 0.35, false, 7, PhaseConfig.THREE_PHASE_N, 50.0, "110 kV HV"),
    EHV_380KV(380_000, 500, 0.20, false, 8, PhaseConfig.THREE_PHASE_N, 50.0, "380 kV EHV");

    private static final VoltageTier[] VALUES = values();

    private final int nominalVolts;
    private final int maxAmps;
    private final double milliohmsPerMeter;
    private final boolean allowsDataBundling;
    private final int thicknessPx;
    private final PhaseConfig defaultPhaseConfig;
    private final double nominalFrequencyHz;
    private final String displayLabel;

    VoltageTier(
            int nominalVolts,
            int maxAmps,
            double milliohmsPerMeter,
            boolean allowsDataBundling,
            int thicknessPx,
            PhaseConfig defaultPhaseConfig,
            double nominalFrequencyHz,
            String displayLabel
    ) {
        this.nominalVolts = nominalVolts;
        this.maxAmps = maxAmps;
        this.milliohmsPerMeter = milliohmsPerMeter;
        this.allowsDataBundling = allowsDataBundling;
        this.thicknessPx = thicknessPx;
        this.defaultPhaseConfig = defaultPhaseConfig;
        this.nominalFrequencyHz = nominalFrequencyHz;
        this.displayLabel = displayLabel;
    }

    public int nominalVolts() {
        return nominalVolts;
    }

    public int maxAmps() {
        return maxAmps;
    }

    public long maxWatts() {
        return (long) nominalVolts * (long) maxAmps;
    }

    public double milliohmsPerMeter() {
        return milliohmsPerMeter;
    }

    public boolean allowsDataBundling() {
        return allowsDataBundling;
    }

    public int thicknessPx() {
        return thicknessPx;
    }

    public PhaseConfig defaultPhaseConfig() {
        return defaultPhaseConfig;
    }

    public double nominalFrequencyHz() {
        return nominalFrequencyHz;
    }

    public String displayLabel() {
        return displayLabel;
    }

    public PowerSpec toPowerSpec() {
        return new PowerSpec(
                nominalVolts,
                maxAmps,
                defaultPhaseConfig,
                nominalFrequencyHz,
                milliohmsPerMeter / 1000.0
        );
    }

    public int toCode() {
        return ordinal() + 1;
    }

    public static VoltageTier fromCode(int code) {
        if (code < 1 || code > VALUES.length) {
            return null;
        }
        return VALUES[code - 1];
    }
}
