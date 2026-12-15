package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial dark-themed screen for the Autocrafter.
 */
public class AutocrafterScreen extends AbstractContainerScreen<AutocrafterMenu> {

    public AutocrafterScreen(AutocrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawStatusLed(gui, x + 158, y + 10, menu.getMachineState());

        // 3x3 pattern slots (left)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + 8 + c * 18, y + 17 + r * 18, SysCoreUiTheme.ACCENT_AMBER);
            }
        }
        // 3x3 input buffer (center)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + 68 + c * 18, y + 17 + r * 18);
            }
        }
        // 2x2 output buffer (right)
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + 130 + c * 18, y + 26 + r * 18, SysCoreUiTheme.ACCENT_BLUE);
            }
        }
        String modeLabel = menu.isEnabledFlag() ? "AUTO: ON" : "AUTO: OFF";
        gui.text(this.font, modeLabel, x + 124, y + 66, SysCoreUiTheme.TEXT_PRIMARY, false);

        // Player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, 84);
    }
}

