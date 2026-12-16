package de.mts.syscore.registry.mineral;

import de.mts.syscore.SysCoreConstants;

/**
 * Minimal auxiliary process fluids required for the 51-element refining pyramid
 * (Saturated Brine, Concentrated Bittern Brine, and Sulfuric Acid).
 */
public enum AuxiliaryFluid {

    BRINE("brine", 0xB8D4D9, 1200, 1100, false),
    CONCENTRATED_BRINE("concentrated_brine", 0x94B8BF, 1450, 1400, false),
    SULFURIC_ACID("sulfuric_acid", 0xD9C94A, 1840, 1500, true);

    private final String id;
    private final int baseHex;
    private final int density;
    private final int viscosity;
    private final boolean corrosive;

    AuxiliaryFluid(String id, int baseHex, int density, int viscosity, boolean corrosive) {
        this.id = id;
        this.baseHex = baseHex & 0x00FFFFFF;
        this.density = density;
        this.viscosity = viscosity;
        this.corrosive = corrosive;
    }

    public String id() { return id; }
    public int baseHex() { return baseHex; }
    public int density() { return density; }
    public int viscosity() { return viscosity; }
    public boolean corrosive() { return corrosive; }

    public String flowingId() { return "flowing_" + id; }
    public String blockId() { return id + "_block"; }
    public String bucketId() { return id + "_bucket"; }
    public String fullFluidId() { return SysCoreConstants.MOD_ID + ":" + id; }
    public String fullBucketId() { return SysCoreConstants.MOD_ID + ":" + bucketId(); }
}
