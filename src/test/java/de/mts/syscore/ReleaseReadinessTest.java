package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Release / modpack readiness audit over generated data: new core blocks, config-gated worldgen,
 * tech-tree advancements, data maps and tag-based recipe inputs.
 */
class ReleaseReadinessTest {

    private static final Path GEN = Path.of("src/generated/resources");
    private static final Gson GSON = new Gson();

    private static JsonObject json(Path p) throws IOException {
        return GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), JsonObject.class);
    }

    @Test
    void newCoreBlocksHaveRecipesLootTablesAndLocalization() throws IOException {
        JsonObject de = json(GEN.resolve("assets/syscore/lang/de_de.json"));
        JsonObject en = json(GEN.resolve("assets/syscore/lang/en_us.json"));
        assertEquals(de.keySet(), en.keySet());
        for (String id : List.of("water_pump", "basic_network_switch", "coal_alternator_230v", "fe_ac_inverter")) {
            assertTrue(Files.exists(GEN.resolve("data/syscore/recipe/" + id + ".json")), "Missing recipe " + id);
            assertTrue(Files.exists(GEN.resolve("data/syscore/loot_table/blocks/" + id + ".json")), "Missing loot " + id);
            assertTrue(de.has("block.syscore." + id), "Missing de name " + id);
            assertTrue(en.has("block.syscore." + id), "Missing en name " + id);
        }
        JsonObject inverter = json(GEN.resolve("data/syscore/recipe/fe_ac_inverter.json"));
        assertTrue(inverter.has("neoforge:conditions"), "FE inverter recipe must be config-gated");
    }

    @Test
    void everyWorldgenBiomeModifierIsConfigGated() throws IOException {
        Path dir = GEN.resolve("data/syscore/neoforge/biome_modifier");
        assertFalse(Files.exists(dir.resolve("add_native_overworld_ores.json")), "Bundled modifier must be split per feature");
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject obj = json(f);
                assertTrue(obj.has("neoforge:conditions"), "Biome modifier without condition: " + f.getFileName());
                JsonElement cond = obj.getAsJsonArray("neoforge:conditions").get(0);
                assertEquals("syscore:worldgen_enabled", cond.getAsJsonObject().get("type").getAsString());
            }
        }
    }

    @Test
    void fifteenTechTreeAdvancementsFormSingleRootedTree() throws IOException {
        Path dir = GEN.resolve("data/syscore/advancement/progression");
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> all = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(15, all.size());
            for (Path f : all) {
                JsonObject obj = json(f);
                boolean root = f.getFileName().toString().equals("root.json");
                assertEquals(root, !obj.has("parent"), "Only root may lack a parent: " + f.getFileName());
                if (!root) {
                    String parent = obj.get("parent").getAsString();
                    assertTrue(Files.exists(dir.resolve(parent.substring("syscore:progression/".length()) + ".json")),
                            "Dangling advancement parent in " + f.getFileName());
                }
            }
        }
    }

    @Test
    void rubberDataMapsAndTagsExist() throws IOException {
        assertTrue(Files.exists(GEN.resolve("data/neoforge/data_maps/item/furnace_fuels.json")));
        assertTrue(Files.exists(GEN.resolve("data/neoforge/data_maps/item/compostables.json")));
        assertTrue(Files.exists(GEN.resolve("data/neoforge/data_maps/block/strippables.json")));
        assertTrue(Files.exists(GEN.resolve("data/curios/tags/item/head.json")));
        assertTrue(Files.exists(GEN.resolve("data/c/tags/item/tools/shear.json")));
    }
}
