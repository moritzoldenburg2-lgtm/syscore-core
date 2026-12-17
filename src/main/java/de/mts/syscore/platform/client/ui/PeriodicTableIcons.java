package de.mts.syscore.platform.client.ui;

import de.mts.syscore.api.MaterialForm;
import de.mts.syscore.core.material.MaterialState;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Map;

/**
 * Crisp 16x16 JAPPA-shaded pixel-art icons for the Periodic Table Element Inspector window:
 * - Flame icon for Melting Point (Schmelzpunkt)
 * - Solid Block/Ingot icon for SOLID state
 * - Liquid Droplet icon for LIQUID state and FLUID variants
 * - Gas Cloud / Cylinder icons for GAS state and GAS variants
 * - Dynamically tinted 5-step JAPPA sprites for all 8 {@link MaterialForm} variants (zero #000000, top-left lighting).
 */
public final class PeriodicTableIcons {

    private static final int SIZE = 16;

    // 5-step JAPPA Thermal Flame palette (zero #000000)
    private static final Map<Character, Integer> FLAME_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF4A1E1B, // Deep cool-shifted ember outline
            '2', 0xFFE54845, // Outer crimson flame
            '3', 0xFFE0A82E, // Mid amber flame
            '4', 0xFFF7D774, // Inner golden flame
            '5', 0xFFFFF5CC  // Hot core highlight
    );

    // 5-step JAPPA Liquid Droplet palette (Signal-Blau)
    private static final Map<Character, Integer> DROPLET_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF1B2A40, // Outline
            '2', 0xFF234B82, // Deep liquid shadow
            '3', 0xFF3B8DF8, // Core liquid blue
            '4', 0xFF79BAFF, // Top-left refraction
            '5', 0xFFE6F4FF  // Specular droplet glint
    );

    // 5-step JAPPA Solid Block/Stone-Ingot palette (Industrial Steel)
    private static final Map<Character, Integer> SOLID_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF27303E, // Outline
            '2', 0xFF414E61, // Right shaded face
            '3', 0xFF65768F, // Left mid face
            '4', 0xFF93A6C0, // Top lit face
            '5', 0xFFCBD9EB  // Top-left specular ridge
    );

    // 5-step JAPPA Gas Cloud palette
    private static final Map<Character, Integer> GAS_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF27303E, // Outline
            '2', 0xFF4D5B72, // Lower cloud shadow
            '3', 0xFF7B8FA8, // Cloud body
            '4', 0xFFB5C7DE, // Upper cloud highlight
            '5', 0xFFF0F5FA  // Top-left vapor crest
    );

    private static final String[] FLAME_GRID = {
            ".......11.......",
            "......1221......",
            ".....12321......",
            ".....134321.....",
            "....1234321.1...",
            "...12345432121..",
            "..123445432231..",
            "..123455443321..",
            ".1234455543321..",
            ".1233455544321..",
            ".1223455543221..",
            "..12234543221...",
            "..11223432211...",
            "...112222211....",
            ".....111111.....",
            "................"
    };

    private static final String[] DROPLET_GRID = {
            ".......11.......",
            "......1321......",
            ".....14321......",
            "....1443321.....",
            "....1453321.....",
            "...145433321....",
            "..14443333221...",
            "..14433333321...",
            ".1343333332221..",
            ".1343333332221..",
            ".1333333322221..",
            "..13333322221...",
            "..12333222221...",
            "...112222211....",
            ".....111111.....",
            "................"
    };

    // Isometric 3D solid cube / ingot block
    private static final String[] SOLID_BLOCK_GRID = {
            "................",
            "......1111......",
            "....11444411....",
            "..114554444411..",
            ".14544444444421.",
            ".13444444444221.",
            ".13334444442221.",
            ".13333344222221.",
            ".13333311222221.",
            ".13333312222221.",
            ".13333312222221.",
            ".1233331222221..",
            "..11333122211...",
            "....1131211.....",
            "......111.......",
            "................"
    };

    private static final String[] GAS_CLOUD_GRID = {
            "................",
            "................",
            "......1111......",
            "....11455411....",
            "...1454444321...",
            ".11444444333211.",
            "1454444443333321",
            "1444444333333221",
            "1344433333322221",
            ".12333333222221.",
            "..111222222111..",
            ".....111111.....",
            "...11......11...",
            "..1421....1321..",
            "...11......11...",
            "................"
    };

    // Form silhouettes for dynamic 5-step JAPPA material tinting
    private static final String[] FORM_ORE_GRID = {
            "................",
            "..11111.........",
            ".145543111......",
            ".145444343111...",
            "14444443443321..",
            "143344333433321.",
            "133333322233221.",
            "132333222112221.",
            "132233221111221.",
            "122221111443321.",
            "1232211134343221",
            ".122221123332111",
            "..1111..12322111",
            ".........122111.",
            "..........1111..",
            "................"
    };

    private static final String[] FORM_DUST_GRID = {
            "................",
            "................",
            "................",
            ".......11.......",
            "......1451......",
            ".....145431.....",
            "....14543421....",
            "...1443432221...",
            "..144332432321..",
            "..133433322221..",
            "..123423232211..",
            "...1233222221...",
            "....11222211....",
            "......1111......",
            "................",
            "................"
    };

    private static final String[] FORM_INGOT_GRID = {
            "................",
            "................",
            "..........11....",
            ".......111441...",
            "....1114554431..",
            ".11145444443321.",
            "1444444444333321",
            "1444444433332321",
            "1434444333222221",
            "1333443222223321",
            "123342222233211.",
            ".123422222111...",
            "..12321111......",
            "...1111.........",
            "................",
            "................"
    };

    private static final String[] FORM_PLATE_GRID = {
            "................",
            "................",
            ".........11.....",
            "........1441....",
            "......1145541...",
            ".....145444331..",
            "...114444433321.",
            "..14444433332221",
            ".14444333332221.",
            "..134333322221..",
            "...1333322221...",
            "....1232221.....",
            ".....12221......",
            "......11........",
            "................",
            "................"
    };

    private static final String[] FORM_WIRE_GRID = {
            "................",
            "....1111111.....",
            "..11455443311...",
            ".1454321112341..",
            ".14321....13421.",
            "14421......1331.",
            "14321......1321.",
            "13321......1221.",
            ".13321....12321.",
            ".1233211112321..",
            "..112333332211..",
            "....11111111321.",
            "...........1431.",
            ".........11431..",
            "........14321...",
            "........1111...."
    };

    private static final String[] FORM_WAFER_GRID = {
            "................",
            ".....111111.....",
            "...1145443311...",
            "..145542424321..",
            ".14424242424321.",
            ".14343434332321.",
            "144242424232231.",
            "143434343323221.",
            "132424232322221.",
            "133334333232221.",
            ".1323232322221..",
            ".1233332322221..",
            "..12223222211...",
            "...111111111....",
            "................",
            "................"
    };

    private PeriodicTableIcons() {
    }

    public static void drawMeltingPointFlame(GuiGraphicsExtractor gui, int x, int y) {
        drawGrid(gui, x, y, FLAME_GRID, FLAME_PALETTE);
    }

    public static void drawStateIcon(GuiGraphicsExtractor gui, int x, int y, MaterialState state) {
        switch (state) {
            case SOLID -> drawGrid(gui, x, y, SOLID_BLOCK_GRID, SOLID_PALETTE);
            case LIQUID -> drawGrid(gui, x, y, DROPLET_GRID, DROPLET_PALETTE);
            case GAS -> drawGrid(gui, x, y, GAS_CLOUD_GRID, GAS_PALETTE);
        }
    }

    /**
     * Renders a 16x16 JAPPA 5-step tinted sprite for any {@link MaterialForm} (Items, Fluids, or Gases)
     * derived from the element's characteristic RGB color.
     */
    public static void drawTintedFormIcon(GuiGraphicsExtractor gui, int x, int y, MaterialForm form, int elementColorHex) {
        Map<Character, Integer> ramp = buildJappaRamp(elementColorHex);
        String[] grid = form == MaterialForm.ORE ? FORM_ORE_GRID
                : form == MaterialForm.DUST ? FORM_DUST_GRID
                : form == MaterialForm.INGOT ? FORM_INGOT_GRID
                : form == MaterialForm.PLATE ? FORM_PLATE_GRID
                : form == MaterialForm.WIRE ? FORM_WIRE_GRID
                : form == MaterialForm.WAFER ? FORM_WAFER_GRID
                : form == MaterialForm.FLUID ? DROPLET_GRID
                : form == MaterialForm.GAS ? GAS_CLOUD_GRID
                : FORM_INGOT_GRID; // add-on forms fall back to the generic ingot silhouette
        drawGrid(gui, x, y, grid, ramp);
    }

    /**
     * Builds a 5-step JAPPA hue-shifted ramp from a base RGB color (cool slate shift in shadows, ice-white shift in highlights, zero #000000).
     */
    private static Map<Character, Integer> buildJappaRamp(int colorHex) {
        int r = (colorHex >> 16) & 0xFF;
        int g = (colorHex >> 8) & 0xFF;
        int b = colorHex & 0xFF;

        // Ensure very dark elements (like carbon 0x2F3136) still retain visible 5-step contrast
        int baseR = Math.max(58, r);
        int baseG = Math.max(62, g);
        int baseB = Math.max(70, b);

        int c1 = packRgb(
                (int) (baseR * 0.24) + 12,
                (int) (baseG * 0.26) + 15,
                (int) (baseB * 0.30) + 22
        );
        int c2 = packRgb(
                (int) (baseR * 0.56) + 8,
                (int) (baseG * 0.58) + 10,
                (int) (baseB * 0.64) + 16
        );
        int c3 = packRgb(baseR, baseG, baseB);
        int c4 = packRgb(
                baseR + (240 - baseR) * 38 / 100,
                baseG + (245 - baseG) * 38 / 100,
                baseB + (252 - baseB) * 42 / 100
        );
        int c5 = packRgb(
                baseR + (248 - baseR) * 75 / 100,
                baseG + (250 - baseG) * 75 / 100,
                baseB + (255 - baseB) * 78 / 100
        );

        return Map.of(
                '.', 0x00000000,
                '1', c1,
                '2', c2,
                '3', c3,
                '4', c4,
                '5', c5
        );
    }

    private static int packRgb(int r, int g, int b) {
        int cr = Math.clamp(r, 20, 255);
        int cg = Math.clamp(g, 24, 255);
        int cb = Math.clamp(b, 30, 255);
        return 0xFF000000 | (cr << 16) | (cg << 8) | cb;
    }

    private static void drawGrid(GuiGraphicsExtractor gui, int x, int y, String[] rows, Map<Character, Integer> palette) {
        for (int py = 0; py < SIZE; py++) {
            String row = rows[py];
            int px = 0;
            while (px < SIZE) {
                char key = row.charAt(px);
                int runEnd = px + 1;
                while (runEnd < SIZE && row.charAt(runEnd) == key) {
                    runEnd++;
                }
                Integer argb = palette.get(key);
                if (argb != null && (argb >>> 24) != 0) {
                    gui.fill(x + px, y + py, x + runEnd, y + py + 1, argb);
                }
                px = runEnd;
            }
        }
    }
}
