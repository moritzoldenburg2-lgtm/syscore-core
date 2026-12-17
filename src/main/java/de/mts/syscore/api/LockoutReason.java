package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.key.OpenRegistry;
import de.mts.syscore.api.key.OpenType;
import de.mts.syscore.api.ApiStatus;

import java.util.List;

/**
 * Deterministic lockout causes across power, data, thermal and manual protection domains.
 * Open type: add-ons register additional values with {@link #register(Key)}.
 */
@ApiStatus.Stable
public final class LockoutReason extends OpenType<LockoutReason> {

    private static final OpenRegistry<LockoutReason> REGISTRY = new OpenRegistry<>(LockoutReason::new);

    public static final LockoutReason NONE = REGISTRY.register(Key.core("none"));
    public static final LockoutReason OVERCURRENT = REGISTRY.register(Key.core("overcurrent"));
    public static final LockoutReason VOLTAGE_MISMATCH = REGISTRY.register(Key.core("voltage_mismatch"));
    public static final LockoutReason SYNC_MISMATCH = REGISTRY.register(Key.core("sync_mismatch"));
    public static final LockoutReason FREQ_OUT_OF_RANGE = REGISTRY.register(Key.core("freq_out_of_range"));
    public static final LockoutReason PHASE_IMBALANCE = REGISTRY.register(Key.core("phase_imbalance"));
    public static final LockoutReason CABLE_SPLIT_ERROR = REGISTRY.register(Key.core("cable_split_error"));
    public static final LockoutReason BANDWIDTH_OVERLOAD = REGISTRY.register(Key.core("bandwidth_overload"));
    public static final LockoutReason SWITCH_OVERLOAD = REGISTRY.register(Key.core("switch_overload"));
    public static final LockoutReason THERMAL_OVERLOAD = REGISTRY.register(Key.core("thermal_overload"));
    public static final LockoutReason HIGH_LATENCY = REGISTRY.register(Key.core("high_latency"));
    public static final LockoutReason MANUAL_TRIP = REGISTRY.register(Key.core("manual_trip"));

    private LockoutReason(Key key, int ordinal) {
        super(key, ordinal);
    }

    public static LockoutReason register(Key key) {
        return REGISTRY.register(key);
    }

    public static LockoutReason valueOf(String name) {
        return REGISTRY.valueOf(name);
    }

    public static List<LockoutReason> values() {
        return REGISTRY.values();
    }

    public static LockoutReason byOrdinal(int ordinal) {
        return REGISTRY.byOrdinal(ordinal);
    }
}
