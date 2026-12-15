package de.mts.syscore;

/**
 * Shared immutable constants for SysCore Core v1.0.
 */
public final class SysCoreConstants {
    public static final String MOD_ID = "syscore";

    public static final double NOMINAL_VOLTAGE_V = 400.0;
    public static final double NOMINAL_FREQUENCY_HZ = 50.0;
    public static final double SYNC_TOLERANCE_HZ = 0.5;
    public static final double CORE_CABLE_MAX_AMPS = 63.0;

    public static final double CORE_DATA_BANDWIDTH_MBPS = 1000.0;
    public static final double CORE_SWITCH_BACKPLANE_MBPS = 4000.0;

    public static final int CORE_FLUID_FLOW_MB_PER_TICK = 1000;

    private SysCoreConstants() {
    }
}
