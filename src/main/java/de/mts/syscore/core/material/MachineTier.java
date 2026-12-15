package de.mts.syscore.core.material;

/**
 * Six-tier industrial progression framework from Tier-1 LV (400V) to Tier-6 UV (380kV).
 */
public enum MachineTier {
    TIER_1_LV(1, "tier1", 0xB8C4CC, 400.0, 63.0, false),
    TIER_2_MV(2, "tier2", 0xD9A441, 1000.0, 125.0, true),
    TIER_3_HV(3, "tier3", 0x3B82C4, 10000.0, 250.0, true),
    TIER_4_EV(4, "tier4", 0x7A49A5, 20000.0, 500.0, true),
    TIER_5_IV(5, "tier5", 0x2E9E6E, 110000.0, 1000.0, true),
    TIER_6_UV(6, "tier6", 0xC93B3B, 380000.0, 2000.0, true);

    private final int tierNumber;
    private final String id;
    private final int colorHex;
    private final double nominalVoltageV;
    private final double maxCurrentA;
    private final boolean multiblockRequired;

    MachineTier(int tierNumber, String id, int colorHex, double nominalVoltageV, double maxCurrentA, boolean multiblockRequired) {
        this.tierNumber = tierNumber;
        this.id = id;
        this.colorHex = colorHex;
        this.nominalVoltageV = nominalVoltageV;
        this.maxCurrentA = maxCurrentA;
        this.multiblockRequired = multiblockRequired;
    }

    public int getTierNumber() {
        return tierNumber;
    }

    public String getId() {
        return id;
    }

    public int getColorHex() {
        return colorHex;
    }

    public double getNominalVoltageV() {
        return nominalVoltageV;
    }

    public double getMaxCurrentA() {
        return maxCurrentA;
    }

    public boolean isMultiblockRequired() {
        return multiblockRequired;
    }
}
