package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.platform.assets.BaseTextureGenerator;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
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

        for (var mat : MaterialRegistry.getInstance().getAllMaterials()) {
            String key = "material.syscore." + mat.id();
            assertTrue(de.has(key), "Missing German translation for material: " + key);
            assertTrue(en.has(key), "Missing English translation for material: " + key);
        }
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

        for (String toolId : List.of("syscore_manual", "ar_goggles", "network_tester", "gas_cylinder")) {
            Path recipePath = RESOURCES_ROOT.resolve("data/syscore/recipe/" + toolId + ".json");
            assertTrue(Files.exists(recipePath), "Missing tool crafting recipe: " + recipePath);
            assertTrue(parseJson(recipePath).has("result"));
        }

        // Duplicate Vanilla Iron/Copper/Gold Ingots & Raw Ores must NOT exist in SysCore item definitions
        for (String removed : List.of("iron_ingot", "iron_ore", "copper_ingot", "copper_ore", "gold_ingot", "gold_ore")) {
            assertFalse(Files.exists(RESOURCES_ROOT.resolve("assets/syscore/items/" + removed + ".json")),
                    "Duplicate Vanilla item definition must be removed: " + removed);
        }

        // Every active non-Vanilla material form (including all 12 filled Gas Cylinders and all Metal Buckets)
        // must have a valid client item definition JSON and bilingual translations
        JsonObject de = parseJson(RESOURCES_ROOT.resolve("assets/syscore/lang/de_de.json"));
        JsonObject en = parseJson(RESOURCES_ROOT.resolve("assets/syscore/lang/en_us.json"));
        assertTrue(Files.exists(RESOURCES_ROOT.resolve("assets/syscore/items/gas_cylinder.json")));
        assertTrue(de.has("item.syscore.gas_cylinder"));
        assertTrue(en.has("item.syscore.gas_cylinder"));

        for (var mat : MaterialRegistry.getInstance().getActiveMaterials()) {
            for (var form : mat.forms()) {
                if (MaterialRegistry.getVanillaItemOverride(mat.id(), form).isPresent()) {
                    continue;
                }
                String itemPath = MaterialRegistry.getSysCoreItemPath(mat.id(), form);
                Path itemDef = RESOURCES_ROOT.resolve("assets/syscore/items/" + itemPath + ".json");
                assertTrue(Files.exists(itemDef), "Missing client item JSON for " + itemPath);
                assertTrue(de.has("item.syscore." + itemPath), "Missing de_de key for " + itemPath);
                assertTrue(en.has("item.syscore." + itemPath), "Missing en_us key for " + itemPath);
            }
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
    void materialTemplateTexturesAreNeutralGrayscale5Step() throws IOException {
        Path itemTexDir = RESOURCES_ROOT.resolve("assets/syscore/textures/item");
        for (String name : List.of("material_ingot.png", "material_dust.png", "material_ore.png",
                "material_plate.png", "material_wire.png", "material_wafer.png",
                "gas_cylinder_window.png", "liquid_bucket_overlay.png")) {
            BufferedImage img = ImageIO.read(itemTexDir.resolve(name).toFile());
            assertNotNull(img, "Missing material template: " + name);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
            int opaquePixels = 0;
            Set<Integer> levels = new HashSet<>();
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
                        assertTrue(r > 0, "Pure #000000 outline forbidden in " + name);
                        levels.add(r);
                    }
                }
            }
            assertTrue(opaquePixels >= 12, "Material template too empty: " + name);
            assertEquals(5, levels.size(), "Material template must use exact 5-step brightness system: " + name);
        }
    }

    @Test
    void industrialSlateDesignRulesAndAll58TexturesPassAgentLinting() throws IOException {
        // 1. Design rule files exist and define the graduated Industrial Slate specification
        Path designRules = Path.of("DESIGN_RULES.md");
        Path agentsMd = Path.of("AGENTS.md");
        Path workspaceRule = Path.of(".agents/rules/design-system.md");
        assertTrue(Files.exists(designRules), "Missing DESIGN_RULES.md");
        assertTrue(Files.exists(agentsMd), "Missing AGENTS.md");
        assertTrue(Files.exists(workspaceRule), "Missing .agents/rules/design-system.md");
        String rulesText = Files.readString(workspaceRule, StandardCharsets.UTF_8);
        assertTrue(rulesText.contains("Industrial Slate"));
        assertTrue(rulesText.contains("2-Klassen-Modell"));
        assertTrue(rulesText.contains("Hybrid-Prinzip"));

        // 2. All 58 PNG textures (44 block + 14 item) satisfy zero #000000, zero AA, darkened block corners, and calm inactive sides
        Path blockTexDir = RESOURCES_ROOT.resolve("assets/syscore/textures/block");
        Path itemTexDir = RESOURCES_ROOT.resolve("assets/syscore/textures/item");
        Set<Integer> inactiveAllowedSteel = Set.of(0xFF27303E, 0xFF414E61, 0xFF65768F);

        try (var stream = Files.list(blockTexDir)) {
            List<Path> blockPngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertEquals(44, blockPngs.size());
            for (Path png : blockPngs) {
                BufferedImage img = ImageIO.read(png.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
                boolean isInactiveChassis = png.getFileName().toString().startsWith("chassis_tier1");
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        int a = (argb >>> 24) & 0xFF;
                        assertEquals(255, a, "Block texture must be 100% opaque (no AA): " + png);
                        assertNotEquals(0x000000, argb & 0x00FFFFFF, "Pure #000000 forbidden in " + png);
                        if (isInactiveChassis) {
                            assertTrue(inactiveAllowedSteel.contains(argb),
                                    "Inactive side " + png.getFileName() + " must only use Steel steps 1..3, got "
                                            + String.format("0x%08X", argb));
                        }
                    }
                }
                // Darkened corner pixels (Stufe 1 Outline #27303E) for optical micro-chamfer grid
                assertEquals(0xFF27303E, img.getRGB(0, 0), "Top-left corner must be darkened #27303E: " + png);
                assertEquals(0xFF27303E, img.getRGB(15, 0), "Top-right corner must be darkened #27303E: " + png);
                assertEquals(0xFF27303E, img.getRGB(0, 15), "Bottom-left corner must be darkened #27303E: " + png);
                assertEquals(0xFF27303E, img.getRGB(15, 15), "Bottom-right corner must be darkened #27303E: " + png);
            }
        }

        // Criterion 2 (Material-Echtheit bei Hybrid-Blöcken): Extended Workbench preserves warm hardwood surface + steel frame
        for (String wbTex : List.of("extended_workbench_top.png", "extended_workbench_front.png", "extended_workbench_side.png")) {
            BufferedImage wbImg = ImageIO.read(blockTexDir.resolve(wbTex).toFile());
            int woodPixels = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int rgb = wbImg.getRGB(x, y) & 0x00FFFFFF;
                    int r = (rgb >>> 16) & 0xFF;
                    int g = (rgb >>> 8) & 0xFF;
                    int b = rgb & 0xFF;
                    if (r > g + 15 && g > b + 10) {
                        woodPixels++;
                    }
                }
            }
            assertTrue(woodPixels >= 40, "Hybrid Extended Workbench texture must feature authentic warm wood pixels: " + wbTex);
        }

        try (var stream = Files.list(itemTexDir)) {
            List<Path> itemPngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertEquals(14, itemPngs.size());
            for (Path png : itemPngs) {
                BufferedImage img = ImageIO.read(png.toFile());
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        int a = (argb >>> 24) & 0xFF;
                        assertTrue(a == 0 || a == 255, "No semi-transparent AA allowed in item sprite: " + png);
                        if (a > 0) {
                            assertNotEquals(0x000000, argb & 0x00FFFFFF, "Pure #000000 forbidden in " + png);
                        }
                    }
                }
            }
        }

        // Criterion 1 (Objekt-Erkennbarkeit vor Zwangsvorlage):
        // AR Goggles must have temple arms + central nose-bridge arch (NOT an iron_helmet);
        // Network Tester must have top protruding probe tip + safety-yellow multimeter body (NOT a round compass).
        BufferedImage goggles = ImageIO.read(itemTexDir.resolve("ar_goggles.png").toFile());
        assertEquals(0, (goggles.getRGB(8, 10) >>> 24) & 0xFF, "AR Goggles must have open nose-bridge arch cutout");
        assertEquals(255, (goggles.getRGB(4, 2) >>> 24) & 0xFF, "AR Goggles must have upper folding temple arm");

        BufferedImage tester = ImageIO.read(itemTexDir.resolve("network_tester.png").toFile());
        assertEquals(255, (tester.getRGB(5, 0) >>> 24) & 0xFF, "Network Tester must feature top protruding test probe tip");
        assertEquals(0, (tester.getRGB(10, 0) >>> 24) & 0xFF, "Network Tester top row must not be a symmetric round compass");

        // Criteria 3 & 5 (Strikte GUI-Einheitlichkeit & Farbdisziplin)
        assertEquals(0xFF191F28, SysCoreUiTheme.BORDER_DEEP);
        assertEquals(0xFF262E3B, SysCoreUiTheme.SLOT_RECESSED);
        assertEquals(0xFF333D4D, SysCoreUiTheme.PANEL_BASE);
        assertEquals(0xFF414D61, SysCoreUiTheme.SURFACE_ELEVATED);
        assertEquals(0xFF4D5B72, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        assertEquals(0xFF5B6B85, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        assertEquals(0xFFF0F5FA, SysCoreUiTheme.TEXT_PRIMARY);
        assertEquals(0xFFA9B7CC, SysCoreUiTheme.TEXT_SECONDARY);
        assertEquals(0xFF234B82, SysCoreUiTheme.ACCENT_DEEP);
        assertEquals(0xFF3B8DF8, SysCoreUiTheme.ACCENT_CORE);
        assertEquals(0xFF79BAFF, SysCoreUiTheme.ACCENT_GLOW);
        assertEquals(0xFF36B34E, SysCoreUiTheme.STATUS_OK);
        assertEquals(0xFFE0A82E, SysCoreUiTheme.STATUS_WARN);
        assertEquals(0xFFE54845, SysCoreUiTheme.STATUS_CRIT);
        assertEquals(0xF0191F28, SysCoreUiTheme.TOOLTIP_BG);

        Path screenDir = Path.of("src/main/java/de/mts/syscore/platform/client/screen");
        try (var stream = Files.list(screenDir)) {
            for (Path screenJava : stream.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = Files.readString(screenJava, StandardCharsets.UTF_8);
                assertFalse(src.contains("Button.builder("),
                        "Screen must use Industrial Slate SysCoreButton instead of vanilla Button.builder: " + screenJava);
                assertFalse(src.toUpperCase().contains("C6C6C6"),
                        "Vanilla gray #C6C6C6 forbidden in Mod-GUIs: " + screenJava);
            }
        }
    }

    private static JsonObject parseJson(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonObject obj = GSON.fromJson(raw, JsonObject.class);
        assertNotNull(obj, "Parsed JSON was null: " + path);
        return obj;
    }
}
