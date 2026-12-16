package de.mts.syscore.core.power;

/**
 * Switchgear cabinet housing families across DC/LV, MV RMU, and HV/EHV GIS (ported from Syscore-unfinished-).
 */
public enum CabinetFamily {
    DC_LV_MCC(1, 1, 3, true, false, false, VoltageTier.DC_48V, VoltageTier.LV_1KV),
    MV_RMU(2, 2, 2, false, false, false, VoltageTier.MV_20KV, VoltageTier.MV_20KV),
    HV_EHV_GIS(3, 2, 3, false, true, true, VoltageTier.HV_110KV, VoltageTier.EHV_380KV);

    private final int depthBlocks;
    private final int minHeightBlocks;
    private final int maxHeightBlocks;
    private final boolean hasHalfDepthSubPanel;
    private final boolean dualBusbar;
    private final boolean requiresGasMonitor;
    private final VoltageTier minTier;
    private final VoltageTier maxTier;

    CabinetFamily(
            int depth,
            int minH,
            int maxH,
            boolean subPanel,
            boolean dualBus,
            boolean gasMon,
            VoltageTier minT,
            VoltageTier maxT
    ) {
        this.depthBlocks = depth;
        this.minHeightBlocks = minH;
        this.maxHeightBlocks = maxH;
        this.hasHalfDepthSubPanel = subPanel;
        this.dualBusbar = dualBus;
        this.requiresGasMonitor = gasMon;
        this.minTier = minT;
        this.maxTier = maxT;
    }

    public boolean supports(VoltageTier t) {
        return t != null && t.ordinal() >= minTier.ordinal() && t.ordinal() <= maxTier.ordinal();
    }

    public int depthBlocks() { return depthBlocks; }
    public int minHeightBlocks() { return minHeightBlocks; }
    public int maxHeightBlocks() { return maxHeightBlocks; }
    public boolean hasHalfDepthSubPanel() { return hasHalfDepthSubPanel; }
    public boolean dualBusbar() { return dualBusbar; }
    public boolean requiresGasMonitor() { return requiresGasMonitor; }
    public VoltageTier minTier() { return minTier; }
    public VoltageTier maxTier() { return maxTier; }
}
