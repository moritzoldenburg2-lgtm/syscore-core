package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial dark-themed screen for the Extended Workbench featuring 8 recipe preset buttons
 * (Save / Load with automatic pulling from adjacent chests and player inventory).
 */
public class ExtendedWorkbenchScreen extends AbstractContainerScreen<ExtendedWorkbenchMenu> {

    private boolean saveMode = false;
    private Button saveToggleButton;

    public ExtendedWorkbenchScreen(ExtendedWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;

        // 8 Preset buttons on left side panel (outside main 176px frame)
        int panelX = x - 44;
        for (int i = 0; i < 8; i++) {
            final int presetIdx = i;
            int col = i % 2;
            int row = i / 2;
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(i + 1)), b -> {
                var gameMode = Minecraft.getInstance().gameMode;
                if (gameMode != null) {
                    int btnId = saveMode ? (8 + presetIdx) : presetIdx;
                    gameMode.handleInventoryButtonClick(this.menu.containerId, btnId);
                    if (saveMode) {
                        saveMode = false;
                        updateSaveButtonLabel();
                    }
                }
            }).bounds(panelX + 4 + col * 18, y + 22 + row * 18, 16, 16).build());
        }

        saveToggleButton = addRenderableWidget(Button.builder(Component.literal("SAVE"), b -> {
            saveMode = !saveMode;
            updateSaveButtonLabel();
        }).bounds(panelX + 4, y + 96, 34, 16).build());
    }

    private void updateSaveButtonLabel() {
        if (saveToggleButton != null) {
            saveToggleButton.setMessage(Component.literal(saveMode ? "SAV*" : "SAVE"));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        // Left side preset panel (8 recipe templates)
        SysCoreUiTheme.drawIndustrialFrame(gui, x - 44, y + 4, 42, 114);
        gui.text(this.font, "PRESET", x - 41, y + 10, SysCoreUiTheme.ACCENT_CYAN, false);

        // Main workbench frame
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

        String adjText = "Chests: " + menu.getAdjacentInventoryCount();
        gui.text(this.font, adjText, x + 92, y + 62, SysCoreUiTheme.TEXT_MUTED, false);

        // Player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, 84);
    }
}


