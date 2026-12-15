package de.mts.syscore.platform.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic 16x16 classic Minecraft-style pixel-art texture generator for SysCore Core base assets.
 * Pure Java (java.awt.image.BufferedImage + ImageIO) so it can run headless during builds or tests.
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

    private static final Map<Character, Integer> STEEL_PALETTE = Map.ofEntries(
            Map.entry('0', 0xFF22272E),
            Map.entry('1', 0xFF353C46),
            Map.entry('2', 0xFF4B5461),
            Map.entry('3', 0xFF636E7C),
            Map.entry('4', 0xFF7C8794),
            Map.entry('5', 0xFF95A0AC),
            Map.entry('6', 0xFFB2BCC6),
            Map.entry('7', 0xFFD0D8E0),
            Map.entry('d', 0xFF181C22),
            Map.entry('e', 0xFF282E37),
            Map.entry('f', 0xFF3C4450),
            Map.entry('c', 0xFF7D4228),
            Map.entry('C', 0xFFB86640),
            Map.entry('K', 0xFFE08B5A),
            Map.entry('b', 0xFF1B4B6B),
            Map.entry('B', 0xFF2B7FA8),
            Map.entry('q', 0xFF46C4D8),
            Map.entry('g', 0xFF1A5E34),
            Map.entry('G', 0xFF2ECC71),
            Map.entry('H', 0xFF96FFB8),
            Map.entry('r', 0xFF6E1818),
            Map.entry('R', 0xFFD93232),
            Map.entry('S', 0xFFFF8B8B)
    );

    private static final Map<Character, Integer> GRAY_PALETTE = Map.of(
            '.', 0x00000000,
            '0', 0xFF303030,
            '1', 0xFF585858,
            '2', 0xFF808080,
            '3', 0xFFA8A8A8,
            '4', 0xFFC8C8C8,
            '5', 0xFFE4E4E4,
            '6', 0xFFFFFFFF
    );

    private BaseTextureGenerator() {
    }

    public static void generateAll(Path outputDir) throws IOException {
        Objects.requireNonNull(outputDir, "outputDir");
        Files.createDirectories(outputDir);

        writePng(outputDir.resolve("chassis_tier1.png"), renderGrid(new String[]{
                "1233333333333321",
                "2766666666666651",
                "3615445445445132",
                "3654454444544532",
                "3644544544445432",
                "3645444454454432",
                "3644422222244432",
                "3644200000024432",
                "3644255555524432",
                "3645444454445432",
                "3644544544544432",
                "3654454444454432",
                "3644445445444532",
                "3615444454445132",
                "2533333333333321",
                "1122222222222211"
        }, STEEL_PALETTE));

        writePng(outputDir.resolve("led_ok.png"), renderLed('g', 'G', 'H'));
        writePng(outputDir.resolve("led_lockout.png"), renderLed('r', 'R', 'S'));

        writePng(outputDir.resolve("cable_400v.png"), renderGrid(new String[]{
                "0122211111122210",
                "1354322222234531",
                "1343210000123431",
                "123210eeee012321",
                "123210fefe012321",
                "12421cCKCcC12421",
                "13531CKCcCK13531",
                "13531KCcCKC13531",
                "12421CcCKCc12421",
                "12321cCKCcC12321",
                "123210efef012321",
                "123210dddd012321",
                "1343210000123431",
                "1343221111223431",
                "1222111111112221",
                "0111100000011110"
        }, STEEL_PALETTE));

        writePng(outputDir.resolve("data_cable.png"), renderGrid(new String[]{
                "0122210000122210",
                "1354321111234531",
                "134321bbbb123431",
                "12321b0000b12321",
                "12321bBbbBb12321",
                "12421bBqBbB12421",
                "13531BqBbBq13531",
                "13531qBbBqB13531",
                "12421BbBqBb12421",
                "12321bBqBbB12321",
                "12321bBbbBb12321",
                "12321b0000b12321",
                "134321bbbb123431",
                "1343221111223431",
                "1222110000112221",
                "0111100000011110"
        }, STEEL_PALETTE));

        writePng(outputDir.resolve("fluid_pipe.png"), renderGrid(new String[]{
                "1232111111112321",
                "2675223333225762",
                "2564346666434652",
                "2554357667534552",
                "2454245555424542",
                "2443231001323442",
                "2443211Bb1123442",
                "244321bbBb123442",
                "2443211bb1123442",
                "2343231001323432",
                "2343234444323432",
                "2333233333323332",
                "2232222222222322",
                "1232112222112321",
                "1121111111111211",
                "0111000000001110"
        }, STEEL_PALETTE));

        // Neutral grayscale material form templates for MaterialTintSource
        writePng(outputDir.resolve("material_ore.png"), renderGrid(new String[]{
                "................",
                "................",
                ".....0000.......",
                "....0456500.....",
                "...035654340....",
                "..02454324530...",
                "..034321356420..",
                ".0245322454310..",
                ".0356433432210..",
                ".0245432213420..",
                "..013321124310..",
                "..00221123210...",
                "...001122100....",
                ".....00000......",
                "................",
                "................"
        }, GRAY_PALETTE));

        writePng(outputDir.resolve("material_dust.png"), renderGrid(new String[]{
                "................",
                "................",
                ".......00.......",
                "......0560......",
                ".....045530.....",
                "....03564320....",
                "...0245434210...",
                "..03453245320...",
                "..02344564310...",
                ".0245434432110..",
                ".0134323321210..",
                ".0023212211100..",
                "..00111111100...",
                "....0000000.....",
                "................",
                "................"
        }, GRAY_PALETTE));

        writePng(outputDir.resolve("material_ingot.png"), renderGrid(new String[]{
                "................",
                "................",
                ".........0000...",
                ".......0045650..",
                "......045665430.",
                ".....04665433210",
                "....046543322110",
                "...0465432211120",
                "..04654321112210",
                ".04554321122110.",
                ".0344321122110..",
                ".022321122110...",
                "..0011122100....",
                "....000000......",
                "................",
                "................"
        }, GRAY_PALETTE));

        writePng(outputDir.resolve("material_plate.png"), renderGrid(new String[]{
                "................",
                "..000000000000..",
                ".05666655554430.",
                ".06155665443120.",
                ".06556654433320.",
                ".06566544332320.",
                ".05665443322320.",
                ".05554433223320.",
                ".05444332233220.",
                ".04433322332210.",
                ".04333223322210.",
                ".04332233222110.",
                ".03122332221110.",
                ".02222222211110.",
                "..000000000000..",
                "................"
        }, GRAY_PALETTE));

        writePng(outputDir.resolve("material_wire.png"), renderGrid(new String[]{
                "................",
                ".....000000.....",
                "...0045665400...",
                "..045643345530..",
                ".04653000034520.",
                ".05530456402420.",
                ".05420500502320.",
                ".04420400402310.",
                ".04320344302210.",
                ".03320000002210.",
                "..032233322110..",
                "...0022221100...",
                "....04300210....",
                "...0540..0210...",
                "...000....000...",
                "................"
        }, GRAY_PALETTE));

        writePng(outputDir.resolve("material_wafer.png"), renderGrid(new String[]{
                "................",
                ".....000000.....",
                "...0056565400...",
                "..056454544330..",
                ".05642424243220.",
                ".06554545433220.",
                ".05424242423210.",
                ".05545454332210.",
                ".04424242322110.",
                ".04444433322110.",
                ".03323232221110.",
                "..033332221110..",
                "...0222221110...",
                "....00000000....",
                "................",
                "................"
        }, GRAY_PALETTE));
    }

    private static BufferedImage renderLed(char dark, char mid, char hi) {
        String d = String.valueOf(dark);
        String m = String.valueOf(mid);
        String h = String.valueOf(hi);
        return renderGrid(new String[]{
                "1233333333333321",
                "2766666666666651",
                "3615444444445132",
                "3652111111112532",
                "36410" + d.repeat(6) + "01432",
                "3641" + d + m + h + h + m + m + m + d + "1432",
                "3641" + d + h + h + m + m + m + m + d + "1432",
                "3641" + d + m.repeat(6) + d + "1432",
                "3641" + d + m.repeat(6) + d + "1432",
                "3641" + d + m.repeat(5) + d + d + "1432",
                "36410" + d.repeat(6) + "01432",
                "3652111111112532",
                "3644544444454432",
                "3615444444445132",
                "2533333333333321",
                "1122222222222211"
        }, STEEL_PALETTE);
    }

    private static BufferedImage renderGrid(String[] rows, Map<Character, Integer> palette) {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < TEXTURE_SIZE; y++) {
            String row = rows[y];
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
}

