package de.mts.syscore.core.api;

/**
 * Deterministic lockout causes across power, data, thermal, and manual protection domains.
 */
public enum LockoutReason {
    NONE,
    OVERCURRENT,
    VOLTAGE_MISMATCH,
    SYNC_MISMATCH,
    FREQ_OUT_OF_RANGE,
    PHASE_IMBALANCE,
    CABLE_SPLIT_ERROR,
    BANDWIDTH_OVERLOAD,
    SWITCH_OVERLOAD,
    THERMAL_OVERLOAD,
    HIGH_LATENCY,
    MANUAL_TRIP
}
