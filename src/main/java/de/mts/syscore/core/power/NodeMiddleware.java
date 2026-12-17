package de.mts.syscore.core.power;

import de.mts.syscore.api.power.PhaseConfig;

import de.mts.syscore.api.LockoutReason;

/**
 * Pluggable protection or metering middleware mounted on a busbar output port.
 */
public interface NodeMiddleware {
    String getMiddlewareId();

    boolean allowsPowerFlow(double voltageV, double currentA, PhaseConfig phase);

    LockoutReason evaluateTrip(double voltageV, double currentA, PhaseConfig phase);

    void reset();
}
