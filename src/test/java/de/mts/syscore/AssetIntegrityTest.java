package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.platform.assets.BaseTextureGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AssetIntegrityTest {

    private static final Gson GSON = new Gson();
    private static final Path RESOURCES_ROOT = Path.of("src/main/resources");

    private static final List<String> CORE_BLOCKS = List.of(
            "universal_cable_400v", "copper_data_cable", "basic_fluid_pipe",
            "basic_network_switch", "fe_converter",
            "crusher", "plate_bender", "wiremill", "electric_furnace", "assembler",
            "extended_workbench", "autocrafter"
    );

    @Test
    void localizationFilesHaveExactKeyParity() throws IOException {
        JsonObject de = parseJson(RESOURCES_ROOT.resolve("assets/syscore/lang/de_de.json"));
        JsonObject en = parseJson(RESOURCES_ROOT.resolve("assets/syscore/lang/en_us.json"));

        Set<String> deKeys = de.keySet();
        Set<String> enKeys = en.keySet();
        assertEquals(deKeys, enKeys, "de_de.json and en_us.json must have 100% key parity");
        assertFalse(deKeys.isEmpty());
    }

    @Test
    void soundsAndAll12BlockstatesAreValidJson() throws IOException {
        JsonObject sounds = parseJson(RESOURCES_ROOT.resolve("assets/syscore/sounds.json"));
        assertTrue(sounds.has("machine_hum"));
        assertTrue(sounds.has("relay_click"));
        assertTrue(sounds.has("breaker_trip"));
        assertTrue(sounds.has("ar_build_place"));
        assertTrue(sounds.has("ar_scan_ping"));

        for (String blockId : CORE_BLOCKS) {
            Path bsPath = RESOURCES_ROOT.resolve("assets/syscore/blockstates/" + blockId + ".json");
            assertTrue(Files.exists(bsPath), "Missing blockstate: " + bsPath);
            JsonObject bs = parseJson(bsPath);
            assertTrue(bs.has("variants"), "Blockstate missing variants: " + blockId);
            JsonObject variants = bs.getAsJsonObject("variants");
            for (String facing : List.of("north", "east", "south", "west")) {
                assertTrue(variants.has("active=false,facing=" + facing + ",locked=false"));
                assertTrue(variants.has("active=true,facing=" + facing + ",locked=false"));
                assertTrue(variants.has("active=false,facing=" + facing + ",locked=true"));
                assertTrue(variants.has("active=true,facing=" + facing + ",locked=true"));
            }
        }
    }

    @Test
    void bilingualManualJsonChaptersLoadIntoManualRegistry() throws IOException {
        ManualRegistry registry = new ManualRegistry();
        for (String lang : List.of("de_de", "en_us")) {
            for (String chapterFile : List.of("01_getting_started.json", "02_power_and_data.json", "03_materials_and_machines.json")) {
                Path p = RESOURCES_ROOT.resolve("data/syscore/syscore_manual/" + lang + "/" + chapterFile);
                assertTrue(Files.exists(p), "Missing manual chapter: " + p);
                registry.loadFromJson(lang, Files.readString(p, StandardCharsets.UTF_8));
            }
            List<ManualChapter> chapters = registry.getChapters(lang);
            assertEquals(3, chapters.size());
            assertTrue(chapters.get(0).sortOrder() < chapters.get(1).sortOrder());
            assertTrue(chapters.get(1).sortOrder() < chapters.get(2).sortOrder());
            for (ManualChapter ch : chapters) {
                assertFalse(ch.pages().isEmpty(), "Manual chapter has no pages: " + ch.chapterId());
            }
        }
    }

    @Test
    void survivalLootTablesRecipesAndPickaxeTagsAreValidJson() throws IOException {
        Path pickaxeTag = RESOURCES_ROOT.resolve("data/minecraft/tags/block/mineable/pickaxe.json");
        assertTrue(Files.exists(pickaxeTag), "Missing pickaxe mineable tag");
        assertNotNull(parseJson(pickaxeTag).getAsJsonArray("values"));

        for (String blockId : CORE_BLOCKS) {
            Path lootPath = RESOURCES_ROOT.resolve("data/syscore/loot_table/blocks/" + blockId + ".json");
            assertTrue(Files.exists(lootPath), "Missing block loot table: " + lootPath);
            JsonObject loot = parseJson(lootPath);
            assertTrue(loot.has("pools"), "Loot table missing pools: " + blockId);

            Path recipePath = RESOURCES_ROOT.resolve("data/syscore/recipe/" + blockId + ".json");
            assertTrue(Files.exists(recipePath), "Missing crafting recipe: " + recipePath);
            JsonObject recipe = parseJson(recipePath);
            assertTrue(recipe.has("result"), "Recipe missing result: " + blockId);
        }

        for (String toolId : List.of("syscore_manual", "ar_goggles", "network_tester")) {
            Path recipePath = RESOURCES_ROOT.resolve("data/syscore/recipe/" + toolId + ".json");
            assertTrue(Files.exists(recipePath), "Missing tool crafting recipe: " + recipePath);
            assertTrue(parseJson(recipePath).has("result"));
        }
    }

    @Test
    void baseTextureGeneratorProducesValid16x16Pngs(@TempDir Path tempDir) throws IOException {
        BaseTextureGenerator.generateAll(tempDir);
        for (String fileName : BaseTextureGenerator.GENERATED_FILES) {
            Path png = tempDir.resolve(fileName);
            assertTrue(Files.exists(png), "Generated PNG missing: " + fileName);
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img, "Failed to decode PNG: " + fileName);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
        }
    }

    @Test
    void allBlockAndItemModelsReferenceValid16x16Textures() throws IOException {
        Path blockModelsDir = RESOURCES_ROOT.resolve("assets/syscore/models/block");
        Path itemModelsDir = RESOURCES_ROOT.resolve("assets/syscore/models/item");
        Path texturesRoot = RESOURCES_ROOT.resolve("assets/syscore/textures");

        try (var stream = Files.list(blockModelsDir)) {
            List<Path> blockModels = stream.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(36, blockModels.size(), "Expected 36 block models (12 blocks x 3 states)");
            for (Path modelPath : blockModels) {
                JsonObject model = parseJson(modelPath);
                JsonObject textures = model.getAsJsonObject("textures");
                assertNotNull(textures, "Missing textures object in " + modelPath);
                for (String key : textures.keySet()) {
                    String ref = textures.get(key).getAsString();
                    assertTrue(ref.startsWith("syscore:"), "Unexpected texture namespace in " + modelPath + ": " + ref);
                    Path pngPath = texturesRoot.resolve(ref.substring("syscore:".length()) + ".png");
                    assertTrue(Files.exists(pngPath), "Missing referenced block texture: " + pngPath + " (from " + modelPath + ")");
                    BufferedImage img = ImageIO.read(pngPath.toFile());
                    assertNotNull(img, "Failed to decode PNG: " + pngPath);
                    assertEquals(16, img.getWidth(), "Texture width must be 16: " + pngPath);
                    assertEquals(16, img.getHeight(), "Texture height must be 16: " + pngPath);
                }
            }
        }

        try (var stream = Files.list(itemModelsDir)) {
            List<Path> itemModels = stream.filter(p -> p.toString().endsWith(".json")).toList();
            assertFalse(itemModels.isEmpty(), "Expected item models");
            for (Path modelPath : itemModels) {
                JsonObject model = parseJson(modelPath);
                JsonObject textures = model.getAsJsonObject("textures");
                assertNotNull(textures, "Missing textures object in " + modelPath);
                for (String key : textures.keySet()) {
                    String ref = textures.get(key).getAsString();
                    assertTrue(ref.startsWith("syscore:"), "Unexpected texture namespace in " + modelPath + ": " + ref);
                    Path pngPath = texturesRoot.resolve(ref.substring("syscore:".length()) + ".png");
                    assertTrue(Files.exists(pngPath), "Missing referenced item texture: " + pngPath + " (from " + modelPath + ")");
                    BufferedImage img = ImageIO.read(pngPath.toFile());
                    assertNotNull(img, "Failed to decode PNG: " + pngPath);
                    assertEquals(16, img.getWidth(), "Texture width must be 16: " + pngPath);
                    assertEquals(16, img.getHeight(), "Texture height must be 16: " + pngPath);
                }
            }
        }
    }

    @Test
    void materialTemplateTexturesAreNeutralGrayscale() throws IOException {
        Path itemTexDir = RESOURCES_ROOT.resolve("assets/syscore/textures/item");
        for (String name : List.of("material_ingot.png", "material_dust.png", "material_ore.png",
                "material_plate.png", "material_wire.png", "material_wafer.png")) {
            BufferedImage img = ImageIO.read(itemTexDir.resolve(name).toFile());
            assertNotNull(img, "Missing material template: " + name);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
            int opaquePixels = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    int a = (argb >>> 24) & 0xFF;
                    if (a > 0) {
                        opaquePixels++;
                        int r = (argb >>> 16) & 0xFF;
                        int g = (argb >>> 8) & 0xFF;
                        int b = argb & 0xFF;
                        assertTrue(r == g && g == b,
                                "Non-grayscale pixel in " + name + " at (" + x + "," + y + "): rgb(" + r + "," + g + "," + b + ")");
                    }
                }
            }
            assertTrue(opaquePixels >= 40, "Material template too empty: " + name);
        }
    }

    private static JsonObject parseJson(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonObject obj = GSON.fromJson(raw, JsonObject.class);
        assertNotNull(obj, "Parsed JSON was null: " + path);
        return obj;
    }
}
