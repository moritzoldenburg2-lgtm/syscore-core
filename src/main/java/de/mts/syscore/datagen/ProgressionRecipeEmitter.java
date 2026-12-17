package de.mts.syscore.datagen;

import com.google.gson.JsonObject;
import de.mts.syscore.registry.alloy.IndustrialAlloy;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import de.mts.syscore.registry.element.SmeltingTier;
import de.mts.syscore.registry.progression.MechanicalPartRegistry;
import de.mts.syscore.registry.tool.SysCoreShears;
import de.mts.syscore.registry.tool.SysCoreToolKind;
import de.mts.syscore.registry.tool.SysCoreToolTier;
import net.minecraft.data.CachedOutput;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Emits all Hardcore / GregTech Progression Overhaul &amp; Diabolical Tier-1 Addendum recipes
 * (T0 Hand Tools &amp; Lossy Microcrafting, Rubber &amp; Polymer Chain, 7 Industrial Alloys,
 * Mechanical Intermediates, 4-Gearbox Line, 24 Tiered Sub-Components, Electronics &amp; Circuits,
 * 4-Group Machine Modules, and Re-Gated T0..T4 Core Blocks &amp; Tools).
 */
final class ProgressionRecipeEmitter {

    interface RecipeSink {
        CompletableFuture<?> shaped(CachedOutput cache, String name, List<String> pattern, Map<String, String> keys, String resultId, int count);
        default CompletableFuture<?> shapedConditional(
                CachedOutput cache, String name, List<String> pattern, Map<String, String> keys,
                String resultId, int count, String conditionType
        ) {
            return shaped(cache, name, pattern, keys, resultId, count);
        }
        CompletableFuture<?> shapeless(CachedOutput cache, String name, List<String> ingredients, String resultId, int count);
        CompletableFuture<?> cooking(CachedOutput cache, String name, String type, String ingredient, String resultId, float xp, int ticks);
        CompletableFuture<?> machine(
                CachedOutput cache, String relPath, String machine,
                List<JsonObject> itemIn, List<JsonObject> fluidIn,
                List<JsonObject> itemOut, List<JsonObject> fluidOut,
                int energyFe, int ticks
        );
        JsonObject entry(String idOrTag, int amount);
    }

    private ProgressionRecipeEmitter() {
    }

    static void emitAll(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        emitRubberAndPolymerChain(cache, out, s);
        emitVanillaDustsAndProcessCompounds(cache, out, s);
        emitIndustrialAlloys(cache, out, s);
        emitT0HandToolsAndLossyMetalforming(cache, out, s);
        emitMechanicalPartsAndGearboxes(cache, out, s);
        emitTieredSubComponents(cache, out, s);
        emitBoardsElectronicsAndCircuits(cache, out, s);
        emitFourGroupModulesAndCores(cache, out, s);
        emitRegatedBlocksUtilitiesAndTools(cache, out, s);
    }

    // =========================================================================
    // 1. Rubber Tree, Wood Extractor, Vulcanization, Polymers & Cable Insulation
    // =========================================================================
    private static void emitRubberAndPolymerChain(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        out.add(s.shapeless(cache, "rubber_planks_from_logs", List.of("#syscore:rubber_logs"), "syscore:rubber_planks", 4));
        out.add(s.shaped(cache, "rubber_wood_from_logs", List.of("LL", "LL"), Map.of("L", "syscore:rubber_log"), "syscore:rubber_wood", 3));
        out.add(s.shaped(cache, "treetap", List.of(" P ", "PPP", "PN "),
                Map.of("P", "#minecraft:planks", "N", "#c:nuggets/iron"), "syscore:treetap", 1));

        // Wood Extractor recipes (species-scaled latex yield)
        out.add(s.machine(cache, "wood_extractor/rubber_log_latex", "wood_extractor",
                List.of(s.entry("syscore:rubber_log", 1)), List.of(),
                List.of(s.entry("syscore:rubber_droplet", 1), s.entry("syscore:wood_pulp", 2)),
                List.of(s.entry("syscore:raw_latex", 250)), 1600, 100));
        out.add(s.machine(cache, "wood_extractor/rubber_resin_log_latex", "wood_extractor",
                List.of(s.entry("syscore:rubber_resin_log", 1)), List.of(),
                List.of(s.entry("syscore:rubber_droplet", 2), s.entry("syscore:wood_pulp", 2)),
                List.of(s.entry("syscore:raw_latex", 350)), 1600, 100));
        out.add(s.machine(cache, "wood_extractor/jungle_log_latex", "wood_extractor",
                List.of(s.entry("minecraft:jungle_log", 1)), List.of(),
                List.of(s.entry("syscore:wood_pulp", 2)),
                List.of(s.entry("syscore:raw_latex", 100)), 1600, 100));

        for (String conifer : List.of("spruce_log", "dark_oak_log")) {
            out.add(s.machine(cache, "wood_extractor/" + conifer + "_latex", "wood_extractor",
                    List.of(s.entry("minecraft:" + conifer, 1)), List.of(),
                    List.of(s.entry("syscore:wood_pulp", 2)),
                    List.of(s.entry("syscore:raw_latex", 60)), 1600, 100));
        }
        for (String stdLog : List.of("oak_log", "birch_log", "acacia_log", "cherry_log", "mangrove_log")) {
            out.add(s.machine(cache, "wood_extractor/" + stdLog + "_latex", "wood_extractor",
                    List.of(s.entry("minecraft:" + stdLog, 1)), List.of(),
                    List.of(s.entry("syscore:wood_pulp", 2)),
                    List.of(s.entry("syscore:raw_latex", 25)), 1600, 100));
        }
        out.add(s.machine(cache, "wood_extractor/rubber_droplet_latex", "wood_extractor",
                List.of(s.entry("syscore:rubber_droplet", 1)), List.of(),
                List.of(s.entry("syscore:raw_rubber_dust", 1)),
                List.of(s.entry("syscore:raw_latex", 150)), 800, 40));

        // T0 Bootstrap vulcanization (lossy, unpowered)
        out.add(s.cooking(cache, "smelt_rubber_droplet", "minecraft:smelting",
                "syscore:rubber_droplet", "syscore:raw_rubber_dust", 0.2f, 200));
        out.add(s.shapeless(cache, "unvulcanized_rubber_mix",
                List.of("syscore:raw_rubber_dust", "syscore:raw_rubber_dust", "syscore:raw_rubber_dust", "#c:dusts/sulfur"),
                "syscore:unvulcanized_rubber_mix", 1));
        out.add(s.cooking(cache, "smelt_unvulcanized_rubber_mix", "minecraft:smelting",
                "syscore:unvulcanized_rubber_mix", "syscore:rubber_bar", 0.3f, 200));

        out.add(s.shapeless(cache, "hand/rubber_sheet",
                List.of("syscore:rubber_bar", "syscore:rubber_bar", "#c:tools/hammers"),
                "syscore:rubber_sheet", 1));
        out.add(s.shapeless(cache, "hand/rubber_ring",
                List.of("syscore:rubber_sheet", "#c:tools/wire_cutters"),
                "syscore:rubber_ring", 1));
        out.add(s.shapeless(cache, "hand/rubber_hose",
                List.of("syscore:rubber_sheet", "syscore:rubber_sheet", "#c:tools/files"),
                "syscore:rubber_hose", 1));

        // Fix 3: T1A Plate Bender Rubber Relief (1:1 sheet, 1:2 rings, 1:1 hose)
        out.add(s.machine(cache, "plate_bender/rubber_sheet_from_bar", "plate_bender",
                List.of(s.entry("syscore:rubber_bar", 1)), List.of(),
                List.of(s.entry("syscore:rubber_sheet", 1)), List.of(), 800, 40));
        out.add(s.machine(cache, "plate_bender/rubber_ring_from_sheet", "plate_bender",
                List.of(s.entry("syscore:rubber_sheet", 1)), List.of(),
                List.of(s.entry("syscore:rubber_ring", 2)), List.of(), 600, 30));
        out.add(s.machine(cache, "extruder/rubber_hose_from_bar", "extruder",
                List.of(s.entry("syscore:rubber_bar", 1)), List.of(),
                List.of(s.entry("syscore:rubber_hose", 1)), List.of(), 1000, 50));

        // Industrial High-Yield Latex, Vulcanization, Silicone Rubber & PTFE Chain
        out.add(s.machine(cache, "evaporator/raw_latex_coagulation", "evaporator",
                List.of(), List.of(s.entry("#c:fluids/raw_latex", 500), s.entry("#c:fluids/water", 250)),
                List.of(s.entry("syscore:raw_rubber_dust", 2)), List.of(), 1200, 60));
        out.add(s.machine(cache, "chemical_reactor/vulcanized_rubber", "chemical_reactor",
                List.of(s.entry("syscore:raw_rubber_dust", 3), s.entry("#c:dusts/sulfur", 1)), List.of(),
                List.of(), List.of(s.entry("syscore:molten_vulcanized_rubber", 576)), 3200, 100));

        out.add(s.machine(cache, "fluid_caster/cast_rubber_bar", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 144)),
                List.of(s.entry("syscore:rubber_bar", 1)), List.of(), 800, 40));
        out.add(s.machine(cache, "fluid_caster/cast_rubber_sheet", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 144)),
                List.of(s.entry("syscore:rubber_sheet", 1)), List.of(), 800, 40));
        out.add(s.machine(cache, "fluid_caster/cast_rubber_ring", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 72)),
                List.of(s.entry("syscore:rubber_ring", 2)), List.of(), 800, 40));
        out.add(s.machine(cache, "fluid_caster/cast_rubber_hose", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 144)),
                List.of(s.entry("syscore:rubber_hose", 2)), List.of(), 800, 40));

        out.add(s.machine(cache, "chemical_reactor/silicone_rubber", "chemical_reactor",
                List.of(s.entry("#c:dusts/silicon", 2)),
                List.of(s.entry("#c:fluids/raw_latex", 500), s.entry("#c:gases/chlorine", 250)),
                List.of(), List.of(s.entry("syscore:molten_silicone_rubber", 576)), 6400, 160));
        out.add(s.machine(cache, "fluid_caster/cast_silicone_sheet", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_silicone_rubber", 144)),
                List.of(s.entry("syscore:silicone_sheet", 1)), List.of(), 800, 40));
        out.add(s.machine(cache, "fluid_caster/cast_silicone_ring", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:silicone_ring", 2)), List.of(), 800, 40));

        out.add(s.machine(cache, "chemical_reactor/ptfe_polymerization", "chemical_reactor",
                List.of(s.entry("#c:dusts/carbon", 2)),
                List.of(s.entry("#c:gases/fluorine", 500), s.entry("#c:fluids/sulfuric_acid", 250)),
                List.of(), List.of(s.entry("syscore:molten_ptfe", 576)), 12000, 200));
        out.add(s.machine(cache, "fluid_caster/cast_ptfe_sheet", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_ptfe", 144)),
                List.of(s.entry("syscore:ptfe_sheet", 1)), List.of(), 1000, 50));
        out.add(s.machine(cache, "fluid_caster/cast_ptfe_ring", "fluid_caster",
                List.of(), List.of(s.entry("#c:fluids/molten_ptfe", 72)),
                List.of(s.entry("syscore:ptfe_ring", 2)), List.of(), 1000, 50));

        // Cable Insulation (Hand T0/T1B bootstrap + Machine Fluid Bottler / Assembler)
        for (String earlyCableMat : List.of("copper", "tin", "silver")) {
            out.add(s.shapeless(cache, "hand/insulated_" + earlyCableMat + "_cable",
                    List.of("#c:wires/" + earlyCableMat, "syscore:rubber_sheet"),
                    "syscore:insulated_" + earlyCableMat + "_cable", 1));
        }
        for (String lvMvMat : List.of("copper", "tin", "silver", "gold")) {
            out.add(s.machine(cache, "fluid_bottler/insulated_" + lvMvMat + "_cable", "fluid_bottler",
                    List.of(s.entry("#c:wires/" + lvMvMat, 1)),
                    List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 72)),
                    List.of(s.entry("syscore:insulated_" + lvMvMat + "_cable", 1)), List.of(), 800, 40));
            out.add(s.machine(cache, "assembler/insulated_" + lvMvMat + "_cable", "assembler",
                    List.of(s.entry("#c:wires/" + lvMvMat, 1)),
                    List.of(s.entry("#c:fluids/molten_vulcanized_rubber", 72)),
                    List.of(s.entry("syscore:insulated_" + lvMvMat + "_cable", 1)), List.of(), 800, 40));
        }
        out.add(s.machine(cache, "fluid_bottler/insulated_aluminum_cable", "fluid_bottler",
                List.of(s.entry("#c:wires/aluminum", 1)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:insulated_aluminum_cable", 1)), List.of(), 1600, 60));
        out.add(s.machine(cache, "assembler/insulated_aluminum_cable", "assembler",
                List.of(s.entry("#c:wires/aluminum", 1)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:insulated_aluminum_cable", 1)), List.of(), 1600, 60));
        out.add(s.machine(cache, "assembler/insulated_niobium_cable", "assembler",
                List.of(s.entry("#c:wires/niobium", 1)),
                List.of(s.entry("#c:fluids/molten_ptfe", 144), s.entry("#c:fluids/liquid_helium", 100)),
                List.of(s.entry("syscore:insulated_niobium_cable", 1)), List.of(), 4800, 120));
    }

    // =========================================================================
    // 2. Crushed Vanilla Dusts & Process Compounds (Diabolical Addendum §1.2-1.3)
    // =========================================================================
    private static void emitVanillaDustsAndProcessCompounds(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        out.add(s.shapeless(cache, "mortar/lapis_dust", List.of("#c:gems/lapis", "#c:tools/mortars"), "syscore:lapis_dust", 1));
        out.add(s.shapeless(cache, "mortar/quartz_dust", List.of("#c:gems/quartz", "#c:tools/mortars"), "syscore:quartz_dust", 1));

        out.add(s.machine(cache, "pulverizer/lapis_to_dust", "pulverizer",
                List.of(s.entry("#c:gems/lapis", 1)), List.of(),
                List.of(s.entry("syscore:lapis_dust", 2)), List.of(), 1000, 50));
        out.add(s.machine(cache, "pulverizer/quartz_to_dust", "pulverizer",
                List.of(s.entry("#c:gems/quartz", 1)), List.of(),
                List.of(s.entry("syscore:quartz_dust", 2)), List.of(), 1200, 60));
        out.add(s.machine(cache, "pulverizer/ender_pearl_to_dust", "pulverizer",
                List.of(s.entry("minecraft:ender_pearl", 1)), List.of(),
                List.of(s.entry("syscore:ender_dust", 2)), List.of(), 1600, 80));
        out.add(s.machine(cache, "pulverizer/obsidian_to_dust", "pulverizer",
                List.of(s.entry("minecraft:obsidian", 1)), List.of(),
                List.of(s.entry("syscore:obsidian_dust", 2)), List.of(), 2400, 120));

        // Industrial Grease (Routes A, B, C)
        out.add(s.shapeless(cache, "industrial_grease_slime",
                List.of("syscore:rubber_droplet", "syscore:rubber_droplet", "minecraft:slime_ball"),
                "syscore:industrial_grease", 4));
        out.add(s.shapeless(cache, "industrial_grease_charcoal",
                List.of("syscore:rubber_droplet", "syscore:rubber_droplet", "minecraft:charcoal", "minecraft:clay_ball"),
                "syscore:industrial_grease", 2));
        out.add(s.machine(cache, "chemical_mixer/industrial_grease", "chemical_mixer",
                List.of(s.entry("#c:dusts/sulfur", 1)),
                List.of(s.entry("#c:fluids/raw_latex", 250), s.entry("#c:fluids/water", 250)),
                List.of(s.entry("syscore:industrial_grease", 8)), List.of(), 1200, 60));

        // Dielectric Compound (T1A clay fallback + T1B quartz boost)
        out.add(s.shapeless(cache, "dielectric_compound_clay",
                List.of("#c:dusts/lapis", "#c:dusts/lapis", "minecraft:clay_ball"),
                "syscore:dielectric_compound", 1));
        out.add(s.shapeless(cache, "dielectric_compound_quartz",
                List.of("#c:dusts/lapis", "#c:dusts/lapis", "#c:dusts/quartz"),
                "syscore:dielectric_compound", 3));

        // Glowstone Solder Paste (T1B)
        out.add(s.shapeless(cache, "glowstone_solder_paste_hand",
                List.of("minecraft:glowstone_dust", "minecraft:glowstone_dust",
                        "#c:dusts/tin", "#c:dusts/lead", "syscore:raw_rubber_dust"),
                "syscore:glowstone_solder_paste", 2));
        out.add(s.machine(cache, "chemical_mixer/glowstone_solder_paste", "chemical_mixer",
                List.of(s.entry("minecraft:glowstone_dust", 2), s.entry("syscore:raw_rubber_dust", 1)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 144)),
                List.of(s.entry("syscore:glowstone_solder_paste", 6)), List.of(), 1600, 60));

        // Refractory Brick (T1B)
        out.add(s.shapeless(cache, "raw_refractory_mix",
                List.of("minecraft:clay_ball", "minecraft:clay_ball",
                        "#c:dusts/carbon", "minecraft:blaze_powder", "#c:dusts/quartz"),
                "syscore:raw_refractory_mix", 2));
        out.add(s.cooking(cache, "blast_refractory_brick", "minecraft:blasting",
                "syscore:raw_refractory_mix", "syscore:refractory_brick", 0.5f, 300));
        out.add(s.machine(cache, "electric_furnace/refractory_brick", "electric_furnace",
                List.of(s.entry("syscore:raw_refractory_mix", 1)), List.of(),
                List.of(s.entry("syscore:refractory_brick", 1)), List.of(), 1800, 100));

        // Ender Sync Core (T2)
        out.add(s.machine(cache, "assembler/ender_sync_core", "assembler",
                List.of(s.entry("#c:dusts/ender_pearl", 2), s.entry("syscore:quartz_oscillator", 1), s.entry("#c:foils/silver", 2)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 72)),
                List.of(s.entry("syscore:ender_sync_core", 1)), List.of(), 4800, 140));
    }

    // =========================================================================
    // 3. The 7 Industrial Alloys (Synthesis + 19 Standard Form Processing Rules)
    // =========================================================================
    private static void emitIndustrialAlloys(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        // Bronze
        out.add(s.shapeless(cache, "alloy/bronze_dust_mix",
                List.of("#c:dusts/copper", "#c:dusts/copper", "#c:dusts/copper", "#c:dusts/tin"),
                "syscore:bronze_dust", 4));
        out.add(s.machine(cache, "induction_smelter/alloy_bronze", "induction_smelter",
                List.of(s.entry("#c:ingots/copper", 3), s.entry("#c:ingots/tin", 1)), List.of(),
                List.of(), List.of(s.entry("syscore:molten_bronze", FluidUnits.INGOT_MB * 4)), 2400, 80));

        // Brass
        out.add(s.shapeless(cache, "alloy/brass_dust_mix",
                List.of("#c:dusts/copper", "#c:dusts/copper", "#c:dusts/copper", "#c:dusts/zinc"),
                "syscore:brass_dust", 4));
        out.add(s.machine(cache, "induction_smelter/alloy_brass", "induction_smelter",
                List.of(s.entry("#c:ingots/copper", 3), s.entry("#c:ingots/zinc", 1)), List.of(),
                List.of(), List.of(s.entry("syscore:molten_brass", FluidUnits.INGOT_MB * 4)), 2400, 80));

        // Steel (T0/T1A slow 400t Blasting fallback + T1B high-efficiency Oxygen Steelmaking in Arc Furnace)
        out.add(s.shapeless(cache, "alloy/steel_dust_fallback",
                List.of("#c:dusts/iron", "#c:dusts/carbon", "#c:dusts/carbon"),
                "syscore:steel_dust", 1));
        out.add(s.cooking(cache, "blast_steel_dust", "minecraft:blasting",
                "#c:dusts/steel", "syscore:steel_ingot", 0.8f, 400));
        out.add(s.machine(cache, "arc_furnace/oxygen_steelmaking", "arc_furnace",
                List.of(s.entry("#c:ingots/iron", 2), s.entry("#c:dusts/carbon", 1)),
                List.of(s.entry("#c:gases/oxygen", 250)),
                List.of(), List.of(s.entry("syscore:molten_steel", FluidUnits.INGOT_MB * 2)), 3200, 100));

        // Soldering Alloy (Antimony & Bismuth routes)
        out.add(s.shapeless(cache, "alloy/soldering_alloy_dust_antimony",
                List.of("#c:dusts/tin", "#c:dusts/tin", "#c:dusts/tin", "#c:dusts/lead", "#c:dusts/antimony"),
                "syscore:soldering_alloy_dust", 5));
        out.add(s.shapeless(cache, "alloy/soldering_alloy_dust_bismuth",
                List.of("#c:dusts/tin", "#c:dusts/tin", "#c:dusts/tin", "#c:dusts/lead", "#c:dusts/bismuth"),
                "syscore:soldering_alloy_dust", 5));

        // Red Alloy
        out.add(s.shapeless(cache, "alloy/red_alloy_dust_mix",
                List.of("#c:dusts/copper", "minecraft:redstone", "minecraft:redstone", "minecraft:redstone", "minecraft:redstone"),
                "syscore:red_alloy_dust", 1));

        // Cupronickel & Osmiridium
        out.add(s.machine(cache, "induction_smelter/alloy_cupronickel", "induction_smelter",
                List.of(s.entry("#c:dusts/copper", 1), s.entry("#c:dusts/nickel", 1)), List.of(),
                List.of(), List.of(s.entry("syscore:molten_cupronickel", FluidUnits.INGOT_MB * 2)), 3200, 100));
        out.add(s.machine(cache, "arc_furnace/alloy_osmiridium", "arc_furnace",
                List.of(s.entry("#c:dusts/osmium", 3), s.entry("#c:dusts/iridium", 1)),
                List.of(s.entry("#c:gases/argon", 250)),
                List.of(), List.of(s.entry("syscore:molten_osmiridium", FluidUnits.INGOT_MB * 4)), 12000, 200));

        // Standard Form Processing Matrix across all 7 IndustrialAlloys
        for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
            String aid = alloy.id();
            String ingotId = alloy.resolveItemId(ElementForm.INGOT);
            String dustId = alloy.resolveItemId(ElementForm.DUST);
            String moltenId = alloy.resolveFluidId();
            String ingotTag = "#c:ingots/" + aid;
            String dustTag = "#c:dusts/" + aid;
            String moltenTag = "#c:fluids/molten_" + aid;

            if (alloy.has(ElementForm.NUGGET)) {
                String nugId = alloy.resolveItemId(ElementForm.NUGGET);
                out.add(s.shaped(cache, aid + "_ingot_from_nuggets", List.of("###", "###", "###"), Map.of("#", "#c:nuggets/" + aid), ingotId, 1));
                out.add(s.shapeless(cache, aid + "_nuggets_from_ingot", List.of(ingotTag), nugId, 9));
            }
            if (alloy.has(ElementForm.STORAGE_BLOCK)) {
                String blkId = alloy.resolveItemId(ElementForm.STORAGE_BLOCK);
                out.add(s.shaped(cache, aid + "_block_from_ingots", List.of("###", "###", "###"), Map.of("#", ingotTag), blkId, 1));
                out.add(s.shapeless(cache, aid + "_ingots_from_block", List.of("#c:storage_blocks/" + aid), ingotId, 9));
            }
            if (alloy.smeltingTier() == SmeltingTier.FURNACE) {
                out.add(s.cooking(cache, "smelt_" + aid + "_dust", "minecraft:smelting", dustTag, ingotId, 0.6f, 200));
                out.add(s.cooking(cache, "blast_" + aid + "_dust", "minecraft:blasting", dustTag, ingotId, 0.6f, 100));
            }
            out.add(s.machine(cache, "pulverizer/" + aid + "_ingot_to_dust", "pulverizer",
                    List.of(s.entry(ingotTag, 1)), List.of(), List.of(s.entry(dustId, 1)), List.of(), 1200, 60));

            String smelter = alloy.smeltingTier() == SmeltingTier.ARC_FURNACE ? "arc_furnace" : "induction_smelter";
            int meltFe = Math.max(1600, alloy.meltingPointK() * 2);
            out.add(s.machine(cache, smelter + "/melt_" + aid + "_ingot", smelter,
                    List.of(s.entry(ingotTag, 1)), List.of(),
                    List.of(), List.of(s.entry(moltenId, FluidUnits.INGOT_MB)), meltFe, 80));
            out.add(s.machine(cache, smelter + "/melt_" + aid + "_dust", smelter,
                    List.of(s.entry(dustTag, 1)), List.of(),
                    List.of(), List.of(s.entry(moltenId, FluidUnits.INGOT_MB)), meltFe, 80));

            out.add(s.machine(cache, "fluid_caster/cast_" + aid + "_ingot", "fluid_caster",
                    List.of(), List.of(s.entry(moltenTag, FluidUnits.INGOT_MB)),
                    List.of(s.entry(ingotId, 1)), List.of(), 800, 40));

            if (alloy.has(ElementForm.PLATE)) {
                String plateId = alloy.resolveItemId(ElementForm.PLATE);
                String plateTag = "#c:plates/" + aid;
                out.add(s.machine(cache, "rolling_mill/" + aid + "_plate", "rolling_mill",
                        List.of(s.entry(ingotTag, 1)), List.of(),
                        List.of(s.entry(plateId, 1)), List.of(), 1600, 80));
                out.add(s.machine(cache, "fluid_caster/cast_" + aid + "_plate", "fluid_caster",
                        List.of(), List.of(s.entry(moltenTag, FluidUnits.INGOT_MB)),
                        List.of(s.entry(plateId, 1)), List.of(), 800, 40));
                if (alloy.has(ElementForm.FOIL)) {
                    out.add(s.machine(cache, "rolling_mill/" + aid + "_foil", "rolling_mill",
                            List.of(s.entry(plateTag, 1)), List.of(),
                            List.of(s.entry(alloy.resolveItemId(ElementForm.FOIL), 4)), List.of(), 1200, 60));
                }
            }
            if (alloy.has(ElementForm.ROD)) {
                String rodId = alloy.resolveItemId(ElementForm.ROD);
                String rodTag = "#c:rods/" + aid;
                out.add(s.machine(cache, "metal_former/" + aid + "_rod", "metal_former",
                        List.of(s.entry(ingotTag, 1)), List.of(),
                        List.of(s.entry(rodId, 2)), List.of(), 1400, 70));
                out.add(s.machine(cache, "fluid_caster/cast_" + aid + "_rod", "fluid_caster",
                        List.of(), List.of(s.entry(moltenTag, FluidUnits.INGOT_MB / 2)),
                        List.of(s.entry(rodId, 1)), List.of(), 800, 40));
                if (alloy.has(ElementForm.BOLT)) {
                    out.add(s.machine(cache, "metal_former/" + aid + "_bolt", "metal_former",
                            List.of(s.entry(rodTag, 1)), List.of(),
                            List.of(s.entry(alloy.resolveItemId(ElementForm.BOLT), 4)), List.of(), 1000, 50));
                }
                if (alloy.has(ElementForm.SPRING)) {
                    out.add(s.machine(cache, "metal_former/" + aid + "_spring", "metal_former",
                            List.of(s.entry(rodTag, 1)), List.of(),
                            List.of(s.entry(alloy.resolveItemId(ElementForm.SPRING), 1)), List.of(), 1000, 50));
                }
            }
            if (alloy.has(ElementForm.GEAR) && alloy.has(ElementForm.PLATE) && alloy.has(ElementForm.ROD)) {
                String gearId = alloy.resolveItemId(ElementForm.GEAR);
                out.add(s.machine(cache, "assembler/" + aid + "_gear", "assembler",
                        List.of(s.entry("#c:plates/" + aid, 4), s.entry("#c:rods/" + aid, 1)), List.of(),
                        List.of(s.entry(gearId, 1)), List.of(), 2400, 100));
                out.add(s.machine(cache, "fluid_caster/cast_" + aid + "_gear", "fluid_caster",
                        List.of(), List.of(s.entry(moltenTag, FluidUnits.INGOT_MB * 4)),
                        List.of(s.entry(gearId, 1)), List.of(), 800, 40));
            }
            if (alloy.has(ElementForm.WIRE)) {
                String wireId = alloy.resolveItemId(ElementForm.WIRE);
                out.add(s.machine(cache, "wiremill/" + aid + "_wire", "wiremill",
                        List.of(s.entry(ingotTag, 1)), List.of(),
                        List.of(s.entry(wireId, 2)), List.of(), 1600, 80));
                if (alloy.has(ElementForm.COIL)) {
                    out.add(s.machine(cache, "coiler/" + aid + "_coil", "coiler",
                            List.of(s.entry("#c:wires/" + aid, 8), s.entry("#c:rods/iron", 1)), List.of(),
                            List.of(s.entry(alloy.resolveItemId(ElementForm.COIL), 1)), List.of(), 2000, 100));
                }
            }
        }
    }

    // =========================================================================
    // 4. T0 Hand Tools (Iron & Steel) & Lossy T0/T1A Hand Metalforming
    // =========================================================================
    private static void emitT0HandToolsAndLossyMetalforming(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        for (String tier : List.of("iron", "steel")) {
            String ing = "#c:ingots/" + tier;
            String plt = "#c:plates/" + tier;
            String rod = "#c:rods/" + tier;

            out.add(s.shaped(cache, tier + "_forge_hammer", List.of("MMM", "MMM", " S "),
                    Map.of("M", ing, "S", "#c:rods/wooden"), "syscore:" + tier + "_forge_hammer", 1));
            out.add(s.shaped(cache, tier + "_mortar", List.of("  S", "CMC", "CCC"),
                    Map.of("C", "#c:cobblestones", "M", ing, "S", "#c:rods/wooden"), "syscore:" + tier + "_mortar", 1));
            out.add(s.shaped(cache, tier + "_wire_cutter", List.of("P P", " M ", "S S"),
                    Map.of("P", plt, "M", ing, "S", "#c:rods/wooden"), "syscore:" + tier + "_wire_cutter", 1));
            out.add(s.shaped(cache, tier + "_metal_file", List.of("  P", " P ", "S  "),
                    Map.of("P", plt, "S", "#c:rods/wooden"), "syscore:" + tier + "_metal_file", 1));
            out.add(s.shaped(cache, tier + "_screwdriver", List.of("  R", " R ", "S  "),
                    Map.of("R", rod, "S", "#c:rods/wooden"), "syscore:" + tier + "_screwdriver", 1));
            out.add(s.shaped(cache, tier + "_hand_saw", List.of("SSS", "MMP"),
                    Map.of("S", "#c:rods/wooden", "M", plt, "P", ing), "syscore:" + tier + "_hand_saw", 1));
        }

        out.add(s.shaped(cache, "wrench", List.of("I I", " C ", " I "),
                Map.of("I", "#c:ingots/iron", "C", "#c:ingots/copper"), "syscore:wrench", 1));
        out.add(s.shaped(cache, "steel_wrench", List.of("S S", " B ", " S "),
                Map.of("S", "#c:ingots/steel", "B", "#c:ingots/bronze"), "syscore:steel_wrench", 1));

        // Mortar: T0 Dusts (1:1 lossy, strictly prevents T0 alloy deadlocks)
        Map<String, String> mortarTargets = new LinkedHashMap<>();
        mortarTargets.put("#c:ingots/iron", "syscore:iron_dust");
        mortarTargets.put("#c:ingots/copper", "syscore:copper_dust");
        mortarTargets.put("#c:ingots/gold", "syscore:gold_dust");
        mortarTargets.put("#c:ingots/tin", "syscore:tin_dust");
        mortarTargets.put("#c:ingots/zinc", "syscore:zinc_dust");
        mortarTargets.put("#c:ingots/lead", "syscore:lead_dust");
        mortarTargets.put("#c:ingots/silver", "syscore:silver_dust");
        mortarTargets.put("#c:ingots/antimony", "syscore:antimony_dust");
        mortarTargets.put("#c:ingots/bismuth", "syscore:bismuth_dust");
        mortarTargets.put("#c:gems/graphite", "syscore:graphite_dust");
        mortarTargets.put("#c:gems/sulfur", "syscore:sulfur_dust");
        for (Map.Entry<String, String> e : mortarTargets.entrySet()) {
            String outName = e.getValue().substring("syscore:".length());
            out.add(s.shapeless(cache, "mortar/" + outName, List.of(e.getKey(), "#c:tools/mortars"), e.getValue(), 1));
        }
        out.add(s.shapeless(cache, "mortar/wood_pulp",
                List.of("#minecraft:planks", "#minecraft:planks", "#c:tools/mortars"), "syscore:wood_pulp", 1));

        // Forge Hammer: 2x Ingot -> 1x Plate (only T0/T1 metals!)
        for (String mat : List.of("iron", "copper", "tin", "zinc", "lead", "silver", "gold", "bronze", "brass", "steel", "red_alloy")) {
            out.add(s.shapeless(cache, "hand/" + mat + "_plate",
                    List.of("#c:ingots/" + mat, "#c:ingots/" + mat, "#c:tools/hammers"),
                    "syscore:" + mat + "_plate", 1));
        }
        // Soft-metal Foils (1x Plate + Hammer -> 2x Foil; Rolling Mill gives 4x)
        for (String foilMat : List.of("copper", "tin", "silver", "gold", "red_alloy")) {
            out.add(s.shapeless(cache, "hand/" + foilMat + "_foil",
                    List.of("#c:plates/" + foilMat, "#c:tools/hammers"),
                    "syscore:" + foilMat + "_foil", 2));
        }

        // Wire Cutter: 1x Plate -> 1x Wire (Wiremill gives 2x from 1x Ingot = 4x cheaper!)
        for (String wireMat : List.of("copper", "tin", "lead", "silver", "gold", "brass", "red_alloy")) {
            out.add(s.shapeless(cache, "hand/" + wireMat + "_wire",
                    List.of("#c:plates/" + wireMat, "#c:tools/wire_cutters"),
                    "syscore:" + wireMat + "_wire", 1));
        }
        out.add(s.shapeless(cache, "hand/soldering_alloy_wire",
                List.of("#c:ingots/soldering_alloy", "#c:tools/wire_cutters"),
                "syscore:soldering_alloy_wire", 1));

        // Metal File: 1x Ingot -> 1x Rod (Metal Former gives 2x); 1x Rod -> 2x Bolt (Metal Former gives 4x)
        for (String rodMat : List.of("iron", "copper", "bronze", "brass", "steel")) {
            out.add(s.shapeless(cache, "hand/" + rodMat + "_rod",
                    List.of("#c:ingots/" + rodMat, "#c:tools/files"),
                    "syscore:" + rodMat + "_rod", 1));
        }
        for (String boltMat : List.of("iron", "bronze", "brass", "steel")) {
            out.add(s.shapeless(cache, "hand/" + boltMat + "_bolt",
                    List.of("#c:rods/" + boltMat, "#c:tools/files"),
                    "syscore:" + boltMat + "_bolt", 2));
        }

        // Wrench: 4x Plate + 4x Rod -> 1x Gear (Assembler saves 3x Rods)
        for (String gearMat : List.of("iron", "bronze", "brass", "steel")) {
            out.add(s.shaped(cache, "hand/" + gearMat + "_gear",
                    List.of("PRP", "RWR", "PRP"),
                    Map.of("P", "#c:plates/" + gearMat, "R", "#c:rods/" + gearMat, "W", "#c:tools/wrenches"),
                    "syscore:" + gearMat + "_gear", 1));
        }

        // Hand-wound LV Copper Coil (required for motor_lv & psu_lv before Wiremill)
        out.add(s.shaped(cache, "hand/copper_coil",
                List.of("WWW", "WRW", "WWW"),
                Map.of("W", "#c:wires/copper", "R", "#c:rods/iron"),
                "syscore:copper_coil", 1));
    }

    // =========================================================================
    // 5. Screws, Small Gears, Reinforced Plates, Bearings, Harness & 4 Gearboxes
    // =========================================================================
    private static void emitMechanicalPartsAndGearboxes(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        // Screws (Hand T0 up to steel; Metal Former for all 7)
        List<String> earlyScrews = List.of("iron", "bronze", "brass", "steel");
        for (String mat : MechanicalPartRegistry.SCREW_MATERIALS) {
            if (earlyScrews.contains(mat)) {
                out.add(s.shapeless(cache, "hand/" + mat + "_screw",
                        List.of("#c:bolts/" + mat, "#c:tools/files"),
                        "syscore:" + mat + "_screw", 1));
            }
            out.add(s.machine(cache, "metal_former/" + mat + "_screw", "metal_former",
                    List.of(s.entry("#c:bolts/" + mat, 1)), List.of(),
                    List.of(s.entry("syscore:" + mat + "_screw", 2)), List.of(), 800, 40));
        }

        // Small Gears (Hand T0 with Saw + File up to steel; Assembler for all 6)
        for (String mat : MechanicalPartRegistry.SMALL_GEAR_MATERIALS) {
            if (earlyScrews.contains(mat)) {
                out.add(s.shaped(cache, "hand/" + mat + "_small_gear",
                        List.of("SP", "RF"),
                        Map.of("S", "#c:tools/saws", "P", "#c:plates/" + mat, "R", "#c:rods/" + mat, "F", "#c:tools/files"),
                        "syscore:" + mat + "_small_gear", 1));
            }
            out.add(s.machine(cache, "assembler/" + mat + "_small_gear", "assembler",
                    List.of(s.entry("#c:plates/" + mat, 1), s.entry("#c:rods/" + mat, 1)), List.of(),
                    List.of(s.entry("syscore:" + mat + "_small_gear", 2)), List.of(), 1600, 70));
        }

        // Reinforced Plates (Hand 4x Plate + 4x Screw + 1x Rod for iron/bronze/steel; Plate Bender / Assembler 50% plate savings)
        for (String mat : List.of("iron", "bronze", "steel")) {
            out.add(s.shaped(cache, "hand/reinforced_" + mat + "_plate",
                    List.of("SPS", "PRP", "SHS"),
                    Map.of("S", "#c:screws/" + mat, "P", "#c:plates/" + mat,
                            "R", "#c:rods/" + mat, "H", "#c:tools/hammers"),
                    "syscore:reinforced_" + mat + "_plate", 1));
        }
        for (String mat : List.of("iron", "bronze", "steel", "aluminum", "titanium")) {
            List<JsonObject> reqs = List.of(
                    s.entry("#c:plates/" + mat, 2),
                    s.entry("#c:screws/" + mat, 4),
                    s.entry("#c:rods/" + mat, 1)
            );
            out.add(s.machine(cache, "plate_bender/reinforced_" + mat + "_plate", "plate_bender",
                    reqs, List.of(), List.of(s.entry("syscore:reinforced_" + mat + "_plate", 1)), List.of(), 2800, 120));
            out.add(s.machine(cache, "assembler/reinforced_" + mat + "_plate", "assembler",
                    reqs, List.of(), List.of(s.entry("syscore:reinforced_" + mat + "_plate", 1)), List.of(), 2400, 100));
        }
        // Special EV reinforced_osmiridium_plate (uses tungsten_screw)
        List<JsonObject> osmirReqs = List.of(
                s.entry("#c:plates/osmiridium", 2),
                s.entry("#c:screws/tungsten", 4),
                s.entry("#c:rods/osmiridium", 1)
        );
        out.add(s.machine(cache, "plate_bender/reinforced_osmiridium_plate", "plate_bender",
                osmirReqs, List.of(), List.of(s.entry("syscore:reinforced_osmiridium_plate", 1)), List.of(), 6400, 180));
        out.add(s.machine(cache, "assembler/reinforced_osmiridium_plate", "assembler",
                osmirReqs, List.of(), List.of(s.entry("syscore:reinforced_osmiridium_plate", 1)), List.of(), 5600, 150));

        // Special T1B Gate: reinforced_obsidian_steel_plate
        List<JsonObject> obsReqs = List.of(
                s.entry("syscore:reinforced_steel_plate", 2),
                s.entry("#c:dusts/obsidian", 2),
                s.entry("#c:screws/steel", 4)
        );
        out.add(s.machine(cache, "plate_bender/reinforced_obsidian_steel_plate", "plate_bender",
                obsReqs, List.of(), List.of(s.entry("syscore:reinforced_obsidian_steel_plate", 1)), List.of(), 4800, 160));
        out.add(s.machine(cache, "assembler/reinforced_obsidian_steel_plate", "assembler",
                obsReqs, List.of(), List.of(s.entry("syscore:reinforced_obsidian_steel_plate", 1)), List.of(), 4000, 130));

        // Ball Bearing & LV Cable Harness
        out.add(s.shaped(cache, "ball_bearing",
                List.of("NFN", "BRB", "NGN"),
                Map.of("N", "#c:nuggets/steel", "F", "#c:tools/files",
                        "B", "#c:plates/bronze", "R", "#c:rods/iron", "G", "syscore:industrial_grease"),
                "syscore:ball_bearing", 2));
        out.add(s.machine(cache, "assembler/ball_bearing", "assembler",
                List.of(s.entry("#c:nuggets/steel", 4), s.entry("#c:rods/iron", 1),
                        s.entry("#c:plates/bronze", 2), s.entry("syscore:industrial_grease", 1)), List.of(),
                List.of(s.entry("syscore:ball_bearing", 4)), List.of(), 2000, 80));

        out.add(s.shaped(cache, "cable_harness_lv",
                List.of("CCC", "ROR", "B O"),
                Map.of("C", "syscore:insulated_copper_cable", "R", "#c:wires/red_alloy",
                        "O", "syscore:rubber_ring", "B", "#c:bolts/brass"),
                "syscore:cable_harness_lv", 1));

        // 4 Multi-Gear Gearboxes (strictly combining DISTINCT gears!)
        out.add(s.shaped(cache, "basic_gearbox",
                List.of("PSP", "GRB", "KWK"),
                Map.of("P", "syscore:reinforced_iron_plate", "S", "#c:screws/iron",
                        "G", "#c:gears/iron", "R", "#c:rods/steel", "B", "#c:small_gears/brass",
                        "K", "syscore:ball_bearing", "W", "#c:tools/wrenches"),
                "syscore:basic_gearbox", 1));

        out.add(s.shaped(cache, "precision_gearbox",
                List.of("PGP", "BKZ", "SWS"),
                Map.of("P", "syscore:reinforced_steel_plate", "G", "#c:gears/steel",
                        "B", "#c:gears/bronze", "K", "syscore:ball_bearing", "Z", "#c:small_gears/brass",
                        "S", "#c:screws/steel", "W", "#c:tools/wrenches"),
                "syscore:precision_gearbox", 1));
        out.add(s.machine(cache, "assembler/precision_gearbox", "assembler",
                List.of(s.entry("syscore:reinforced_steel_plate", 2), s.entry("#c:gears/steel", 1),
                        s.entry("#c:gears/bronze", 1), s.entry("#c:small_gears/brass", 1),
                        s.entry("syscore:ball_bearing", 2), s.entry("syscore:industrial_grease", 2)), List.of(),
                List.of(s.entry("syscore:precision_gearbox", 1)), List.of(), 3200, 120));

        out.add(s.machine(cache, "assembler/heavy_gearbox_mv", "assembler",
                List.of(s.entry("syscore:reinforced_aluminum_plate", 2), s.entry("#c:gears/cobalt", 2),
                        s.entry("#c:small_gears/steel", 2), s.entry("#c:gears/aluminum", 2),
                        s.entry("syscore:ball_bearing", 4), s.entry("syscore:industrial_grease", 2)), List.of(),
                List.of(s.entry("syscore:heavy_gearbox_mv", 1)), List.of(), 4800, 160));

        out.add(s.machine(cache, "assembler/planetary_gearbox_hv", "assembler",
                List.of(s.entry("syscore:reinforced_titanium_plate", 2), s.entry("#c:gears/titanium", 2),
                        s.entry("#c:small_gears/cobalt", 2), s.entry("#c:rods/tungsten", 2),
                        s.entry("syscore:ball_bearing", 4), s.entry("syscore:silicone_ring", 2)), List.of(),
                List.of(s.entry("syscore:planetary_gearbox_hv", 1)), List.of(), 8000, 200));
    }

    // =========================================================================
    // 6. 24 Standard Tiered Sub-Components (LV, MV, HV, EV)
    // =========================================================================
    private static void emitTieredSubComponents(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        // Fix 1: machine_frame_lv exact 9-slot recipe (4x steel_plate + 4x bronze_rod + wrench)
        out.add(s.shaped(cache, "machine_frame_lv",
                List.of("PRP", "RWR", "PRP"),
                Map.of("P", "#c:plates/steel", "R", "#c:rods/bronze", "W", "#c:tools/wrenches"),
                "syscore:machine_frame_lv", 1));
        out.add(s.shaped(cache, "machine_frame_mv",
                List.of("PGP", "ROR", "PGP"),
                Map.of("P", "syscore:reinforced_aluminum_plate", "G", "#c:gears/steel",
                        "R", "#c:rods/cobalt", "O", "syscore:rubber_ring"),
                "syscore:machine_frame_mv", 1));
        out.add(s.shaped(cache, "machine_frame_hv",
                List.of("PBP", "ROR", "PBP"),
                Map.of("P", "syscore:reinforced_titanium_plate", "B", "#c:bolts/titanium",
                        "R", "#c:rods/tungsten", "O", "syscore:silicone_ring"),
                "syscore:machine_frame_hv", 1));
        out.add(s.shaped(cache, "machine_frame_ev",
                List.of("PBP", "FOF", "PBP"),
                Map.of("P", "syscore:reinforced_osmiridium_plate", "B", "#c:bolts/tungsten",
                        "F", "syscore:carbon_fiber", "O", "syscore:ptfe_ring"),
                "syscore:machine_frame_ev", 1));

        // Motors (LV..EV)
        out.add(s.shaped(cache, "motor_lv",
                List.of("KC ", "CRC", " BK"),
                Map.of("K", "syscore:insulated_copper_cable", "C", "#c:coils/copper",
                        "R", "#c:rods/iron", "B", "#c:bolts/bronze"),
                "syscore:motor_lv", 1));
        out.add(s.shaped(cache, "motor_mv",
                List.of("KC ", "CRC", " NK"),
                Map.of("K", "syscore:insulated_silver_cable", "C", "#c:coils/silver",
                        "R", "#c:rods/steel", "N", "syscore:neodymium_pellet"),
                "syscore:motor_mv", 1));
        out.add(s.shaped(cache, "motor_hv",
                List.of("KC ", "CRC", " NK"),
                Map.of("K", "syscore:insulated_aluminum_cable", "C", "#c:coils/gold",
                        "R", "#c:rods/titanium", "N", "#c:rods/neodymium"),
                "syscore:motor_hv", 1));
        out.add(s.shaped(cache, "motor_ev",
                List.of("KC ", "CRC", " NK"),
                Map.of("K", "syscore:insulated_niobium_cable", "C", "#c:coils/niobium",
                        "R", "#c:rods/tungsten", "N", "#c:rods/neodymium"),
                "syscore:motor_ev", 1));

        // Pumps (LV..EV)
        out.add(s.shaped(cache, "pump_lv",
                List.of("OPO", "MH ", " P "),
                Map.of("O", "syscore:rubber_ring", "P", "#c:plates/bronze",
                        "M", "syscore:motor_lv", "H", "syscore:rubber_hose"),
                "syscore:pump_lv", 1));
        out.add(s.shaped(cache, "pump_mv",
                List.of("OPO", "MGH", " P "),
                Map.of("O", "syscore:rubber_ring", "P", "#c:plates/steel",
                        "M", "syscore:motor_mv", "G", "#c:gears/brass", "H", "syscore:rubber_hose"),
                "syscore:pump_mv", 1));
        out.add(s.shaped(cache, "pump_hv",
                List.of("OPO", "MR ", " P "),
                Map.of("O", "syscore:silicone_ring", "P", "#c:plates/titanium",
                        "M", "syscore:motor_hv", "R", "#c:rods/aluminum"),
                "syscore:pump_hv", 1));
        out.add(s.shaped(cache, "pump_ev",
                List.of("OPO", "MR ", " P "),
                Map.of("O", "syscore:ptfe_ring", "P", "#c:plates/osmiridium",
                        "M", "syscore:motor_ev", "R", "#c:rods/zirconium"),
                "syscore:pump_ev", 1));

        // Pistons (LV..EV)
        out.add(s.shaped(cache, "piston_lv",
                List.of("PPP", "RMR", " G "),
                Map.of("P", "#c:plates/steel", "R", "#c:rods/steel",
                        "M", "syscore:motor_lv", "G", "#c:gears/iron"),
                "syscore:piston_lv", 1));
        out.add(s.shaped(cache, "piston_mv",
                List.of("PPP", "RMR", " G "),
                Map.of("P", "#c:plates/aluminum", "R", "#c:rods/cobalt",
                        "M", "syscore:motor_mv", "G", "#c:gears/cobalt"),
                "syscore:piston_mv", 1));
        out.add(s.shaped(cache, "piston_hv",
                List.of("PPP", "RMR", " G "),
                Map.of("P", "#c:plates/titanium", "R", "#c:rods/titanium",
                        "M", "syscore:motor_hv", "G", "#c:gears/titanium"),
                "syscore:piston_hv", 1));
        out.add(s.shaped(cache, "piston_ev",
                List.of("PPP", "RMR", " G "),
                Map.of("P", "#c:plates/osmiridium", "R", "#c:rods/tungsten",
                        "M", "syscore:motor_ev", "G", "#c:gears/osmiridium"),
                "syscore:piston_ev", 1));

        // Conveyors (LV..EV)
        out.add(s.shaped(cache, "conveyor_lv",
                List.of("SSS", "MCM", "SSS"),
                Map.of("S", "syscore:rubber_sheet", "M", "syscore:motor_lv", "C", "syscore:insulated_copper_cable"),
                "syscore:conveyor_lv", 1));
        out.add(s.shaped(cache, "conveyor_mv",
                List.of("SSS", "MRM", "SSS"),
                Map.of("S", "syscore:rubber_sheet", "M", "syscore:motor_mv", "R", "#c:rods/steel"),
                "syscore:conveyor_mv", 1));
        out.add(s.shaped(cache, "conveyor_hv",
                List.of("SSS", "MRM", "SSS"),
                Map.of("S", "syscore:silicone_sheet", "M", "syscore:motor_hv", "R", "#c:rods/titanium"),
                "syscore:conveyor_hv", 1));
        out.add(s.shaped(cache, "conveyor_ev",
                List.of("SSS", "MFM", "SSS"),
                Map.of("S", "syscore:ptfe_sheet", "M", "syscore:motor_ev", "F", "syscore:carbon_fiber"),
                "syscore:conveyor_ev", 1));

        // Heating Units (LV..EV — LV uses copper_coil + steel_plate + carbon_rod -> ZERO nickel deadlock!)
        out.add(s.shaped(cache, "heating_unit_lv",
                List.of("CRC", "P P", " R "),
                Map.of("C", "#c:coils/copper", "R", "#c:rods/carbon", "P", "#c:plates/steel"),
                "syscore:heating_unit_lv", 1));
        out.add(s.shaped(cache, "heating_unit_mv",
                List.of("CEC", "P P", " E "),
                Map.of("C", "#c:coils/cupronickel", "E", "syscore:carbon_electrode", "P", "#c:plates/aluminum"),
                "syscore:heating_unit_mv", 1));
        out.add(s.shaped(cache, "heating_unit_hv",
                List.of("CEC", "P P", " E "),
                Map.of("C", "#c:coils/tungsten", "E", "syscore:tungsten_electrode", "P", "#c:plates/titanium"),
                "syscore:heating_unit_hv", 1));
        out.add(s.shaped(cache, "heating_unit_ev",
                List.of("CEC", "P P", " E "),
                Map.of("C", "#c:coils/niobium", "E", "syscore:platinum_electrode", "P", "#c:plates/osmiridium"),
                "syscore:heating_unit_ev", 1));
    }

    // =========================================================================
    // 7. Boards, Discrete Electronics, Early Processors & 4-Tier Circuit Tree
    // =========================================================================
    private static void emitBoardsElectronicsAndCircuits(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        // Circuit Boards
        out.add(s.shapeless(cache, "hand/phenolic_board",
                List.of("syscore:wood_pulp", "syscore:wood_pulp", "syscore:rubber_droplet", "#c:tools/hammers"),
                "syscore:phenolic_board", 1));
        out.add(s.machine(cache, "compactor/phenolic_board", "compactor",
                List.of(s.entry("syscore:wood_pulp", 2), s.entry("syscore:rubber_droplet", 1)), List.of(),
                List.of(s.entry("syscore:phenolic_board", 2)), List.of(), 1000, 50));
        out.add(s.machine(cache, "assembler/phenolic_board_latex", "assembler",
                List.of(s.entry("syscore:wood_pulp", 2)), List.of(s.entry("#c:fluids/raw_latex", 100)),
                List.of(s.entry("syscore:phenolic_board", 2)), List.of(), 1000, 50));

        out.add(s.shapeless(cache, "primitive_circuit_board",
                List.of("syscore:phenolic_board", "#c:foils/red_alloy", "#c:foils/red_alloy",
                        "syscore:dielectric_compound", "syscore:rubber_droplet"),
                "syscore:primitive_circuit_board", 1));

        out.add(s.shapeless(cache, "etched_bronze_board",
                List.of("syscore:primitive_circuit_board", "#c:foils/copper", "#c:foils/copper",
                        "syscore:glowstone_solder_paste"),
                "syscore:etched_bronze_board", 1));

        out.add(s.machine(cache, "assembler/copper_clad_board", "assembler",
                List.of(s.entry("syscore:phenolic_board", 1), s.entry("#c:foils/copper", 2)),
                List.of(s.entry("#c:fluids/raw_latex", 100)),
                List.of(s.entry("syscore:copper_clad_board", 1)), List.of(), 1600, 60));

        out.add(s.machine(cache, "chemical_reactor/etched_pcb", "chemical_reactor",
                List.of(s.entry("syscore:copper_clad_board", 1)),
                List.of(s.entry("#c:fluids/sulfuric_acid", 250)),
                List.of(s.entry("syscore:etched_pcb", 1)), List.of(), 2400, 80));

        out.add(s.machine(cache, "chemical_reactor/multilayer_pcb", "chemical_reactor",
                List.of(s.entry("syscore:etched_pcb", 2), s.entry("#c:foils/gold", 2)),
                List.of(s.entry("#c:gases/chlorine", 250), s.entry("#c:fluids/molten_silicone_rubber", 144)),
                List.of(s.entry("syscore:multilayer_pcb", 1)), List.of(), 6400, 140));

        out.add(s.machine(cache, "chemical_reactor/ptfe_quantum_board", "chemical_reactor",
                List.of(s.entry("syscore:multilayer_pcb", 1), s.entry("#c:foils/platinum", 2)),
                List.of(s.entry("#c:fluids/molten_ptfe", 288)),
                List.of(s.entry("syscore:ptfe_quantum_board", 1)), List.of(), 12000, 200));

        // Discrete Electronics (T0/T1A/T1B..T4)
        out.add(s.shapeless(cache, "red_alloy_bus",
                List.of("#c:wires/red_alloy", "#c:wires/red_alloy", "syscore:rubber_sheet", "syscore:dielectric_compound"),
                "syscore:red_alloy_bus", 2));

        out.add(s.shaped(cache, "lapis_capacitor",
                List.of("FLF", "WRW"),
                Map.of("F", "#c:foils/tin", "L", "#c:dusts/lapis",
                        "W", "#c:wires/copper", "R", "syscore:rubber_sheet"),
                "syscore:lapis_capacitor", 2));

        out.add(s.shaped(cache, "quartz_oscillator",
                List.of("FQF", "WBW"),
                Map.of("F", "#c:foils/red_alloy", "Q", "#c:gems/quartz",
                        "W", "#c:wires/silver", "B", "#c:plates/brass"),
                "syscore:quartz_oscillator", 2));

        out.add(s.shaped(cache, "resistor",
                List.of(" P ", "WGW"),
                Map.of("P", "minecraft:paper", "W", "#c:wires/copper", "G", "#c:dusts/carbon"),
                "syscore:resistor", 2));
        out.add(s.machine(cache, "assembler/resistor", "assembler",
                List.of(s.entry("#c:dusts/carbon", 1), s.entry("#c:wires/copper", 2), s.entry("minecraft:paper", 1)),
                List.of(s.entry("#c:fluids/raw_latex", 100)),
                List.of(s.entry("syscore:resistor", 4)), List.of(), 1200, 50));

        out.add(s.shaped(cache, "vacuum_tube",
                List.of(" G ", "WRW", " B "),
                Map.of("G", "#c:glass_blocks", "W", "#c:wires/copper",
                        "R", "#c:rods/iron", "B", "#c:bolts/brass"),
                "syscore:vacuum_tube", 2));

        out.add(s.machine(cache, "assembler/capacitor", "assembler",
                List.of(s.entry("#c:foils/aluminum", 2), s.entry("syscore:rubber_sheet", 1), s.entry("#c:wires/tin", 2)), List.of(),
                List.of(s.entry("syscore:capacitor", 2)), List.of(), 2000, 70));

        out.add(s.machine(cache, "assembler/smd_diode", "assembler",
                List.of(s.entry("syscore:silicon_wafer", 1), s.entry("#c:wires/silver", 2)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:smd_diode", 4)), List.of(), 3200, 90));

        out.add(s.machine(cache, "assembler/smd_transistor", "assembler",
                List.of(s.entry("syscore:germanium_wafer", 1), s.entry("#c:wires/gold", 2)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:smd_transistor", 4)), List.of(), 4800, 110));

        out.add(s.machine(cache, "assembler/tantalum_capacitor", "assembler",
                List.of(s.entry("#c:foils/tantalum", 2), s.entry("#c:dusts/manganese", 1)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 72)),
                List.of(s.entry("syscore:tantalum_capacitor", 4)), List.of(), 6400, 120));

        // Two-Stage Tier-1 Circuits + Simple Processor + Tier 2..4 Circuits (Addendum §3.2)
        out.add(s.shaped(cache, "circuit_lv_primitive",
                List.of("RVR", "BPB", "CDC"),
                Map.of("R", "syscore:resistor", "V", "syscore:vacuum_tube",
                        "B", "syscore:red_alloy_bus", "P", "syscore:primitive_circuit_board",
                        "C", "syscore:insulated_copper_cable", "D", "#c:tools/screwdrivers"),
                "syscore:circuit_lv_primitive", 1));

        out.add(s.shaped(cache, "simple_processor",
                List.of("GQG", "BEB", "VLV"),
                Map.of("G", "syscore:glowstone_solder_paste", "Q", "syscore:quartz_oscillator",
                        "B", "syscore:red_alloy_bus", "E", "syscore:etched_bronze_board",
                        "V", "syscore:vacuum_tube", "L", "syscore:lapis_capacitor"),
                "syscore:simple_processor", 1));

        out.add(s.shaped(cache, "circuit_lv",
                List.of("LPL", "CBC", "GDG"),
                Map.of("L", "syscore:lapis_capacitor", "P", "syscore:simple_processor",
                        "C", "syscore:insulated_silver_cable", "B", "syscore:circuit_lv_primitive",
                        "G", "syscore:glowstone_solder_paste", "D", "#c:tools/screwdrivers"),
                "syscore:circuit_lv", 1));
        out.add(s.machine(cache, "assembler/circuit_lv", "assembler",
                List.of(s.entry("syscore:circuit_lv_primitive", 1), s.entry("syscore:simple_processor", 1),
                        s.entry("syscore:lapis_capacitor", 2), s.entry("syscore:insulated_silver_cable", 2)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 72)),
                List.of(s.entry("syscore:circuit_lv", 2)), List.of(), 3200, 100));

        out.add(s.machine(cache, "assembler/circuit_mv", "assembler",
                List.of(s.entry("syscore:etched_pcb", 1), s.entry("#c:circuits/lv", 2),
                        s.entry("syscore:capacitor", 2), s.entry("syscore:smd_diode", 2),
                        s.entry("syscore:quartz_oscillator", 1)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 144)),
                List.of(s.entry("syscore:circuit_mv", 1)), List.of(), 6400, 140));

        out.add(s.machine(cache, "assembler/circuit_hv", "assembler",
                List.of(s.entry("syscore:multilayer_pcb", 1), s.entry("#c:circuits/mv", 2),
                        s.entry("syscore:smd_transistor", 2), s.entry("syscore:tantalum_capacitor", 2),
                        s.entry("#c:wires/gold", 4)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 144)),
                List.of(s.entry("syscore:circuit_hv", 1)), List.of(), 12000, 180));

        out.add(s.machine(cache, "assembler/circuit_ev", "assembler",
                List.of(s.entry("syscore:ptfe_quantum_board", 1), s.entry("#c:circuits/hv", 2),
                        s.entry("syscore:smd_transistor", 4), s.entry("syscore:tantalum_capacitor", 4),
                        s.entry("syscore:insulated_niobium_cable", 2)),
                List.of(s.entry("#c:fluids/molten_soldering_alloy", 288), s.entry("#c:fluids/liquid_helium", 100)),
                List.of(s.entry("syscore:circuit_ev", 1)), List.of(), 24000, 240));
    }

    // =========================================================================
    // 8. 4-Group Power, Control, Chassis & 7 Dedicated Machine Process Cores
    // =========================================================================
    private static void emitFourGroupModulesAndCores(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        out.add(s.shaped(cache, "psu_lv",
                List.of("CLC", "BPB", "KLK"),
                Map.of("C", "#c:coils/copper", "L", "syscore:lapis_capacitor",
                        "B", "syscore:red_alloy_bus", "P", "syscore:reinforced_iron_plate",
                        "K", "syscore:cable_harness_lv"),
                "syscore:psu_lv", 1));

        out.add(s.shaped(cache, "control_panel_lv",
                List.of("BGB", "RCR", "PSD"),
                Map.of("B", "#c:bolts/brass", "G", "#c:glass_panes",
                        "R", "syscore:red_alloy_bus", "C", "#c:circuits/lv",
                        "P", "syscore:reinforced_steel_plate", "S", "syscore:glowstone_solder_paste",
                        "D", "#c:tools/screwdrivers"),
                "syscore:control_panel_lv", 1));

        out.add(s.shaped(cache, "heavy_chassis_t1a",
                List.of("SPS", "PFP", "SPS"),
                Map.of("S", "#c:screws/bronze", "P", "syscore:reinforced_iron_plate", "F", "syscore:machine_frame_lv"),
                "syscore:heavy_chassis_t1a", 1));

        out.add(s.shaped(cache, "heavy_chassis_t1b",
                List.of("SBS", "OFO", "SBS"),
                Map.of("S", "syscore:reinforced_steel_plate", "B", "syscore:reinforced_bronze_plate",
                        "O", "syscore:rubber_ring", "F", "syscore:machine_frame_lv"),
                "syscore:heavy_chassis_t1b", 1));

        out.add(s.shaped(cache, "heavy_chassis_obsidian",
                List.of("SPS", "PCP", "SPS"),
                Map.of("S", "#c:screws/steel", "P", "syscore:reinforced_obsidian_steel_plate",
                        "C", "syscore:heavy_chassis_t1b"),
                "syscore:heavy_chassis_obsidian", 1));

        // 7 Dedicated Process Cores
        out.add(s.shaped(cache, "crushing_drum",
                List.of("BPB", "GRG", "KPK"),
                Map.of("B", "#c:bolts/iron", "P", "syscore:reinforced_iron_plate",
                        "G", "#c:gears/steel", "R", "#c:rods/steel", "K", "syscore:ball_bearing"),
                "syscore:crushing_drum", 1));

        out.add(s.shaped(cache, "hydraulic_press_head",
                List.of("HGH", "P P", "S S"),
                Map.of("H", "syscore:rubber_hose", "G", "syscore:basic_gearbox",
                        "P", "syscore:piston_lv", "S", "syscore:reinforced_steel_plate"),
                "syscore:hydraulic_press_head", 1));

        out.add(s.shaped(cache, "wire_drawing_die",
                List.of("P P", "GKG", "R R"),
                Map.of("P", "syscore:reinforced_bronze_plate", "G", "#c:small_gears/brass",
                        "K", "syscore:ball_bearing", "R", "#c:rods/iron"),
                "syscore:wire_drawing_die", 1));

        out.add(s.shaped(cache, "thermal_chamber_lv",
                List.of("BPB", "HCH", "BPB"),
                Map.of("B", "syscore:refractory_brick", "P", "syscore:reinforced_steel_plate",
                        "H", "syscore:heating_unit_lv", "C", "#c:coils/copper"),
                "syscore:thermal_chamber_lv", 1));

        out.add(s.shaped(cache, "electrode_rack_lv",
                List.of("CBC", "OEO", "EBE"),
                Map.of("C", "syscore:insulated_silver_cable", "B", "#c:plates/bronze",
                        "O", "syscore:rubber_ring", "E", "syscore:carbon_electrode"),
                "syscore:electrode_rack_lv", 1));

        out.add(s.shaped(cache, "pressure_vessel_lv",
                List.of("POP", "TBT", "POP"),
                Map.of("P", "syscore:reinforced_steel_plate", "O", "syscore:rubber_ring",
                        "T", "syscore:basic_fluid_tank", "B", "#c:bolts/brass"),
                "syscore:pressure_vessel_lv", 1));

        out.add(s.shaped(cache, "arc_furnace_core",
                List.of("ETE", "P P", "KTK"),
                Map.of("E", "syscore:electrode_rack_lv", "T", "syscore:thermal_chamber_lv",
                        "P", "syscore:reinforced_obsidian_steel_plate", "K", "syscore:cable_harness_lv"),
                "syscore:arc_furnace_core", 1));
    }

    // =========================================================================
    // 9. Re-Gated Core Blocks, Conduits, Utilities & Elemental Tools (T0..T4)
    // =========================================================================
    private static void emitRegatedBlocksUtilitiesAndTools(CachedOutput cache, List<CompletableFuture<?>> out, RecipeSink s) {
        // --- Tier 0 / Early Infrastructure & Technical Manual ---
        out.add(s.shapeless(cache, "syscore_manual",
                List.of("minecraft:book", "#c:ingots/iron", "#c:ingots/copper"),
                "syscore:syscore_manual", 1));

        out.add(s.shaped(cache, "extended_workbench",
                List.of("PSP", "RCR", "BWB"),
                Map.of("P", "#c:plates/bronze", "S", "#c:plates/iron",
                        "R", "#c:rods/iron", "C", "minecraft:crafting_table",
                        "B", "minecraft:chest", "W", "#c:tools/wrenches"),
                "syscore:extended_workbench", 1));

        out.add(s.shaped(cache, "power_cable_230v",
                List.of(" S ", "CCC", " B "),
                Map.of("S", "syscore:rubber_sheet", "C", "syscore:insulated_copper_cable", "B", "#c:bolts/iron"),
                "syscore:power_cable_230v", 3));

        out.add(s.shaped(cache, "power_splice_muffe",
                List.of("BSB", "PCP", "BSB"),
                Map.of("B", "#c:bolts/brass", "S", "syscore:rubber_sheet",
                        "P", "#c:plates/steel", "C", "syscore:power_cable_230v"),
                "syscore:power_splice_muffe", 2));

        out.add(s.shaped(cache, "cable_tray",
                List.of("BWB", "PPP"),
                Map.of("B", "#c:bolts/iron", "W", "#c:tools/wrenches", "P", "#c:plates/steel"),
                "syscore:cable_tray", 6));

        out.add(s.shaped(cache, "basic_fluid_pipe",
                List.of("PP ", "OWO", "PP "),
                Map.of("P", "#c:plates/bronze", "O", "syscore:rubber_ring", "W", "#c:tools/wrenches"),
                "syscore:basic_fluid_pipe", 4));

        out.add(s.shaped(cache, "basic_fluid_tank",
                List.of("PGP", "OWO", "PGP"),
                Map.of("P", "#c:plates/bronze", "G", "#c:glass_blocks",
                        "O", "syscore:rubber_ring", "W", "#c:tools/wrenches"),
                "syscore:basic_fluid_tank", 1));

        // Phase 0.2: Water Pump (T0 / T1A passive infinite water pump)
        out.add(s.shaped(cache, "water_pump",
                List.of("PFP", "OGO", "PBP"),
                Map.of("P", "#c:plates/bronze", "F", "syscore:basic_fluid_pipe",
                        "O", "syscore:rubber_ring", "G", "#c:gears/iron", "B", "minecraft:bucket"),
                "syscore:water_pump", 1));

        // Phase 1.1: 230V AC Coal Alternator (T0 / T1A unpowered bootstrap power source)
        out.add(s.shaped(cache, "coal_alternator_230v",
                List.of("PCP", "GFG", "PKP"),
                Map.of("P", "#c:plates/steel", "C", "syscore:insulated_copper_cable",
                        "G", "#c:gears/bronze", "F", "minecraft:blast_furnace", "K", "syscore:power_cable_230v"),
                "syscore:coal_alternator_230v", 1));

        out.add(s.shaped(cache, "gas_canister",
                List.of("BO ", "PGP", "PPP"),
                Map.of("B", "#c:bolts/brass", "O", "syscore:rubber_ring",
                        "P", "#c:plates/steel", "G", "#c:glass_panes"),
                "syscore:gas_canister", 1));

        out.add(s.shaped(cache, "empty_ampoule",
                List.of(" O ", "G G", " G "),
                Map.of("O", "syscore:rubber_ring", "G", "#c:glass_panes"),
                "syscore:empty_ampoule", 4));

        // --- Tier 1A: Overworld Industry (Zero Nether Inputs!) ---
        out.add(s.shaped(cache, "wood_extractor",
                List.of("GMP", "HTH", "BKC"),
                Map.of("G", "syscore:basic_gearbox", "M", "syscore:motor_lv", "P", "syscore:piston_lv",
                        "H", "syscore:rubber_hose", "T", "syscore:heavy_chassis_t1a",
                        "B", "syscore:basic_fluid_tank", "K", "syscore:cable_harness_lv", "C", "syscore:power_cable_230v"),
                "syscore:wood_extractor", 1));

        out.add(s.shaped(cache, "crusher",
                List.of("DMD", "GTG", "CPK"),
                Map.of("D", "syscore:crushing_drum", "M", "syscore:motor_lv",
                        "G", "syscore:basic_gearbox", "T", "syscore:heavy_chassis_t1a",
                        "C", "syscore:circuit_lv_primitive", "P", "syscore:psu_lv", "K", "syscore:cable_harness_lv"),
                "syscore:crusher", 1));

        out.add(s.shaped(cache, "plate_bender",
                List.of("PHP", "GTK", "C U"),
                Map.of("P", "syscore:piston_lv", "H", "syscore:hydraulic_press_head",
                        "G", "syscore:basic_gearbox", "T", "syscore:heavy_chassis_t1a", "K", "syscore:cable_harness_lv",
                        "C", "syscore:circuit_lv_primitive", "U", "syscore:psu_lv"),
                "syscore:plate_bender", 1));

        out.add(s.shaped(cache, "wiremill",
                List.of("DVD", "GTG", "CPK"),
                Map.of("D", "syscore:wire_drawing_die", "V", "syscore:conveyor_lv",
                        "G", "syscore:basic_gearbox", "T", "syscore:heavy_chassis_t1a",
                        "C", "syscore:circuit_lv_primitive", "P", "syscore:psu_lv", "K", "syscore:cable_harness_lv"),
                "syscore:wiremill", 1));

        out.add(s.shaped(cache, "electric_furnace",
                List.of("HBH", "RTR", "CPK"),
                Map.of("H", "syscore:heating_unit_lv", "B", "minecraft:blast_furnace",
                        "R", "syscore:reinforced_bronze_plate", "T", "syscore:heavy_chassis_t1a",
                        "C", "syscore:circuit_lv_primitive", "P", "syscore:psu_lv", "K", "syscore:cable_harness_lv"),
                "syscore:electric_furnace", 1));

        // --- Tier 1B: Nether Precision & Chemistry (Quartz, Glowstone, Blaze, Obsidian) ---
        out.add(s.shaped(cache, "assembler",
                List.of("PIP", "GTG", "VUV"),
                Map.of("P", "syscore:piston_lv", "I", "syscore:control_panel_lv",
                        "G", "syscore:precision_gearbox", "T", "syscore:heavy_chassis_t1b",
                        "V", "syscore:conveyor_lv", "U", "syscore:psu_lv"),
                "syscore:assembler", 1));

        out.add(s.shaped(cache, "fluid_caster",
                List.of("UCU", "FTF", "GPI"),
                Map.of("U", "syscore:pump_lv", "C", "syscore:thermal_chamber_lv",
                        "F", "syscore:basic_fluid_pipe", "T", "syscore:heavy_chassis_t1b",
                        "G", "syscore:precision_gearbox", "P", "syscore:psu_lv", "I", "syscore:control_panel_lv"),
                "syscore:fluid_caster", 1));

        out.add(s.shaped(cache, "electrolyzer",
                List.of("EBE", "UTU", "PIP"),
                Map.of("E", "syscore:electrode_rack_lv", "B", "syscore:basic_fluid_tank",
                        "U", "syscore:pump_lv", "T", "syscore:heavy_chassis_t1b",
                        "P", "syscore:psu_lv", "I", "syscore:control_panel_lv"),
                "syscore:electrolyzer", 1));

        out.add(s.shaped(cache, "chemical_reactor",
                List.of("VCV", "UTU", "GPI"),
                Map.of("V", "syscore:pressure_vessel_lv", "C", "syscore:thermal_chamber_lv",
                        "U", "syscore:pump_lv", "T", "syscore:heavy_chassis_obsidian",
                        "G", "syscore:precision_gearbox", "P", "syscore:psu_lv", "I", "syscore:control_panel_lv"),
                "syscore:chemical_reactor", 1));

        out.add(s.shaped(cache, "arc_smelter",
                List.of("AGA", "HTH", "PIP"),
                Map.of("A", "syscore:arc_furnace_core", "G", "syscore:precision_gearbox",
                        "H", "syscore:heating_unit_lv", "T", "syscore:heavy_chassis_obsidian",
                        "P", "syscore:psu_lv", "I", "syscore:control_panel_lv"),
                "syscore:arc_smelter", 1));

        // Phase 3.1: Bidirectional FE <-> 230V AC Inverter (T1B/T2, gated behind syscore:fe_inverter_enabled condition)
        out.add(s.shapedConditional(cache, "fe_ac_inverter",
                List.of("CIC", "UTU", "BKB"),
                Map.of("C", "#c:coils/copper", "I", "syscore:control_panel_lv",
                        "U", "syscore:psu_lv", "T", "syscore:heavy_chassis_t1b",
                        "B", "syscore:red_alloy_bus", "K", "syscore:power_cable_230v"),
                "syscore:fe_ac_inverter", 1, "syscore:fe_inverter_enabled"));

        // --- Tier 2: MV Breakthrough & SysCore IT ---
        out.add(s.shaped(cache, "copper_data_cable",
                List.of("RTR", "CCC", "STE"),
                Map.of("R", "#c:foils/red_alloy", "T", "#c:foils/tin",
                        "C", "syscore:insulated_copper_cable", "S", "syscore:rubber_sheet", "E", "#c:dusts/ender_pearl"),
                "syscore:copper_data_cable", 4));
        out.add(s.machine(cache, "assembler/copper_data_cable", "assembler",
                List.of(s.entry("syscore:insulated_copper_cable", 3), s.entry("#c:foils/red_alloy", 2),
                        s.entry("#c:foils/tin", 2), s.entry("#c:dusts/ender_pearl", 1)),
                List.of(s.entry("#c:fluids/molten_silicone_rubber", 144)),
                List.of(s.entry("syscore:copper_data_cable", 8)), List.of(), 3200, 100));

        // Phase 0.2: 4-Port Basic Network Switch (T2 standalone data switch)
        out.add(s.shaped(cache, "basic_network_switch",
                List.of("DCD", "PFP", "DCD"),
                Map.of("D", "syscore:copper_data_cable", "C", "#c:circuits/mv",
                        "P", "#c:plates/aluminum", "F", "syscore:machine_frame_mv"),
                "syscore:basic_network_switch", 1));

        out.add(s.shaped(cache, "autocrafter",
                List.of("CEC", "VFW", "GDV"),
                Map.of("C", "#c:circuits/mv", "E", "syscore:ender_sync_core",
                        "V", "syscore:conveyor_mv", "F", "syscore:machine_frame_mv", "W", "syscore:extended_workbench",
                        "G", "syscore:heavy_gearbox_mv", "D", "syscore:copper_data_cable"),
                "syscore:autocrafter", 1));

        out.add(s.shaped(cache, "network_tester",
                List.of(" R ", "PGP", "CDS"),
                Map.of("R", "#c:wires/red_alloy", "P", "#c:plates/bronze", "G", "#c:glass_panes",
                        "C", "#c:circuits/mv", "D", "syscore:copper_data_cable", "S", "#c:tools/screwdrivers"),
                "syscore:network_tester", 1));

        out.add(s.shaped(cache, "ar_goggles",
                List.of("OGO", "WCW", "PDP"),
                Map.of("O", "syscore:rubber_ring", "G", "#c:foils/gold",
                        "W", "syscore:silicon_wafer", "C", "#c:circuits/mv",
                        "P", "#c:plates/aluminum", "D", "#c:tools/screwdrivers"),
                "syscore:ar_goggles", 1));

        // --- Tier 3 (HV Cryo) & Tier 4 (EV Nuclear) ---
        out.add(s.shaped(cache, "cryo_separator",
                List.of("UPU", "TFT", "KCI"),
                Map.of("U", "syscore:pump_hv", "P", "syscore:planetary_gearbox_hv",
                        "T", "syscore:basic_fluid_tank", "F", "syscore:machine_frame_hv",
                        "K", "#c:coils/cupronickel", "C", "#c:circuits/hv", "I", "syscore:control_panel_lv"),
                "syscore:cryo_separator", 1));

        out.add(s.shaped(cache, "nuclear_cell",
                List.of("LLL", "UFP", "CEC"),
                Map.of("L", "#c:plates/lead", "U", "syscore:pump_ev",
                        "F", "syscore:machine_frame_ev", "P", "#c:plates/zirconium",
                        "C", "#c:circuits/ev", "E", "syscore:control_panel_lv"),
                "syscore:nuclear_cell", 1));

        // --- Elemental Tools & Industrial Shears (Phase 3.3 Forged Plate / Pellet Gate for Ti / W / Os) ---
        for (SysCoreToolTier tier : SysCoreToolTier.values()) {
            boolean highTier = tier == SysCoreToolTier.TITANIUM
                    || tier == SysCoreToolTier.TUNGSTEN
                    || tier == SysCoreToolTier.OSMIUM;
            String forgedMat = tier == SysCoreToolTier.OSMIUM
                    ? "syscore:osmium_pellet"
                    : ("#c:plates/" + tier.id());

            for (SysCoreToolKind kind : SysCoreToolKind.values()) {
                String toolId = kind.formatRegistryId(tier.id());
                if (!highTier) {
                    Map<String, String> keys = new LinkedHashMap<>();
                    keys.put("M", tier.headIngredient());
                    keys.put("H", tier.handleIngredient());
                    if (kind == SysCoreToolKind.PAXE) {
                        keys.put("P", "syscore:" + SysCoreToolKind.PICKAXE.formatRegistryId(tier.id()));
                        keys.put("A", "syscore:" + SysCoreToolKind.AXE.formatRegistryId(tier.id()));
                    }
                    out.add(s.shaped(cache, toolId, kind.craftingPattern(), keys, "syscore:" + toolId, 1));
                } else {
                    List<String> pat = switch (kind) {
                        case SWORD -> List.of(" M ", "TMB", " H ");
                        case PICKAXE -> List.of("MMM", "THB", " H ");
                        case AXE -> List.of("MMB", "MH ", "TH ");
                        case SHOVEL -> List.of("TMB", " H ", " H ");
                        case HOE -> List.of("MMB", "TH ", " H ");
                        case PAXE -> List.of("PMA", "THB", " H ");
                    };
                    Map<String, String> keys = new LinkedHashMap<>();
                    keys.put("M", forgedMat);
                    keys.put("H", tier.handleIngredient());
                    keys.put("T", "#c:tools/hammers");
                    keys.put("B", "#c:bolts/titanium");
                    if (kind == SysCoreToolKind.PAXE) {
                        keys.put("P", "syscore:" + SysCoreToolKind.PICKAXE.formatRegistryId(tier.id()));
                        keys.put("A", "syscore:" + SysCoreToolKind.AXE.formatRegistryId(tier.id()));
                    }
                    out.add(s.shaped(cache, toolId, pat, keys, "syscore:" + toolId, 1));
                }
            }
        }
        for (SysCoreShears shears : SysCoreShears.values()) {
            out.add(s.shaped(cache, shears.id(), List.of("TP", "PB"),
                    Map.of("T", "#c:tools/hammers", "P", shears.plateIngredient(), "B", shears.boltIngredient()),
                    "syscore:" + shears.id(), 1));
        }
    }
}
