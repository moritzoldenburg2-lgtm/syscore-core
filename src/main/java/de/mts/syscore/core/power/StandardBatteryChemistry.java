package de.mts.syscore.core.power;

public enum StandardBatteryChemistry implements BatterySpec {
    LEAD_ACID("lead_acid", 1.0, 0.5, 0.5, 0.82),
    LITHIUM_ION("lithium_ion", 4.0, 1.5, 2.5, 0.96);

    private final String chemistryId;
    private final double energyDensityMultiplier;
    private final double maxChargeCRate;
    private final double maxDischargeCRate;
    private final double roundTripEfficiency;

    StandardBatteryChemistry(
            String chemistryId,
            double energyDensityMultiplier,
            double maxChargeCRate,
            double maxDischargeCRate,
            double roundTripEfficiency
    ) {
        this.chemistryId = chemistryId;
        this.energyDensityMultiplier = energyDensityMultiplier;
        this.maxChargeCRate = maxChargeCRate;
        this.maxDischargeCRate = maxDischargeCRate;
        this.roundTripEfficiency = roundTripEfficiency;
    }

    @Override public String chemistryId() { return chemistryId; }
    @Override public double energyDensityMultiplier() { return energyDensityMultiplier; }
    @Override public double maxChargeCRate() { return maxChargeCRate; }
    @Override public double maxDischargeCRate() { return maxDischargeCRate; }
    @Override public double roundTripEfficiency() { return roundTripEfficiency; }
}
