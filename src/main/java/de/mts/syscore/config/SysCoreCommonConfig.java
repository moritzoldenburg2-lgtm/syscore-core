package de.mts.syscore.config;

import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.mineral.CompoundMineral;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Server / Common configuration ({@code syscore-common.toml}) controlling per-ore &amp; rubber-tree Worldgen toggles,
 * machine/generator balance multipliers, FE &lt;-&gt; 230V AC Inverter settings, active Hazard effects,
 * and first-join manual delivery.
 */
public final class SysCoreCommonConfig {

    public static final String RUBBER_TREE_FEATURE_KEY = "rubber_tree";

    public static final ModConfigSpec SPEC;
    public static final Map<String, ModConfigSpec.BooleanValue> WORLDGEN_TOGGLES;

    // [balance]
    public static final ModConfigSpec.DoubleValue MACHINE_ENERGY_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue MACHINE_TIME_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue GENERATOR_POWER_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue REQUIRE_ARC_FURNACE_FOR_REFRACTORIES;

    // [features]
    public static final ModConfigSpec.BooleanValue ENABLE_FE_INVERTER;
    public static final ModConfigSpec.IntValue FE_PER_WATT_TICK;
    public static final ModConfigSpec.IntValue INVERTER_CONVERSION_LOSS_PERCENT;
    public static final ModConfigSpec.BooleanValue ENABLE_HAZARD_EFFECTS;
    public static final ModConfigSpec.BooleanValue GIVE_MANUAL_ON_FIRST_JOIN;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        // 1. [worldgen] - Per-ore / deposit & rubber_tree toggles
        b.comment("Per-ore, mineral deposit, and rubber tree world generation toggles for Modpack integration.")
                .push("worldgen");
        Map<String, ModConfigSpec.BooleanValue> toggles = new LinkedHashMap<>();
        for (OreMaterial ore : OreMaterial.values()) {
            toggles.put(ore.oreId(), b.comment("Enable world generation for native " + ore.oreId() + " ore veins.")
                    .define(ore.oreId(), true));
        }
        for (CompoundMineral min : CompoundMineral.values()) {
            toggles.put(min.mineralId(), b.comment("Enable world generation for " + min.mineralId() + " deposits.")
                    .define(min.mineralId(), true));
        }
        toggles.put(RUBBER_TREE_FEATURE_KEY, b.comment("Enable world generation for Rubber Trees in forest, jungle, and swamp biomes.")
                .define(RUBBER_TREE_FEATURE_KEY, true));
        WORLDGEN_TOGGLES = Collections.unmodifiableMap(toggles);
        b.pop();

        // 2. [balance] - Energy, processing duration, generator output & progression gates
        b.comment("Global machine energy, processing speed, and generator output multipliers.")
                .push("balance");
        MACHINE_ENERGY_MULTIPLIER = b.comment("Multiplier applied to machine processing energy consumption (0.1 .. 10.0).")
                .defineInRange("machineEnergyMultiplier", 1.0, 0.1, 10.0);
        MACHINE_TIME_MULTIPLIER = b.comment("Multiplier applied to machine processing duration in ticks (0.1 .. 10.0).")
                .defineInRange("machineTimeMultiplier", 1.0, 0.1, 10.0);
        GENERATOR_POWER_MULTIPLIER = b.comment("Multiplier applied to Coal Alternator 230V AC rated current and power output (0.25 .. 5.0).")
                .defineInRange("generatorPowerMultiplier", 1.0, 0.25, 5.0);
        REQUIRE_ARC_FURNACE_FOR_REFRACTORIES = b.comment("Require Arc Smelter / Induction Smelter instead of Blast Furnace for refractory metals.")
                .define("requireArcFurnaceForRefractories", true);
        b.pop();

        // 3. [features] - FE Inverter, Hazards & First-Join Manual
        b.comment("Feature flags and cross-mod FE <-> 230V AC conversion parameters.")
                .push("features");
        ENABLE_FE_INVERTER = b.comment("Enable the Bidirectional FE <-> 230V AC Inverter block and crafting recipe.")
                .define("enableFeInverter", true);
        FE_PER_WATT_TICK = b.comment("Conversion ratio in Forge Energy (FE) per Watt-tick (1 .. 100).")
                .defineInRange("fePerWattTick", 4, 1, 100);
        INVERTER_CONVERSION_LOSS_PERCENT = b.comment("Fixed energy loss percentage when converting between FE and 230V AC (0 .. 50).")
                .defineInRange("inverterConversionLossPercent", 15, 0, 50);
        ENABLE_HAZARD_EFFECTS = b.comment("Enable active survival hazard effects (water-reactive, radioactive, corrosive, cryogenic).")
                .define("enableHazardEffects", true);
        GIVE_MANUAL_ON_FIRST_JOIN = b.comment("Automatically give new players a SysCore Technical Manual on first world join.")
                .define("giveManualOnFirstJoin", true);
        b.pop();

        SPEC = b.build();
    }

    private SysCoreCommonConfig() {
    }

    public static <T> T getSafe(Supplier<T> configVal, T fallback) {
        if (!SPEC.isLoaded()) {
            return fallback;
        }
        try {
            return configVal.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static boolean isWorldgenEnabled(String featureKey) {
        if (featureKey == null || featureKey.isBlank()) {
            return true;
        }
        String norm = featureKey.trim().toLowerCase(Locale.ROOT);
        ModConfigSpec.BooleanValue val = WORLDGEN_TOGGLES.get(norm);
        return val == null || getSafe(val, true);
    }

    public static double machineEnergyMultiplier() {
        return getSafe(MACHINE_ENERGY_MULTIPLIER, 1.0);
    }

    public static double machineTimeMultiplier() {
        return getSafe(MACHINE_TIME_MULTIPLIER, 1.0);
    }

    public static double generatorPowerMultiplier() {
        return getSafe(GENERATOR_POWER_MULTIPLIER, 1.0);
    }

    public static boolean requireArcFurnaceForRefractories() {
        return getSafe(REQUIRE_ARC_FURNACE_FOR_REFRACTORIES, true);
    }

    public static boolean enableFeInverter() {
        return getSafe(ENABLE_FE_INVERTER, true);
    }

    public static int fePerWattTick() {
        return getSafe(FE_PER_WATT_TICK, 4);
    }

    public static int inverterConversionLossPercent() {
        return getSafe(INVERTER_CONVERSION_LOSS_PERCENT, 15);
    }

    public static boolean enableHazardEffects() {
        return getSafe(ENABLE_HAZARD_EFFECTS, true);
    }

    public static boolean giveManualOnFirstJoin() {
        return getSafe(GIVE_MANUAL_ON_FIRST_JOIN, true);
    }
}
