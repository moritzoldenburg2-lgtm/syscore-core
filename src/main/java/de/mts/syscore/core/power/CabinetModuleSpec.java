package de.mts.syscore.core.power;

/**
 * Switchgear DIN-rail / rack-unit cabinet modules and selective trip grading rules (ported from Syscore-unfinished-).
 */
public enum CabinetModuleSpec {
    FEEDER_CLAMP_2U("feeder_clamp_2u", 2, VoltageTier.DC_48V, VoltageTier.LV_1KV, F.FEEDER_CLAMP),
    FEEDER_CLAMP_4U("feeder_clamp_4u", 4, VoltageTier.AC_600V_3P, VoltageTier.EHV_380KV, F.FEEDER_CLAMP | F.HIGH_CURRENT),
    DC48_DIRECT_TAP("dc48_direct_tap", 2, VoltageTier.DC_48V, VoltageTier.DC_48V, F.FEEDER_CLAMP | F.DIRECT_RACK_BUS),
    RECTIFIER_N_PLUS_1("rectifier_n1", 2, VoltageTier.DC_48V, VoltageTier.DC_48V, F.N1_REDUNDANT),
    BUSBAR_COUPLER("busbar_coupler", 4, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.BUS_COUPLER | F.SWITCHABLE | F.LOAD_BREAK_SAFE),
    ATS_TRANSFER_SWITCH("ats_switch", 3, VoltageTier.DC_48V, VoltageTier.LV_1KV, F.ATS_SWITCH | F.SWITCHABLE | F.LOAD_BREAK_SAFE),

    FUSE_STRIP("fuse_strip", 1, VoltageTier.DC_48V, VoltageTier.AC_600V_3P, F.OVERCURRENT_TRIP | F.CONSUMABLE_FUSE),
    MCB_BREAKER("mcb_breaker", 2, VoltageTier.AC_230V, VoltageTier.LV_1KV, F.SWITCHABLE | F.LOAD_BREAK_SAFE | F.OVERCURRENT_TRIP | F.MANUAL_RESET),
    DC_SOLID_BREAKER("dc_solid_breaker", 2, VoltageTier.DC_48V, VoltageTier.DC_48V, F.SWITCHABLE | F.LOAD_BREAK_SAFE | F.OVERCURRENT_TRIP | F.SCADA_RESET),
    DISCONNECTOR_ISOL("disconnector", 2, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.SWITCHABLE | F.ARC_DAMAGE_UNDER_LOAD),
    CIRCUIT_BREAKER_4U("circuit_breaker_4u", 4, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.SWITCHABLE | F.LOAD_BREAK_SAFE | F.HIGH_CURRENT | F.SCADA_RESET),
    SELECTIVE_RELAY("selective_relay", 2, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.SELECTIVE_RELAY | F.NEEDS_CT_VT_GE_600V),
    LOAD_SHED_CTRL("lvd_controller", 2, VoltageTier.DC_48V, VoltageTier.AC_600V_3P, F.LVD_SHEDDER),
    MCC_CONTACTOR_LIM("mcc_contactor", 3, VoltageTier.AC_230V, VoltageTier.AC_600V_3P, F.SWITCHABLE | F.LOAD_BREAK_SAFE | F.PEAK_LIMITER | F.SCADA_RESET | F.HIGH_CURRENT),
    AC230_DC48_RECTIFIER("ac230_dc48_rectifier", 2, VoltageTier.AC_230V, VoltageTier.AC_230V, F.SWITCHABLE | F.LOAD_BREAK_SAFE | F.OVERCURRENT_TRIP | F.MANUAL_RESET | F.STEPDOWN_48V_SOURCE),

    CT_VT_TRANSDUCER("ct_vt_module", 2, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.CT_VT_SOURCE),
    MULTIFUNC_METER("multifunc_meter", 2, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.FRONT_DISPLAY | F.NEEDS_CT_VT_GE_600V),
    SCADA_COPPER_UPLINK("scada_copper", 1, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.SCADA_COPPER),
    SCADA_FIBER_UPLINK("scada_fiber", 1, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.SCADA_FIBER),

    GIS_GAS_MONITOR("gis_gas_monitor", 2, VoltageTier.HV_110KV, VoltageTier.EHV_380KV, F.GIS_GAS_MONITOR),
    CONTROL_UPS_2U("control_ups", 2, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.CONTROL_UPS),
    EMC_SHIELD_PLATE("emc_shield", 1, VoltageTier.AC_230V, VoltageTier.AC_600V_3P, F.EMC_SHIELD),
    BLANK_DUST_PANEL("blank_panel", 1, VoltageTier.DC_48V, VoltageTier.EHV_380KV, F.DUST_SEAL),
    DROOP_CONTROLLER("droop_controller", 2, VoltageTier.AC_230V, VoltageTier.EHV_380KV, F.DROOP_LOAD_SHARE | F.SWITCHABLE | F.LOAD_BREAK_SAFE);

    public static final class F {
        public static final int FEEDER_CLAMP = 1 << 0;
        public static final int DIRECT_RACK_BUS = 1 << 1;
        public static final int N1_REDUNDANT = 1 << 2;
        public static final int BUS_COUPLER = 1 << 3;
        public static final int ATS_SWITCH = 1 << 4;
        public static final int SWITCHABLE = 1 << 5;
        public static final int LOAD_BREAK_SAFE = 1 << 6;
        public static final int ARC_DAMAGE_UNDER_LOAD = 1 << 7;
        public static final int OVERCURRENT_TRIP = 1 << 8;
        public static final int CONSUMABLE_FUSE = 1 << 9;
        public static final int MANUAL_RESET = 1 << 10;
        public static final int SCADA_RESET = 1 << 11;
        public static final int SELECTIVE_RELAY = 1 << 12;
        public static final int LVD_SHEDDER = 1 << 13;
        public static final int PEAK_LIMITER = 1 << 14;
        public static final int CT_VT_SOURCE = 1 << 15;
        public static final int NEEDS_CT_VT_GE_600V = 1 << 16;
        public static final int FRONT_DISPLAY = 1 << 17;
        public static final int SCADA_COPPER = 1 << 18;
        public static final int SCADA_FIBER = 1 << 19;
        public static final int GIS_GAS_MONITOR = 1 << 20;
        public static final int CONTROL_UPS = 1 << 21;
        public static final int EMC_SHIELD = 1 << 22;
        public static final int DUST_SEAL = 1 << 23;
        public static final int HIGH_CURRENT = 1 << 24;
        public static final int STEPDOWN_48V_SOURCE = 1 << 25;
        public static final int DROOP_LOAD_SHARE = 1 << 26;

        private F() {
        }
    }

    private final String registryId;
    private final int heightHe;
    private final VoltageTier minTier;
    private final VoltageTier maxTier;
    private final int flags;

    CabinetModuleSpec(String id, int he, VoltageTier minT, VoltageTier maxT, int flags) {
        this.registryId = id;
        this.heightHe = he;
        this.minTier = minT;
        this.maxTier = maxT;
        this.flags = flags;
    }

    public String registryId() { return registryId; }
    public int heightHe() { return heightHe; }
    public int flags() { return flags; }
    public boolean hasFlag(int mask) { return (flags & mask) != 0; }
    public boolean supportsTier(VoltageTier t) {
        return t != null && t.ordinal() >= minTier.ordinal() && t.ordinal() <= maxTier.ordinal();
    }
    public VoltageTier minTier() { return minTier; }
    public VoltageTier maxTier() { return maxTier; }

    public static CabinetModuleSpec byRegistryId(String id) {
        for (CabinetModuleSpec spec : values()) {
            if (spec.registryId.equals(id)) {
                return spec;
            }
        }
        return null;
    }

    public static int defaultSelectiveDelayTicks(VoltageTier tier) {
        return switch (tier) {
            case DC_48V, AC_230V -> 1;
            case AC_600V_3P, LV_1KV -> 3;
            case MV_20KV -> 7;
            case HV_110KV, EHV_380KV -> 12;
        };
    }
}
