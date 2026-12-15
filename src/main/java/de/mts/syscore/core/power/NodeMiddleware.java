package de.mts.syscore.core.power;

import de.mts.syscore.core.api.LockoutReason;

/**
 * Pluggable protection or metering middleware mounted on a busbar output port.
 */
public interface NodeMiddleware {
    String getMiddlewareId();

    boolean allowsPowerFlow(double voltageV, double currentA, PhaseConfig phase);

    LockoutReason evaluateTrip(double voltageV, double currentA, PhaseConfig phase);

    void reset();
}
