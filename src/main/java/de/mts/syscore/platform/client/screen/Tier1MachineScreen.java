package de.mts.syscore.platform.client.screen;

import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;

/**
 * Industrial Slate screen for all 5 Tier-1 mechanical machines (DESIGN_RULES.md):
 * - 1px micro-chamfered 176x172 frame (176x188 for 6-slot + dual-fluid {@code Assembler})
 * - Vertical 10x52px persistent energy buffer bar on left edge with 20% scale ticks
 * - Adaptive 1 / 2 / 3 / 6 (3x2) Input slots (#3B8DF8 marker) + 2 compact fluid input tanks on {@code Assembler}
 * - Clickable 22x15 angular progress arrow opening {@link SysCoreRecipeBrowserScreen}
 * - 2 Output slots (#E0A82E marker), 230V telemetry strip, lockout banner, and double inventory divider.
 */
public class Tier1MachineScreen extends AbstractContainerScreen<Tier1MachineMenu> {

    public static final int ARROW_X = 76;
    public static final int TRIPLE_ARROW_X = 80;
    public static final int ASSEMBLER_ARROW_X = 102;
    public static final int ARROW_Y = 26;
    public static final int ASSEMBLER_ARROW_Y = 32;

    public Tier1MachineScreen(Tier1MachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, menu.isAssemblerLayout() ? 188 : 172);
    }

    private int arrowX() {
        if (menu.isAssemblerLayout()) {
            return ASSEMBLER_ARROW_X;
        }
        return menu.getInputSlotCount() == 3 ? TRIPLE_ARROW_X : ARROW_X;
    }

    private int arrowY() {
        return menu.isAssemblerLayout() ? ASSEMBLER_ARROW_Y : ARROW_Y;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, menu.getPlayerInvY() - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, this.imageWidth, menu.getMachineState());

        // Vertical 10x52px persistent internal capacitor buffer gauge on the left edge
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + 8, y + 22, menu.getPowerSupplyRatio());

        // Input slots: 1, 2, 3, or 6 (3x2 grid + 2 fluid input tanks)
        int inputCount = menu.getInputSlotCount();
        if (inputCount == 1) {
            int sx = x + Tier1MachineMenu.SINGLE_INPUT_X;
            SysCoreUiTheme.drawInputSlotFrame(gui, sx, y + Tier1MachineMenu.SLOT_Y);
            if (!menu.getSlot(0).hasItem()) {
                SysCoreUiTheme.drawGhostIcon(gui, sx, y + Tier1MachineMenu.SLOT_Y, GhostIcon.INPUT_INGOT);
            }
        } else if (inputCount == 2) {
            for (int i = 0; i < 2; i++) {
                int sx = x + (i == 0 ? Tier1MachineMenu.DUAL_INPUT_0_X : Tier1MachineMenu.DUAL_INPUT_1_X);
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, y + Tier1MachineMenu.SLOT_Y);
                if (!menu.getSlot(i).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, y + Tier1MachineMenu.SLOT_Y, GhostIcon.INPUT_INGOT);
                }
            }
        } else if (inputCount == 3) {
            for (int i = 0; i < 3; i++) {
                int sx = x + Tier1MachineMenu.TRIPLE_INPUT_BASE_X + i * 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, y + Tier1MachineMenu.SLOT_Y);
                if (!menu.getSlot(i).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, y + Tier1MachineMenu.SLOT_Y, GhostIcon.INPUT_INGOT);
                }
            }
        } else {
            for (int i = 0; i < inputCount; i++) {
                int sx = x + Tier1MachineMenu.ASSEMBLER_GRID_X + (i % 3) * 18;
                int sy = y + Tier1MachineMenu.ASSEMBLER_GRID_Y + (i / 3) * 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
                if (!menu.getSlot(i).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.INPUT_INGOT);
                }
            }
            for (int t = 0; t < Tier1MachineBlockEntity.INPUT_FLUID_TANKS; t++) {
                int tx = x + Tier1MachineMenu.ASSEMBLER_TANK_X - 1;
                int ty = y + Tier1MachineMenu.ASSEMBLER_GRID_Y - 1 + t * 18;
                drawCompactFluidTankSlot(gui, tx, ty, menu.getTankFluid(t), menu.getTankAmountMb(t));
            }
        }

        // Angular 22x15px process arrow with 1px #79BAFF leading edge (clickable for recipes!)
        SysCoreUiTheme.drawProgressArrow(gui, x + arrowX(), y + arrowY(), menu.getProgressRatio());

        // 2 Output slots with STATUS_WARN (#E0A82E) semantic output marker + Ghost-Icons when empty
        int out0Idx = inputCount;
        int out1Idx = inputCount + 1;
        int out0X = menu.isAssemblerLayout() ? Tier1MachineMenu.ASSEMBLER_OUTPUT_0_X : Tier1MachineMenu.OUTPUT_0_X;
        int out1X = menu.isAssemblerLayout() ? Tier1MachineMenu.ASSEMBLER_OUTPUT_1_X : Tier1MachineMenu.OUTPUT_1_X;
        int outY = menu.isAssemblerLayout() ? Tier1MachineMenu.ASSEMBLER_OUTPUT_Y : Tier1MachineMenu.SLOT_Y;
        SysCoreUiTheme.drawOutputSlotFrame(gui, x + out0X, y + outY, false);
        if (!menu.getSlot(out0Idx).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + out0X, y + outY, GhostIcon.OUTPUT_SPARK);
        }
        SysCoreUiTheme.drawOutputSlotFrame(gui, x + out1X, y + outY, false);
        if (!menu.getSlot(out1Idx).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, x + out1X, y + outY, GhostIcon.OUTPUT_SPARK);
        }

        // Live electrical telemetry strip & optional lockout banner
        int stripY = menu.isAssemblerLayout() ? 62 : 47;
        SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 22, y + stripY, 146, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());
        SysCoreUiTheme.drawLockoutBanner(gui, this.font, x + 22, y + stripY + 15, 146, menu.getLockoutReason());

        // Double horizontal divider + standard player inventory slot frames
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, menu.getPlayerInvY());
    }

    private static void drawCompactFluidTankSlot(GuiGraphicsExtractor gui, int x, int y, Fluid fluid, int amountMb) {
        SysCoreUiTheme.drawInputSlotFrame(gui, x + 1, y + 1);
        if (fluid != Fluids.EMPTY && amountMb > 0) {
            float ratio = Math.clamp((float) amountMb / (float) Tier1MachineBlockEntity.TANK_CAPACITY_MB, 0.0f, 1.0f);
            int fillH = Math.max(1, Math.round(16 * ratio));
            int topY = y + 17 - fillH;
            int color = ProcessMachineScreen.resolveFluidDisplayColor(fluid);
            gui.fill(x + 1, topY, x + 17, y + 17, color);
            gui.fill(x + 1, topY, x + 17, topY + 1, SysCoreUiTheme.ACCENT_GLOW);
        }
        // Subtle 50% scale tick
        gui.fill(x + 1, y + 9, x + 5, y + 10, SysCoreUiTheme.PANEL_BASE);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (menu.isAssemblerLayout()) {
            for (int t = 0; t < Tier1MachineBlockEntity.INPUT_FLUID_TANKS; t++) {
                int tx = this.leftPos + Tier1MachineMenu.ASSEMBLER_TANK_X - 1;
                int ty = this.topPos + Tier1MachineMenu.ASSEMBLER_GRID_Y - 1 + t * 18;
                if (mouseX >= tx && mouseX < tx + 18 && mouseY >= ty && mouseY < ty + 18) {
                    Fluid fluid = menu.getTankFluid(t);
                    int amt = menu.getTankAmountMb(t);
                    Component roleHeader = Component.translatable("ui.syscore.tank.input")
                            .append(Component.literal(" #" + (t + 1)))
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW));
                    Component fluidName = (fluid == Fluids.EMPTY || amt <= 0)
                            ? Component.translatable("tooltip.syscore.gas_cylinder.empty")
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
                            : new FluidStack(fluid, amt).getHoverName().copy()
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY));
                    Component volLine = Component.literal(String.valueOf(amt))
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" / " + Tier1MachineBlockEntity.TANK_CAPACITY_MB + " mB")
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
                    Component clickHint = Component.translatable("ui.syscore.tank.click_container")
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY));
                    gui.setComponentTooltipForNextFrame(this.font, List.of(roleHeader, fluidName, volLine, clickHint), mouseX, mouseY);
                    return;
                }
            }
        }
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int barX = this.leftPos + 8;
        int barY = this.topPos + 22;
        if (mouseX >= barX && mouseX < barX + 10 && mouseY >= barY && mouseY < barY + 52) {
            List<Component> lines = List.of(
                    Component.translatable("ui.syscore.energy_buffer").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                    Component.literal(menu.getStoredEnergyFe() + " / " + menu.getMaxEnergyFe())
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" FE").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                    Component.literal(String.format(Locale.ROOT, "%.0f", menu.getVoltageV()))
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" V / 230 V | ").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
                            .append(Component.literal(String.format(Locale.ROOT, "%.1f", menu.getCurrentA()))
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)))
                            .append(Component.literal(" A | ").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
                            .append(Component.literal(String.format(Locale.ROOT, "%.1f", menu.getFrequencyHz()))
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)))
                            .append(Component.literal(" Hz").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
            );
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }
        int ax = this.leftPos + arrowX();
        int ay = this.topPos + arrowY();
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
            if (menu.isAssemblerLayout() && !menu.getCarried().isEmpty() && this.minecraft != null && this.minecraft.gameMode != null) {
                for (int t = 0; t < Tier1MachineBlockEntity.INPUT_FLUID_TANKS; t++) {
                    int tx = this.leftPos + Tier1MachineMenu.ASSEMBLER_TANK_X - 1;
                    int ty = this.topPos + Tier1MachineMenu.ASSEMBLER_GRID_Y - 1 + t * 18;
                    if (event.x() >= tx && event.x() < tx + 18 && event.y() >= ty && event.y() < ty + 18) {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, Tier1MachineMenu.BTN_TANK_INTERACT_BASE + t);
                        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                        return true;
                    }
                }
            }
            int ax = this.leftPos + arrowX();
            int ay = this.topPos + arrowY();
            if (event.x() >= ax && event.x() < ax + 22 && event.y() >= ay && event.y() < ay + 15) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                Minecraft.getInstance().setScreen(new SysCoreRecipeBrowserScreen(this, menu.getMachineType().getId()));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
