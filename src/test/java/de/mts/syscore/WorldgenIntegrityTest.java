package de.mts.syscore;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression and preventive audit suite for BUG-WG-01 ("Feature order cycle found" in FeatureSorter).
 * Guarantees that:
 * 1. No split/duplicate biome modifiers exist in main or generated resources.
 * 2. Every PlacedFeature is referenced at most once across all BiomeModifiers and in a single Decoration step.
 * 3. Overlapping biome tags (including minecraft:meadow inside #minecraft:is_mountain, and worst-case
 *    multi-tag modded biomes) never inject any PlacedFeature twice or create a feature-order cycle.
 */
class WorldgenIntegrityTest {

    private static final Path MAIN_DATA = Path.of("src/main/resources/data/syscore");
    private static final Path GEN_DATA = Path.of("src/generated/resources/data/syscore");

    @Test
    void noManualWorldgenDuplicatesInMainResources() throws IOException {
        for (String sub : List.of("neoforge/biome_modifier", "worldgen/placed_feature", "worldgen/configured_feature")) {
            Path dir = MAIN_DATA.resolve(sub);
            if (Files.exists(dir)) {
                try (Stream<Path> s = Files.walk(dir)) {
                    List<Path> jsonFiles = s.filter(p -> p.toString().endsWith(".json")).toList();
                    assertTrue(jsonFiles.isEmpty(),
                            "Manual worldgen JSONs in src/main/resources would collide with datagen: " + jsonFiles);
                }
            }
        }
    }

    @Test
    void everyPlacedFeatureIsInjectedOnceInSingleStepAndSortedDeterministically() throws IOException {
        Path bmDir = GEN_DATA.resolve("neoforge/biome_modifier");
        assertTrue(Files.isDirectory(bmDir), "Missing biome_modifier directory: " + bmDir);

        List<Path> modifierFiles;
        try (Stream<Path> s = Files.list(bmDir)) {
            modifierFiles = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(modifierFiles.isEmpty(), "Expected generated biome modifiers");

        Map<String, Path> featureToModifier = new LinkedHashMap<>();
        Map<String, String> featureToStep = new LinkedHashMap<>();

        for (Path bmFile : modifierFiles) {
            String fileName = bmFile.getFileName().toString();
            assertFalse(fileName.matches(".*_(tag\\d*|biomes)\\.json"),
                    "Split biome modifier file must not exist (causes FeatureSorter cycle on overlapping tags): " + fileName);

            JsonObject bm = parseJson(bmFile);
            assertEquals("neoforge:add_features", bm.get("type").getAsString(), "Unexpected modifier type in " + fileName);

            String step = bm.get("step").getAsString();
            if ("add_rubber_trees.json".equals(fileName)) {
                assertEquals("vegetal_decoration", step, "Rubber tree modifier must use vegetal_decoration");
            } else {
                assertEquals("underground_ores", step, "All SysCore ore modifiers must use underground_ores in " + fileName);
            }

            // Validate biome selector target
            JsonElement biomesEl = bm.get("biomes");
            assertNotNull(biomesEl, "Missing biomes in " + fileName);
            if (biomesEl.isJsonPrimitive()) {
                String sel = biomesEl.getAsString();
                if (sel.startsWith("#syscore:")) {
                    String relTag = sel.substring("#syscore:".length());
                    Path tagPath = GEN_DATA.resolve("tags/worldgen/biome/" + relTag + ".json");
                    assertTrue(Files.exists(tagPath), "Missing biome tag " + sel + " referenced by " + fileName);
                    assertTagValuesSortedAndUnique(tagPath);
                }
            }

            List<String> features = extractFeatureList(bm.get("features"));
            assertFalse(features.isEmpty(), "Empty features in " + fileName);

            List<String> sortedCopy = features.stream().sorted().toList();
            assertEquals(sortedCopy, features, "Features in " + fileName + " must be deterministically sorted");

            for (String featureId : features) {
                assertTrue(featureId.startsWith("syscore:"),
                        "Must never inject vanilla PlacedFeatures (cycle risk): " + featureId + " in " + fileName);

                Path prev = featureToModifier.put(featureId, bmFile);
                assertNull(prev, () -> "PlacedFeature " + featureId + " is referenced by MULTIPLE biome modifiers ("
                        + prev.getFileName() + " and " + fileName + ") — guaranteed FeatureSorter cycle on overlapping biomes!");

                featureToStep.put(featureId, step);

                String shortId = featureId.substring("syscore:".length());
                Path pfPath = GEN_DATA.resolve("worldgen/placed_feature/" + shortId + ".json");
                assertTrue(Files.exists(pfPath), "Missing PlacedFeature JSON for " + featureId);
                String cfRef = parseJson(pfPath).get("feature").getAsString();
                assertTrue(cfRef.startsWith("syscore:"), "PlacedFeature must reference syscore ConfiguredFeature: " + cfRef);
                String cfShort = cfRef.substring("syscore:".length());
                assertTrue(Files.exists(GEN_DATA.resolve("worldgen/configured_feature/" + cfShort + ".json")),
                        "Missing ConfiguredFeature JSON for " + cfRef);
            }
        }

        // 7 native base + 5 native boosts + 14 compound base + 9 compound boosts + 1 rubber_trees = 36 unique PlacedFeatures
        assertEquals(36, featureToModifier.size(), "Expected all 36 unique SysCore PlacedFeatures to be registered");
    }

    @Test
    void featureSorterSimulationAcrossMeadowAndOverlappingBiomesIsAcyclic() throws IOException {
        // Exact Vanilla 26.1.2 tag memberships (including meadow in #minecraft:is_mountain and deep oceans in #minecraft:is_ocean)
        Map<String, Set<String>> biomeTags = new HashMap<>();
        biomeTags.put("minecraft:is_mountain", Set.of(
                "minecraft:meadow", "minecraft:frozen_peaks", "minecraft:jagged_peaks",
                "minecraft:stony_peaks", "minecraft:snowy_slopes", "minecraft:cherry_grove",
                "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_deep_ocean", Set.of(
                "minecraft:deep_ocean", "minecraft:deep_cold_ocean", "minecraft:deep_frozen_ocean",
                "minecraft:deep_lukewarm_ocean", "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_ocean", union(biomeTags.get("minecraft:is_deep_ocean"), Set.of(
                "minecraft:ocean", "minecraft:cold_ocean", "minecraft:frozen_ocean",
                "minecraft:lukewarm_ocean", "minecraft:warm_ocean", "modded:omni_overlap_biome")));
        biomeTags.put("minecraft:is_beach", Set.of("minecraft:beach", "minecraft:snowy_beach", "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_badlands", Set.of(
                "minecraft:badlands", "minecraft:eroded_badlands", "minecraft:wooded_badlands", "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_jungle", Set.of(
                "minecraft:jungle", "minecraft:sparse_jungle", "minecraft:bamboo_jungle", "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_forest", Set.of(
                "minecraft:forest", "minecraft:flower_forest", "minecraft:birch_forest", "minecraft:dark_forest",
                "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_savanna", Set.of(
                "minecraft:savanna", "minecraft:savanna_plateau", "minecraft:windswept_savanna", "modded:omni_overlap_biome"));
        biomeTags.put("minecraft:is_hill", Set.of(
                "minecraft:windswept_hills", "minecraft:windswept_forest", "minecraft:windswept_gravelly_hills", "modded:omni_overlap_biome"));

        Set<String> allTestBiomes = new LinkedHashSet<>(List.of(
                "minecraft:meadow", "minecraft:plains", "minecraft:desert", "minecraft:lush_caves",
                "minecraft:dripstone_caves", "minecraft:stony_peaks", "minecraft:deep_ocean",
                "minecraft:beach", "minecraft:badlands", "minecraft:jungle", "minecraft:forest",
                "minecraft:swamp", "minecraft:mangrove_swamp", "minecraft:savanna",
                "minecraft:windswept_hills", "modded:omni_overlap_biome"));
        for (Set<String> members : biomeTags.values()) {
            allTestBiomes.addAll(members);
        }
        biomeTags.put("minecraft:is_overworld", allTestBiomes);

        // Load generated #syscore:has_ore/* and #syscore:has_rubber_trees biome tags using deduplicated Set semantics
        Path syscoreBiomeTagDir = GEN_DATA.resolve("tags/worldgen/biome/has_ore");
        assertTrue(Files.isDirectory(syscoreBiomeTagDir), "Missing generated syscore biome tags dir");
        try (Stream<Path> s = Files.list(syscoreBiomeTagDir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String name = p.getFileName().toString().replace(".json", "");
                JsonArray values = parseJson(p).getAsJsonArray("values");
                Set<String> resolved = new LinkedHashSet<>();
                for (JsonElement el : values) {
                    String sel = el.getAsString();
                    if (sel.startsWith("#")) {
                        resolved.addAll(biomeTags.getOrDefault(sel.substring(1), Set.of()));
                    } else {
                        resolved.add(sel);
                    }
                }
                biomeTags.put("syscore:has_ore/" + name, resolved);
            }
        }
        Path rubberBiomeTagPath = GEN_DATA.resolve("tags/worldgen/biome/has_rubber_trees.json");
        assertTrue(Files.exists(rubberBiomeTagPath), "Missing has_rubber_trees biome tag");
        Set<String> resolvedRubberBiomes = new LinkedHashSet<>();
        for (JsonElement el : parseJson(rubberBiomeTagPath).getAsJsonArray("values")) {
            String sel = el.getAsString();
            if (sel.startsWith("#")) {
                resolvedRubberBiomes.addAll(biomeTags.getOrDefault(sel.substring(1), Set.of()));
            } else {
                resolvedRubberBiomes.add(sel);
            }
        }
        biomeTags.put("syscore:has_rubber_trees", resolvedRubberBiomes);

        // Apply all generated BiomeModifiers in deterministic order to each biome
        List<Path> modifierFiles;
        try (Stream<Path> s = Files.list(GEN_DATA.resolve("neoforge/biome_modifier"))) {
            modifierFiles = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }

        Map<String, List<String>> biomeFeatures = new LinkedHashMap<>();
        for (String biome : allTestBiomes) {
            biomeFeatures.put(biome, new ArrayList<>());
        }

        for (Path bmFile : modifierFiles) {
            JsonObject bm = parseJson(bmFile);
            Set<String> matchedBiomes = resolveBiomes(bm.get("biomes"), biomeTags);
            List<String> features = extractFeatureList(bm.get("features"));
            for (String biome : allTestBiomes) {
                if (matchedBiomes.contains(biome)) {
                    biomeFeatures.get(biome).addAll(features);
                }
            }
        }

        // 1. Verify minecraft:meadow specifically has ore_silver_mountain ONCE (regression check for BUG-WG-01)
        List<String> meadowFeatures = biomeFeatures.get("minecraft:meadow");
        assertEquals(1, meadowFeatures.stream().filter("syscore:ore_silver_mountain"::equals).count(),
                "minecraft:meadow must receive syscore:ore_silver_mountain exactly once");
        assertEquals(1, meadowFeatures.stream().filter("syscore:ore_graphite_mountain"::equals).count(),
                "minecraft:meadow must receive syscore:ore_graphite_mountain exactly once");

        // 2. Verify NO biome (including modded:omni_overlap_biome matching every tag at once) has duplicate features
        Map<String, Set<String>> adjacency = new LinkedHashMap<>();
        for (var entry : biomeFeatures.entrySet()) {
            String biome = entry.getKey();
            List<String> list = entry.getValue();
            Set<String> unique = new LinkedHashSet<>(list);
            assertEquals(unique.size(), list.size(),
                    "Duplicate PlacedFeature detected in biome " + biome + ": " + list);

            for (int i = 0; i < list.size(); i++) {
                adjacency.computeIfAbsent(list.get(i), k -> new LinkedHashSet<>());
                if (i + 1 < list.size()) {
                    adjacency.get(list.get(i)).add(list.get(i + 1));
                }
            }
        }

        // 3. Topological sort (Kahn's algorithm) mirroring FeatureSorter cycle check across all biomes
        Map<String, Integer> inDegree = new LinkedHashMap<>();
        adjacency.keySet().forEach(f -> inDegree.put(f, 0));
        adjacency.values().forEach(nexts -> nexts.forEach(n -> inDegree.merge(n, 1, Integer::sum)));

        Deque<String> queue = new ArrayDeque<>();
        inDegree.forEach((f, deg) -> {
            if (deg == 0) queue.add(f);
        });

        int visited = 0;
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            visited++;
            for (String next : adjacency.getOrDefault(cur, Set.of())) {
                int newDeg = inDegree.merge(next, -1, Integer::sum);
                if (newDeg == 0) {
                    queue.add(next);
                }
            }
        }
        assertEquals(adjacency.size(), visited, "Feature order cycle detected in global feature dependency graph!");
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> out = new LinkedHashSet<>(a);
        out.addAll(b);
        return out;
    }

    private static Set<String> resolveBiomes(JsonElement el, Map<String, Set<String>> tags) {
        if (el.isJsonPrimitive()) {
            String s = el.getAsString();
            return s.startsWith("#") ? tags.getOrDefault(s.substring(1), Set.of()) : Set.of(s);
        }
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement item : el.getAsJsonArray()) {
            out.addAll(resolveBiomes(item, tags));
        }
        return out;
    }

    private static void assertTagValuesSortedAndUnique(Path tagPath) throws IOException {
        JsonObject tag = parseJson(tagPath);
        JsonArray arr = tag.getAsJsonArray("values");
        assertNotNull(arr, "Missing values array in " + tagPath);
        List<String> vals = new ArrayList<>();
        for (JsonElement e : arr) {
            vals.add(e.getAsString());
        }
        assertFalse(vals.isEmpty(), "Empty values in " + tagPath);
        assertEquals(new LinkedHashSet<>(vals).size(), vals.size(), "Duplicate selector in " + tagPath);
        assertEquals(vals.stream().sorted().toList(), vals, "Unsorted selectors in " + tagPath);
    }

    private static List<String> extractFeatureList(JsonElement el) {
        if (el.isJsonPrimitive()) {
            return List.of(el.getAsString());
        }
        List<String> out = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            out.add(item.getAsString());
        }
        return out;
    }

    private static JsonObject parseJson(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
