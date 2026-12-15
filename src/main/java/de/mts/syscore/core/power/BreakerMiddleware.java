package de.mts.syscore.core.power;

import de.mts.syscore.core.api.LockoutReason;

import java.util.Objects;

/**
 * Deterministic overcurrent circuit breaker middleware that latches in tripped state until manually reset.
 */
public class BreakerMiddleware implements NodeMiddleware {
    private final String middlewareId;
    private final double ratedCurrentA;
    private boolean tripped;

    public BreakerMiddleware(String middlewareId, double ratedCurrentA) {
        this.middlewareId = Objects.requireNonNull(middlewareId, "middlewareId");
        if (ratedCurrentA <= 0.0) {
            throw new IllegalArgumentException("ratedCurrentA must be > 0");
        }
        this.ratedCurrentA = ratedCurrentA;
        this.tripped = false;
    }

    @Override
    public String getMiddlewareId() {
        return middlewareId;
    }

    public double getRatedCurrentA() {
        return ratedCurrentA;
    }

    public boolean isTripped() {
        return tripped;
    }

    @Override
    public boolean allowsPowerFlow(double voltageV, double currentA, PhaseConfig phase) {
        return !tripped && currentA <= ratedCurrentA;
    }

    @Override
    public LockoutReason evaluateTrip(double voltageV, double currentA, PhaseConfig phase) {
        if (tripped) {
            return LockoutReason.OVERCURRENT;
        }
        if (currentA > ratedCurrentA) {
            tripped = true;
            return LockoutReason.OVERCURRENT;
        }
        return LockoutReason.NONE;
    }

    @Override
    public void reset() {
        tripped = false;
    }
}
