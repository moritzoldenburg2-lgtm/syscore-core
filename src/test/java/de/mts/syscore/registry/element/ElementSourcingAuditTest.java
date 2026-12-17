package de.mts.syscore.registry.element;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.mts.syscore.registry.mineral.AuxiliaryFluid;
import de.mts.syscore.registry.mineral.AuxiliaryItem;
import de.mts.syscore.registry.mineral.CompoundMineral;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end completeness & acyclic bootstrap audit for the 51-element Sourcing & Refining System:
 * 1. Verifies every single {@link ChemicalElement} (all 51) has at least one registered Survival production source.
 * 2. Executes an iterative Day-1 Survival reachability solver over all generated Worldgen Loot Tables and Recipes
 *    to prove zero recipe deadlocks from Stone-Tool bootstrap through Endgame Nuclear Reprocessing & Noble Gases.
 * 3. Audits CompoundMineral Worldgen bounds, dual-pool Evaporite loot table, cross-mod {@code c:} tags,
 *    auxiliary fluid tags, and 100% bilingual localization coverage.
 */
class ElementSourcingAuditTest {

    private static final Gson GSON = new Gson();
    private static final Path GEN_ROOT = Path.of("src/generated/resources");

    private record ParsedRecipe(Path file, Set<String> inputs, Set<String> outputs) {
    }

    @Test
    void all51ElementsHaveRegisteredSourcesAndAcyclicBootstrapUnlocksEveryElementAndForm() throws IOException {
        // 1. Seed strictly with Day-1 Vanilla & Rubber Tree items/fluids obtainable in Survival without SysCore machines
        Set<String> unlocked = new LinkedHashSet<>(List.of(
                "minecraft:water",
                "minecraft:glass",
                "minecraft:glass_pane",
                "minecraft:quartz",
                "minecraft:clay_ball",
                "minecraft:bone_meal",
                "minecraft:dried_kelp",
                "minecraft:sand",
                "minecraft:red_sand",
                "minecraft:coal",
                "minecraft:charcoal",
                "minecraft:stick",
                "#c:rods/wooden",
                "minecraft:bucket",
                "syscore:rubber_log",
                "syscore:rubber_resin_log",
                "syscore:rubber_droplet",
                // Vanilla ores & compression products
                "minecraft:raw_iron", "minecraft:iron_ingot", "minecraft:iron_nugget",
                "minecraft:iron_block", "minecraft:raw_iron_block",
                "minecraft:raw_copper", "minecraft:copper_ingot",
                "minecraft:copper_block", "minecraft:raw_copper_block",
                "minecraft:raw_gold", "minecraft:gold_ingot", "minecraft:gold_nugget",
                "minecraft:gold_block", "minecraft:raw_gold_block"
        ));

        // 2. Collect all Worldgen ore/deposit drops from generated block loot tables (Native + Compound + Evaporite)
        Set<String> worldgenOreBlocks = new LinkedHashSet<>();
        for (OreMaterial ore : OreMaterial.values()) {
            if (ore.hasStoneOre()) worldgenOreBlocks.add(ore.stoneBlockId());
            if (ore.hasDeepslateOre()) worldgenOreBlocks.add(ore.deepslateBlockId());
        }
        for (CompoundMineral min : CompoundMineral.values()) {
            if (min.hasStoneBlock()) worldgenOreBlocks.add(min.stoneBlockId());
            if (min.hasDeepslateBlock()) worldgenOreBlocks.add(min.deepslateBlockId());
        }

        Set<String> allLootAndRecipeOutputs = new LinkedHashSet<>(unlocked);
        for (String blockId : worldgenOreBlocks) {
            Path ltPath = GEN_ROOT.resolve("data/syscore/loot_table/blocks/" + blockId + ".json");
            assertTrue(Files.exists(ltPath), "Missing worldgen ore loot table: " + ltPath);
            Set<String> drops = extractLootTableItemDrops(parseJson(ltPath));
            assertFalse(drops.isEmpty(), "Empty loot drops in " + ltPath);
            // Both Silk Touch block & mined drops are obtainable from Worldgen
            unlocked.add("syscore:" + blockId);
            unlocked.addAll(drops);
            allLootAndRecipeOutputs.add("syscore:" + blockId);
            allLootAndRecipeOutputs.addAll(drops);
        }

        // Verify Evaporite Deposit dual-pool drops BOTH rock_salt and borax_dust
        Set<String> evapDrops = extractLootTableItemDrops(
                parseJson(GEN_ROOT.resolve("data/syscore/loot_table/blocks/evaporite_deposit.json")));
        assertTrue(evapDrops.contains("syscore:rock_salt"), "evaporite_deposit must drop syscore:rock_salt");
        assertTrue(evapDrops.contains("syscore:borax_dust"), "evaporite_deposit must drop syscore:borax_dust");

        // Load generated item tags so tag-based recipes (#c:dusts/*, #c:tools/*, #minecraft:planks) propagate deterministically
        java.util.Map<String, Set<String>> itemTags = loadGeneratedItemTags();

        // 3. Parse every generated Crafting, Smelting/Blasting, and Machine recipe in src/generated/resources/data/syscore/recipe
        List<ParsedRecipe> recipes = loadAllGeneratedRecipes();
        assertTrue(recipes.size() >= 350, "Expected >= 350 generated recipes, found " + recipes.size());
        for (ParsedRecipe r : recipes) {
            allLootAndRecipeOutputs.addAll(r.outputs());
        }

        // Direct audit check 1: Every single one of the 51 ChemicalElements has at least one registered production source
        for (ChemicalElement el : ChemicalElement.values()) {
            boolean hasAnySource = el.allForms().stream()
                    .map(f -> resolveCanonicalResourceId(el, f))
                    .anyMatch(allLootAndRecipeOutputs::contains);
            assertTrue(hasAnySource, "Element has NO registered production source: " + el.id() + " (Z=" + el.atomicNumber() + ")");
        }

        // 4. Iterative Acyclic Bootstrap Solver: fire recipes only when ALL inputs (including #tags) are unlocked!
        boolean progressed = true;
        int rounds = 0;
        while (progressed) {
            progressed = false;
            rounds++;
            assertTrue(rounds <= 50, "Bootstrap graph exceeded 50 rounds");
            for (var tagEntry : itemTags.entrySet()) {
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
            for (ParsedRecipe r : recipes) {
                if (unlocked.containsAll(r.inputs())) {
                    if (unlocked.addAll(r.outputs())) {
                        progressed = true;
                    }
                }
            }
        }

        // Assert critical bootstrap reagents unlocked without deadlock
        assertTrue(unlocked.contains("syscore:tin_ingot"), "Early-game tin_ingot fallback must unlock");
        assertTrue(unlocked.contains("syscore:empty_ampoule"), "empty_ampoule (rubber_ring + glass_pane) must unlock");
        assertTrue(unlocked.contains("syscore:oxygen_gas"), "Tier-1 oxygen_gas must unlock");
        assertTrue(unlocked.contains("syscore:sulfuric_acid"), "Central sulfuric_acid must unlock without deadlock");
        assertTrue(unlocked.contains("syscore:chlorine_gas"), "Rock-salt chlorine_gas must unlock without deadlock");
        assertTrue(unlocked.contains("syscore:fluorine_gas"), "Fluorite + sulfuric_acid fluorine_gas must unlock without deadlock");
        assertTrue(unlocked.contains("syscore:depleted_uranium_pellet"), "Breeder reactor depleted_uranium_pellet must unlock");

        // Assert ALL 51 ChemicalElements AND EVERY SINGLE ONE of their registered forms is reachable without deadlock!
        List<String> unreachable = new ArrayList<>();
        for (ChemicalElement el : ChemicalElement.values()) {
            for (ElementForm form : el.allForms()) {
                String canonicalId = resolveCanonicalResourceId(el, form);
                if (!unlocked.contains(canonicalId)) {
                    unreachable.add(el.id() + "[" + form.name() + " -> " + canonicalId + "]");
                }
            }
        }
        assertTrue(unreachable.isEmpty(),
                "Deadlocked or unreachable element forms detected: " + String.join(", ", unreachable));
    }

    @Test
    void compoundMineralsWorldgenCommonTagsAndBilingualTranslationsAreComplete() throws IOException {
        assertEquals(14, CompoundMineral.values().length, "Expected 13 compound ores + 1 evaporite deposit");
        int blockTotal = 0;
        for (CompoundMineral min : CompoundMineral.values()) {
            if (min.hasStoneBlock()) blockTotal++;
            if (min.hasDeepslateBlock()) blockTotal++;
        }
        assertEquals(24, blockTotal, "Expected 10 Stone + 13 Deepslate + 1 Evaporite = 24 deposit blocks");

        // Verify Deepslate-only deep ores (wolframite, coltan, uraninite) never spawn above Y = -20 and replace ONLY deepslate
        for (String deepFeature : List.of("ore_wolframite", "ore_coltan", "ore_coltan_jungle", "ore_uraninite")) {
            JsonObject pf = parseJson(GEN_ROOT.resolve("data/syscore/worldgen/placed_feature/" + deepFeature + ".json"));
            int maxY = Integer.MAX_VALUE;
            for (JsonElement modEl : pf.getAsJsonArray("placement")) {
                JsonObject mod = modEl.getAsJsonObject();
                if ("minecraft:height_range".equals(mod.get("type").getAsString())) {
                    maxY = mod.getAsJsonObject("height").getAsJsonObject("max_inclusive").get("absolute").getAsInt();
                }
            }
            assertTrue(maxY <= -20, deepFeature + " must spawn at Y <= -20, got " + maxY);

            JsonObject cf = parseJson(GEN_ROOT.resolve("data/syscore/worldgen/configured_feature/" + deepFeature + ".json"));
            JsonArray targets = cf.getAsJsonObject("config").getAsJsonArray("targets");
            assertEquals(1, targets.size(), deepFeature + " must target only deepslate");
            assertEquals("minecraft:deepslate_ore_replaceables",
                    targets.get(0).getAsJsonObject().getAsJsonObject("target").get("tag").getAsString());
        }

        // Verify deposit_evaporite replaces stone_ore_replaceables, sandstone, red_sandstone, and gravel
        JsonObject evapCf = parseJson(GEN_ROOT.resolve("data/syscore/worldgen/configured_feature/deposit_evaporite.json"));
        assertEquals(4, evapCf.getAsJsonObject("config").getAsJsonArray("targets").size(),
                "deposit_evaporite must target stone_ore_replaceables + sandstone + red_sandstone + gravel");

        // Verify cross-mod c:ores/* alias tags & auxiliary fluid tags
        for (String alias : List.of(
                "aluminum", "aluminium", "bauxite", "tin", "cassiterite", "lead", "galena",
                "zinc", "sphalerite", "nickel", "cobalt", "pentlandite", "titanium", "ilmenite",
                "chromium", "chromite", "cinnabar", "mercury", "fluorite", "monazite", "thorium",
                "tungsten", "wolframite", "coltan", "niobium", "tantalum", "uranium", "uraninite",
                "salt", "borax"
        )) {
            assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ores/" + alias + ".json")),
                    "Missing block tag c:ores/" + alias);
            assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/item/ores/" + alias + ".json")),
                    "Missing item tag c:ores/" + alias);
        }

        for (AuxiliaryFluid af : AuxiliaryFluid.values()) {
            assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/fluid/fluids/" + af.id() + ".json")),
                    "Missing fluid tag c:fluids/" + af.id());
        }
        assertTrue(Files.exists(GEN_ROOT.resolve("data/syscore/tags/fluid/corrosive.json")),
                "Missing syscore:corrosive tag for sulfuric_acid");

        // Verify complete de_de & en_us translations for all 14 deposits, 4 auxiliary items, and 3 auxiliary fluids
        JsonObject de = parseJson(GEN_ROOT.resolve("assets/syscore/lang/de_de.json"));
        JsonObject en = parseJson(GEN_ROOT.resolve("assets/syscore/lang/en_us.json"));
        assertEquals(de.keySet(), en.keySet());

        for (CompoundMineral min : CompoundMineral.values()) {
            if (min.hasStoneBlock()) assertTrue(de.has("block.syscore." + min.stoneBlockId()));
            if (min.hasDeepslateBlock()) assertTrue(de.has("block.syscore." + min.deepslateBlockId()));
            if (min.hasDedicatedRawOrCrystalItem()) assertTrue(de.has("item.syscore." + min.rawOrCrystalItemId()));
            if (min.hasDedicatedDustItem()) assertTrue(de.has("item.syscore." + min.dustItemId()));
        }
        for (AuxiliaryItem aux : AuxiliaryItem.values()) {
            assertTrue(de.has("item.syscore." + aux.id()), "Missing translation for " + aux.id());
        }
        for (AuxiliaryFluid af : AuxiliaryFluid.values()) {
            assertTrue(de.has("fluid.syscore." + af.id()), "Missing fluid translation for " + af.id());
            assertTrue(de.has("item.syscore." + af.bucketId()), "Missing bucket translation for " + af.bucketId());
        }
    }

    private static String resolveCanonicalResourceId(ChemicalElement el, ElementForm form) {
        if (form.kind() == ElementForm.FormKind.FLUID || form.kind() == ElementForm.FormKind.GAS) {
            return "syscore:" + form.formatRegistryId(el.id());
        }
        return el.resolveItemId(form);
    }

    private static Set<String> extractLootTableItemDrops(JsonObject lt) {
        Set<String> drops = new LinkedHashSet<>();
        for (JsonElement poolEl : lt.getAsJsonArray("pools")) {
            for (JsonElement entryEl : poolEl.getAsJsonObject().getAsJsonArray("entries")) {
                collectEntryNames(entryEl.getAsJsonObject(), drops);
            }
        }
        return drops;
    }

    private static void collectEntryNames(JsonObject entry, Set<String> out) {
        if (entry.has("name")) {
            out.add(entry.get("name").getAsString());
        }
        if (entry.has("children")) {
            for (JsonElement child : entry.getAsJsonArray("children")) {
                collectEntryNames(child.getAsJsonObject(), out);
            }
        }
    }

    private static List<ParsedRecipe> loadAllGeneratedRecipes() throws IOException {
        List<ParsedRecipe> list = new ArrayList<>();
        Path recipeRoot = GEN_ROOT.resolve("data/syscore/recipe");
        try (Stream<Path> walk = Files.walk(recipeRoot)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject obj = parseJson(p);
                String type = obj.get("type").getAsString();
                Set<String> ins = new LinkedHashSet<>();
                Set<String> outs = new LinkedHashSet<>();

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
                    case "minecraft:smelting", "minecraft:blasting" -> {
                        ins.add(obj.get("ingredient").getAsString());
                        outs.add(obj.getAsJsonObject("result").get("id").getAsString());
                    }
                    case "syscore:machine_processing" -> {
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
                list.add(new ParsedRecipe(p, ins, outs));
            }
        }
        return list;
    }

    private static java.util.Map<String, Set<String>> loadGeneratedItemTags() throws IOException {
        java.util.Map<String, Set<String>> tags = new java.util.LinkedHashMap<>();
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
