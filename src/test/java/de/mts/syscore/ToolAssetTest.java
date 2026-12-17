package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Asset/datagen acceptance checks for the elemental tool tiers, paxes and industrial shears
 * ({@code docs/TOOL_TIERS_SPEC.md}). Pure file checks: the unit test classpath has no Minecraft classes.
 */
class ToolAssetTest {

    private static final Gson GSON = new Gson();
    private static final Path TEX = Path.of("src/main/resources/assets/syscore/textures/item");
    private static final Path GEN = Path.of("src/generated/resources");
    private static final List<String> TIERS = List.of("silver", "cobalt", "titanium", "tungsten", "osmium");
    private static final List<String> KINDS = List.of("sword", "pickaxe", "axe", "shovel", "hoe", "paxe");
    private static final List<String> SHEARS = List.of("titanium_shears", "tungsten_shears");

    private static List<String> handheldIds() {
        List<String> ids = new ArrayList<>();
        for (String t : TIERS) {
            for (String k : KINDS) {
                ids.add(t + "_" + k);
            }
        }
        return ids;
    }

    private static JsonObject json(Path p) throws IOException {
        assertTrue(Files.exists(p), "Missing " + p);
        return GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), JsonObject.class);
    }

    private static List<String> tagValues(String ns, String registry, String path) throws IOException {
        JsonArray arr = json(GEN.resolve("data/" + ns + "/tags/" + registry + "/" + path + ".json")).getAsJsonArray("values");
        List<String> out = new ArrayList<>();
        arr.forEach(e -> out.add(e.getAsString()));
        return out;
    }

    @Test
    void allToolTexturesAre16x16WithoutPureBlackOrTranslucency() throws IOException {
        List<String> ids = new ArrayList<>(handheldIds());
        ids.addAll(SHEARS);
        assertEquals(32, ids.size());
        for (String id : ids) {
            BufferedImage img = ImageIO.read(TEX.resolve(id + ".png").toFile());
            assertNotNull(img, id);
            assertEquals(16, img.getWidth(), id);
            assertEquals(16, img.getHeight(), id);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    int a = argb >>> 24;
                    assertTrue(a == 0 || a == 255, id + " has anti-aliased alpha at " + x + "," + y);
                    if (a == 255) {
                        assertNotEquals(0x000000, argb & 0xFFFFFF, id + " uses #000000 at " + x + "," + y);
                    }
                }
            }
        }
    }

    @Test
    void handheldToolsUseHandheldParentAndShearsUseGenerated() throws IOException {
        for (String id : handheldIds()) {
            JsonObject model = json(GEN.resolve("assets/syscore/models/item/" + id + ".json"));
            assertEquals("minecraft:item/handheld", model.get("parent").getAsString(), id);
        }
        for (String id : SHEARS) {
            JsonObject model = json(GEN.resolve("assets/syscore/models/item/" + id + ".json"));
            assertEquals("minecraft:item/generated", model.get("parent").getAsString(), id);
        }
    }

    @Test
    void recipesUseTierScaledRodTagsAndForgedPlatesForHighTiers() throws IOException {
        String[][] expected = {
                {"silver", "#c:rods/wooden", "#c:ingots/silver"},
                {"cobalt", "#c:rods/iron", "#c:ingots/cobalt"},
                {"titanium", "#c:rods/iron", "#c:plates/titanium"},
                {"tungsten", "#c:rods/carbon", "#c:plates/tungsten"},
                {"osmium", "#c:rods/tungsten", "syscore:osmium_pellet"}
        };
        for (String[] e : expected) {
            boolean highTier = "titanium".equals(e[0]) || "tungsten".equals(e[0]) || "osmium".equals(e[0]);
            for (String k : KINDS) {
                JsonObject key = json(GEN.resolve("data/syscore/recipe/" + e[0] + "_" + k + ".json")).getAsJsonObject("key");
                assertEquals(e[1], key.get("H").getAsString(), e[0] + "_" + k);
                assertEquals(e[2], key.get("M").getAsString(), e[0] + "_" + k);
                if (highTier) {
                    assertEquals("#c:tools/hammers", key.get("T").getAsString(), e[0] + "_" + k);
                    assertEquals("#c:bolts/titanium", key.get("B").getAsString(), e[0] + "_" + k);
                }
            }
        }
        JsonObject shears = json(GEN.resolve("data/syscore/recipe/titanium_shears.json")).getAsJsonObject("key");
        assertEquals("#c:tools/hammers", shears.get("T").getAsString());
        assertEquals("#c:plates/titanium", shears.get("P").getAsString());
        assertEquals("#c:bolts/iron", shears.get("B").getAsString());
    }

    @Test
    void toolTagsAreComplete() throws IOException {
        for (String t : TIERS) {
            assertTrue(tagValues("minecraft", "item", "swords").contains("syscore:" + t + "_sword"));
            assertTrue(tagValues("minecraft", "item", "pickaxes").contains("syscore:" + t + "_pickaxe"));
            assertTrue(tagValues("minecraft", "item", "axes").contains("syscore:" + t + "_axe"));
            assertTrue(tagValues("minecraft", "item", "shovels").contains("syscore:" + t + "_shovel"));
            assertTrue(tagValues("minecraft", "item", "hoes").contains("syscore:" + t + "_hoe"));
            for (String melee : List.of("_sword", "_axe", "_paxe")) {
                assertTrue(tagValues("c", "item", "tools/melee_weapon").contains("syscore:" + t + melee));
            }
            for (String mining : List.of("_pickaxe", "_paxe")) {
                assertTrue(tagValues("c", "item", "tools/mining_tool").contains("syscore:" + t + mining));
                assertTrue(tagValues("minecraft", "item", "cluster_max_harvestables").contains("syscore:" + t + mining));
            }
        }
        for (String s : SHEARS) {
            assertTrue(tagValues("c", "item", "tools/shear").contains("syscore:" + s));
            assertTrue(tagValues("minecraft", "item", "enchantable/durability").contains("syscore:" + s));
        }
        assertEquals(List.of("#minecraft:mineable/pickaxe", "#minecraft:mineable/axe"),
                tagValues("syscore", "block", "mineable/paxe"));
        assertTrue(tagValues("syscore", "block", "incorrect_for_osmium_tool").isEmpty());
        for (String lower : List.of("wooden", "stone", "iron", "diamond", "netherite")) {
            assertTrue(tagValues("minecraft", "block", "incorrect_for_" + lower + "_tool").contains("#syscore:needs_osmium_tool"));
        }
    }

    @Test
    void localizationIsComplete() throws IOException {
        JsonObject de = json(GEN.resolve("assets/syscore/lang/de_de.json"));
        JsonObject en = json(GEN.resolve("assets/syscore/lang/en_us.json"));
        List<String> ids = new ArrayList<>(handheldIds());
        ids.addAll(SHEARS);
        for (String id : ids) {
            assertTrue(de.has("item.syscore." + id), "de_de missing " + id);
            assertTrue(en.has("item.syscore." + id), "en_us missing " + id);
        }
        assertEquals("Wolfram-Spitzhacke", de.get("item.syscore.tungsten_pickaxe").getAsString());
        assertEquals("Osmium-Schwert", de.get("item.syscore.osmium_sword").getAsString());
        assertEquals("Titan-Spitzaxt", de.get("item.syscore.titanium_paxe").getAsString());
        assertEquals("Titanium Paxe", en.get("item.syscore.titanium_paxe").getAsString());
        assertEquals("Wolfram-Industrieschere", de.get("item.syscore.tungsten_shears").getAsString());
        assertEquals("Tungsten Shears", en.get("item.syscore.tungsten_shears").getAsString());
    }
}
