package de.mts.syscore.platform.client.ui;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import org.joml.Vector2ic;

import java.util.List;
import java.util.Locale;

/**
 * Binding Industrial Slate Corporate Identity & Design System implementation (DESIGN_RULES.md)
 * for SysCore Core and all add-ons on NeoForge 26.1.2.
 */
public final class SysCoreUiTheme {

    // 2.A — UI & Housing Neutrals (Industrial Slate)
    public static final int BORDER_DEEP = 0xFF191F28;
    public static final int SLOT_RECESSED = 0xFF262E3B;
    public static final int PANEL_BASE = 0xFF333D4D;
    public static final int SURFACE_ELEVATED = 0xFF414D61;
    public static final int SLOT_EDGE_LIGHT = 0xFF4D5B72;
    public static final int BEVEL_HIGHLIGHT = 0xFF5B6B85;
    public static final int TEXT_PRIMARY = 0xFFF0F5FA;
    public static final int TEXT_SECONDARY = 0xFFA9B7CC;

    // 2.B — Primary System Accent (Signal-Blau)
    public static final int ACCENT_DEEP = 0xFF234B82;
    public static final int ACCENT_CORE = 0xFF3B8DF8;
    public static final int ACCENT_GLOW = 0xFF79BAFF;

    // 2.C — Semantic Status Colors
    public static final int STATUS_OK = 0xFF36B34E;
    public static final int STATUS_OK_HI = 0xFF6CE681;
    public static final int STATUS_WARN = 0xFFE0A82E;
    public static final int STATUS_WARN_HI = 0xFFF7D774;
    public static final int STATUS_CRIT = 0xFFE54845;
    public static final int STATUS_CRIT_HI = 0xFFFF8C85;

    // 3 — Interaction States (Buttons & Side Tabs)
    public static final int BTN_DEFAULT_BG = SURFACE_ELEVATED;
    public static final int BTN_HOVER_BG = 0xFF4C5A70;
    public static final int BTN_HOVER_TEXT = 0xFFFFFFFF;
    public static final int BTN_ACTIVE_BG = ACCENT_DEEP;
    public static final int BTN_DISABLED_BG = 0xFF2A3240;
    public static final int BTN_DISABLED_BORDER = 0xFF3A4557;
    public static final int BTN_DISABLED_TEXT = 0xFF6E7D94;

    // 3 — Tooltips (94% opacity #191F28)
    public static final int TOOLTIP_BG = 0xF0191F28;

    // Legacy compatibility aliases mapped strictly to Industrial Slate tokens
    public static final int BG_DARK = SLOT_RECESSED;
    public static final int PANEL = PANEL_BASE;
    public static final int PANEL_ALT = SURFACE_ELEVATED;
    public static final int SLOT_BG = SLOT_RECESSED;
    public static final int SLOT_SHADOW = BORDER_DEEP;
    public static final int SLOT_HIGHLIGHT = SLOT_EDGE_LIGHT;
    public static final int BORDER = BORDER_DEEP;
    public static final int BORDER_LIGHT = BEVEL_HIGHLIGHT;
    public static final int ACCENT_BLUE = ACCENT_CORE;
    public static final int ACCENT_CYAN = ACCENT_GLOW;
    public static final int ACCENT_AMBER = STATUS_WARN;
    public static final int LED_OK = STATUS_OK;
    public static final int LED_WARN = STATUS_WARN;
    public static final int LED_LOCKOUT = STATUS_CRIT;
    public static final int TEXT_MUTED = TEXT_SECONDARY;

    public static final int HEADER_HEIGHT = 18;

    public enum GhostIcon {
        INPUT_INGOT,
        OUTPUT_SPARK,
        CRAFT_GRID,
        PATTERN_MATRIX,
        CHEST_LINK,
        FUEL_FLAME,
        TOOL_HAMMER,
        TOOL_WIRE_CUTTER,
        TOOL_FILE,
        TOOL_MORTAR,
        TOOL_SAW,
        TOOL_WRENCH,
        TOOL_SCREWDRIVER
    }

    private SysCoreUiTheme() {
    }

    /**
     * Draws an Industrial Slate window frame with exact 1px 45-degree micro-chamfered corners
     * (4 outer corner pixels transparent, 4 diagonally inset pixels BORDER_DEEP, top/left BEVEL_HIGHLIGHT,
     * bottom/right SLOT_RECESSED, flat PANEL_BASE interior, and 18px SURFACE_ELEVATED header bar).
     */
    public static void drawIndustrialFrame(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        drawMicroChamferPanel(gui, x, y, width, height, true);
    }

    /**
     * Draws an Industrial Slate micro-chamfered panel with optional 18px SURFACE_ELEVATED header bar.
     */
    public static void drawMicroChamferPanel(GuiGraphicsExtractor gui, int x, int y, int width, int height, boolean withHeader) {
        if (width < 6 || height < 6) {
            return;
        }
        // Main PANEL_BASE fill excluding the 4 transparent outer corner pixels
        gui.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL_BASE);

        // Optional 18px elevated header bar
        if (withHeader && height > HEADER_HEIGHT + 2) {
            gui.fill(x + 1, y + 1, x + width - 1, y + HEADER_HEIGHT, SURFACE_ELEVATED);
            gui.fill(x + 1, y + HEADER_HEIGHT, x + width - 1, y + HEADER_HEIGHT + 1, BORDER_DEEP);
        }

        // Outer 1px BORDER_DEEP edges (4 outermost corner pixels remain transparent)
        gui.fill(x + 1, y, x + width - 1, y + 1, BORDER_DEEP);
        gui.fill(x + 1, y + height - 1, x + width - 1, y + height, BORDER_DEEP);
        gui.fill(x, y + 1, x + 1, y + height - 1, BORDER_DEEP);
        gui.fill(x + width - 1, y + 1, x + width, y + height - 1, BORDER_DEEP);

        // Inner 1px top/left light bevel (BEVEL_HIGHLIGHT) & bottom/right shadow bevel (SLOT_RECESSED)
        gui.fill(x + 2, y + 1, x + width - 2, y + 2, BEVEL_HIGHLIGHT);
        gui.fill(x + 1, y + 2, x + 2, y + height - 2, BEVEL_HIGHLIGHT);
        gui.fill(x + 2, y + height - 2, x + width - 2, y + height - 1, SLOT_RECESSED);
        gui.fill(x + width - 2, y + 2, x + width - 1, y + height - 2, SLOT_RECESSED);

        // 4 diagonally inset corner pixels in BORDER_DEEP (1px 45-degree micro-chamfer)
        gui.fill(x + 1, y + 1, x + 2, y + 2, BORDER_DEEP);
        gui.fill(x + width - 2, y + 1, x + width - 1, y + 2, BORDER_DEEP);
        gui.fill(x + 1, y + height - 2, x + 2, y + height - 1, BORDER_DEEP);
        gui.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, BORDER_DEEP);
    }

    /**
     * Draws the continuous horizontal double divider line between machine functional workspace and player inventory:
     * 1px BORDER_DEEP (#191F28) on top, 1px SLOT_EDGE_LIGHT (#4D5B72) directly underneath.
     */
    public static void drawInventoryDivider(GuiGraphicsExtractor gui, int x, int y, int width) {
        gui.fill(x + 1, y, x + width - 1, y + 1, BORDER_DEEP);
        gui.fill(x + 1, y + 1, x + width - 1, y + 2, SLOT_EDGE_LIGHT);
    }

    /**
     * Draws a header title at (x + 8, y + 5) in TEXT_PRIMARY without vanilla drop shadow.
     */
    public static void drawHeaderTitle(GuiGraphicsExtractor gui, Font font, Component title, int frameX, int frameY) {
        gui.text(font, title, frameX + 8, frameY + 5, TEXT_PRIMARY, false);
    }

    public static void drawHeaderTitle(GuiGraphicsExtractor gui, Font font, String title, int frameX, int frameY) {
        gui.text(font, title, frameX + 8, frameY + 5, TEXT_PRIMARY, false);
    }

    /**
     * Draws the 4x4px semantic Status-LED in the top-right header bar (default x = frameX + width - 12, y = frameY + 7).
     * Idle uses TEXT_SECONDARY (#A9B7CC), Running uses #36B34E/#6CE681, Lockout/Tripped uses #E54845/#FF8C85.
     */
    public static void drawHeaderStatusLed(GuiGraphicsExtractor gui, int frameX, int frameY, int frameWidth, MachineState state) {
        drawStatusLed(gui, frameX + frameWidth - 12, frameY + 7, state);
    }

    public static void drawStatusLed(GuiGraphicsExtractor gui, int x, int y, MachineState state) {
        int baseColor = switch (state) {
            case RUNNING -> STATUS_OK;
            case IDLE -> TEXT_SECONDARY;
            case LOCKOUT, TRIPPED -> STATUS_CRIT;
        };
        int hiColor = switch (state) {
            case RUNNING -> STATUS_OK_HI;
            case IDLE -> TEXT_PRIMARY;
            case LOCKOUT, TRIPPED -> STATUS_CRIT_HI;
        };
        gui.fill(x - 1, y - 1, x + 5, y + 5, BORDER_DEEP);
        gui.fill(x, y, x + 4, y + 4, baseColor);
        // Top-left 1px highlight (strictly opaque, no alpha blending)
        gui.fill(x, y, x + 1, y + 1, hiColor);
    }

    /**
     * Draws a standard 18x18px recessed item slot around a 16x16 slot at (slotX, slotY):
     * 16x16 interior SLOT_RECESSED (#262E3B), top/left 1px BORDER_DEEP (#191F28), bottom/right 1px SLOT_EDGE_LIGHT (#4D5B72).
     */
    public static void drawSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY) {
        int x = slotX - 1;
        int y = slotY - 1;
        gui.fill(x, y, x + 18, y + 18, SLOT_RECESSED);
        gui.fill(x, y, x + 18, y + 1, BORDER_DEEP);
        gui.fill(x, y, x + 1, y + 18, BORDER_DEEP);
        gui.fill(x, y + 17, x + 18, y + 18, SLOT_EDGE_LIGHT);
        gui.fill(x + 17, y + 1, x + 18, y + 18, SLOT_EDGE_LIGHT);
    }

    /**
     * Draws an 18x18px recessed slot with a subtle 1px bottom-edge semantic/accent marker.
     */
    public static void drawSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY, int markerColor) {
        drawSlotFrame(gui, slotX, slotY);
        if (markerColor != BORDER_DEEP && markerColor != SLOT_EDGE_LIGHT) {
            gui.fill(slotX - 1, slotY + 16, slotX + 17, slotY + 17, markerColor);
        }
    }

    /**
     * Input-Slot: Standard 18x18px recessed slot with subtle 1px ACCENT_CORE (#3B8DF8) bottom marker.
     */
    public static void drawInputSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY) {
        drawSlotFrame(gui, slotX, slotY, ACCENT_CORE);
    }

    /**
     * Output-Slot: Either compact 18x18px with 1px #E0A82E marker, or 26x26px focus enclosure in SURFACE_ELEVATED
     * with 1px #E0A82E semantic output marker.
     */
    public static void drawOutputSlotFrame(GuiGraphicsExtractor gui, int slotX, int slotY, boolean largeFocus) {
        if (!largeFocus) {
            drawSlotFrame(gui, slotX, slotY, STATUS_WARN);
            return;
        }
        int fx = slotX - 5;
        int fy = slotY - 5;
        // 26x26px elevated focus collar
        gui.fill(fx, fy, fx + 26, fy + 26, SURFACE_ELEVATED);
        gui.fill(fx, fy, fx + 26, fy + 1, BORDER_DEEP);
        gui.fill(fx, fy, fx + 1, fy + 26, BORDER_DEEP);
        gui.fill(fx, fy + 25, fx + 26, fy + 26, SLOT_EDGE_LIGHT);
        gui.fill(fx + 25, fy + 1, fx + 26, fy + 26, SLOT_EDGE_LIGHT);
        // Inner recessed 18x18 slot + 1px #E0A82E semantic output border
        gui.outline(slotX - 2, slotY - 2, 20, 20, STATUS_WARN);
        drawSlotFrame(gui, slotX, slotY);
    }

    /**
     * Draws a centered 16x16 Ghost-Icon pictogram in SURFACE_ELEVATED (#414D61) on SLOT_RECESSED (#262E3B)
     * when a specialized slot is empty.
     */
    public static void drawGhostIcon(GuiGraphicsExtractor gui, int slotX, int slotY, GhostIcon icon) {
        int c = SURFACE_ELEVATED;
        switch (icon) {
            case INPUT_INGOT -> {
                gui.fill(slotX + 3, slotY + 6, slotX + 13, slotY + 10, c);
                gui.fill(slotX + 4, slotY + 5, slotX + 12, slotY + 6, c);
                gui.fill(slotX + 2, slotY + 10, slotX + 14, slotY + 11, c);
            }
            case OUTPUT_SPARK -> {
                gui.fill(slotX + 7, slotY + 3, slotX + 9, slotY + 13, c);
                gui.fill(slotX + 3, slotY + 7, slotX + 13, slotY + 9, c);
                gui.fill(slotX + 5, slotY + 5, slotX + 11, slotY + 11, c);
            }
            case CRAFT_GRID -> {
                for (int r = 0; r < 3; r++) {
                    for (int col = 0; col < 3; col++) {
                        int px = slotX + 3 + col * 4;
                        int py = slotY + 3 + r * 4;
                        gui.fill(px, py, px + 2, py + 2, c);
                    }
                }
            }
            case PATTERN_MATRIX -> {
                gui.outline(slotX + 3, slotY + 3, 10, 10, c);
                gui.fill(slotX + 5, slotY + 6, slotX + 11, slotY + 7, c);
                gui.fill(slotX + 5, slotY + 9, slotX + 9, slotY + 10, c);
            }
            case CHEST_LINK -> {
                gui.outline(slotX + 3, slotY + 4, 10, 9, c);
                gui.fill(slotX + 3, slotY + 7, slotX + 13, slotY + 8, c);
                gui.fill(slotX + 7, slotY + 6, slotX + 9, slotY + 9, c);
            }
            case FUEL_FLAME -> {
                gui.fill(slotX + 7, slotY + 3, slotX + 9, slotY + 6, c);
                gui.fill(slotX + 5, slotY + 6, slotX + 11, slotY + 10, c);
                gui.fill(slotX + 4, slotY + 9, slotX + 12, slotY + 12, c);
                gui.fill(slotX + 6, slotY + 12, slotX + 10, slotY + 13, c);
            }
            case TOOL_HAMMER -> {
                gui.fill(slotX + 4, slotY + 3, slotX + 12, slotY + 7, c);
                gui.fill(slotX + 7, slotY + 7, slotX + 9, slotY + 13, c);
            }
            case TOOL_WIRE_CUTTER -> {
                gui.fill(slotX + 5, slotY + 3, slotX + 7, slotY + 7, c);
                gui.fill(slotX + 9, slotY + 3, slotX + 11, slotY + 7, c);
                gui.fill(slotX + 6, slotY + 7, slotX + 10, slotY + 9, c);
                gui.fill(slotX + 4, slotY + 9, slotX + 6, slotY + 13, c);
                gui.fill(slotX + 10, slotY + 9, slotX + 12, slotY + 13, c);
            }
            case TOOL_FILE -> {
                gui.fill(slotX + 7, slotY + 2, slotX + 9, slotY + 10, c);
                gui.fill(slotX + 6, slotY + 10, slotX + 10, slotY + 14, c);
            }
            case TOOL_MORTAR -> {
                gui.fill(slotX + 9, slotY + 3, slotX + 11, slotY + 7, c);
                gui.fill(slotX + 3, slotY + 7, slotX + 13, slotY + 9, c);
                gui.fill(slotX + 4, slotY + 9, slotX + 12, slotY + 12, c);
                gui.fill(slotX + 5, slotY + 12, slotX + 11, slotY + 13, c);
            }
            case TOOL_SAW -> {
                gui.fill(slotX + 3, slotY + 5, slotX + 13, slotY + 8, c);
                gui.fill(slotX + 4, slotY + 8, slotX + 5, slotY + 9, c);
                gui.fill(slotX + 7, slotY + 8, slotX + 8, slotY + 9, c);
                gui.fill(slotX + 10, slotY + 8, slotX + 11, slotY + 9, c);
                gui.fill(slotX + 11, slotY + 8, slotX + 13, slotY + 12, c);
            }
            case TOOL_WRENCH -> {
                gui.fill(slotX + 5, slotY + 3, slotX + 7, slotY + 6, c);
                gui.fill(slotX + 9, slotY + 3, slotX + 11, slotY + 6, c);
                gui.fill(slotX + 6, slotY + 5, slotX + 10, slotY + 7, c);
                gui.fill(slotX + 7, slotY + 7, slotX + 9, slotY + 13, c);
            }
            case TOOL_SCREWDRIVER -> {
                gui.fill(slotX + 7, slotY + 3, slotX + 9, slotY + 9, c);
                gui.fill(slotX + 6, slotY + 9, slotX + 10, slotY + 13, c);
            }
        }
    }

    /**
     * Draws a top-docked Industrial Slate bar (e.g. 176x26px Extended Workbench Tool Rack) with 1px micro-chamfer
     * on the top-left and top-right corners and seamless flush docking into the main panel header below.
     */
    public static void drawTopDockedPanel(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        gui.fill(x + 1, y + 1, x + width - 1, y + height, PANEL_BASE);
        // Top & side 1px BORDER_DEEP (top-left & top-right outermost pixels stay transparent for 1px micro-chamfer)
        gui.fill(x + 1, y, x + width - 1, y + 1, BORDER_DEEP);
        gui.fill(x, y + 1, x + 1, y + height, BORDER_DEEP);
        gui.fill(x + width - 1, y + 1, x + width, y + height, BORDER_DEEP);
        // Top/left BEVEL_HIGHLIGHT & right SLOT_RECESSED
        gui.fill(x + 2, y + 1, x + width - 2, y + 2, BEVEL_HIGHLIGHT);
        gui.fill(x + 1, y + 2, x + 2, y + height - 1, BEVEL_HIGHLIGHT);
        gui.fill(x + width - 2, y + 2, x + width - 1, y + height - 1, SLOT_RECESSED);
        // Top-left & top-right diagonally inset chamfer pixels
        gui.fill(x + 1, y + 1, x + 2, y + 2, BORDER_DEEP);
        gui.fill(x + width - 2, y + 1, x + width - 1, y + 2, BORDER_DEEP);
        // Bottom 1px seam separating docked bar cleanly from header below
        gui.fill(x + 1, y + height - 1, x + width - 1, y + height, BORDER_DEEP);
    }

    /**
     * Draws the standard horizontal divider + 3x9 player inventory + 1x9 hotbar slot frames.
     */
    public static void drawPlayerInventorySlots(GuiGraphicsExtractor gui, int leftPos, int topPos, int invY) {
        drawInventoryDivider(gui, leftPos, topPos + invY - 13, 176);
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

    /**
     * Angular progress bar: 1px BORDER_DEEP outline, SLOT_RECESSED background, ACCENT_CORE fill,
     * and 1px ACCENT_GLOW (#79BAFF) leading edge.
     */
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
        gui.fill(x, y, x + width, y + height, SLOT_RECESSED);
        gui.outline(x, y, width, height, BORDER_DEEP);
        int maxInner = Math.max(0, width - 2);
        int innerWidth = Math.round(maxInner * clamped);
        if (innerWidth > 0) {
            int coreColor = (fillColor == ACCENT_GLOW || fillColor == ACCENT_CORE) ? ACCENT_CORE : fillColor;
            gui.fill(x + 1, y + 1, x + 1 + innerWidth, y + height - 1, coreColor);
            // 1px Leading Edge in ACCENT_GLOW
            if (coreColor == ACCENT_CORE) {
                gui.fill(x + innerWidth, y + 1, x + 1 + innerWidth, y + height - 1, ACCENT_GLOW);
            }
        }
    }

    /**
     * Angular 22x15px industrial crafting/process arrow with 1px BORDER_DEEP frame, SLOT_RECESSED interior,
     * and progressive ACCENT_CORE fill + 1px ACCENT_GLOW leading edge.
     */
    public static void drawProgressArrow(GuiGraphicsExtractor gui, int x, int y, float ratio) {
        float clamped = Math.clamp(ratio, 0.0f, 1.0f);
        // Shaft (14x7 at y+4)
        gui.fill(x, y + 4, x + 15, y + 11, BORDER_DEEP);
        gui.fill(x + 1, y + 5, x + 15, y + 10, SLOT_RECESSED);
        // Angular arrow head (x+14..x+21, height tapering 15 -> 1)
        for (int col = 0; col < 8; col++) {
            int top = y + col;
            int bot = y + 15 - col;
            gui.fill(x + 14 + col, top, x + 15 + col, bot, BORDER_DEEP);
            if (col < 7 && bot - top > 2) {
                gui.fill(x + 14 + col, top + 1, x + 15 + col, bot - 1, SLOT_RECESSED);
            }
        }
        int fillPx = Math.round(20 * clamped);
        if (fillPx > 0) {
            for (int px = 0; px < fillPx; px++) {
                int color = (px == fillPx - 1) ? ACCENT_GLOW : ACCENT_CORE;
                int drawX = x + 1 + px;
                if (px < 13) {
                    gui.fill(drawX, y + 5, drawX + 1, y + 10, color);
                } else {
                    int headCol = px - 13;
                    int top = y + headCol + 1;
                    int bot = y + 14 - headCol;
                    if (bot > top) {
                        gui.fill(drawX, top, drawX + 1, bot, color);
                    }
                }
            }
        }
    }

    /**
     * Vertical 10x52px Energy / Storage bar with 1px BORDER_DEEP frame, SLOT_RECESSED empty interior,
     * ACCENT_CORE fill + 1px ACCENT_GLOW top leading edge, and horizontal 1px PANEL_BASE scale ticks every 10px (20%).
     */
    public static void drawVerticalEnergyBar(GuiGraphicsExtractor gui, int x, int y, float ratio) {
        int width = 10;
        int height = 52;
        float clamped = Math.clamp(ratio, 0.0f, 1.0f);
        gui.fill(x, y, x + width, y + height, SLOT_RECESSED);
        gui.outline(x, y, width, height, BORDER_DEEP);

        int maxInner = height - 2; // 50px = 5 x 10px (exact 20% steps!)
        int fillH = Math.round(maxInner * clamped);
        if (fillH > 0) {
            int topY = y + height - 1 - fillH;
            gui.fill(x + 1, topY, x + width - 1, y + height - 1, ACCENT_CORE);
            gui.fill(x + 1, topY, x + width - 1, topY + 1, ACCENT_GLOW);
        }

        // 20% horizontal scale ticks every 10px in PANEL_BASE (#333D4D)
        for (int step = 1; step <= 4; step++) {
            int tickY = y + 1 + step * 10;
            gui.fill(x + 1, tickY, x + width - 1, tickY + 1, PANEL_BASE);
        }
    }

    /**
     * Renders live electrical telemetry using TEXT_SECONDARY labels/units and ACCENT_GLOW / TEXT_PRIMARY numeric values.
     */
    public static void drawTelemetryStrip(
            GuiGraphicsExtractor gui,
            Font font,
            int x,
            int y,
            double voltageV,
            double currentA,
            double frequencyHz
    ) {
        drawTelemetryStrip(gui, font, x, y, 144, voltageV, currentA, frequencyHz);
    }

    public static void drawTelemetryStrip(
            GuiGraphicsExtractor gui,
            Font font,
            int x,
            int y,
            int width,
            double voltageV,
            double currentA,
            double frequencyHz
    ) {
        gui.fill(x, y, x + width, y + 13, SLOT_RECESSED);
        gui.fill(x, y, x + width, y + 1, BORDER_DEEP);
        gui.fill(x, y, x + 1, y + 13, BORDER_DEEP);
        gui.fill(x, y + 12, x + width, y + 13, SLOT_EDGE_LIGHT);
        gui.fill(x + width - 1, y + 1, x + width, y + 13, SLOT_EDGE_LIGHT);

        int cx = x + 4;
        int cy = y + 3;
        String vVal = String.format(Locale.ROOT, "%.0f", voltageV);
        gui.text(font, vVal, cx, cy, ACCENT_GLOW, false);
        cx += font.width(vVal);
        gui.text(font, "V ", cx, cy, TEXT_SECONDARY, false);
        cx += font.width("V ");

        String aVal = String.format(Locale.ROOT, "%.1f", currentA);
        gui.text(font, aVal, cx, cy, ACCENT_GLOW, false);
        cx += font.width(aVal);
        gui.text(font, "A ", cx, cy, TEXT_SECONDARY, false);
        cx += font.width("A ");

        String fVal = String.format(Locale.ROOT, "%.1f", frequencyHz);
        gui.text(font, fVal, cx, cy, ACCENT_GLOW, false);
        cx += font.width(fVal);
        gui.text(font, "Hz", cx, cy, TEXT_SECONDARY, false);
    }

    public static void drawLockoutBanner(GuiGraphicsExtractor gui, Font font, int x, int y, int width, LockoutReason lockout) {
        if (lockout == null || lockout == LockoutReason.NONE) {
            return;
        }
        String key = "lockout.syscore." + lockout.name().toLowerCase(Locale.ROOT);
        gui.fill(x, y, x + width, y + 12, SLOT_RECESSED);
        gui.outline(x, y, width, 12, STATUS_CRIT);
        gui.text(font, Component.translatable(key), x + 4, y + 2, STATUS_CRIT_HI, false);
    }

    /**
     * Renders an Industrial Slate tooltip (#191F28 @ 94% opacity = 0xF0191F28, sharp 1px ACCENT_CORE or BEVEL_HIGHLIGHT border).
     */
    public static void drawIndustrialTooltip(
            GuiGraphicsExtractor gui,
            Font font,
            List<ClientTooltipComponent> lines,
            int mouseX,
            int mouseY,
            ClientTooltipPositioner positioner,
            boolean technicalAccent
    ) {
        if (lines.isEmpty()) {
            return;
        }
        int textWidth = 0;
        int totalHeight = lines.size() == 1 ? -2 : 0;
        for (ClientTooltipComponent line : lines) {
            textWidth = Math.max(textWidth, line.getWidth(font));
            totalHeight += line.getHeight(font);
        }

        Vector2ic pos = positioner.positionTooltip(gui.guiWidth(), gui.guiHeight(), mouseX, mouseY, textWidth, totalHeight);
        int x = pos.x();
        int y = pos.y();
        int boxX = x - 4;
        int boxY = y - 4;
        int boxW = textWidth + 8;
        int boxH = totalHeight + 8;
        int borderColor = technicalAccent ? ACCENT_CORE : BEVEL_HIGHLIGHT;

        gui.pose().pushMatrix();
        // 94% opacity #191F28 fill + sharp 1px border
        gui.fill(boxX, boxY, boxX + boxW, boxY + boxH, TOOLTIP_BG);
        gui.outline(boxX, boxY, boxW, boxH, borderColor);

        int localY = y;
        for (int i = 0; i < lines.size(); i++) {
            ClientTooltipComponent line = lines.get(i);
            line.extractText(gui, font, x, localY);
            localY += line.getHeight(font) + (i == 0 ? 2 : 0);
        }
        localY = y;
        for (int i = 0; i < lines.size(); i++) {
            ClientTooltipComponent line = lines.get(i);
            line.extractImage(font, x, localY, textWidth, totalHeight, gui);
            localY += line.getHeight(font) + (i == 0 ? 2 : 0);
        }
        gui.pose().popMatrix();
    }
}
