package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.LockoutReason;

import java.util.Objects;

/** Type-safe telemetry reading for multimeter, Jade and later SCADA. */
@ApiStatus.Stable
public record TelemetrySnapshot(double volts, double amps, double watts, double maxWatts, double frequencyHz,
                                double loadPercent, boolean n1Redundant, LockoutReason lockoutReason) {

    public TelemetrySnapshot {
        Objects.requireNonNull(lockoutReason, "lockoutReason");
    }

    public static TelemetrySnapshot idle(double volts, double maxWatts) {
        return new TelemetrySnapshot(volts, 0.0, 0.0, maxWatts, 0.0, 0.0, false, LockoutReason.NONE);
    }
}
