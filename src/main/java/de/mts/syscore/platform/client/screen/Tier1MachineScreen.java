package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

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
        SysCoreUiTheme.drawProgressBar(gui, x + 56, y + 34, 64, 10, menu.getProgressRatio(), SysCoreUiTheme.ACCENT_BLUE);
        SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 13, y + 52, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());

        LockoutReason lockout = menu.getLockoutReason();
        if (lockout != LockoutReason.NONE) {
            String key = "lockout.syscore." + lockout.name().toLowerCase(Locale.ROOT);
            gui.fill(x + 13, y + 68, x + 163, y + 80, 0xFF3A1616);
            gui.outline(x + 13, y + 68, 150, 12, SysCoreUiTheme.LED_LOCKOUT);
            gui.text(this.font, Component.translatable(key), x + 16, y + 70, SysCoreUiTheme.LED_LOCKOUT, false);
        }
    }
}
