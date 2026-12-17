package de.mts.syscore.core.power;

import de.mts.syscore.api.power.VoltageTier;

import java.util.Objects;

/**
 * Ohmic transmission-line physics (current, ampacity, I^2*R line losses, delivered power, and voltage drop %)
 * ported from Syscore-unfinished-.
 */
public final class PowerLinePhysics {

    private PowerLinePhysics() {
    }

    public static double computeCurrentAmps(VoltageTier tier, long loadWatts) {
        Objects.requireNonNull(tier, "tier");
        if (loadWatts <= 0L) {
            return 0.0;
        }
        return (double) loadWatts / (double) tier.nominalVolts();
    }

    public static boolean isAmpacityExceeded(VoltageTier tier, long loadWatts) {
        Objects.requireNonNull(tier, "tier");
        return loadWatts > tier.maxWatts();
    }

    public static long computeOhmicLossWatts(VoltageTier tier, long loadWatts, int lengthMeters) {
        Objects.requireNonNull(tier, "tier");
        if (loadWatts <= 0L || lengthMeters <= 0) {
            return 0L;
        }
        double amps = computeCurrentAmps(tier, loadWatts);
        double resistanceOhms = (tier.milliohmsPerMeter() * (double) lengthMeters) / 1000.0;
        double rawLoss = amps * amps * resistanceOhms;
        if (rawLoss >= (double) loadWatts) {
            return loadWatts;
        }
        return Math.min(loadWatts, Math.max(0L, Math.round(rawLoss)));
    }

    public static long computeDeliveredWatts(VoltageTier tier, long inputWatts, int lengthMeters) {
        Objects.requireNonNull(tier, "tier");
        if (inputWatts <= 0L) {
            return 0L;
        }
        return Math.max(0L, inputWatts - computeOhmicLossWatts(tier, inputWatts, lengthMeters));
    }

    public static double computeEfficiencyPercent(VoltageTier tier, long inputWatts, int lengthMeters) {
        Objects.requireNonNull(tier, "tier");
        if (inputWatts <= 0L || lengthMeters <= 0) {
            return 100.0;
        }
        return (computeDeliveredWatts(tier, inputWatts, lengthMeters) * 100.0) / (double) inputWatts;
    }

    public static double computeVoltageDropPercent(VoltageTier tier, long loadWatts, int lengthMeters) {
        Objects.requireNonNull(tier, "tier");
        if (loadWatts <= 0L || lengthMeters <= 0) {
            return 0.0;
        }
        double amps = computeCurrentAmps(tier, loadWatts);
        double resistanceOhms = (tier.milliohmsPerMeter() * (double) lengthMeters) / 1000.0;
        return Math.min(100.0, ((amps * resistanceOhms) / (double) tier.nominalVolts()) * 100.0);
    }
}
