package de.mts.syscore.core.power;

public interface BatterySpec {

    String chemistryId();

    double energyDensityMultiplier();

    double maxChargeCRate();

    double maxDischargeCRate();

    double roundTripEfficiency();

    default long maxChargeWatts(long capacityWattHoursEquivalent) {
        if (capacityWattHoursEquivalent <= 0L) return 0L;
        return Math.max(1L, Math.round(capacityWattHoursEquivalent * maxChargeCRate()));
    }

    default long maxDischargeWatts(long capacityWattHoursEquivalent) {
        if (capacityWattHoursEquivalent <= 0L) return 0L;
        return Math.max(1L, Math.round(capacityWattHoursEquivalent * maxDischargeCRate()));
    }

    default long effectiveStoredEnergy(long inputWattTicks) {
        if (inputWattTicks <= 0L) return 0L;
        return Math.max(0L, Math.round(inputWattTicks * roundTripEfficiency()));
    }

    default long computeAutonomySeconds(long storedWattTicks, long clusterLoadWatts) {
        if (storedWattTicks <= 0L) return 0L;
        if (clusterLoadWatts <= 0L) return Long.MAX_VALUE;
        return (storedWattTicks / clusterLoadWatts) / 20L;
    }
}
