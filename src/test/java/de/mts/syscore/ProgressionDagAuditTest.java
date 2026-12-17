package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.registry.alloy.IndustrialAlloy;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.mineral.CompoundMineral;
import de.mts.syscore.registry.progression.MechanicalPartRegistry;
import de.mts.syscore.registry.progression.T0HandTool;
import de.mts.syscore.registry.rubber.PolymerFluid;
import de.mts.syscore.registry.rubber.PolymerItem;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-End Hardcore / GregTech & Diabolical Tier-1 Progression Milestone DAG Audit:
 * 1. Workstation-gated 3-stage reachability solver proving:
 *    - Stage 1 (T1A Overworld-Only, Slime-Free): unlocks all 5 T1A machines with ZERO Nether/End items,
 *      while keeping T1B/T2/T3/T4 machines strictly locked behind Nether/End gates.
 *    - Stage 2 (T1B + Nether Quartz/Glowstone/Blaze/Obsidian): unlocks Simple Processor, Precision LV Circuit,
 *      Control Panel, Precision Gearbox, Refractory Brick, Reinforced Obsidian-Steel, and all 5 T1B machines,
 *      while keeping SysCore IT (Copper Data Cable & Autocrafter) gated behind Ender Sync Core.
 *    - Stage 3 (T2..T4 + Ender Pearl & Bio inputs): unlocks MV/HV/EV circuits, SysCore IT Autocrafter,
 *      Cryo Separator, Nuclear Cell, all 7 Industrial Alloys, all 84 mechanical/electronic parts, and all 51 elements.
 * 2. Audits zero Smelting/Blasting shortcuts on BLAST_ONLY/ARC_FURNACE metals, 3x3 crafting slot bounds,
 *    physical machine input slot bounds, and distinct multi-gear requirements on all 4 gearboxes.
 */
class ProgressionDagAuditTest {

    private static final Gson GSON = new Gson();
    private static final Path MAIN_ROOT = Path.of("src/main/resources");
    private static final Path GEN_ROOT = Path.of("src/generated/resources");

    private record DagRecipe(
            Path file,
            String type,
            String requiredWorkstationItem, // null for hand crafting / vanilla furnace / blast_furnace
            Set<String> inputs,
            Set<String> outputs
    ) {
    }

    @Test
    void threeStageWorkstationGatedProgressionDagUnlocksT1AThenT1BThenT2ThroughT4WithoutDeadlocks() throws IOException {
        Map<String, Set<String>> itemTags = loadGeneratedItemTags();
        List<DagRecipe> recipes = loadAllProgressionRecipes();
        assertTrue(recipes.size() >= 600, "Expected >= 600 total progression + element recipes, found " + recipes.size());

        // =====================================================================
        // STAGE 1: T1A Overworld-Only Bootstrap (NO Nether items, NO Ender Pearl, NO Slime Ball!)
        // =====================================================================
        Set<String> unlocked = new LinkedHashSet<>(List.of(
                // Basic Overworld Vanilla blocks, materials & workstations
                "minecraft:water",
                "minecraft:oak_log", "minecraft:spruce_log", "minecraft:dark_oak_log", "minecraft:jungle_log",
                "minecraft:birch_log", "minecraft:acacia_log", "minecraft:cherry_log", "minecraft:mangrove_log",
                "minecraft:oak_planks", "#minecraft:planks",
                "minecraft:stick", "#c:rods/wooden",
                "minecraft:cobblestone", "#c:cobblestones",
                "minecraft:crafting_table", "minecraft:furnace", "minecraft:blast_furnace", "minecraft:chest",
                "minecraft:paper", "minecraft:book",
                "minecraft:sand", "minecraft:red_sand", "minecraft:gravel",
                "minecraft:clay_ball",
                "minecraft:glass", "minecraft:glass_pane",
                "minecraft:coal", "minecraft:charcoal",
                "minecraft:redstone", "minecraft:lapis_lazuli",
                "minecraft:bucket",
                // Vanilla Overworld metals
                "minecraft:raw_iron", "minecraft:iron_ingot", "minecraft:iron_nugget",
                "minecraft:iron_block", "minecraft:raw_iron_block",
                "minecraft:raw_copper", "minecraft:copper_ingot",
                "minecraft:copper_block", "minecraft:raw_copper_block",
                "minecraft:raw_gold", "minecraft:gold_ingot", "minecraft:gold_nugget",
                "minecraft:gold_block", "minecraft:raw_gold_block",
                // Overworld Rubber Tree worldgen harvest
                "syscore:rubber_log", "syscore:rubber_resin_log", "syscore:stripped_rubber_log",
                "syscore:rubber_wood", "syscore:rubber_planks", "syscore:rubber_sapling", "syscore:rubber_leaves",
                "syscore:rubber_droplet"
        ));

        // Seed Overworld ore drops from generated block loot tables (Native + Compound + Evaporite)
        for (OreMaterial ore : OreMaterial.values()) {
            if (ore.hasStoneOre()) addOreLootToSeed(ore.stoneBlockId(), unlocked);
            if (ore.hasDeepslateOre()) addOreLootToSeed(ore.deepslateBlockId(), unlocked);
        }
        for (CompoundMineral min : CompoundMineral.values()) {
            if (min.hasStoneBlock()) addOreLootToSeed(min.stoneBlockId(), unlocked);
            if (min.hasDeepslateBlock()) addOreLootToSeed(min.deepslateBlockId(), unlocked);
        }

        runWorkstationGatedFixpoint(unlocked, itemTags, recipes);

        // Assert T0 Hand Tools & Overworld T1A Intermediates unlocked (including slime-free grease & clay dielectric!)
        assertTrue(unlocked.contains("syscore:treetap"), "T0 treetap must unlock in Overworld");
        for (T0HandTool tool : T0HandTool.values()) {
            assertTrue(unlocked.contains(tool.fullItemId()), "T0 hand tool must unlock in Overworld T1A: " + tool.fullItemId());
        }
        assertTrue(unlocked.contains("syscore:bronze_ingot"), "T0 bronze_ingot must unlock via mortar");
        assertTrue(unlocked.contains("syscore:brass_ingot"), "T0 brass_ingot must unlock via mortar");
        assertTrue(unlocked.contains("syscore:steel_ingot"), "T0 steel_ingot blast fallback must unlock");
        assertTrue(unlocked.contains("syscore:red_alloy_ingot"), "T1A red_alloy_ingot must unlock");
        assertTrue(unlocked.contains("syscore:industrial_grease"), "Slime-free industrial_grease route must unlock");
        assertTrue(unlocked.contains("syscore:dielectric_compound"), "Quartz-free clay dielectric_compound route must unlock");
        assertTrue(unlocked.contains("syscore:basic_gearbox"), "Multi-gear basic_gearbox must unlock in T1A");
        assertTrue(unlocked.contains("syscore:circuit_lv_primitive"), "T1A circuit_lv_primitive must unlock without Nether");
        assertTrue(unlocked.contains("syscore:psu_lv"), "T1A psu_lv must unlock without Nether");
        assertTrue(unlocked.contains("syscore:heavy_chassis_t1a"), "T1A heavy_chassis_t1a must unlock");
        assertTrue(unlocked.contains("syscore:extended_workbench"), "T0 extended_workbench must unlock");
        assertTrue(unlocked.contains("syscore:power_cable_230v"), "T0/T1A power_cable_230v must unlock");

        // Assert ALL 5 Tier-1A Overworld machines are 100% reachable without any Nether item!
        List<String> t1aMachines = List.of(
                "syscore:wood_extractor",
                "syscore:crusher",
                "syscore:plate_bender",
                "syscore:wiremill",
                "syscore:electric_furnace"
        );
        for (String m : t1aMachines) {
            assertTrue(unlocked.contains(m), "Tier-1A machine MUST be 100% reachable with Overworld-only inputs: " + m);
        }

        // Assert Tier-1B, Tier-2, Tier-3 & Tier-4 gates are STRICTLY UNREACHABLE without Nether inputs!
        for (String gated : List.of(
                "syscore:simple_processor", "syscore:circuit_lv", "syscore:control_panel_lv",
                "syscore:assembler", "syscore:fluid_caster", "syscore:electrolyzer",
                "syscore:chemical_reactor", "syscore:arc_smelter",
                "syscore:autocrafter", "syscore:cryo_separator", "syscore:nuclear_cell"
        )) {
            assertFalse(unlocked.contains(gated), "Nether/End-gated item leaked into Overworld-only Stage 1: " + gated);
        }

        // =====================================================================
        // STAGE 2: T1B Nether Precision & Chemistry (+ Quartz, Glowstone, Blaze, Obsidian)
        // =====================================================================
        unlocked.addAll(List.of(
                "minecraft:quartz",
                "minecraft:glowstone_dust",
                "minecraft:blaze_powder",
                "minecraft:obsidian"
        ));
        runWorkstationGatedFixpoint(unlocked, itemTags, recipes);

        for (String t1bTarget : List.of(
                "syscore:quartz_oscillator",
                "syscore:glowstone_solder_paste",
                "syscore:etched_bronze_board",
                "syscore:simple_processor",
                "syscore:circuit_lv",
                "syscore:control_panel_lv",
                "syscore:precision_gearbox",
                "syscore:refractory_brick",
                "syscore:obsidian_dust",
                "syscore:reinforced_obsidian_steel_plate",
                "syscore:heavy_chassis_t1b",
                "syscore:heavy_chassis_obsidian",
                "syscore:assembler",
                "syscore:fluid_caster",
                "syscore:electrolyzer",
                "syscore:chemical_reactor",
                "syscore:arc_smelter"
        )) {
            assertTrue(unlocked.contains(t1bTarget), "Tier-1B target MUST unlock once Nether resources are added: " + t1bTarget);
        }

        // SysCore IT (Copper Data Cable & Autocrafter) must still require Ender Pearl (ender_dust / ender_sync_core)
        assertFalse(unlocked.contains("syscore:copper_data_cable"), "copper_data_cable must require ender_dust");
        assertFalse(unlocked.contains("syscore:autocrafter"), "autocrafter must require ender_sync_core & copper_data_cable");

        // =====================================================================
        // STAGE 3: T2 -> T3 -> T4 Endgame (+ Ender Pearl & Bio reagents)
        // =====================================================================
        unlocked.addAll(List.of(
                "minecraft:ender_pearl",
                "minecraft:slime_ball",
                "minecraft:bone_meal",
                "minecraft:dried_kelp"
        ));
        runWorkstationGatedFixpoint(unlocked, itemTags, recipes);

        // Verify Tier 2 (MV & SysCore IT), Tier 3 (HV Cryo) & Tier 4 (EV Nuclear) milestones
        for (String endgame : List.of(
                "syscore:aluminum_ingot", "syscore:cobalt_ingot", "syscore:silicon_wafer",
                "syscore:circuit_mv", "syscore:heavy_gearbox_mv", "syscore:ender_sync_core",
                "syscore:copper_data_cable", "syscore:autocrafter", "syscore:network_tester", "syscore:ar_goggles",
                "syscore:titanium_ingot", "syscore:tungsten_ingot", "syscore:germanium_wafer", "syscore:tantalum_foil",
                "syscore:circuit_hv", "syscore:planetary_gearbox_hv", "syscore:cryo_separator",
                "syscore:osmium_ingot", "syscore:osmiridium_ingot", "syscore:niobium_ingot", "syscore:molten_ptfe",
                "syscore:circuit_ev", "syscore:nuclear_cell", "syscore:plutonium_pellet",
                "syscore:coal_alternator_230v", "syscore:water_pump", "syscore:basic_network_switch", "syscore:syscore_manual"
        )) {
            assertTrue(unlocked.contains(endgame), "Endgame milestone unreachable in Stage 3: " + endgame);
        }

        // Verify all 7 Industrial Alloys (every form), all 28 PolymerItems, all 4 PolymerFluids, and all 84 Mechanical Parts
        for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
            for (ElementForm form : alloy.forms()) {
                String target = form == ElementForm.MOLTEN ? alloy.resolveFluidId() : alloy.resolveItemId(form);
                assertTrue(unlocked.contains(target), "Unreachable IndustrialAlloy form: " + target);
            }
        }
        for (PolymerItem pi : PolymerItem.values()) {
            assertTrue(unlocked.contains(pi.fullItemId()), "Unreachable PolymerItem: " + pi.fullItemId());
        }
        for (PolymerFluid pf : PolymerFluid.values()) {
            assertTrue(unlocked.contains(pf.fullFluidId()), "Unreachable PolymerFluid: " + pf.fullFluidId());
        }
        for (MechanicalPartRegistry.PartSpec part : MechanicalPartRegistry.getAllPartSpecs().values()) {
            assertTrue(unlocked.contains(part.fullItemId()), "Unreachable MechanicalPartRegistry item: " + part.fullItemId());
        }

        // Verify all 51 ChemicalElements and every single registered form unlock under strict workstation gating
        List<String> deadlockedForms = new ArrayList<>();
        for (ChemicalElement el : ChemicalElement.values()) {
            for (ElementForm form : el.allForms()) {
                String id = (form.kind() == ElementForm.FormKind.FLUID || form.kind() == ElementForm.FormKind.GAS)
                        ? "syscore:" + form.formatRegistryId(el.id())
                        : el.resolveItemId(form);
                if (!unlocked.contains(id)) {
                    deadlockedForms.add(el.id() + ":" + form.name() + "(" + id + ")");
                }
            }
        }
        assertTrue(deadlockedForms.isEmpty(),
                "Workstation-gated DAG found unreachable element forms: " + String.join(", ", deadlockedForms));
    }

    @Test
    void noSmeltingShortcutsExistAndAllCraftingAndMachineSlotLimitsAndMultiGearboxesAreValid() throws IOException {
        Set<String> forbiddenCookingIngots = Set.of(
                "syscore:aluminum_ingot",
                "syscore:cobalt_ingot",
                "syscore:nickel_ingot",
                "syscore:titanium_ingot",
                "syscore:tungsten_ingot",
                "syscore:osmium_ingot",
                "syscore:uranium_ingot",
                "syscore:platinum_ingot",
                "syscore:osmiridium_ingot",
                "syscore:cupronickel_ingot"
        );

        List<Path> recipeFiles = new ArrayList<>();
        for (Path root : List.of(MAIN_ROOT.resolve("data/syscore/recipe"), GEN_ROOT.resolve("data/syscore/recipe"))) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> walk = Files.walk(root)) {
                recipeFiles.addAll(walk.filter(p -> p.toString().endsWith(".json")).toList());
            }
        }
        assertFalse(recipeFiles.isEmpty());

        for (Path p : recipeFiles) {
            JsonObject obj = parseJson(p);
            String type = obj.get("type").getAsString();

            switch (type) {
                case "minecraft:smelting", "minecraft:blasting" -> {
                    String resId = obj.getAsJsonObject("result").get("id").getAsString();
                    assertFalse(forbiddenCookingIngots.contains(resId),
                            "Forbidden Vanilla smelting/blasting shortcut found in " + p + " -> " + resId);
                    if ("minecraft:smelting".equals(type)) {
                        assertNotEquals("syscore:steel_ingot", resId,
                                "steel_ingot must never be smeltable in a normal furnace: " + p);
                    }
                }
                case "minecraft:crafting_shaped" -> {
                    JsonArray pattern = obj.getAsJsonArray("pattern");
                    assertTrue(pattern.size() >= 1 && pattern.size() <= 3, "Shaped pattern height > 3 in " + p);
                    int totalUsed = 0;
                    for (JsonElement rowEl : pattern) {
                        String row = rowEl.getAsString();
                        assertTrue(row.length() >= 1 && row.length() <= 3, "Shaped pattern width > 3 in " + p);
                        for (int i = 0; i < row.length(); i++) {
                            if (row.charAt(i) != ' ') totalUsed++;
                        }
                    }
                    assertTrue(totalUsed <= 9, "Shaped recipe exceeds 9 slots in " + p);
                }
                case "minecraft:crafting_shapeless" -> {
                    int count = obj.getAsJsonArray("ingredients").size();
                    assertTrue(count >= 1 && count <= 9, "Shapeless recipe exceeds 9 slots (" + count + ") in " + p);
                }
                case "syscore:machine_processing" -> {
                    String machine = obj.get("machine").getAsString();
                    int itemIn = obj.has("item_inputs") ? obj.getAsJsonArray("item_inputs").size() : 0;
                    int fluidIn = obj.has("fluid_inputs") ? obj.getAsJsonArray("fluid_inputs").size() : 0;

                    Optional<Tier1MachineType> t1 = Tier1MachineType.forRecipeMachine(machine);
                    Optional<ProcessMachineType> pm = ProcessMachineType.forRecipeMachine(machine);
                    assertTrue(t1.isPresent() ^ pm.isPresent(), "Unmapped machine '" + machine + "' in " + p);

                    if (t1.isPresent()) {
                        Tier1MachineType mt = t1.get();
                        assertTrue(itemIn <= mt.getInputSlotCount(),
                                "Recipe " + p + " uses " + itemIn + " item inputs, exceeding " + mt + " capacity " + mt.getInputSlotCount());
                        int maxFluids = mt == Tier1MachineType.ASSEMBLER ? 2 : 0;
                        assertTrue(fluidIn <= maxFluids,
                                "Recipe " + p + " uses " + fluidIn + " fluid inputs, exceeding " + mt + " capacity " + maxFluids);
                    } else {
                        assertTrue(itemIn <= 2, "ProcessMachine recipe " + p + " exceeds 2 item input slots (" + itemIn + ")");
                        assertTrue(fluidIn <= 2, "ProcessMachine recipe " + p + " exceeds 2 fluid input tanks (" + fluidIn + ")");
                    }
                }
                default -> fail("Unexpected recipe type in " + p + ": " + type);
            }
        }

        // Verify all 4 Gearboxes require >= 2 DISTINCT gear items
        assertDistinctGearsInShapedRecipe(GEN_ROOT.resolve("data/syscore/recipe/basic_gearbox.json"), 2);
        assertDistinctGearsInShapedRecipe(GEN_ROOT.resolve("data/syscore/recipe/precision_gearbox.json"), 3);
        assertDistinctGearsInMachineRecipe(GEN_ROOT.resolve("data/syscore/recipe/machine/assembler/heavy_gearbox_mv.json"), 3);
        assertDistinctGearsInMachineRecipe(GEN_ROOT.resolve("data/syscore/recipe/machine/assembler/planetary_gearbox_hv.json"), 2);
    }

    private static void assertDistinctGearsInShapedRecipe(Path path, int minDistinctGears) throws IOException {
        JsonObject key = parseJson(path).getAsJsonObject("key");
        Set<String> gears = new LinkedHashSet<>();
        for (String k : key.keySet()) {
            String item = key.get(k).getAsString();
            if (item.endsWith("_gear") || item.contains("gears/")) {
                gears.add(item);
            }
        }
        assertTrue(gears.size() >= minDistinctGears,
                "Expected >= " + minDistinctGears + " distinct gears in " + path + ", found " + gears);
    }

    private static void assertDistinctGearsInMachineRecipe(Path path, int minDistinctGears) throws IOException {
        JsonArray ins = parseJson(path).getAsJsonArray("item_inputs");
        Set<String> gears = new LinkedHashSet<>();
        for (JsonElement el : ins) {
            String item = entryRef(el.getAsJsonObject());
            if (item.endsWith("_gear") || item.contains("gears/")) {
                gears.add(item);
            }
        }
        assertTrue(gears.size() >= minDistinctGears,
                "Expected >= " + minDistinctGears + " distinct gears in " + path + ", found " + gears);
    }

    private static void runWorkstationGatedFixpoint(
            Set<String> unlocked, Map<String, Set<String>> itemTags, List<DagRecipe> recipes
    ) {
        boolean progressed = true;
        int rounds = 0;
        while (progressed) {
            progressed = false;
            rounds++;
            assertTrue(rounds <= 80, "Progression DAG exceeded 80 fixpoint rounds");

            for (Map.Entry<String, Set<String>> tagEntry : itemTags.entrySet()) {
                String tagRef = "#" + tagEntry.getKey();
                if (!unlocked.contains(tagRef)) {
                    for (String member : tagEntry.getValue()) {
                        if (unlocked.contains(member)) {
                            unlocked.add(tagRef);
                            progressed = true;
                            break;
                        }
                    }
                }
            }

            for (DagRecipe r : recipes) {
                if (r.requiredWorkstationItem() != null && !unlocked.contains(r.requiredWorkstationItem())) {
                    continue; // Strictly gated behind physical machine block reachability!
                }
                if (unlocked.containsAll(r.inputs())) {
                    if (unlocked.addAll(r.outputs())) {
                        progressed = true;
                    }
                }
            }
        }
    }

    private static void addOreLootToSeed(String blockId, Set<String> unlocked) throws IOException {
        Path ltPath = GEN_ROOT.resolve("data/syscore/loot_table/blocks/" + blockId + ".json");
        assertTrue(Files.exists(ltPath), "Missing ore loot table: " + ltPath);
        unlocked.add("syscore:" + blockId);
        JsonObject lt = parseJson(ltPath);
        for (JsonElement poolEl : lt.getAsJsonArray("pools")) {
            for (JsonElement entryEl : poolEl.getAsJsonObject().getAsJsonArray("entries")) {
                collectLootNames(entryEl.getAsJsonObject(), unlocked);
            }
        }
    }

    private static void collectLootNames(JsonObject entry, Set<String> out) {
        if (entry.has("name")) {
            out.add(entry.get("name").getAsString());
        }
        if (entry.has("children")) {
            for (JsonElement child : entry.getAsJsonArray("children")) {
                collectLootNames(child.getAsJsonObject(), out);
            }
        }
    }

    private static List<DagRecipe> loadAllProgressionRecipes() throws IOException {
        List<DagRecipe> list = new ArrayList<>();
        for (Path root : List.of(MAIN_ROOT.resolve("data/syscore/recipe"), GEN_ROOT.resolve("data/syscore/recipe"))) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path p : walk.filter(f -> f.toString().endsWith(".json")).toList()) {
                    JsonObject obj = parseJson(p);
                    String type = obj.get("type").getAsString();
                    Set<String> ins = new LinkedHashSet<>();
                    Set<String> outs = new LinkedHashSet<>();
                    String workstation = null;

                    switch (type) {
                        case "minecraft:crafting_shaped" -> {
                            JsonObject keys = obj.getAsJsonObject("key");
                            for (String k : keys.keySet()) {
                                ins.add(keys.get(k).getAsString());
                            }
                            outs.add(obj.getAsJsonObject("result").get("id").getAsString());
                        }
                        case "minecraft:crafting_shapeless" -> {
                            for (JsonElement ing : obj.getAsJsonArray("ingredients")) {
                                ins.add(ing.getAsString());
                            }
                            outs.add(obj.getAsJsonObject("result").get("id").getAsString());
                        }
                        case "minecraft:smelting" -> {
                            workstation = "minecraft:furnace";
                            ins.add(obj.get("ingredient").getAsString());
                            outs.add(obj.getAsJsonObject("result").get("id").getAsString());
                        }
                        case "minecraft:blasting" -> {
                            workstation = "minecraft:blast_furnace";
                            ins.add(obj.get("ingredient").getAsString());
                            outs.add(obj.getAsJsonObject("result").get("id").getAsString());
                        }
                        case "syscore:machine_processing" -> {
                            String machine = obj.get("machine").getAsString();
                            workstation = Tier1MachineType.forRecipeMachine(machine)
                                    .map(t -> "syscore:" + t.getId())
                                    .or(() -> ProcessMachineType.forRecipeMachine(machine).map(pm -> "syscore:" + pm.getId()))
                                    .orElseThrow(() -> new AssertionError("Unmapped machine '" + machine + "' in " + p));
                            if (obj.has("item_inputs")) {
                                for (JsonElement e : obj.getAsJsonArray("item_inputs")) {
                                    ins.add(entryRef(e.getAsJsonObject()));
                                }
                            }
                            if (obj.has("fluid_inputs")) {
                                for (JsonElement e : obj.getAsJsonArray("fluid_inputs")) {
                                    ins.add(entryRef(e.getAsJsonObject()));
                                }
                            }
                            if (obj.has("item_outputs")) {
                                for (JsonElement e : obj.getAsJsonArray("item_outputs")) {
                                    outs.add(entryRef(e.getAsJsonObject()));
                                }
                            }
                            if (obj.has("fluid_outputs")) {
                                for (JsonElement e : obj.getAsJsonArray("fluid_outputs")) {
                                    outs.add(entryRef(e.getAsJsonObject()));
                                }
                            }
                        }
                        default -> fail("Unexpected recipe type in " + p + ": " + type);
                    }
                    list.add(new DagRecipe(p, type, workstation, ins, outs));
                }
            }
        }
        return list;
    }

    private static Map<String, Set<String>> loadGeneratedItemTags() throws IOException {
        Map<String, Set<String>> tags = new LinkedHashMap<>();
        Path dataDir = GEN_ROOT.resolve("data");
        try (Stream<Path> namespaces = Files.list(dataDir)) {
            for (Path nsPath : namespaces.filter(Files::isDirectory).toList()) {
                String ns = nsPath.getFileName().toString();
                for (String kind : java.util.List.of("tags/item", "tags/fluid")) {
                Path itemTagRoot = nsPath.resolve(kind);
                if (!Files.isDirectory(itemTagRoot)) continue;
                try (Stream<Path> walk = Files.walk(itemTagRoot)) {
                    for (Path f : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                        String rel = itemTagRoot.relativize(f).toString().replace('\\', '/').replace(".json", "");
                        Set<String> members = new LinkedHashSet<>();
                        for (JsonElement el : parseJson(f).getAsJsonArray("values")) {
                            members.add(el.getAsString());
                        }
                        tags.computeIfAbsent(ns + ":" + rel, k -> new LinkedHashSet<>()).addAll(members);
                    }
                }
                }
            }
        }
        return tags;
    }

    private static String entryRef(JsonObject entry) {
        return entry.has("id") ? entry.get("id").getAsString() : "#" + entry.get("tag").getAsString();
    }

    private static JsonObject parseJson(Path path) throws IOException {
        return GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonObject.class);
    }
}
