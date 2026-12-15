package de.mts.syscore.platform.client.ui;

import de.mts.syscore.core.api.MachineState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

/**
 * Pure technical micro-chamfered dark industrial UI theme for SysCore 26.1.2 screens.
 */
public final class SysCoreUiTheme {

    public static final int BG_DARK = 0xFF14181F;
    public static final int PANEL = 0xFF1C222B;
    public static final int BORDER = 0xFF344154;
    public static final int ACCENT_BLUE = 0xFF2B7FD9;
    public static final int LED_OK = 0xFF2ECC71;
    public static final int LED_WARN = 0xFFF1C40F;
    public static final int LED_LOCKOUT = 0xFFE74C3C;
    public static final int TEXT_PRIMARY = 0xFFE8EEF5;
    public static final int TEXT_MUTED = 0xFF8C9BB0;

    private SysCoreUiTheme() {
    }

    public static void drawIndustrialFrame(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        gui.fill(x, y, x + width, y + height, BG_DARK);
        gui.fill(x + 2, y + 2, x + width - 2, y + height - 2, PANEL);
        gui.outline(x, y, width, height, BORDER);
        // Top accent bar
        gui.fill(x + 2, y + 2, x + width - 2, y + 4, ACCENT_BLUE);
    }

    public static void drawStatusLed(GuiGraphicsExtractor gui, int x, int y, MachineState state) {
        int color = switch (state) {
            case RUNNING -> LED_OK;
            case IDLE -> LED_WARN;
            case LOCKOUT, TRIPPED -> LED_LOCKOUT;
        };
        gui.fill(x - 1, y - 1, x + 7, y + 7, BORDER);
        gui.fill(x, y, x + 6, y + 6, color);
    }

    public static void drawProgressBar(
            GuiGraphicsExtractor gui,
            int x,
            int y,
            int width,
            int height,
            float ratio,
            int fillColor
    ) {
        float clamped = Math.clamp(ratio, 0.0f, 1.0f);
        gui.fill(x, y, x + width, y + height, BG_DARK);
        gui.outline(x, y, width, height, BORDER);
        int innerWidth = Math.round((width - 2) * clamped);
        if (innerWidth > 0) {
            gui.fill(x + 1, y + 1, x + 1 + innerWidth, y + height - 1, fillColor);
        }
    }

    public static void drawTelemetryStrip(
            GuiGraphicsExtractor gui,
            Font font,
            int x,
            int y,
            double voltageV,
            double currentA,
            double frequencyHz
    ) {
        String text = String.format(Locale.ROOT, "%.0fV | %.1fA | %.1fHz", voltageV, currentA, frequencyHz);
        gui.fill(x, y, x + 150, y + 14, BG_DARK);
        gui.outline(x, y, 150, 14, BORDER);
        gui.text(font, text, x + 4, y + 3, TEXT_PRIMARY, false);
    }
}
