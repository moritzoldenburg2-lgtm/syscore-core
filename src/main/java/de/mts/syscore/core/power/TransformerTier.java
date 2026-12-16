package de.mts.syscore.core.power;

/**
 * Power Transformer tiers T1..T6 with ONAN/ONAF/OFAF mixed cooling and +/-8-step OLTC voltage regulation
 * (ported from Syscore-unfinished- for syscore-grid).
 */
public enum TransformerTier {
    T1(VoltageTier.AC_230V, VoltageTier.DC_48V, 10_000L, 0.985, 1, 2, 2, 1, 0, false, 0, 1.05, 1.20, 600, 1.50),
    T2(VoltageTier.AC_600V_3P, VoltageTier.AC_230V, 100_000L, 0.987, 2, 2, 2, 2, 2, false, 0, 1.05, 1.20, 900, 1.45),
    T3(VoltageTier.LV_1KV, VoltageTier.AC_600V_3P, 500_000L, 0.989, 3, 2, 2, 2, 2, true, 1, 1.05, 1.20, 900, 1.40),
    T4(VoltageTier.MV_20KV, VoltageTier.LV_1KV, 4_000_000L, 0.991, 3, 3, 3, 2, 4, true, 1, 1.05, 1.15, 1200, 1.35),
    T5(VoltageTier.HV_110KV, VoltageTier.MV_20KV, 40_000_000L, 0.993, 5, 4, 4, 12, 12, true, 1, 1.02, 1.12, 1200, 1.30),
    T6(VoltageTier.EHV_380KV, VoltageTier.HV_110KV, 350_000_000L, 0.995, 7, 5, 5, 45, 20, true, 2, 1.00, 1.10, 900, 1.25);

    public static final double NO_LOAD_LOSS_RATIO = 0.0015;
    public static final int MAX_OLTC_STEPS = 8;

    private final VoltageTier highSide;
    private final VoltageTier lowSide;
    private final long onanNominalWatts;
    private final double efficiency;
    private final int width, height, depth;
    private final int requiredCoreBlocks;
    private final int nominalCoolingSlots;
    private final boolean requiresConservator;
    private final int requiredBuchholzCount;
    private final double warnLoadRatio;
    private final double delayedLockoutRatio;
    private final int lockoutDelayTicks;
    private final double instantLockoutRatio;

    TransformerTier(
            VoltageTier highSide, VoltageTier lowSide, long onanNominalWatts, double efficiency,
            int width, int height, int depth, int requiredCoreBlocks, int nominalCoolingSlots,
            boolean requiresConservator, int requiredBuchholzCount, double warnLoadRatio,
            double delayedLockoutRatio, int lockoutDelayTicks, double instantLockoutRatio
    ) {
        this.highSide = highSide;
        this.lowSide = lowSide;
        this.onanNominalWatts = onanNominalWatts;
        this.efficiency = efficiency;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.requiredCoreBlocks = requiredCoreBlocks;
        this.nominalCoolingSlots = nominalCoolingSlots;
        this.requiresConservator = requiresConservator;
        this.requiredBuchholzCount = requiredBuchholzCount;
        this.warnLoadRatio = warnLoadRatio;
        this.delayedLockoutRatio = delayedLockoutRatio;
        this.lockoutDelayTicks = lockoutDelayTicks;
        this.instantLockoutRatio = instantLockoutRatio;
    }

    public long computeEffectiveMaxWatts(int onanCount, int onafCount, int ofafCount, boolean auxPowerAvailable) {
        if (nominalCoolingSlots == 0) {
            double factor = (ofafCount > 0 && auxPowerAvailable) ? 1.6 : ((onafCount > 0 && auxPowerAvailable) ? 1.3 : 1.0);
            return Math.round(onanNominalWatts * factor);
        }
        boolean needsAux = this.ordinal() >= T4.ordinal();
        double effOnaf = (auxPowerAvailable || !needsAux) ? 1.3 : 1.0;
        double effOfaf = auxPowerAvailable ? 1.6 : 1.0;
        double weightedSum = onanCount * 1.0 + onafCount * effOnaf + ofafCount * effOfaf;
        int denom = Math.max(nominalCoolingSlots, onanCount + onafCount + ofafCount);
        double coolingMultiplier = Math.min(1.6, weightedSum / (double) denom);
        return Math.round(onanNominalWatts * coolingMultiplier);
    }

    public long noLoadLossWatts() {
        return Math.max(1L, Math.round(onanNominalWatts * NO_LOAD_LOSS_RATIO));
    }

    public static double oltcVoltageMultiplier(int step) {
        int clamped = Math.max(-MAX_OLTC_STEPS, Math.min(MAX_OLTC_STEPS, step));
        return 1.0 + (clamped * 0.0125);
    }

    public boolean requiresStandardOltc() { return this == T5 || this == T6; }
    public boolean supportsOptionalOltc() { return this.ordinal() >= T3.ordinal(); }

    public VoltageTier highSide() { return highSide; }
    public VoltageTier lowSide() { return lowSide; }
    public long onanNominalWatts() { return onanNominalWatts; }
    public double efficiency() { return efficiency; }
    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public int requiredCoreBlocks() { return requiredCoreBlocks; }
    public int nominalCoolingSlots() { return nominalCoolingSlots; }
    public boolean requiresConservator() { return requiresConservator; }
    public int requiredBuchholzCount() { return requiredBuchholzCount; }
    public double warnLoadRatio() { return warnLoadRatio; }
    public double delayedLockoutRatio() { return delayedLockoutRatio; }
    public int lockoutDelayTicks() { return lockoutDelayTicks; }
    public double instantLockoutRatio() { return instantLockoutRatio; }

    public long onafMaxWatts() { return Math.round(onanNominalWatts * 1.3); }
    public long ofafMaxWatts() { return Math.round(onanNominalWatts * 1.6); }
}
