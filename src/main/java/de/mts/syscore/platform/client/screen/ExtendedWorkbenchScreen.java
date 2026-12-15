package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial dark-themed screen for the Extended Workbench.
 */
public class ExtendedWorkbenchScreen extends AbstractContainerScreen<ExtendedWorkbenchMenu> {

    public ExtendedWorkbenchScreen(ExtendedWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);

        // 3x3 persistent crafting grid visual outline
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                gui.fill(x + 28 + c * 18, y + 18 + r * 18, x + 44 + c * 18, y + 34 + r * 18, SysCoreUiTheme.BG_DARK);
                gui.outline(x + 28 + c * 18, y + 18 + r * 18, 16, 16, SysCoreUiTheme.BORDER);
            }
        }
        // Result slot box
        gui.fill(x + 122, y + 34, x + 142, y + 54, SysCoreUiTheme.BG_DARK);
        gui.outline(x + 122, y + 34, 20, 20, SysCoreUiTheme.ACCENT_BLUE);

        String adjText = "Adj. Inv: " + menu.getAdjacentInventoryCount();
        gui.text(this.font, adjText, x + 94, y + 64, SysCoreUiTheme.TEXT_MUTED, false);
    }
}
