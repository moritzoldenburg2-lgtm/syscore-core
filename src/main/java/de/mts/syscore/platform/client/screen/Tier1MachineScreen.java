package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial dark-themed screen for all 5 Tier-1 machines using NeoForge 26.1.2 GuiGraphicsExtractor.
 */
public class Tier1MachineScreen extends AbstractContainerScreen<Tier1MachineMenu> {

    public Tier1MachineScreen(Tier1MachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawStatusLed(gui, x + 158, y + 10, menu.getMachineState());

        // Machine input & output slot frames
        SysCoreUiTheme.drawSlotFrame(gui, x + 16, y + 26);
        SysCoreUiTheme.drawSlotFrame(gui, x + 36, y + 26);
        SysCoreUiTheme.drawSlotFrame(gui, x + 124, y + 26, SysCoreUiTheme.ACCENT_BLUE);
        SysCoreUiTheme.drawSlotFrame(gui, x + 144, y + 26, SysCoreUiTheme.ACCENT_BLUE);

        // Progress bar between input and output
        SysCoreUiTheme.drawProgressBar(gui, x + 58, y + 29, 60, 10, menu.getProgressRatio(), SysCoreUiTheme.ACCENT_CYAN);

        // Live electrical telemetry strip & optional lockout banner
        SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 13, y + 48, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());
        SysCoreUiTheme.drawLockoutBanner(gui, this.font, x + 13, y + 66, 150, menu.getLockoutReason());

        // Standard player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, 84);
    }
}

