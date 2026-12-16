package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Interactive 118-element IUPAC Periodic Table viewer built strictly on the Industrial Slate Design System:
 * - Single primary accent color (#3B8DF8 Signal-Blau) for active Tier-1 elements and focus hover states
 * - Semantic green (#36B34E) strictly for live status indication in the detail telemetry strip
 * - SysCoreButton back action and 1px micro-chamfered window frame with 18px SURFACE_ELEVATED header.
 */
public class PeriodicTableScreen extends Screen {

    private static final int COLS = 18;
    private static final int CELL_W = 19;
    private static final int CELL_H = 18;

    private final @Nullable Screen parentScreen;
    private final List<MaterialDefinition> elements;
    private @Nullable MaterialDefinition hoveredElement;

    public PeriodicTableScreen(@Nullable Screen parentScreen) {
        super(Component.translatable("ui.syscore.periodic_table.title"));
        this.parentScreen = parentScreen;
        this.elements = MaterialRegistry.getInstance().getAllElements();
    }

    @Override
    protected void init() {
        super.init();
        int panelW = COLS * CELL_W + 16;
        int panelH = 10 * CELL_H + 56;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        addRenderableWidget(new SysCoreButton(
                left + panelW - 8 - 56,
                top + panelH - 24,
                56,
                16,
                Component.translatable("ui.syscore.manual.prev"),
                b -> Minecraft.getInstance().setScreen(parentScreen)
        ));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelW = COLS * CELL_W + 16;
        int panelH = 10 * CELL_H + 56;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, panelW, panelH);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, this.title, left, top);
        SysCoreUiTheme.drawHeaderStatusLed(gui, left, top, panelW, MachineState.RUNNING);

        int gridX = left + 8;
        int gridY = top + 24;
        hoveredElement = null;

        MaterialRegistry reg = MaterialRegistry.getInstance();
        for (MaterialDefinition el : elements) {
            int[] rc = gridPositionForZ(el.atomicNumber());
            int cx = gridX + rc[1] * CELL_W;
            int cy = gridY + rc[0] * CELL_H + (rc[0] >= 7 ? 4 : 0);
            int cw = CELL_W - 1;
            int ch = CELL_H - 1;
            boolean active = reg.isMaterialActive(el.id());
            boolean hovered = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch;
            if (hovered) {
                hoveredElement = el;
            }

            int bg;
            int borderTopLeft;
            int borderBottomRight;
            int textColor;

            if (hovered) {
                bg = SysCoreUiTheme.BTN_HOVER_BG;
                borderTopLeft = SysCoreUiTheme.ACCENT_CORE;
                borderBottomRight = SysCoreUiTheme.ACCENT_CORE;
                textColor = SysCoreUiTheme.BTN_HOVER_TEXT;
            } else if (active) {
                bg = SysCoreUiTheme.ACCENT_DEEP;
                borderTopLeft = SysCoreUiTheme.ACCENT_CORE;
                borderBottomRight = SysCoreUiTheme.BORDER_DEEP;
                textColor = SysCoreUiTheme.TEXT_PRIMARY;
            } else {
                bg = SysCoreUiTheme.SLOT_RECESSED;
                borderTopLeft = SysCoreUiTheme.BORDER_DEEP;
                borderBottomRight = SysCoreUiTheme.SLOT_EDGE_LIGHT;
                textColor = SysCoreUiTheme.TEXT_SECONDARY;
            }

            gui.fill(cx, cy, cx + cw, cy + ch, bg);
            gui.fill(cx, cy, cx + cw, cy + 1, borderTopLeft);
            gui.fill(cx, cy, cx + 1, cy + ch, borderTopLeft);
            gui.fill(cx, cy + ch - 1, cx + cw, cy + ch, borderBottomRight);
            gui.fill(cx + cw - 1, cy + 1, cx + cw, cy + ch, borderBottomRight);

            gui.text(this.font, el.symbol(), cx + 3, cy + 5, textColor, false);
        }

        // Bottom info detail telemetry strip (8px left padding, 4px gap before 56px Back button)
        int infoY = top + panelH - 24;
        int infoW = panelW - 16 - 60;
        gui.fill(left + 8, infoY, left + 8 + infoW, infoY + 16, SysCoreUiTheme.SLOT_RECESSED);
        gui.fill(left + 8, infoY, left + 8 + infoW, infoY + 1, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(left + 8, infoY, left + 9, infoY + 16, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(left + 8, infoY + 15, left + 8 + infoW, infoY + 16, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.fill(left + 7 + infoW, infoY + 1, left + 8 + infoW, infoY + 16, SysCoreUiTheme.SLOT_EDGE_LIGHT);

        if (hoveredElement != null) {
            boolean active = reg.isMaterialActive(hoveredElement.id());
            String forms = hoveredElement.forms().stream()
                    .map(MaterialForm::name)
                    .collect(Collectors.joining(", "));

            int tx = left + 12;
            int ty = infoY + 4;

            String titlePart = hoveredElement.symbol() + " (" + hoveredElement.id() + ") ";
            gui.text(this.font, titlePart, tx, ty, SysCoreUiTheme.TEXT_PRIMARY, false);
            tx += this.font.width(titlePart);

            gui.text(this.font, "Z=", tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);
            tx += this.font.width("Z=");
            String zVal = String.valueOf(hoveredElement.atomicNumber());
            gui.text(this.font, zVal, tx, ty, SysCoreUiTheme.ACCENT_GLOW, false);
            tx += this.font.width(zVal);

            gui.text(this.font, " | ", tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);
            tx += this.font.width(" | ");
            String kVal = String.format(Locale.ROOT, "%.0f", hoveredElement.meltingPointK());
            gui.text(this.font, kVal, tx, ty, SysCoreUiTheme.ACCENT_GLOW, false);
            tx += this.font.width(kVal);

            String meta = " K | " + hoveredElement.standardState().name() + " | [" + forms + "] ";
            gui.text(this.font, meta, tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);
            tx += this.font.width(meta);

            String status = active ? "ACTIVE" : "STANDBY";
            int statusColor = active ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.TEXT_SECONDARY;
            gui.text(this.font, status, tx, ty, statusColor, false);
        } else {
            gui.text(this.font, Component.translatable("ui.syscore.periodic_table.hint"), left + 12, infoY + 4, SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    /**
     * Maps IUPAC atomic number Z (1..118) to (row, col) in the standard 18-column Periodic Table.
     * Rows 0..6 are Periods 1..7; Row 7 is Lanthanides (57..71); Row 8 is Actinides (89..103).
     */
    public static int[] gridPositionForZ(int z) {
        if (z == 1) return new int[]{0, 0};
        if (z == 2) return new int[]{0, 17};
        if (z <= 4) return new int[]{1, z - 3};
        if (z <= 10) return new int[]{1, z + 7};
        if (z <= 12) return new int[]{2, z - 11};
        if (z <= 18) return new int[]{2, z - 1};
        if (z <= 36) return new int[]{3, z - 19};
        if (z <= 54) return new int[]{4, z - 37};
        if (z <= 56) return new int[]{5, z - 55};
        if (z <= 71) return new int[]{7, z - 55}; // Lanthanides (cols 2..16)
        if (z <= 86) return new int[]{5, z - 69};
        if (z <= 88) return new int[]{6, z - 87};
        if (z <= 103) return new int[]{8, z - 87}; // Actinides (cols 2..16)
        return new int[]{6, Math.min(17, z - 101)};
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
