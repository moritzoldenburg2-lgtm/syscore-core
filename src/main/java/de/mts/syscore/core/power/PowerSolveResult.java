package de.mts.syscore.core.power;

import de.mts.syscore.core.api.LockoutReason;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable result of solving a connected electrical component.
 */
public record PowerSolveResult(
        double busVoltageV,
        double busFrequencyHz,
        double ampsL1,
        double ampsL2,
        double ampsL3,
        double ampsNeutral,
        double speedMultiplier,
        double efficiencyFactor,
        LockoutReason lockoutReason,
        Map<String, LockoutReason> nodeLockouts
) {
    public PowerSolveResult {
        Objects.requireNonNull(lockoutReason, "lockoutReason");
        nodeLockouts = nodeLockouts == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(nodeLockouts));
    }

    public boolean isHealthy() {
        return lockoutReason == LockoutReason.NONE;
    }
}
