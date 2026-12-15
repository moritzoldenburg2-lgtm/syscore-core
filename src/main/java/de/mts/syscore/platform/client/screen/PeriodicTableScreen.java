package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Interactive 118-element IUPAC Periodic Table viewer built on the unified SysCore UI CI.
 * Displays active Tier-1 core elements with bright accent borders and dormant add-on-ready elements
 * in muted industrial frames, with live hover inspection of atomic number, state, melting point, and forms.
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

        addRenderableWidget(Button.builder(Component.translatable("ui.syscore.manual.prev"), b -> {
            Minecraft.getInstance().setScreen(parentScreen);
        }).bounds(left + panelW - 64, top + 6, 56, 16).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelW = COLS * CELL_W + 16;
        int panelH = 10 * CELL_H + 56;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, panelW, panelH);
        gui.text(this.font, this.title, left + 10, top + 9, SysCoreUiTheme.ACCENT_CYAN, false);

        int gridX = left + 8;
        int gridY = top + 26;
        hoveredElement = null;

        MaterialRegistry reg = MaterialRegistry.getInstance();
        for (MaterialDefinition el : elements) {
            int[] rc = gridPositionForZ(el.atomicNumber());
            int cx = gridX + rc[1] * CELL_W;
            int cy = gridY + rc[0] * CELL_H + (rc[0] >= 7 ? 4 : 0);
            boolean active = reg.isMaterialActive(el.id());
            boolean hovered = mouseX >= cx && mouseX < cx + CELL_W - 1 && mouseY >= cy && mouseY < cy + CELL_H - 1;
            if (hovered) {
                hoveredElement = el;
            }

            int rgb = el.colorHex() & 0x00FFFFFF;
            int bg = active ? (0xFF000000 | darken(rgb, 0.45f)) : SysCoreUiTheme.SLOT_BG;
            int border = hovered
                    ? SysCoreUiTheme.ACCENT_CYAN
                    : (active ? (0xFF000000 | rgb) : SysCoreUiTheme.BORDER);

            gui.fill(cx, cy, cx + CELL_W - 1, cy + CELL_H - 1, bg);
            gui.outline(cx, cy, CELL_W - 1, CELL_H - 1, border);

            int textColor = active ? SysCoreUiTheme.TEXT_PRIMARY : SysCoreUiTheme.TEXT_MUTED;
            gui.text(this.font, el.symbol(), cx + 3, cy + 5, textColor, false);
        }

        // Bottom info detail strip
        int infoY = top + panelH - 24;
        gui.fill(left + 8, infoY, left + panelW - 8, infoY + 18, SysCoreUiTheme.BG_DARK);
        gui.outline(left + 8, infoY, panelW - 16, 18, SysCoreUiTheme.BORDER);

        if (hoveredElement != null) {
            boolean active = reg.isMaterialActive(hoveredElement.id());
            String forms = hoveredElement.forms().stream()
                    .map(MaterialForm::name)
                    .collect(Collectors.joining(", "));
            String status = active ? "TIER-1 ACTIVE" : "ADD-ON READY";
            String summary = String.format(
                    Locale.ROOT,
                    "Z=%d %s (%s) | %.0f K | %s | %s | [%s]",
                    hoveredElement.atomicNumber(),
                    hoveredElement.symbol(),
                    hoveredElement.id(),
                    hoveredElement.meltingPointK(),
                    hoveredElement.standardState().name(),
                    status,
                    forms
            );
            int infoColor = active ? SysCoreUiTheme.LED_OK : SysCoreUiTheme.TEXT_PRIMARY;
            gui.text(this.font, summary, left + 12, infoY + 5, infoColor, false);
        } else {
            gui.text(this.font, Component.translatable("ui.syscore.periodic_table.hint"), left + 12, infoY + 5, SysCoreUiTheme.TEXT_MUTED, false);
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

    private static int darken(int rgb, float factor) {
        int r = Math.round(((rgb >> 16) & 0xFF) * factor);
        int g = Math.round(((rgb >> 8) & 0xFF) * factor);
        int b = Math.round((rgb & 0xFF) * factor);
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
