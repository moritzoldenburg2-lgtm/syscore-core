package de.mts.syscore;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.platform.assets.BaseTextureGenerator;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.OreMaterial;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AssetIntegrityTest {

    private static final Gson GSON = new Gson();
    private static final Path MAIN_RES = Path.of("src/main/resources");
    private static final Path GEN_RES = Path.of("src/generated/resources");

    private static final List<String> CONDUIT_BLOCKS = List.of(
            "power_cable_230v", "copper_data_cable", "basic_fluid_pipe", "cable_tray"
    );

    private static final List<String> DIRECTIONAL_MACHINE_BLOCKS = List.of(
            "creative_power_source", "basic_fluid_tank",
            "wood_extractor",
            "crusher", "plate_bender", "wiremill", "electric_furnace", "assembler",
            "arc_smelter", "fluid_caster", "electrolyzer", "chemical_reactor", "cryo_separator", "nuclear_cell",
            "extended_workbench", "autocrafter"
    );

    private static final List<String> SURVIVAL_CORE_BLOCKS = List.of(
            "power_cable_230v", "copper_data_cable", "basic_fluid_pipe", "cable_tray",
            "basic_fluid_tank",
            "wood_extractor",
            "crusher", "plate_bender", "wiremill", "electric_furnace", "assembler",
            "arc_smelter", "fluid_caster", "electrolyzer", "chemical_reactor", "cryo_separator", "nuclear_cell",
            "extended_workbench", "autocrafter"
    );

    private static Path resolveResource(String relative) {
        Path main = MAIN_RES.resolve(relative);
        if (Files.exists(main)) {
            return main;
        }
        return GEN_RES.resolve(relative);
    }

    @Test
    void localizationFilesHaveExactKeyParityAndCoverAllOresAndElements() throws IOException {
        JsonObject de = parseJson(resolveResource("assets/syscore/lang/de_de.json"));
        JsonObject en = parseJson(resolveResource("assets/syscore/lang/en_us.json"));

        assertEquals(de.keySet(), en.keySet(), "de_de.json and en_us.json must have 100% key parity");
        assertFalse(de.keySet().isEmpty());

        for (var mat : MaterialRegistry.getInstance().getAllMaterials()) {
            String key = "material.syscore." + mat.id();
            assertTrue(de.has(key), "Missing German translation for material: " + key);
            assertTrue(en.has(key), "Missing English translation for material: " + key);
        }

        for (OreMaterial ore : OreMaterial.values()) {
            if (ore.hasStoneOre()) {
                assertTrue(de.has("block.syscore." + ore.stoneBlockId()));
                assertTrue(en.has("block.syscore." + ore.stoneBlockId()));
            }
            if (ore.hasDeepslateOre()) {
                assertTrue(de.has("block.syscore." + ore.deepslateBlockId()));
                assertTrue(en.has("block.syscore." + ore.deepslateBlockId()));
            }
        }

        for (ChemicalElement el : ChemicalElement.values()) {
            for (ElementForm form : el.registeredForms()) {
                String regId = form.formatRegistryId(el.id());
                if (form.kind() == ElementForm.FormKind.BLOCK) {
                    assertTrue(de.has("block.syscore." + regId), "Missing block key: " + regId);
                } else if (form.kind() == ElementForm.FormKind.ITEM) {
                    assertTrue(de.has("item.syscore." + regId), "Missing item key: " + regId);
                } else if (form.kind() == ElementForm.FormKind.FLUID) {
                    assertTrue(de.has("fluid.syscore." + regId), "Missing fluid key: " + regId);
                    assertTrue(de.has("item.syscore." + regId + "_bucket"), "Missing bucket key: " + regId);
                } else if (form.kind() == ElementForm.FormKind.GAS) {
                    assertTrue(de.has("fluid.syscore." + regId), "Missing gas key: " + regId);
                }
            }
        }
    }

    @Test
    void soundsAndAllCoreAndGeneratedBlockstatesAreValidJson() throws IOException {
        JsonObject sounds = parseJson(MAIN_RES.resolve("assets/syscore/sounds.json"));
        assertTrue(sounds.has("machine_hum"));
        assertTrue(sounds.has("relay_click"));
        assertTrue(sounds.has("breaker_trip"));
        assertTrue(sounds.has("ar_build_place"));
        assertTrue(sounds.has("ar_scan_ping"));

        // 3D 6-Way Conduits & Cable Tray use multipart blockstates (core + 6 directional arms across idle/active/locked)
        for (String conduitId : CONDUIT_BLOCKS) {
            Path bsPath = MAIN_RES.resolve("assets/syscore/blockstates/" + conduitId + ".json");
            assertTrue(Files.exists(bsPath), "Missing conduit blockstate: " + bsPath);
            JsonObject bs = parseJson(bsPath);
            assertTrue(bs.has("multipart"), "Conduit blockstate must use 6-way multipart: " + conduitId);
            assertEquals(21, bs.getAsJsonArray("multipart").size(), "Expected 3*(1 core + 6 arms) = 21 multipart rules");
        }

        for (String blockId : DIRECTIONAL_MACHINE_BLOCKS) {
            Path bsPath = MAIN_RES.resolve("assets/syscore/blockstates/" + blockId + ".json");
            assertTrue(Files.exists(bsPath), "Missing blockstate: " + bsPath);
            JsonObject bs = parseJson(bsPath);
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
        List<String> chapterFiles = List.of(
                "01_getting_started.json",
                "02_workbench_and_autocrafter.json",
                "03_power_and_cabling.json",
                "04_machines_and_processing.json",
                "05_fluids_and_elements.json"
        );
        for (String lang : List.of("de_de", "en_us")) {
            for (String chapterFile : chapterFiles) {
                Path p = MAIN_RES.resolve("data/syscore/syscore_manual/" + lang + "/" + chapterFile);
                assertTrue(Files.exists(p), "Missing manual chapter: " + p);
                registry.loadFromJson(lang, Files.readString(p, StandardCharsets.UTF_8));
            }
            List<ManualChapter> chapters = registry.getChapters(lang);
            assertEquals(5, chapters.size());
            for (ManualChapter ch : chapters) {
                assertFalse(ch.pages().isEmpty());
                assertTrue(ch.pages().get(0).iconItemId().isPresent(), "Hero item icon expected on page 1 of " + ch.chapterId());
            }
        }
    }

    @Test
    void survivalLootTablesRecipesPickaxeTagsAndNoDuplicateVanillaItems() throws IOException {
        Path pickaxeTag = resolveResource("data/minecraft/tags/block/mineable/pickaxe.json");
        assertTrue(Files.exists(pickaxeTag), "Missing pickaxe mineable tag");
        assertNotNull(parseJson(pickaxeTag).getAsJsonArray("values"));

        for (String blockId : SURVIVAL_CORE_BLOCKS) {
            assertTrue(Files.exists(resolveResource("data/syscore/loot_table/blocks/" + blockId + ".json")),
                    "Missing loot table for " + blockId);
            assertTrue(Files.exists(resolveResource("data/syscore/recipe/" + blockId + ".json")),
                    "Missing Survival crafting recipe for " + blockId);
        }

        for (String toolId : List.of("wrench", "power_splice_muffe", "syscore_manual", "ar_goggles", "network_tester", "gas_canister", "empty_ampoule")) {
            Path recipePath = resolveResource("data/syscore/recipe/" + toolId + ".json");
            assertTrue(Files.exists(recipePath), "Missing tool/container recipe: " + recipePath);
            assertTrue(parseJson(recipePath).has("result"));
        }

        // Removed blocks (400V cable, FE converter, Solid Fuel Generator, Basic Network Switch) must not exist anywhere
        assertFalse(Files.exists(resolveResource("assets/syscore/items/fe_converter.json")));
        assertFalse(Files.exists(resolveResource("assets/syscore/items/universal_cable_400v.json")));
        assertFalse(Files.exists(resolveResource("assets/syscore/items/solid_fuel_generator.json")));
        assertFalse(Files.exists(resolveResource("assets/syscore/items/basic_network_switch.json")));
        assertFalse(Files.exists(resolveResource("assets/syscore/blockstates/solid_fuel_generator.json")));
        assertFalse(Files.exists(resolveResource("assets/syscore/blockstates/basic_network_switch.json")));
        assertFalse(Files.exists(resolveResource("data/syscore/recipe/solid_fuel_generator.json")));
        assertFalse(Files.exists(resolveResource("data/syscore/recipe/basic_network_switch.json")));
        assertFalse(Files.exists(resolveResource("data/syscore/loot_table/blocks/solid_fuel_generator.json")));
        assertFalse(Files.exists(resolveResource("data/syscore/loot_table/blocks/basic_network_switch.json")));

        // Duplicate Vanilla items must never exist in either main or generated resources
        for (String forbidden : List.of("iron_ingot", "raw_iron", "iron_nugget", "iron_block", "raw_iron_block",
                "copper_ingot", "raw_copper", "copper_block", "raw_copper_block",
                "gold_ingot", "raw_gold", "gold_nugget", "gold_block", "raw_gold_block")) {
            assertFalse(Files.exists(MAIN_RES.resolve("assets/syscore/items/" + forbidden + ".json")));
            assertFalse(Files.exists(GEN_RES.resolve("assets/syscore/items/" + forbidden + ".json")),
                    "Forbidden duplicate Vanilla item generated: " + forbidden);
        }
    }

    @Test
    void baseTextureGeneratorAndPythonMasterTemplatesAreValid16x16Pngs(@TempDir Path tempDir) throws IOException {
        BaseTextureGenerator.generateAll(tempDir);
        for (String fileName : BaseTextureGenerator.GENERATED_FILES) {
            BufferedImage img = ImageIO.read(tempDir.resolve(fileName).toFile());
            assertNotNull(img);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
        }

        Path templatesDir = Path.of("tools/templates");
        assertTrue(Files.exists(templatesDir), "Missing tools/templates directory");
        try (var stream = Files.list(templatesDir)) {
            List<Path> tpls = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertTrue(tpls.size() >= 25, "Expected >= 25 master JAPPA templates");
            for (Path tpl : tpls) {
                BufferedImage img = ImageIO.read(tpl.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        int a = (argb >>> 24) & 0xFF;
                        assertTrue(a == 0 || a == 255, "No AA allowed in master template: " + tpl);
                        if (a > 0) {
                            assertNotEquals(0x000000, argb & 0x00FFFFFF, "No #000000 allowed in template: " + tpl);
                        }
                    }
                }
            }
        }
    }

    @Test
    void allMainAndGeneratedModelsReferenceValid16x16TexturesWithZeroBlackAndZeroAA() throws IOException {
        Path texturesRoot = MAIN_RES.resolve("assets/syscore/textures");

        List<Path> allModelDirs = List.of(
                MAIN_RES.resolve("assets/syscore/models/block"),
                GEN_RES.resolve("assets/syscore/models/block"),
                MAIN_RES.resolve("assets/syscore/models/item"),
                GEN_RES.resolve("assets/syscore/models/item")
        );

        for (Path dir : allModelDirs) {
            if (!Files.exists(dir)) continue;
            try (var stream = Files.list(dir)) {
                for (Path modelPath : stream.filter(p -> p.toString().endsWith(".json")).toList()) {
                    JsonObject model = parseJson(modelPath);
                    JsonObject textures = model.getAsJsonObject("textures");
                    assertNotNull(textures, "Missing textures in " + modelPath);
                    for (String key : textures.keySet()) {
                        String ref = textures.get(key).getAsString();
                        if ("minecraft:block/water_still".equals(ref)) {
                            continue; // Particle reference for LiquidBlock
                        }
                        assertTrue(ref.startsWith("syscore:"), "Unexpected namespace in " + modelPath + ": " + ref);
                        Path pngPath = texturesRoot.resolve(ref.substring("syscore:".length()) + ".png");
                        assertTrue(Files.exists(pngPath), "Missing texture " + pngPath + " referenced by " + modelPath);
                        BufferedImage img = ImageIO.read(pngPath.toFile());
                        assertNotNull(img);
                        assertEquals(16, img.getWidth());
                        assertEquals(16, img.getHeight());
                    }
                }
            }
        }

        // Lint every single block and item PNG in assets/syscore/textures/
        Set<Integer> inactiveAllowedSteel = Set.of(0xFF27303E, 0xFF414E61, 0xFF65768F);
        try (var stream = Files.list(texturesRoot.resolve("block"))) {
            List<Path> blockPngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertTrue(blockPngs.size() >= 88, "Expected >= 88 block PNGs");
            for (Path png : blockPngs) {
                String fname = png.getFileName().toString();
                BufferedImage img = ImageIO.read(png.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
                boolean isInactiveChassis = fname.startsWith("chassis_tier1");
                boolean isCutoutBlock = fname.startsWith("basic_fluid_tank_")
                        || fname.equals("rubber_sapling.png")
                        || fname.equals("rubber_leaves.png");
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        int a = (argb >>> 24) & 0xFF;
                        if (isCutoutBlock) {
                            assertTrue(a == 0 || a == 255, "No semi-transparent AA allowed in cutout block PNG: " + png);
                        } else {
                            assertEquals(255, a, "Non-cutout block PNG must be 100% opaque: " + png);
                        }
                        if (a > 0) {
                            assertNotEquals(0x000000, argb & 0x00FFFFFF, "Pure #000000 forbidden in " + png);
                        }
                        if (isInactiveChassis) {
                            assertTrue(inactiveAllowedSteel.contains(argb));
                        }
                    }
                }
            }
        }

        // Verify cutout sight-glass transparency on BasicFluidTank & symmetric 4x4px square pads on ExtendedWorkbench
        BufferedImage tankFront = ImageIO.read(texturesRoot.resolve("block/basic_fluid_tank_front.png").toFile());
        assertEquals(0, (tankFront.getRGB(8, 8) >>> 24) & 0xFF, "BasicFluidTank sight-glass center must be cutout transparent");
        BufferedImage wbTop = ImageIO.read(texturesRoot.resolve("block/extended_workbench_top.png").toFile());
        assertEquals(0xFF3B281B, wbTop.getRGB(5, 3), "Extended Workbench vertical groove x=5 must separate 4x4 square pads");
        assertEquals(0xFF3B281B, wbTop.getRGB(10, 3), "Extended Workbench vertical groove x=10 must separate 4x4 square pads");
        assertEquals(0xFF3B281B, wbTop.getRGB(3, 5), "Extended Workbench horizontal groove y=5 must separate 4x4 square pads");
        assertEquals(0xFF3B281B, wbTop.getRGB(3, 10), "Extended Workbench horizontal groove y=10 must separate 4x4 square pads");

        try (var stream = Files.list(texturesRoot.resolve("item"))) {
            List<Path> itemPngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertTrue(itemPngs.size() >= 260, "Expected >= 260 pre-baked JAPPA 16x16 item PNGs");
            for (Path png : itemPngs) {
                BufferedImage img = ImageIO.read(png.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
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

        // Overhauled AR Goggles verification: 16x16 item sprite + 64x32 3D humanoid equipment model & texture
        BufferedImage goggles = ImageIO.read(texturesRoot.resolve("item/ar_goggles.png").toFile());
        assertEquals(0, (goggles.getRGB(8, 10) >>> 24) & 0xFF, "AR Goggles item must have open nose-bridge arch cutout");
        assertEquals(255, (goggles.getRGB(3, 2) >>> 24) & 0xFF, "AR Goggles item must have left angled temple arm");
        assertEquals(255, (goggles.getRGB(12, 2) >>> 24) & 0xFF, "AR Goggles item must have symmetric right angled temple arm");

        assertTrue(Files.exists(MAIN_RES.resolve("assets/syscore/equipment/ar_goggles.json")),
                "Missing 3D EquipmentAsset definition for AR Goggles");
        BufferedImage humanoidGoggles = ImageIO.read(texturesRoot.resolve("entity/equipment/humanoid/ar_goggles.png").toFile());
        assertEquals(64, humanoidGoggles.getWidth());
        assertEquals(32, humanoidGoggles.getHeight());
        assertEquals(0, (humanoidGoggles.getRGB(11, 12) >>> 24) & 0xFF, "Humanoid AR Goggles must leave nose bridge uncovered");
        assertEquals(255, (humanoidGoggles.getRGB(9, 11) >>> 24) & 0xFF, "Humanoid AR Goggles must cover left eye with HUD lens");
        assertEquals(255, (humanoidGoggles.getRGB(14, 11) >>> 24) & 0xFF, "Humanoid AR Goggles must cover right eye with HUD lens");
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                int argb = humanoidGoggles.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                assertTrue(a == 0 || a == 255);
                if (a > 0) {
                    assertNotEquals(0x000000, argb & 0x00FFFFFF);
                }
            }
        }

        // Industrial Slate GUI theme & screen linting
        assertEquals(0xFF191F28, SysCoreUiTheme.BORDER_DEEP);
        assertEquals(0xFF3B8DF8, SysCoreUiTheme.ACCENT_CORE);
        Path screenDir = Path.of("src/main/java/de/mts/syscore/platform/client/screen");
        try (var stream = Files.list(screenDir)) {
            for (Path screenJava : stream.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = Files.readString(screenJava, StandardCharsets.UTF_8);
                assertFalse(src.contains("Button.builder("));
                assertFalse(src.toUpperCase().contains("C6C6C6"));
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
