package de.mts.syscore.registry.element;

/**
 * Canonical NeoForge fluid & gas volume constants (in millibuckets, mB).
 */
public final class FluidUnits {

    /** 1 Ingot = 144 mB (divisible cleanly into 9 nuggets of 16 mB). */
    public static final int INGOT_MB = 144;

    /** 1 Nugget = 16 mB (1/9 of an ingot). */
    public static final int NUGGET_MB = 16;

    /** 1 Storage Block = 1296 mB (9 ingots). */
    public static final int STORAGE_BLOCK_MB = 1296;

    /** 1 Sealed Glass Ampoule = 250 mB (4 ampoules = 1000 mB). */
    public static final int AMPOULE_MB = 250;

    /** Standard bucket / gas canister capacity = 1000 mB. */
    public static final int BUCKET_MB = 1000;

    /** Cryo condensation ratio: 1000 mB GAS <-> 100 mB CRYO_LIQUID. */
    public static final int GAS_TO_CRYO_RATIO = 10;

    private FluidUnits() {
    }
}
