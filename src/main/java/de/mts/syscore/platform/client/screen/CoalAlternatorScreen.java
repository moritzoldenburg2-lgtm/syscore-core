package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.platform.blockentity.CoalAlternatorBlockEntity;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.CoalAlternatorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * Industrial Slate 176x166px GUI screen for the 230V AC Survival Coal Alternator ({@code syscore:coal_alternator_230v}).
 */
public class CoalAlternatorScreen extends AbstractContainerScreen<CoalAlternatorMenu> {

    public static final int GUI_WIDTH = 176;
    public static final int GUI_HEIGHT = 166;
    private static final int BUFFER_BAR_X = 12;
    private static final int BUFFER_BAR_Y = 23;
    private static final int BURN_BAR_X = 43;
    private static final int BURN_BAR_Y = 33;
    private static final int BURN_BAR_W = 18;
    private static final int BURN_BAR_H = 6;

    public CoalAlternatorScreen(CoalAlternatorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, GUI_WIDTH, GUI_HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, CoalAlternatorMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, GUI_WIDTH, GUI_HEIGHT);

        MachineState state = menu.getMachineState();
        LockoutReason lockout = menu.getLockoutReason();
        if (lockout != LockoutReason.NONE && state != MachineState.LOCKOUT && state != MachineState.TRIPPED) {
            state = MachineState.TRIPPED;
        }
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, GUI_WIDTH, state);

        // Vertical 10x52px FE buffer bar
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + BUFFER_BAR_X, y + BUFFER_BAR_Y, menu.getBufferFillRatio());

        // Burn progress bar (18x6px above fuel slot)
        gui.fill(x + BURN_BAR_X, y + BURN_BAR_Y, x + BURN_BAR_X + BURN_BAR_W, y + BURN_BAR_Y + BURN_BAR_H, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(x + BURN_BAR_X, y + BURN_BAR_Y, BURN_BAR_W, BURN_BAR_H, SysCoreUiTheme.BORDER_DEEP);
        float burnRatio = menu.getBurnRatio();
        if (burnRatio > 0.0f) {
            int fillW = Math.max(1, Math.round((BURN_BAR_W - 2) * burnRatio));
            gui.fill(x + BURN_BAR_X + 1, y + BURN_BAR_Y + 1, x + BURN_BAR_X + 1 + fillW, y + BURN_BAR_Y + BURN_BAR_H - 1, SysCoreUiTheme.STATUS_WARN);
            gui.fill(x + BURN_BAR_X + fillW, y + BURN_BAR_Y + 1, x + BURN_BAR_X + 1 + fillW, y + BURN_BAR_Y + BURN_BAR_H - 1, SysCoreUiTheme.STATUS_WARN_HI);
        }

        // Fuel input slot (18x18px around 16x16 slot)
        int sx = x + CoalAlternatorMenu.FUEL_SLOT_X;
        int sy = y + CoalAlternatorMenu.FUEL_SLOT_Y;
        SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
        if (!menu.getSlot(0).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.FUEL_FLAME);
        }

        // Telemetry readout box (x=70..168, y=23..71)
        int boxX = x + 70;
        int boxY = y + 24;
        int boxW = 98;
        int boxH = 46;
        gui.fill(boxX, boxY, boxX + boxW, boxY + boxH, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(boxX, boxY, boxW, boxH, SysCoreUiTheme.BORDER_DEEP);

        String vStr = String.format(Locale.ROOT, "%.0f V AC", menu.getVoltageV());
        String fStr = String.format(Locale.ROOT, "%.1f Hz", menu.getFrequencyHz());
        gui.text(this.font, vStr, boxX + 5, boxY + 5, SysCoreUiTheme.ACCENT_GLOW, false);
        gui.text(this.font, fStr, boxX + boxW - 5 - this.font.width(fStr), boxY + 5, SysCoreUiTheme.TEXT_SECONDARY, false);

        String ampStr = String.format(Locale.ROOT, "%.1f / %.1f A", menu.getLoadAmps(), menu.getRatedAmps());
        gui.text(this.font, ampStr, boxX + 5, boxY + 18,
                lockout == LockoutReason.OVERCURRENT ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.ACCENT_GLOW, false);

        Component statusComp;
        int statusColor;
        if (lockout != LockoutReason.NONE) {
            statusComp = Component.translatable("lockout.syscore." + lockout.name().toLowerCase(Locale.ROOT));
            statusColor = SysCoreUiTheme.STATUS_CRIT_HI;
        } else if (state == MachineState.RUNNING) {
            statusComp = Component.translatable("ui.syscore.alternator.generating");
            statusColor = SysCoreUiTheme.STATUS_OK_HI;
        } else {
            statusComp = Component.translatable("ui.syscore.alternator.no_fuel");
            statusColor = SysCoreUiTheme.TEXT_SECONDARY;
        }
        String statusStr = statusComp.getString();
        int maxStatusW = boxW - 10;
        if (this.font.width(statusStr) > maxStatusW) {
            while (statusStr.length() > 3 && this.font.width(statusStr + "…") > maxStatusW) {
                statusStr = statusStr.substring(0, statusStr.length() - 1);
            }
            statusStr = statusStr + "…";
        }
        gui.text(this.font, statusStr, boxX + 5, boxY + 32, statusColor, false);

        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, CoalAlternatorMenu.PLAYER_INV_Y);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int x = this.leftPos;
        int y = this.topPos;
        if (mouseX >= x + BUFFER_BAR_X && mouseX < x + BUFFER_BAR_X + 10
                && mouseY >= y + BUFFER_BAR_Y && mouseY < y + BUFFER_BAR_Y + 52) {
            List<Component> lines = List.of(
                    Component.translatable("ui.syscore.energy_buffer").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                    Component.literal(menu.getStoredEnergyFe() + " / " + CoalAlternatorBlockEntity.MAX_BUFFER_FE)
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" FE").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
            );
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }
}
