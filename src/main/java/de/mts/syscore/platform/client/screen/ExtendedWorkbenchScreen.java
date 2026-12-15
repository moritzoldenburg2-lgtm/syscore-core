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

        // 3x3 persistent crafting grid slot frames (aligned to Menu 30, 17)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + 30 + c * 18, y + 17 + r * 18);
            }
        }
        // Arrow indicator
        gui.text(this.font, "=>", x + 94, y + 39, SysCoreUiTheme.ACCENT_CYAN, false);

        // Result slot frame (aligned to Menu 124, 35)
        SysCoreUiTheme.drawSlotFrame(gui, x + 124, y + 35, SysCoreUiTheme.ACCENT_BLUE);

        String adjText = "Adj. Inv: " + menu.getAdjacentInventoryCount();
        gui.text(this.font, adjText, x + 92, y + 62, SysCoreUiTheme.TEXT_MUTED, false);

        // Player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, 84);
    }
}

