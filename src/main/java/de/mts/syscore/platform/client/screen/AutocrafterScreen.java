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

        // Locked 3x3 pattern visual box
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                gui.fill(x + 16 + c * 16, y + 20 + r * 16, x + 30 + c * 16, y + 34 + r * 16, SysCoreUiTheme.BG_DARK);
                gui.outline(x + 16 + c * 16, y + 20 + r * 16, 14, 14, SysCoreUiTheme.BORDER);
            }
        }
        // Output 2x2 buffer visual box
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                gui.fill(x + 116 + c * 18, y + 26 + r * 18, x + 132 + c * 18, y + 42 + r * 18, SysCoreUiTheme.BG_DARK);
                gui.outline(x + 116 + c * 18, y + 26 + r * 18, 16, 16, SysCoreUiTheme.ACCENT_BLUE);
            }
        }
        String modeLabel = menu.isEnabledFlag() ? "AUTO: ON" : "AUTO: OFF";
        gui.text(this.font, modeLabel, x + 114, y + 66, SysCoreUiTheme.TEXT_PRIMARY, false);
    }
}
