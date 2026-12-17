package de.mts.syscore.api.sched;

import de.mts.syscore.api.ApiStatus;

/** Deterministic exponential back-off helper (no randomness, so server and tests agree). */
@ApiStatus.Stable
public final class Backoff {

    private Backoff() {
    }

    /**
     * Delay in ticks for the given zero-based attempt: {@code base * 2^attempt}, capped at {@code maxTicks}.
     */
    public static long delayTicks(int attempt, long baseTicks, long maxTicks) {
        if (attempt < 0 || baseTicks <= 0 || maxTicks < baseTicks) {
            throw new IllegalArgumentException("attempt>=0, baseTicks>0, maxTicks>=baseTicks required");
        }
        long delay = baseTicks;
        for (int i = 0; i < attempt && delay < maxTicks; i++) {
            delay = delay > Long.MAX_VALUE / 2 ? Long.MAX_VALUE : delay * 2;
        }
        return Math.min(delay, maxTicks);
    }
}
