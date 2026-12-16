package de.mts.syscore.core.power;

/**
 * FE <-> SysCore Converter tiers C1..C5 IN/OUT (ported from Syscore-unfinished- for syscore-grid).
 */
public enum ConverterTier {
    C1_IN(DirectionMode.FE_TO_SYSCORE, VoltageTier.DC_48V, VoltageTier.AC_230V, 16_000L, 0.920, 1, 2, 1, false, 1.25, 0, 1.25, 0.00),
    C1_OUT(DirectionMode.SYSCORE_TO_FE, VoltageTier.DC_48V, VoltageTier.AC_230V, 16_000L, 0.920, 1, 2, 1, false, 1.25, 0, 1.25, 0.85),
    C2_IN(DirectionMode.FE_TO_SYSCORE, VoltageTier.AC_230V, VoltageTier.AC_600V_3P, 160_000L, 0.940, 2, 2, 1, false, 1.15, 600, 1.35, 0.00),
    C2_OUT(DirectionMode.SYSCORE_TO_FE, VoltageTier.AC_230V, VoltageTier.AC_600V_3P, 160_000L, 0.940, 2, 2, 1, false, 1.15, 600, 1.35, 0.85),
    C3_IN(DirectionMode.FE_TO_SYSCORE, VoltageTier.LV_1KV, VoltageTier.MV_20KV, 2_000_000L, 0.960, 3, 2, 2, true, 1.12, 600, 1.30, 0.00),
    C3_OUT(DirectionMode.SYSCORE_TO_FE, VoltageTier.LV_1KV, VoltageTier.MV_20KV, 2_000_000L, 0.960, 3, 2, 2, true, 1.12, 600, 1.30, 0.88),
    C4_IN(DirectionMode.FE_TO_SYSCORE, VoltageTier.MV_20KV, VoltageTier.HV_110KV, 25_000_000L, 0.975, 3, 3, 4, true, 1.10, 400, 1.25, 0.00),
    C4_OUT(DirectionMode.SYSCORE_TO_FE, VoltageTier.MV_20KV, VoltageTier.HV_110KV, 25_000_000L, 0.975, 3, 3, 4, true, 1.10, 400, 1.25, 0.90),
    C5_IN(DirectionMode.FE_TO_SYSCORE, VoltageTier.HV_110KV, VoltageTier.EHV_380KV, 250_000_000L, 0.985, 5, 4, 5, true, 1.05, 300, 1.20, 0.00),
    C5_OUT(DirectionMode.SYSCORE_TO_FE, VoltageTier.HV_110KV, VoltageTier.EHV_380KV, 250_000_000L, 0.985, 5, 4, 5, true, 1.05, 300, 1.20, 0.92);

    public enum DirectionMode {
        FE_TO_SYSCORE,
        SYSCORE_TO_FE
    }

    private final DirectionMode mode;
    private final VoltageTier primaryOptionA;
    private final VoltageTier primaryOptionB;
    private final long maxGrossRate;
    private final double efficiency;
    private final int width, height, depth;
    private final boolean requiresActiveCoolingAndScada;
    private final double delayedLockoutRatio;
    private final int lockoutDelayTicks;
    private final double instantLockoutRatio;
    private final double minVoltageRatio;

    ConverterTier(
            DirectionMode mode,
            VoltageTier optA,
            VoltageTier optB,
            long maxGrossRate,
            double efficiency,
            int width,
            int height,
            int depth,
            boolean requiresActiveCoolingAndScada,
            double delayedLockoutRatio,
            int lockoutDelayTicks,
            double instantLockoutRatio,
            double minVoltageRatio
    ) {
        this.mode = mode;
        this.primaryOptionA = optA;
        this.primaryOptionB = optB;
        this.maxGrossRate = maxGrossRate;
        this.efficiency = efficiency;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.requiresActiveCoolingAndScada = requiresActiveCoolingAndScada;
        this.delayedLockoutRatio = delayedLockoutRatio;
        this.lockoutDelayTicks = lockoutDelayTicks;
        this.instantLockoutRatio = instantLockoutRatio;
        this.minVoltageRatio = minVoltageRatio;
    }

    public long maxNetOutput() { return Math.round(maxGrossRate * efficiency); }
    public boolean supportsVoltage(VoltageTier t) { return t == primaryOptionA || t == primaryOptionB; }

    public long convertGrossToNet(long grossInput) {
        return Math.round(Math.max(0L, Math.min(maxGrossRate, grossInput)) * efficiency);
    }

    public long smoothingBufferCapacity() {
        return maxGrossRate * 4L;
    }

    public DirectionMode mode() { return mode; }
    public VoltageTier primaryOptionA() { return primaryOptionA; }
    public VoltageTier primaryOptionB() { return primaryOptionB; }
    public long maxGrossRate() { return maxGrossRate; }
    public double efficiency() { return efficiency; }
    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public boolean requiresActiveCoolingAndScada() { return requiresActiveCoolingAndScada; }
    public double delayedLockoutRatio() { return delayedLockoutRatio; }
    public int lockoutDelayTicks() { return lockoutDelayTicks; }
    public double instantLockoutRatio() { return instantLockoutRatio; }
    public double minVoltageRatio() { return minVoltageRatio; }
}
