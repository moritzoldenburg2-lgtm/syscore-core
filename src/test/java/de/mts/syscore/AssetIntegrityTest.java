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
            assertTrue(variants.has("active=false,locked=false"));
            assertTrue(variants.has("active=true,locked=false"));
            assertTrue(variants.has("active=false,locked=true"));
            assertTrue(variants.has("active=true,locked=true"));
        }
    }

    @Test
    void bilingualManualJsonChaptersLoadIntoManualRegistry() throws IOException {
        ManualRegistry registry = new ManualRegistry();
        for (String lang : List.of("de_de", "en_us")) {
            for (String chapterFile : List.of("01_getting_started.json", "02_power_and_data.json")) {
                Path p = RESOURCES_ROOT.resolve("data/syscore/syscore_manual/" + lang + "/" + chapterFile);
                assertTrue(Files.exists(p), "Missing manual chapter: " + p);
                registry.loadFromJson(lang, Files.readString(p, StandardCharsets.UTF_8));
            }
            List<ManualChapter> chapters = registry.getChapters(lang);
            assertEquals(2, chapters.size());
            assertTrue(chapters.get(0).sortOrder() < chapters.get(1).sortOrder());
            for (ManualChapter ch : chapters) {
                assertFalse(ch.pages().isEmpty(), "Manual chapter has no pages: " + ch.chapterId());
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

    private static JsonObject parseJson(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonObject obj = GSON.fromJson(raw, JsonObject.class);
        assertNotNull(obj, "Parsed JSON was null: " + path);
        return obj;
    }
}
