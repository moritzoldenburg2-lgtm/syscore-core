package de.mts.syscore.platform.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic 16x16 pixel-art texture generator for all SysCore Core block and item assets,
 * strictly conforming to the Industrial Slate Corporate Identity & Design System (DESIGN_RULES.md):
 * - 5-step Steel Material System (#27303E, #414E61, #65768F, #93A6C0, #CBD9EB)
 * - Low-contrast inactive machine sides (levels 1..3) with 1px outer frame & darkened corner pixels
 * - High-contrast functional fronts with displays, ports, and 2x2px semantic status LEDs
 * - Exact Vanilla 16x16 item pixel masks with top-left lighting, JAPPA hue-shifting, zero #000000, zero AA.
 */
public final class BaseTextureGenerator {

    public static final int TEXTURE_SIZE = 16;

    public static final List<String> GENERATED_FILES = List.of(
            "chassis_tier1.png",
            "led_ok.png",
            "led_lockout.png",
            "cable_400v.png",
            "data_cable.png",
            "fluid_pipe.png",
            "material_ore.png",
            "material_dust.png",
            "material_ingot.png",
            "material_plate.png",
            "material_wire.png",
            "material_wafer.png"
    );

    /**
     * Industrial Slate 5-step Steel + UI/Semantic Accent Palette (DESIGN_RULES.md Sections 2 & 4).
     */
    public static final Map<Character, Integer> INDUSTRIAL_PALETTE = Map.ofEntries(
            Map.entry('.', 0x00000000),
            // 5-Step Steel Material System
            Map.entry('1', 0xFF27303E), // Stufe 1 - Outline / Darkened corners & deep seams
            Map.entry('2', 0xFF414E61), // Stufe 2 - Shadow (bottom-right flank & inner grooves)
            Map.entry('3', 0xFF65768F), // Stufe 3 - Base tone (main steel body)
            Map.entry('4', 0xFF93A6C0), // Stufe 4 - Light edge (top-left bevel & facets)
            Map.entry('5', 0xFFCBD9EB), // Stufe 5 - Specular (max 2-4 pixels hard metallic glint)
            // UI & Display Port Neutrals
            Map.entry('d', 0xFF191F28), // BORDER_DEEP
            Map.entry('s', 0xFF262E3B), // SLOT_RECESSED
            Map.entry('p', 0xFF333D4D), // PANEL_BASE
            Map.entry('e', 0xFF414D61), // SURFACE_ELEVATED
            Map.entry('i', 0xFFA9B7CC), // TEXT_SECONDARY (Idle LED highlight)
            Map.entry('w', 0xFFF0F5FA), // TEXT_PRIMARY (Manual pages / high-contrast gauge mark)
            // Primary System Accent (Signal-Blau)
            Map.entry('b', 0xFF234B82), // ACCENT_DEEP
            Map.entry('B', 0xFF3B8DF8), // ACCENT_CORE
            Map.entry('q', 0xFF79BAFF), // ACCENT_GLOW
            // Semantic Status Colors
            Map.entry('g', 0xFF36B34E), // Optimal / Active base
            Map.entry('G', 0xFF6CE681), // Optimal / Active highlight
            Map.entry('a', 0xFFE0A82E), // Warning / Output / Thermal base
            Map.entry('A', 0xFFF7D774), // Warning / Output / Thermal highlight
            Map.entry('r', 0xFFE54845), // Critical / Lockout base
            Map.entry('R', 0xFFFF8C85)  // Critical / Lockout highlight
    );

    /**
     * 5-step neutral grayscale template palette for hard metallic/crystalline MaterialItems
     * (large jump between step 3 and step 5, max 2-4 specular pixels, zero #000000).
     */
    public static final Map<Character, Integer> METAL_GRAY_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF303030, // 1 - Outline
            '2', 0xFF5A5A5A, // 2 - Shadow
            '3', 0xFF8E8E8E, // 3 - Base
            '4', 0xFFC4C4C4, // 4 - Light edge
            '5', 0xFFFFFFFF  // 5 - Specular
    );

    /**
     * 5-step neutral grayscale template palette for matte rock/powder MaterialItems
     * (smaller jump between step 3 and step 5 for non-metallic matte finish, zero #000000).
     */
    public static final Map<Character, Integer> MATTE_GRAY_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF343434, // 1 - Outline
            '2', 0xFF5C5C5C, // 2 - Shadow
            '3', 0xFF8A8A8A, // 3 - Base
            '4', 0xFFACACAC, // 4 - Light edge
            '5', 0xFFC8C8C8  // 5 - Matte highlight
    );

    private enum FrontState {
        IDLE, ACTIVE, LOCKED
    }

    private BaseTextureGenerator() {
    }

    /**
     * Generates the 12 core reference PNGs into {@code outputDir} (flat layout).
     */
    public static void generateAll(Path outputDir) throws IOException {
        Objects.requireNonNull(outputDir, "outputDir");
        Files.createDirectories(outputDir);

        Map<String, BufferedImage> blocks = buildAllBlockTextures();
        Map<String, BufferedImage> items = buildAllItemTextures();

        for (String file : GENERATED_FILES) {
            BufferedImage img = blocks.containsKey(file) ? blocks.get(file) : items.get(file);
            writePng(outputDir.resolve(file), Objects.requireNonNull(img, "Missing texture: " + file));
        }
    }

    /**
     * Generates all 39 block textures and 9 item textures directly into {@code texturesRoot/block} and {@code texturesRoot/item}.
     */
    public static void generateResourceTree(Path texturesRoot) throws IOException {
        Objects.requireNonNull(texturesRoot, "texturesRoot");
        Path blockDir = texturesRoot.resolve("block");
        Path itemDir = texturesRoot.resolve("item");
        Files.createDirectories(blockDir);
        Files.createDirectories(itemDir);

        for (Map.Entry<String, BufferedImage> entry : buildAllBlockTextures().entrySet()) {
            writePng(blockDir.resolve(entry.getKey()), entry.getValue());
        }
        for (Map.Entry<String, BufferedImage> entry : buildAllItemTextures().entrySet()) {
            writePng(itemDir.resolve(entry.getKey()), entry.getValue());
        }
    }

    public static Map<String, BufferedImage> buildAllBlockTextures() {
        Map<String, BufferedImage> out = new LinkedHashMap<>();

        // Inactive machine housing sides: strictly Steel levels 1..3 with 1px outer frame & darkened corner pixels
        out.put("chassis_tier1.png", renderGrid(new String[]{
                "1222222222222221",
                "2333333333333321",
                "2323333333333221",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2333222222223321",
                "2333211111123321",
                "2333233333323321",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2323333333333221",
                "2322222222222221",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        out.put("chassis_tier1_top.png", renderGrid(new String[]{
                "1222222222222221",
                "2333333333333321",
                "2322222222222221",
                "2323333333333121",
                "2323333333333121",
                "2323332222333121",
                "2323323333233121",
                "2323323223233121",
                "2323323223233121",
                "2323323333233121",
                "2323332222333121",
                "2323333333333121",
                "2323333333333121",
                "2321111111111121",
                "2322222222222221",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        out.put("chassis_tier1_bottom.png", renderGrid(new String[]{
                "1222222222222221",
                "2233333333333221",
                "2312222222222121",
                "2322222222222221",
                "2322112222112221",
                "2322122222122221",
                "2322222222222221",
                "2322221111222221",
                "2322221111222221",
                "2322222222222221",
                "2322122222122221",
                "2322112222112221",
                "2322222222222221",
                "2312222222222121",
                "2222222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // Status LED indicator blocks
        out.put("led_ok.png", renderLedBlock('g', 'G'));
        out.put("led_lockout.png", renderLedBlock('r', 'R'));

        // Conduits (400V Power, Data Cable, Fluid Pipe) in idle / active / locked states
        addConduitSet(out, "cable_400v", 'b', 'B', 'a');
        addConduitSet(out, "data_cable", 'b', 'B', 'q');
        addConduitSet(out, "fluid_pipe", 'e', '4', 'B');

        // 5 Tier-1 Machine fronts
        addMachineFrontSet(out, "crusher_front", new String[]{
                "dddddddd",
                "ds4ss4sd",
                "ds3443sd",
                "dss33ssd",
                "ds3ss3sd",
                "ds4ss4sd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsqssqsd",
                "dsBBBBsd",
                "dssBBssd",
                "dsBssBsd",
                "dsqssqsd",
                "dddddddd"
        });

        addMachineFrontSet(out, "plate_bender_front", new String[]{
                "dddddddd",
                "d444444d",
                "d222222d",
                "dssssssd",
                "d444444d",
                "d222222d",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "d444444d",
                "d222222d",
                "dqBBBBqd",
                "d444444d",
                "d222222d",
                "dddddddd"
        });

        addMachineFrontSet(out, "wiremill_front", new String[]{
                "dddddddd",
                "dss33ssd",
                "ds4ss4sd",
                "ds3BB3sd",
                "ds4ss4sd",
                "dss22ssd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dssBBssd",
                "dsqssqsd",
                "dsBqqBsd",
                "dsqssqsd",
                "dssBBssd",
                "dddddddd"
        });

        addMachineFrontSet(out, "electric_furnace_front", new String[]{
                "dddddddd",
                "dssssssd",
                "ds2ss2sd",
                "ds2ss2sd",
                "ds2222sd",
                "dssssssd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dssssssd",
                "dsAssAsd",
                "dsaaaasd",
                "dsAAAasd",
                "dssssssd",
                "dddddddd"
        });

        addMachineFrontSet(out, "assembler_front", new String[]{
                "dddddddd",
                "dsbBBbsd",
                "dsBssBsd",
                "dssBBssd",
                "dsBssBsd",
                "dsbBBbsd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsBqqBsd",
                "dsqBBqsd",
                "dssqqssd",
                "dsqBBqsd",
                "dsBqqBsd",
                "dddddddd"
        });

        // FE Converter & Basic Network Switch fronts
        addMachineFrontSet(out, "fe_converter_front", new String[]{
                "dddddddd",
                "dsaBBasd",
                "dsassasd",
                "dsaBBasd",
                "dsassasd",
                "dsaBBasd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsAqqAsd",
                "dsaBBasd",
                "dsAqqAsd",
                "dsaBBasd",
                "dsAqqAsd",
                "dddddddd"
        });

        addMachineFrontSet(out, "basic_network_switch_front", new String[]{
                "dddddddd",
                "dsbsbsbd",
                "dssssssd",
                "dsbsbsbd",
                "dssssssd",
                "dBBBBBBd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsqsqsqd",
                "dsBsBsBd",
                "dsqsqsqd",
                "dsBsBsBd",
                "dqBBBBqd",
                "dddddddd"
        });

        // Autocrafter front & top
        addMachineFrontSet(out, "autocrafter_front", new String[]{
                "dddddddd",
                "dsbsbsbd",
                "dssssssd",
                "dsbsbsbd",
                "dssssssd",
                "dsbaaabd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsqsqsqd",
                "dsBBBBBd",
                "dsqsqsqd",
                "dsBBBBBd",
                "dsqAAAqd",
                "dddddddd"
        });

        out.put("autocrafter_top.png", renderGrid(new String[]{
                "1244444444444321",
                "2543333333333321",
                "44dddddddddddd21",
                "43dssdssdssdsd21",
                "43dssdssdssdsd21",
                "43dddddddddddd21",
                "43dssdssdssdsd21",
                "43dssdssdssdsd21",
                "43dddddddddddd21",
                "43dssdssdssdsd21",
                "43dssdssdssdsd21",
                "43ddddBqqBdddd21",
                "4333333333333321",
                "3333333333333221",
                "2222222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // Extended Workbench front (N/S/E/W chest link couplings + tool drawer) & top (3x3 persistent crafting surface)
        addMachineFrontSet(out, "extended_workbench_front", new String[]{
                "dddddddd",
                "dpeeeepd",
                "dpdBBdpd",
                "dppppppd",
                "dpeeeepd",
                "dpddddpd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dpeeeepd",
                "dpBqqBpd",
                "dppppppd",
                "dpeeeepd",
                "dpBBBBpd",
                "dddddddd"
        });

        out.put("extended_workbench_top.png", renderGrid(new String[]{
                "124444BB44444321",
                "255333dd33333321",
                "453dddddddddd321",
                "433dssdssdssd321",
                "433dssdssdssd321",
                "433dddddddddd321",
                "BdddssdssdssdddB",
                "BdddssdssdssdddB",
                "433dddddddddd321",
                "433dssdssdssd321",
                "433dssdssdssd321",
                "433dddddddddd321",
                "433333dd33333321",
                "333333BB33333221",
                "222222BB22222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        return out;
    }

    public static Map<String, BufferedImage> buildAllItemTextures() {
        Map<String, BufferedImage> out = new LinkedHashMap<>();

        // 1. material_ingot.png — Exact 16x16 Vanilla iron_ingot silhouette (5-step hard metal grayscale, 3 specular px)
        out.put("material_ingot.png", renderGrid(new String[]{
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
        }, METAL_GRAY_PALETTE));

        // 2. material_dust.png — Exact 16x16 Vanilla glowstone_dust/redstone silhouette (5-step matte powder grayscale)
        out.put("material_dust.png", renderGrid(new String[]{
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
        }, MATTE_GRAY_PALETTE));

        // 3. material_ore.png — Exact 16x16 Vanilla raw_iron silhouette (5-step matte rock grayscale)
        out.put("material_ore.png", renderGrid(new String[]{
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
        }, MATTE_GRAY_PALETTE));

        // 4. material_plate.png — Exact 16x16 Vanilla paper sheet silhouette (5-step hard metal grayscale, 3 specular px)
        out.put("material_plate.png", renderGrid(new String[]{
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
        }, METAL_GRAY_PALETTE));

        // 5. material_wire.png — Exact 16x16 Vanilla lead coil silhouette (5-step hard metal grayscale, 3 specular px)
        out.put("material_wire.png", renderGrid(new String[]{
                "................",
                "................",
                "....1455431.....",
                "...145111331....",
                "...141....131...",
                "...131.....131..",
                "....131....121..",
                ".....133332221..",
                ".......1112321..",
                "..........131...",
                "..........131...",
                "..........121...",
                "...1....1321....",
                "...14332211.....",
                "...111111.......",
                "................"
        }, METAL_GRAY_PALETTE));

        // 6. material_wafer.png — Exact 16x16 Vanilla round disc silhouette (5-step crystalline die grid, 3 specular px)
        out.put("material_wafer.png", renderGrid(new String[]{
                "................",
                "................",
                "......1111......",
                "....11454411....",
                "...1455434321...",
                "...1442424231...",
                "..144343433221..",
                "..142424232321..",
                "..134343332221..",
                "..132323232211..",
                "...1333322221...",
                "...1232322211...",
                "....11222211....",
                "......1111......",
                "................",
                "................"
        }, METAL_GRAY_PALETTE));

        // 7. ar_goggles.png — Exact 16x16 Vanilla iron_helmet silhouette (5-step Steel + Signal-Blau AR visor)
        out.put("ar_goggles.png", renderGrid(new String[]{
                "................",
                "................",
                "................",
                ".....111111.....",
                "....14554321....",
                "...1444333321...",
                "...143dddd321...",
                "...13dqBBBb21...",
                "...13dBBbbb21...",
                "...121dddd121...",
                "...1211111121...",
                "....11....11....",
                "................",
                "................",
                "................",
                "................"
        }, INDUSTRIAL_PALETTE));

        // 8. syscore_manual.png — Exact 16x16 Vanilla book silhouette (5-step Industrial Slate cover + Signal-Blau emblem)
        out.put("syscore_manual.png", renderGrid(new String[]{
                "................",
                "........111.....",
                "......114431....",
                "....114553331...",
                "..114433BB3321..",
                "114333BqBB33321.",
                "143333BBBB333221",
                "1233333bb3332w4.",
                "12w333333332ww3.",
                "13ww3333323ww312",
                ".13ww3323ww31211",
                "..13ww3ww31211..",
                "...13ww32211....",
                "....122211......",
                ".....111........",
                "................"
        }, INDUSTRIAL_PALETTE));

        // 9. network_tester.png — Exact 16x16 Vanilla compass_16 silhouette (5-step Steel meter + OLED Signal-Blau probe)
        out.put("network_tester.png", renderGrid(new String[]{
                "................",
                "................",
                ".....111111.....",
                "...1145543211...",
                "..144ddddddd21..",
                ".14ddssssGssdd1.",
                ".14dsssqBssssd1.",
                ".13dsssBBssssd1.",
                ".13dssBBsssssd1.",
                ".13dsBBssBBssd1.",
                ".12ddssssssdd21.",
                "..122ddddddd21..",
                "...1123333211...",
                ".....111111.....",
                "................",
                "................"
        }, INDUSTRIAL_PALETTE));

        return out;
    }

    private static void addMachineFrontSet(
            Map<String, BufferedImage> out,
            String baseName,
            String[] idleViewport,
            String[] activeViewport
    ) {
        out.put(baseName + ".png", renderMachineFront(idleViewport, FrontState.IDLE));
        out.put(baseName + "_active.png", renderMachineFront(activeViewport, FrontState.ACTIVE));
        out.put(baseName + "_locked.png", renderMachineFront(idleViewport, FrontState.LOCKED));
    }

    /**
     * Renders an Industrial Slate machine front with:
     * - 1px outer frame & darkened corner pixels ('1' = #27303E)
     * - Top-left light bevel ('4' = #93A6C0) with 3 specular pixels ('5' = #CBD9EB) at top-left
     * - 2x2px semantic Status-LED at (12..13, 2..3)
     * - 8x7 central functional display/port at (4..11, 5..11)
     */
    private static BufferedImage renderMachineFront(String[] viewport8x7, FrontState state) {
        String ledTop = switch (state) {
            case IDLE -> "i3";
            case ACTIVE -> "Gg";
            case LOCKED -> "Rr";
        };
        String ledBot = switch (state) {
            case IDLE -> "32";
            case ACTIVE -> "gg";
            case LOCKED -> "rr";
        };
        String[] rows = new String[]{
                "1244444444444321",
                "2554444444444321",
                "45333333333d" + ledTop + "21",
                "44333333333d" + ledBot + "21",
                "4333333333333321",
                "4333" + viewport8x7[0] + "3321",
                "4333" + viewport8x7[1] + "3321",
                "4333" + viewport8x7[2] + "3321",
                "4333" + viewport8x7[3] + "3321",
                "4333" + viewport8x7[4] + "3321",
                "4333" + viewport8x7[5] + "3321",
                "4333" + viewport8x7[6] + "3321",
                "4333333333333321",
                "3323333333332321",
                "2322222222222211",
                "1111111111111111"
        };
        return renderGrid(rows, INDUSTRIAL_PALETTE);
    }

    private static void addConduitSet(
            Map<String, BufferedImage> out,
            String baseName,
            char coreDark,
            char coreMid,
            char coreGlow
    ) {
        out.put(baseName + ".png", renderConduit(coreDark, coreMid, coreMid, 'i'));
        out.put(baseName + "_active.png", renderConduit(coreMid, coreGlow, 'q', 'G'));
        out.put(baseName + "_locked.png", renderConduit('d', 'r', 'R', 'r'));
    }

    private static BufferedImage renderConduit(char cDark, char cMid, char cHi, char led) {
        String coreA = "" + cDark + cMid + cHi + cMid + cDark + cDark;
        String coreB = "" + cMid + cHi + cMid + cDark + cMid + cDark;
        String[] rows = new String[]{
                "1233211111123321",
                "2454322222234431",
                "343321dddd123321",
                "33321dssssd12321",
                "23321ds" + led + led + "sd12321",
                "12321" + coreA + "12321",
                "12431" + coreB + "13321",
                "12431" + coreA + "13321",
                "12321" + coreB + "12321",
                "12321" + coreA + "12321",
                "23321dssssd12321",
                "33321dddddd12321",
                "3433212222123321",
                "2433221111223321",
                "2322111111112211",
                "1111111111111111"
        };
        return renderGrid(rows, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage renderLedBlock(char base, char hi) {
        String b = String.valueOf(base);
        String h = String.valueOf(hi);
        return renderGrid(new String[]{
                "1244444444444321",
                "2554444444444321",
                "4533333333333321",
                "4332dddddddd2321",
                "433ds" + b.repeat(6) + "sd321",
                "433d" + b + h + h + b + b + b + b + "sd321",
                "433d" + b + h + b.repeat(5) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433ds" + b.repeat(6) + "sd321",
                "4332dddddddd2321",
                "4333333333333321",
                "3323333333332321",
                "2322222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage renderGrid(String[] rows, Map<Character, Integer> palette) {
        if (rows.length != TEXTURE_SIZE) {
            throw new IllegalArgumentException("Expected 16 rows, got " + rows.length);
        }
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < TEXTURE_SIZE; y++) {
            String row = rows[y];
            if (row.length() != TEXTURE_SIZE) {
                throw new IllegalArgumentException("Row " + y + " length != 16: " + row.length() + " (" + row + ")");
            }
            for (int x = 0; x < TEXTURE_SIZE; x++) {
                Integer argb = palette.get(row.charAt(x));
                if (argb == null) {
                    throw new IllegalArgumentException("Unknown palette key '" + row.charAt(x) + "' at (" + x + "," + y + ")");
                }
                img.setRGB(x, y, argb);
            }
        }
        return img;
    }

    private static void writePng(Path target, BufferedImage img) throws IOException {
        ImageIO.write(img, "png", target.toFile());
    }

    public static void main(String[] args) throws IOException {
        Path root = args.length > 0
                ? Path.of(args[0])
                : Path.of("src/main/resources/assets/syscore/textures");
        generateResourceTree(root);
    }
}
