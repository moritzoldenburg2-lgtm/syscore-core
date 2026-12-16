package de.mts.syscore.core.cabling;

import de.mts.syscore.core.power.VoltageTier;

/**
 * Structured IT & telemetry data cable specifications with EMI shielding limits alongside power lines
 * (ported from Syscore-unfinished-).
 */
public enum DataCableType {
    CAT_6A(CableLane.COPPER_DATA, 1, 75, 10, 1, 30, 240, 0.0, 0.0, 0, "Cat 6A"),
    CAT_7(CableLane.COPPER_DATA, 2, 100, 25, 2, 60, 1_000, 0.0, 0.0, 0, "Cat 7 S/FTP"),
    CAT_8(CableLane.COPPER_DATA, 3, 30, 40, 4, 90, 1_000, 0.0, 0.0, 0, "Cat 8"),
    FIBER_OM3(CableLane.FIBER_DATA, 1, 300, 40, 4, 0, Integer.MAX_VALUE, 3.5, 2.6, 850, "OM3 Fiber"),
    FIBER_OM4(CableLane.FIBER_DATA, 2, 550, 100, 8, 0, Integer.MAX_VALUE, 3.0, 3.2, 850, "OM4 Fiber"),
    FIBER_OS2(CableLane.FIBER_DATA, 3, 4_000, 100, 8, 0, Integer.MAX_VALUE, 0.35, 6.0, 1310, "OS2 Singlemode"),
    DAC_TWINAX(CableLane.DIRECT_BUS, 1, 7, 100, 8, 0, 1_000, 0.0, 0.0, 0, "SFP+ DAC"),
    NVLINK_BRIDGE(CableLane.DIRECT_BUS, 2, 4, 900, 16, 0, 1_000, 0.0, 0.0, 0, "NVLink Bridge"),
    CAT_5E(CableLane.COPPER_DATA, 4, 100, 1, 1, 15, 240, 0.0, 0.0, 0, "Cat 5e UTP"),
    CAT_6(CableLane.COPPER_DATA, 5, 100, 5, 1, 30, 240, 0.0, 0.0, 0, "Cat 6");

    private static final DataCableType[] VALUES = values();

    private final CableLane lane;
    private final int laneCode;
    private final int maxLengthMeters;
    private final int nominalGbps;
    private final int gatewayCapMultiplier;
    private final int maxPoeWatts;
    private final int maxShieldedAdjacentVolts;
    private final double attenuationDbPerKm;
    private final double opticalBudgetDb;
    private final int wavelengthNm;
    private final String displayLabel;

    DataCableType(
            CableLane lane, int laneCode, int maxLengthMeters, int nominalGbps,
            int gatewayCapMultiplier, int maxPoeWatts, int maxShieldedAdjacentVolts,
            double attenuationDbPerKm, double opticalBudgetDb, int wavelengthNm, String displayLabel
    ) {
        this.lane = lane;
        this.laneCode = laneCode;
        this.maxLengthMeters = maxLengthMeters;
        this.nominalGbps = nominalGbps;
        this.gatewayCapMultiplier = gatewayCapMultiplier;
        this.maxPoeWatts = maxPoeWatts;
        this.maxShieldedAdjacentVolts = maxShieldedAdjacentVolts;
        this.attenuationDbPerKm = attenuationDbPerKm;
        this.opticalBudgetDb = opticalBudgetDb;
        this.wavelengthNm = wavelengthNm;
        this.displayLabel = displayLabel;
    }

    public CableLane lane() { return lane; }
    public int laneCode() { return laneCode; }
    public int maxLengthMeters() { return maxLengthMeters; }
    public int nominalGbps() { return nominalGbps; }
    public long bandwidthMbps() { return nominalGbps * 1_000L; }
    public int gatewayCapMultiplier() { return gatewayCapMultiplier; }
    public int maxPoeWatts() { return maxPoeWatts; }
    public int maxShieldedAdjacentVolts() { return maxShieldedAdjacentVolts; }
    public double attenuationDbPerKm() { return attenuationDbPerKm; }
    public double opticalBudgetDb() { return opticalBudgetDb; }
    public int wavelengthNm() { return wavelengthNm; }
    public String displayLabel() { return displayLabel; }

    public double emiThroughputFactor(VoltageTier adjacentPower) {
        if (adjacentPower == null || lane == CableLane.FIBER_DATA) return 1.0;
        return adjacentPower.nominalVolts() > maxShieldedAdjacentVolts ? 0.5 : 1.0;
    }

    public static DataCableType fromOrdinal(int ord) {
        return (ord >= 0 && ord < VALUES.length) ? VALUES[ord] : null;
    }
}
