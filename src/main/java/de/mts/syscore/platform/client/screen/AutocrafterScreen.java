package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial Slate screen for the Autocrafter (DESIGN_RULES.md):
 * - 1px micro-chamfered 176x174 frame, 18px SURFACE_ELEVATED header & 4x4px semantic status LED
 * - 3x3 pattern slots (standard recessed + PATTERN_MATRIX Ghost-Icons), 3x3 input buffer (#3B8DF8 Input-Slots),
 *   2x2 output buffer (#E0A82E Output-Slots), and interactive Industrial Slate AUTO toggle button.
 */
public class AutocrafterScreen extends AbstractContainerScreen<AutocrafterMenu> {

    private SysCoreButton autoToggleButton;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 174);
    }

    @Override
    protected void init() {
        super.init();
        autoToggleButton = addRenderableWidget(new SysCoreButton(
                this.leftPos + 131,
                this.topPos + 60,
                37,
                16,
                getAutoLabel(),
                b -> {
                    var gm = Minecraft.getInstance().gameMode;
                    if (gm != null) {
                        gm.handleInventoryButtonClick(this.menu.containerId, 0);
                    }
                }
        ).withActiveToggle(menu::isEnabledFlag));
    }

    private Component getAutoLabel() {
        return Component.translatable(menu.isEnabledFlag() ? "ui.syscore.autocrafter.on" : "ui.syscore.autocrafter.off");
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        if (autoToggleButton != null) {
            autoToggleButton.setMessage(getAutoLabel());
        }
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, AutocrafterMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, this.imageWidth, menu.getMachineState());

        // 3x3 pattern slots (left — standard recessed + PATTERN_MATRIX Ghost-Icons)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                int sx = x + 8 + c * 18;
                int sy = y + 22 + r * 18;
                SysCoreUiTheme.drawSlotFrame(gui, sx, sy);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.PATTERN_MATRIX);
                }
            }
        }
        // 3x3 input buffer (center — ACCENT_CORE #3B8DF8 Input-Slots + CRAFT_GRID Ghost-Icons)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = AutocrafterMenu.PATTERN_COUNT + r * 3 + c;
                int sx = x + 68 + c * 18;
                int sy = y + 22 + r * 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.CRAFT_GRID);
                }
            }
        }
        // 2x2 output buffer (right — STATUS_WARN #E0A82E Output-Slots + OUTPUT_SPARK Ghost-Icons)
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                int idx = AutocrafterMenu.PATTERN_COUNT + AutocrafterMenu.INPUT_COUNT + r * 2 + c;
                int sx = x + 132 + c * 18;
                int sy = y + 22 + r * 18;
                SysCoreUiTheme.drawOutputSlotFrame(gui, sx, sy, false);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.OUTPUT_SPARK);
                }
            }
        }

        // Double horizontal divider + player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, AutocrafterMenu.PLAYER_INV_Y);
    }
}
