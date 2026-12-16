package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * Industrial Slate screen for all 5 Tier-1 mechanical machines (DESIGN_RULES.md):
 * - 1px micro-chamfered 176x172 frame with 18px SURFACE_ELEVATED header & 4x4px semantic status LED
 * - Vertical 10x52px power bar on left edge with 20% scale ticks
 * - Input slots (#3B8DF8 marker + Ghost-Icons), clickable 22x15 angular progress arrow opening
 *   {@link SysCoreRecipeBrowserScreen}, Output slots (#E0A82E marker + Ghost-Icons), telemetry strip,
 *   lockout banner, and double inventory divider.
 */
public class Tier1MachineScreen extends AbstractContainerScreen<Tier1MachineMenu> {

    private static final int ARROW_X = 76;
    private static final int ARROW_Y = 26;

    public Tier1MachineScreen(Tier1MachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 172);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, Tier1MachineMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, this.imageWidth, menu.getMachineState());

        // Vertical 10x52px power supply gauge on the left edge of the workspace
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + 8, y + 22, menu.getPowerSupplyRatio());

        // 2 Input slots with ACCENT_CORE (#3B8DF8) marker + Ghost-Icons when empty
        SysCoreUiTheme.drawInputSlotFrame(gui, x + 26, y + 25);
        if (!menu.getSlot(0).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + 26, y + 25, GhostIcon.INPUT_INGOT);
        }
        SysCoreUiTheme.drawInputSlotFrame(gui, x + 46, y + 25);
        if (!menu.getSlot(1).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + 46, y + 25, GhostIcon.INPUT_INGOT);
        }

        // Angular 22x15px process arrow with 1px #79BAFF leading edge (clickable for recipes!)
        SysCoreUiTheme.drawProgressArrow(gui, x + ARROW_X, y + ARROW_Y, menu.getProgressRatio());

        // 2 Output slots with STATUS_WARN (#E0A82E) semantic output marker + Ghost-Icons when empty
        SysCoreUiTheme.drawOutputSlotFrame(gui, x + 114, y + 25, false);
        if (!menu.getSlot(2).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + 114, y + 25, GhostIcon.OUTPUT_SPARK);
        }
        SysCoreUiTheme.drawOutputSlotFrame(gui, x + 134, y + 25, false);
        if (!menu.getSlot(3).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + 134, y + 25, GhostIcon.OUTPUT_SPARK);
        }

        // Live electrical telemetry strip & optional lockout banner
        SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 24, y + 47, 144, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());
        SysCoreUiTheme.drawLockoutBanner(gui, this.font, x + 24, y + 62, 144, menu.getLockoutReason());

        // Double horizontal divider + standard player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, Tier1MachineMenu.PLAYER_INV_Y);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int barX = this.leftPos + 8;
        int barY = this.topPos + 22;
        if (mouseX >= barX && mouseX < barX + 10 && mouseY >= barY && mouseY < barY + 52) {
            List<Component> lines = List.of(
                    Component.translatable("ui.syscore.voltage").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                    Component.literal(String.format(Locale.ROOT, "%.0f", menu.getVoltageV()))
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" V / 400 V").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                    Component.literal(String.format(Locale.ROOT, "%.1f", menu.getCurrentA()))
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" A | ").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
                            .append(Component.literal(String.format(Locale.ROOT, "%.1f", menu.getFrequencyHz()))
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)))
                            .append(Component.literal(" Hz").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
            );
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }
        int ax = this.leftPos + ARROW_X;
        int ay = this.topPos + ARROW_Y;
        if (mouseX >= ax && mouseX < ax + 22 && mouseY >= ay && mouseY < ay + 15) {
            gui.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.translatable("ui.syscore.recipes.click_to_view")
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))),
                    mouseX,
                    mouseY
            );
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int ax = this.leftPos + ARROW_X;
            int ay = this.topPos + ARROW_Y;
            if (event.x() >= ax && event.x() < ax + 22 && event.y() >= ay && event.y() < ay + 15) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                Minecraft.getInstance().setScreen(new SysCoreRecipeBrowserScreen(this, menu.getMachineType().getId()));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
