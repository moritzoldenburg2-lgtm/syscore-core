package de.mts.syscore;

import de.mts.syscore.core.power.VoltageTier;

/**
 * Shared immutable constants for SysCore Core v1.0.
 * Core single-block cabling and Tier-1 machines operate on {@link VoltageTier#AC_230V} (230V AC / 32A / 50Hz),
 * while the full 48V DC .. 380kV EHV engine in {@code de.mts.syscore.core.power} is ready for {@code syscore-grid}.
 */
public final class SysCoreConstants {
    public static final String MOD_ID = "syscore";

    public static final VoltageTier CORE_VOLTAGE_TIER = VoltageTier.AC_230V;
    public static final double NOMINAL_VOLTAGE_V = CORE_VOLTAGE_TIER.nominalVolts(); // 230.0 V
    public static final double CORE_MIN_OPERATING_VOLTAGE_V = 200.0;                 // 230 V undervoltage threshold
    public static final double NOMINAL_FREQUENCY_HZ = 50.0;
    public static final double SYNC_TOLERANCE_HZ = 0.5;
    public static final double CORE_CABLE_MAX_AMPS = CORE_VOLTAGE_TIER.maxAmps();    // 32.0 A

    public static final double CORE_DATA_BANDWIDTH_MBPS = 1000.0;
    public static final double CORE_SWITCH_BACKPLANE_MBPS = 4000.0;

    public static final int CORE_FLUID_FLOW_MB_PER_TICK = 1000;

    private SysCoreConstants() {
    }
}
