package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;

/** Supplies a {@link TelemetrySnapshot} for multimeter, Jade and SCADA. */
@ApiStatus.Stable
public interface ITelemetryProvider {

    TelemetrySnapshot telemetry();
}
