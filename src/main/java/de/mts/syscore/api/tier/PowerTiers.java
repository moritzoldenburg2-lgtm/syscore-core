package de.mts.syscore.api.tier;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.VoltageTier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/** Standard PT1..PT8 occupation plus an open registry for PT9+ add-on tiers. */
@ApiStatus.Stable
public final class PowerTiers {

    private static final int STEEL_BRONZE = 0x536073;
    private static final int ALU_COBALT = 0x7B8EA6;
    private static final int TITAN_TUNGSTEN = 0x28303D;
    private static final int OSMIRIDIUM = 0x1B2230;

    private static final TreeMap<Integer, IPowerTier> TIERS = new TreeMap<>();

    public static final IPowerTier PT1 = core(1, 1, false, 15_000L, VoltageTier.AC_230V, STEEL_BRONZE);
    public static final IPowerTier PT2 = core(2, 1, true, 100_000L, VoltageTier.AC_600V_3P, STEEL_BRONZE);
    public static final IPowerTier PT3 = core(3, 2, false, 500_000L, VoltageTier.LV_1KV, ALU_COBALT);
    public static final IPowerTier PT4 = core(4, 2, false, 2_500_000L, VoltageTier.MV_20KV, ALU_COBALT);
    public static final IPowerTier PT5 = core(5, 3, true, 12_000_000L, VoltageTier.MV_20KV, TITAN_TUNGSTEN);
    public static final IPowerTier PT6 = core(6, 3, false, 60_000_000L, VoltageTier.HV_110KV, TITAN_TUNGSTEN);
    public static final IPowerTier PT7 = core(7, 4, false, 250_000_000L, VoltageTier.EHV_380KV, OSMIRIDIUM);
    public static final IPowerTier PT8 = core(8, 4, true, 1_000_000_000L, VoltageTier.EHV_380KV, OSMIRIDIUM);

    private PowerTiers() {
    }

    private static IPowerTier core(int level, int tech, boolean heavy, long watts, VoltageTier v, int rgb) {
        IPowerTier t = new PowerTier(level, "PT" + level, tech, heavy, watts, v, rgb);
        TIERS.put(level, t);
        return t;
    }

    /** Registers an add-on tier (PT9+). Levels must be unique. */
    public static synchronized IPowerTier register(IPowerTier tier) {
        if (tier.tierLevel() <= 8) {
            throw new IllegalArgumentException("PT1..PT8 are reserved by the core");
        }
        if (TIERS.putIfAbsent(tier.tierLevel(), tier) != null) {
            throw new IllegalArgumentException("Power tier already registered: " + tier.code());
        }
        return tier;
    }

    public static synchronized Optional<IPowerTier> byLevel(int level) {
        return Optional.ofNullable(TIERS.get(level));
    }

    public static synchronized Optional<IPowerTier> byCode(String code) {
        return TIERS.values().stream().filter(t -> t.code().equals(code)).findFirst();
    }

    public static synchronized List<IPowerTier> values() {
        return Collections.unmodifiableList(new ArrayList<>(TIERS.values()));
    }
}
