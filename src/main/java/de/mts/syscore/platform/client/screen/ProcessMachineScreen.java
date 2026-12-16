package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.ProcessMachineMenu;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.mineral.AuxiliaryFluid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Extended 212x186px Industrial Slate GUI screen for all 6 Tier-1 {@code ProcessMachine} blocks:
 * - 1px micro-chamfered 212x186 frame with 18px SURFACE_ELEVATED header & 4x4px semantic Status-LED
 * - Vertical 10x52px 400V power gauge + 2x 10x52px Fluid/Gas Input gauges + 2 Item Input slots
 * - Clickable 22x15px angular process arrow opening the In-Game Recipe Browser for this machine
 * - 2x2 Item Output grid + 4x 10x52px Fluid/Gas Output gauges with 20% PANEL_BASE scale ticks.
 */
public class ProcessMachineScreen extends AbstractContainerScreen<ProcessMachineMenu> {

    public static final int GUI_WIDTH = 212;
    public static final int GUI_HEIGHT = 186;

    private static final int[] FLUID_GAUGE_X = {22, 36, 148, 162, 176, 190};
    private static final int GAUGE_Y = 24;
    private static final int ARROW_X = 76;
    private static final int ARROW_Y = 40;

    private static @Nullable Consumer<String> openRecipesHook;

    public static void setOpenRecipesHook(@Nullable Consumer<String> hook) {
        openRecipesHook = hook;
    }

    public ProcessMachineScreen(ProcessMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, GUI_WIDTH, GUI_HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, ProcessMachineMenu.PLAYER_INV_X, ProcessMachineMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, this.imageWidth, menu.getMachineState());

        // 1. Vertical 10x52px 400V power gauge at x+8
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + 8, y + GAUGE_Y, menu.getPowerSupplyRatio());

        // 2. 6 Fluid/Gas vertical 10x52px gauges (0..1 inputs, 2..5 outputs)
        for (int t = 0; t < ProcessMachineBlockEntity.TOTAL_FLUID_TANKS; t++) {
            Fluid fluid = menu.getTankFluid(t);
            int amt = menu.getTankAmountMb(t);
            drawFluidGauge(gui, x + FLUID_GAUGE_X[t], y + GAUGE_Y, fluid, amt, t >= 2);
        }

        // 3. 2 Stacked Item Input slots
        for (int i = 0; i < 2; i++) {
            int sx = x + 53;
            int sy = y + 26 + i * 22;
            SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
            if (!menu.getSlot(i).hasItem()) {
                SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.INPUT_INGOT);
            }
        }

        // 4. Angular 22x15px clickable process arrow
        SysCoreUiTheme.drawProgressArrow(gui, x + ARROW_X, y + ARROW_Y, menu.getProgressRatio());

        // 5. 2x2 Item Output slots
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                int slotIdx = 2 + row * 2 + col;
                int sx = x + 105 + col * 20;
                int sy = y + 26 + row * 22;
                SysCoreUiTheme.drawOutputSlotFrame(gui, sx, sy, false);
                if (!menu.getSlot(slotIdx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.OUTPUT_SPARK);
                }
            }
        }

        // 6. Electrical telemetry strip / lockout banner
        if (menu.getLockoutReason() != LockoutReason.NONE) {
            SysCoreUiTheme.drawLockoutBanner(gui, this.font, x + 8, y + 79, 196, menu.getLockoutReason());
        } else {
            SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 8, y + 79, 196, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());
        }

        // 7. Double horizontal divider + centered 9x3 player inventory inside 212px frame
        SysCoreUiTheme.drawInventoryDivider(gui, x, y + ProcessMachineMenu.PLAYER_INV_Y - 12, this.imageWidth);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + ProcessMachineMenu.PLAYER_INV_X + col * 18, y + ProcessMachineMenu.PLAYER_INV_Y + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            SysCoreUiTheme.drawSlotFrame(gui, x + ProcessMachineMenu.PLAYER_INV_X + col * 18, y + ProcessMachineMenu.HOTBAR_Y);
        }
    }

    public static void drawFluidGauge(
            GuiGraphicsExtractor gui,
            int x,
            int y,
            Fluid fluid,
            int amountMb,
            boolean isOutput
    ) {
        int w = 10;
        int h = 52;
        gui.fill(x, y, x + w, y + h, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(x, y, w, h, SysCoreUiTheme.BORDER_DEEP);
        // Subtle 1px semantic IO marker at bottom edge (Signal-Blau for input, Amber for output)
        gui.fill(x, y + h - 1, x + w, y + h, isOutput ? SysCoreUiTheme.STATUS_WARN : SysCoreUiTheme.ACCENT_CORE);

        if (fluid != Fluids.EMPTY && amountMb > 0) {
            float ratio = Math.clamp((float) amountMb / (float) ProcessMachineBlockEntity.TANK_CAPACITY_MB, 0.0f, 1.0f);
            int fillH = Math.max(1, Math.round(50 * ratio));
            int topY = y + h - 1 - fillH;
            int color = resolveFluidDisplayColor(fluid);
            int hiColor = brightenColor(color);
            gui.fill(x + 1, topY, x + w - 1, y + h - 1, color);
            gui.fill(x + 1, topY, x + w - 1, topY + 1, hiColor);
        }

        // 20% horizontal scale ticks every 10px in PANEL_BASE (#333D4D)
        for (int step = 1; step <= 4; step++) {
            int tickY = y + 1 + step * 10;
            gui.fill(x + 1, tickY, x + w - 1, tickY + 1, SysCoreUiTheme.PANEL_BASE);
        }
    }

    public static int resolveFluidDisplayColor(Fluid fluid) {
        if (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER) {
            return 0xFF3B8DF8;
        }
        if (fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA) {
            return 0xFFE0702E;
        }
        String path = BuiltInRegistries.FLUID.getKey(fluid).getPath();
        for (AuxiliaryFluid aux : AuxiliaryFluid.values()) {
            if (path.equals(aux.id()) || path.equals("flowing_" + aux.id())) {
                return 0xFF000000 | aux.baseHex();
            }
        }
        var gasEl = ElementRegistry.findElementForGasFluid(fluid);
        if (gasEl.isPresent()) {
            return 0xFF000000 | gasEl.get().baseHex();
        }
        for (var el : de.mts.syscore.registry.element.ChemicalElement.values()) {
            if (path.contains(el.id())) {
                return 0xFF000000 | el.baseHex();
            }
        }
        return SysCoreUiTheme.ACCENT_CORE;
    }

    private static int brightenColor(int argb) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + 38);
        int g = Math.min(255, ((argb >> 8) & 0xFF) + 38);
        int b = Math.min(255, (argb & 0xFF) + 42);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int x = this.leftPos;
        int y = this.topPos;

        // Power & internal capacitor buffer tooltip
        if (mouseX >= x + 8 && mouseX < x + 18 && mouseY >= y + GAUGE_Y && mouseY < y + GAUGE_Y + 52) {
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

        // Fluid/Gas tank tooltips
        for (int t = 0; t < ProcessMachineBlockEntity.TOTAL_FLUID_TANKS; t++) {
            int gx = x + FLUID_GAUGE_X[t];
            if (mouseX >= gx && mouseX < gx + 10 && mouseY >= y + GAUGE_Y && mouseY < y + GAUGE_Y + 52) {
                Fluid fluid = menu.getTankFluid(t);
                int amt = menu.getTankAmountMb(t);
                Component roleHeader = Component.translatable(t < 2 ? "ui.syscore.tank.input" : "ui.syscore.tank.output")
                        .withStyle(Style.EMPTY.withColor(t < 2 ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.STATUS_WARN_HI));
                Component fluidName = (fluid == Fluids.EMPTY || amt <= 0)
                        ? Component.translatable("tooltip.syscore.gas_cylinder.empty").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
                        : new FluidStack(fluid, amt).getHoverName().copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY));
                Component volLine = Component.literal(String.valueOf(amt))
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                        .append(Component.literal(" / " + ProcessMachineBlockEntity.TANK_CAPACITY_MB + " mB")
                                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
                gui.setComponentTooltipForNextFrame(this.font, List.of(roleHeader, fluidName, volLine), mouseX, mouseY);
                return;
            }
        }

        // Process arrow recipe browser hint
        if (mouseX >= x + ARROW_X && mouseX < x + ARROW_X + 22 && mouseY >= y + ARROW_Y && mouseY < y + ARROW_Y + 15) {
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
        if (event.button() == 0 && openRecipesHook != null) {
            int ax = this.leftPos + ARROW_X;
            int ay = this.topPos + ARROW_Y;
            if (event.x() >= ax && event.x() < ax + 22 && event.y() >= ay && event.y() < ay + 15) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                openRecipesHook.accept(menu.getMachineType().getId());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
