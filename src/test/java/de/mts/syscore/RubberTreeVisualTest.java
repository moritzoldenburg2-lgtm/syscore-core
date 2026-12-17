package de.mts.syscore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Guards the Vanilla-JAPPA rules for the rubber tree wood set (design-system.md, "Naturblöcke"). */
class RubberTreeVisualTest {

    private static final Path TEX = Path.of("src/main/resources/assets/syscore/textures/block");
    private static final Path GEN = Path.of("src/generated/resources/assets/syscore");

    private static BufferedImage read(String name) throws IOException {
        return ImageIO.read(TEX.resolve(name).toFile());
    }

    @Test
    void leavesAreGrayscaleWithCutouts() throws IOException {
        BufferedImage img = read("rubber_leaves.png");
        assertEquals(16, img.getWidth());
        assertEquals(16, img.getHeight());
        int transparent = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                if (a == 0) {
                    transparent++;
                    continue;
                }
                assertEquals(255, a, "no half transparency");
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                assertTrue(r == g && g == b, "leaves must be grayscale (tinted at runtime) at " + x + "," + y);
                assertTrue(r >= 110 && r <= 235, "gray level out of range at " + x + "," + y);
            }
        }
        double ratio = transparent / 256.0;
        assertTrue(ratio >= 0.18 && ratio <= 0.27, "transparent ratio " + ratio);
    }

    @Test
    void planksHaveFourBoardsWithGrooveRows() throws IOException {
        BufferedImage img = read("rubber_planks.png");
        int[] grooveRows = {3, 7, 11, 15};
        for (int gy : grooveRows) {
            long dark = 0;
            for (int x = 0; x < 16; x++) {
                int rgb = img.getRGB(x, gy) & 0xFFFFFF;
                if (rgb == 0x8E7756 || rgb == 0xA68D68) dark++;
            }
            assertEquals(16, dark, "groove row y=" + gy + " must consist of grooves stage 1/2");
        }
        // board interiors are never made up only of groove colours (no corrugation)
        for (int by = 0; by < 4; by++) {
            for (int dy = 0; dy < 3; dy++) {
                int y = by * 4 + dy;
                long bright = 0;
                for (int x = 0; x < 16; x++) {
                    int rgb = img.getRGB(x, y) & 0xFFFFFF;
                    if (rgb == 0xBFA57D || rgb == 0xD1BA93) bright++;
                }
                assertTrue(bright >= 10, "board row " + y + " should be mostly stage 3/4");
            }
        }
    }

    @Test
    void leavesModelUsesTintedVanillaParent() throws IOException {
        JsonObject model = JsonParser.parseString(Files.readString(
                GEN.resolve("models/block/rubber_leaves.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:block/leaves", model.get("parent").getAsString());
        assertEquals("minecraft:cutout_mipped", model.get("render_type").getAsString());
        assertEquals("syscore:block/rubber_leaves", model.getAsJsonObject("textures").get("all").getAsString());

        JsonObject item = JsonParser.parseString(Files.readString(
                GEN.resolve("items/rubber_leaves.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject m = item.getAsJsonObject("model");
        assertEquals("minecraft:constant", m.getAsJsonArray("tints").get(0).getAsJsonObject().get("type").getAsString());
    }

    @Test
    void woodTexturesContainNoPureBlack() throws IOException {
        for (String n : new String[]{"rubber_log", "rubber_log_top", "stripped_rubber_log", "stripped_rubber_log_top",
                "rubber_resin_log_dry", "rubber_resin_log_wet", "rubber_planks"}) {
            BufferedImage img = read(n + ".png");
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    assertEquals(255, argb >>> 24, n + " must be fully opaque");
                    assertNotEquals(0x000000, argb & 0xFFFFFF, n + " has #000000");
                }
            }
        }
    }
}
