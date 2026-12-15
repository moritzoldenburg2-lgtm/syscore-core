package de.mts.syscore.platform.assets;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic procedural 16x16 industrial texture generator for SysCore Core base assets.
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
            "material_dust.png",
            "material_ingot.png",
            "material_plate.png",
            "material_wire.png",
            "material_wafer.png"
    );

    private BaseTextureGenerator() {
    }

    public static void generateAll(Path outputDir) throws IOException {
        Objects.requireNonNull(outputDir, "outputDir");
        Files.createDirectories(outputDir);

        writePng(outputDir.resolve("chassis_tier1.png"), createChassis(new Color(0x3B4450), new Color(0x232931), new Color(0x566475)));
        writePng(outputDir.resolve("led_ok.png"), createLed(new Color(0x1C222B), new Color(0x2ECC71)));
        writePng(outputDir.resolve("led_lockout.png"), createLed(new Color(0x1C222B), new Color(0xE74C3C)));
        writePng(outputDir.resolve("cable_400v.png"), createConduit(new Color(0x262B33), new Color(0xD9822B)));
        writePng(outputDir.resolve("data_cable.png"), createConduit(new Color(0x1E2A38), new Color(0x2B7FD9)));
        writePng(outputDir.resolve("fluid_pipe.png"), createConduit(new Color(0x3C4854), new Color(0x4FA3B8)));

        // Grayscale material form templates for ItemColor tinting
        writePng(outputDir.resolve("material_dust.png"), createGrayscaleDust());
        writePng(outputDir.resolve("material_ingot.png"), createGrayscaleIngot());
        writePng(outputDir.resolve("material_plate.png"), createGrayscalePlate());
        writePng(outputDir.resolve("material_wire.png"), createGrayscaleWire());
        writePng(outputDir.resolve("material_wafer.png"), createGrayscaleWafer());
    }

    private static BufferedImage createChassis(Color base, Color border, Color highlight) {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(base);
        g.fillRect(0, 0, TEXTURE_SIZE, TEXTURE_SIZE);
        g.setColor(border);
        g.drawRect(0, 0, TEXTURE_SIZE - 1, TEXTURE_SIZE - 1);
        g.setColor(highlight);
        g.drawLine(1, 1, TEXTURE_SIZE - 2, 1);
        g.drawLine(1, 1, 1, TEXTURE_SIZE - 2);
        // Micro-chamfered corner bolts
        g.setColor(border);
        g.fillRect(2, 2, 1, 1);
        g.fillRect(13, 2, 1, 1);
        g.fillRect(2, 13, 1, 1);
        g.fillRect(13, 13, 1, 1);
        g.dispose();
        return img;
    }

    private static BufferedImage createLed(Color housing, Color glow) {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(housing);
        g.fillRect(0, 0, TEXTURE_SIZE, TEXTURE_SIZE);
        g.setColor(glow);
        g.fillRect(4, 4, 8, 8);
        g.dispose();
        return img;
    }

    private static BufferedImage createConduit(Color jacket, Color stripe) {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(jacket);
        g.fillRect(0, 0, TEXTURE_SIZE, TEXTURE_SIZE);
        g.setColor(stripe);
        g.fillRect(0, 6, TEXTURE_SIZE, 4);
        g.dispose();
        return img;
    }

    private static BufferedImage createGrayscaleDust() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xCCCCCC));
        g.fillRect(4, 8, 8, 5);
        g.setColor(new Color(0xEAEAEA));
        g.fillRect(6, 5, 4, 4);
        g.dispose();
        return img;
    }

    private static BufferedImage createGrayscaleIngot() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xBDBDBD));
        g.fillRect(2, 5, 12, 6);
        g.setColor(new Color(0xF0F0F0));
        g.fillRect(3, 6, 10, 2);
        g.dispose();
        return img;
    }

    private static BufferedImage createGrayscalePlate() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xD8D8D8));
        g.fillRect(2, 2, 12, 12);
        g.setColor(new Color(0x888888));
        g.drawRect(2, 2, 11, 11);
        g.dispose();
        return img;
    }

    private static BufferedImage createGrayscaleWire() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xDCDCDC));
        g.drawRect(3, 3, 10, 10);
        g.drawRect(5, 5, 6, 6);
        g.dispose();
        return img;
    }

    private static BufferedImage createGrayscaleWafer() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xE0E0E0));
        g.fillOval(2, 2, 12, 12);
        g.setColor(new Color(0x9E9E9E));
        g.drawLine(4, 8, 12, 8);
        g.drawLine(8, 4, 8, 12);
        g.dispose();
        return img;
    }

    private static void writePng(Path target, BufferedImage img) throws IOException {
        ImageIO.write(img, "png", target.toFile());
    }
}
