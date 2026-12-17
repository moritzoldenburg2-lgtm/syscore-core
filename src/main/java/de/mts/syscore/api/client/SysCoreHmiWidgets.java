package de.mts.syscore.api.client;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.Nullable;

/**
 * Stable client drawing helpers in the Industrial Slate standard (1px micro bevel, no #000000 outlines):
 * panels, HMI headers and the shared telemetry HUD box. Used by core screens, the clipboard and add-ons.
 */
@ApiStatus.Stable
public final class SysCoreHmiWidgets {

    public static final int HEADER_HEIGHT = SysCoreUiTheme.HEADER_HEIGHT;
    /** Semi-transparent #191F28 HUD background (94 % opacity). */
    public static final int HUD_BACKGROUND = SysCoreUiTheme.TOOLTIP_BG;

    private SysCoreHmiWidgets() {
    }

    /** Panel with 1px micro bevel: #191F28 rim, #5B6B85 top/left light, #262E3B bottom/right shade, #333D4D fill. */
    public static void drawPanelWithMicroBevel(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        SysCoreUiTheme.drawMicroChamferPanel(gui, x, y, width, height, false);
    }

    /**
     * 18 px header (#414D61) with title, optional {@code [PTx | voltage]} badge, a 4x4 status LED and an optional
     * {@code [LOTO]} switch indicator.
     *
     * @param badge optional badge text, e.g. {@code "PT3 | 1 kV LV"}
     * @param loto  {@code null} hides the LOTO switch, otherwise shows it locked (true) or released (false)
     */
    public static void drawHmiHeader(GuiGraphicsExtractor gui, Font font, int x, int y, int width, String title,
                                     @Nullable String badge, MachineState state, @Nullable Boolean loto) {
        SysCoreUiTheme.drawMicroChamferPanel(gui, x, y, width, HEADER_HEIGHT + 6, true);
        SysCoreUiTheme.drawHeaderTitle(gui, font, title, x, y);
        int cursor = x + width - 20;
        if (loto != null) {
            String label = "[LOTO]";
            int w = font.width(label);
            cursor -= w;
            gui.text(font, label, cursor, y + 5, loto ? SysCoreUiTheme.STATUS_WARN_HI : SysCoreUiTheme.TEXT_SECONDARY, false);
            cursor -= 6;
        }
        if (badge != null && !badge.isEmpty()) {
            String text = "[" + badge + "]";
            cursor -= font.width(text);
            gui.text(font, text, cursor, y + 5, SysCoreUiTheme.ACCENT_GLOW, false);
        }
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, width, state);
    }

    /** Shared HUD panel (multimeter clamp, clipboard, AR layer status) with one text line per entry. */
    public static void drawTelemetryHudBox(GuiGraphicsExtractor gui, Font font, int x, int y, String title,
                                           String... lines) {
        int textW = font.width(title);
        for (String line : lines) {
            textW = Math.max(textW, font.width(line));
        }
        int w = textW + 12;
        int h = 16 + lines.length * 10;
        gui.fill(x + 1, y, x + w - 1, y + h, HUD_BACKGROUND);
        gui.fill(x, y + 1, x + w, y + h - 1, HUD_BACKGROUND);
        gui.fill(x + 1, y, x + w - 1, y + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        gui.fill(x, y + 1, x + 1, y + h - 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        gui.fill(x + 1, y + h - 1, x + w - 1, y + h, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(x + w - 1, y + 1, x + w, y + h - 1, SysCoreUiTheme.BORDER_DEEP);
        gui.text(font, title, x + 6, y + 4, SysCoreUiTheme.TEXT_PRIMARY, false);
        for (int i = 0; i < lines.length; i++) {
            gui.text(font, lines[i], x + 6, y + 15 + i * 10, SysCoreUiTheme.TEXT_SECONDARY, false);
        }
    }
}
