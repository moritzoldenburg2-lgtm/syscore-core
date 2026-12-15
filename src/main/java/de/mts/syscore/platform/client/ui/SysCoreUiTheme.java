package de.mts.syscore.platform.client.ui;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Unified industrial dark-tech UI design system (CI) for SysCore Core and all add-ons on NeoForge 26.1.2.
 * Provides classic Minecraft-compatible recessed slot frames, status LEDs, telemetry strips, progress bars,
 * and lockout banners on top of {@link GuiGraphicsExtractor}.
 */
public final class SysCoreUiTheme {

    public static final int BG_DARK = 0xFF14181F;
    public static final int PANEL = 0xFF1C222B;
    public static final int PANEL_ALT = 0xFF232B36;
    public static final int SLOT_BG = 0xFF10141A;
    public static final int SLOT_SHADOW = 0xFF0A0D12;
    public static final int SLOT_HIGHLIGHT = 0xFF3A4658;
    public static final int BORDER = 0xFF344154;
    public static final int BORDER_LIGHT = 0xFF4A5B74;
    public static final int ACCENT_BLUE = 0xFF2B7FD9;
    public static final int ACCENT_CYAN = 0xFF46C4D8;
    public static final int ACCENT_AMBER = 0xFFD99B2B;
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
        // Subtle top-left bevel highlight + SysCore top accent bar
        gui.fill(x + 1, y + 1, x + width - 1, y + 2, BORDER_LIGHT);
        gui.fill(x + 2, y + 2, x + width - 2, y + 4, ACCENT_BLUE);
    }

    /**
     * Draws a classic Minecraft 18x18 recessed item slot frame centered around a 16x16 slot at (slotX, slotY).
     */
    public static void drawSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY) {
        drawSlotFrame(gui, slotX, slotY, BORDER);
    }

    public static void drawSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY, int accentColor) {
        int x = slotX - 1;
        int y = slotY - 1;
        gui.fill(x, y, x + 18, y + 18, SLOT_BG);
        // Top & left inner shadow
        gui.fill(x, y, x + 18, y + 1, SLOT_SHADOW);
        gui.fill(x, y, x + 1, y + 18, SLOT_SHADOW);
        // Bottom & right bevel highlight
        gui.fill(x, y + 17, x + 18, y + 18, accentColor == BORDER ? SLOT_HIGHLIGHT : accentColor);
        gui.fill(x + 17, y, x + 18, y + 18, accentColor == BORDER ? SLOT_HIGHLIGHT : accentColor);
    }

    /**
     * Draws the standard 3x9 player inventory + 1x9 hotbar slot frames matching AbstractContainerMenu coordinates.
     */
    public static void drawPlayerInventorySlots(GuiGraphicsExtractor gui, int leftPos, int topPos, int invY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(gui, leftPos + 8 + col * 18, topPos + invY + row * 18);
            }
        }
        int hotbarY = invY + 58;
        for (int col = 0; col < 9; col++) {
            drawSlotFrame(gui, leftPos + 8 + col * 18, topPos + hotbarY);
        }
    }

    public static void drawStatusLed(GuiGraphicsExtractor gui, int x, int y, MachineState state) {
        int color = switch (state) {
            case RUNNING -> LED_OK;
            case IDLE -> LED_WARN;
            case LOCKOUT, TRIPPED -> LED_LOCKOUT;
        };
        gui.fill(x - 1, y - 1, x + 7, y + 7, BORDER);
        gui.fill(x, y, x + 6, y + 6, color);
        // 1px specular glint
        gui.fill(x + 1, y + 1, x + 2, y + 2, 0xCCFFFFFF);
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

    public static void drawLockoutBanner(GuiGraphicsExtractor gui, Font font, int x, int y, int width, LockoutReason lockout) {
        if (lockout == null || lockout == LockoutReason.NONE) {
            return;
        }
        String key = "lockout.syscore." + lockout.name().toLowerCase(Locale.ROOT);
        gui.fill(x, y, x + width, y + 12, 0xFF3A1616);
        gui.outline(x, y, width, 12, LED_LOCKOUT);
        gui.text(font, Component.translatable(key), x + 4, y + 2, LED_LOCKOUT, false);
    }
}

