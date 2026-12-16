package de.mts.syscore.core.power;

/**
 * Bidirectional voltage transformation stages between adjacent SysCore voltage tiers (ported from Syscore-unfinished-).
 */
public enum TransformerStage {
    TR_230V_48V(VoltageTier.AC_230V, VoltageTier.DC_48V, 0.985),
    TR_600V_230V(VoltageTier.AC_600V_3P, VoltageTier.AC_230V, 0.988),
    TR_1KV_600V(VoltageTier.LV_1KV, VoltageTier.AC_600V_3P, 0.990),
    TR_20KV_1KV(VoltageTier.MV_20KV, VoltageTier.LV_1KV, 0.992),
    TR_110KV_20KV(VoltageTier.HV_110KV, VoltageTier.MV_20KV, 0.994),
    TR_380KV_110KV(VoltageTier.EHV_380KV, VoltageTier.HV_110KV, 0.995);

    private final VoltageTier highSide;
    private final VoltageTier lowSide;
    private final double efficiency;

    TransformerStage(VoltageTier highSide, VoltageTier lowSide, double efficiency) {
        this.highSide = highSide;
        this.lowSide = lowSide;
        this.efficiency = efficiency;
    }

    public VoltageTier highSide() { return highSide; }
    public VoltageTier lowSide() { return lowSide; }
    public double efficiency() { return efficiency; }
    public long maxThroughputWatts() { return lowSide.maxWatts(); }

    public long transformWatts(long inputWatts) {
        if (inputWatts <= 0L) return 0L;
        long clamped = Math.min(inputWatts, maxThroughputWatts());
        return Math.max(0L, Math.round(clamped * efficiency));
    }

    public long heatLossWatts(long inputWatts) {
        if (inputWatts <= 0L) return 0L;
        long clamped = Math.min(inputWatts, maxThroughputWatts());
        return Math.max(0L, clamped - transformWatts(clamped));
    }

    public static TransformerStage between(VoltageTier a, VoltageTier b) {
        if (a == null || b == null || a == b) return null;
        for (TransformerStage stage : values()) {
            if ((stage.highSide == a && stage.lowSide == b) || (stage.highSide == b && stage.lowSide == a)) {
                return stage;
            }
        }
        return null;
    }
}
