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
    private static final int IO_BTN_X = 79;
    private static final int IO_BTN_Y = 59;
    private static final int SIDE_PANEL_W = 104;
    private static final int SIDE_PANEL_H = 112;
    private static final net.minecraft.core.Direction[] SIDE_ORDER = {
            net.minecraft.core.Direction.NORTH,
            net.minecraft.core.Direction.SOUTH,
            net.minecraft.core.Direction.WEST,
            net.minecraft.core.Direction.EAST,
            net.minecraft.core.Direction.UP,
            net.minecraft.core.Direction.DOWN
    };

    private static @Nullable Consumer<String> openRecipesHook;
    private boolean showPortConfig = false;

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

        // 1. Vertical 10x52px 230V power gauge at x+8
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

        // 4. Angular 22x15px clickable process arrow + 16x16px Fluid-Port Side-Config button
        SysCoreUiTheme.drawProgressArrow(gui, x + ARROW_X, y + ARROW_Y, menu.getProgressRatio());
        drawPortConfigToggleButton(gui, x + IO_BTN_X, y + IO_BTN_Y, mouseX, mouseY);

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

        if (showPortConfig) {
            drawPortConfigPanel(gui, x - SIDE_PANEL_W - 2, y, mouseX, mouseY);
        }
    }

    private void drawPortConfigToggleButton(GuiGraphicsExtractor gui, int bx, int by, int mouseX, int mouseY) {
        boolean hovered = mouseX >= bx && mouseX < bx + 16 && mouseY >= by && mouseY < by + 16;
        if (showPortConfig) {
            gui.fill(bx, by, bx + 16, by + 16, SysCoreUiTheme.ACCENT_DEEP);
            gui.fill(bx, by, bx + 16, by + 1, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(bx, by, bx + 1, by + 16, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(bx, by + 15, bx + 16, by + 16, SysCoreUiTheme.ACCENT_CORE);
            gui.fill(bx + 15, by + 1, bx + 16, by + 16, SysCoreUiTheme.ACCENT_CORE);
        } else if (hovered) {
            gui.fill(bx, by, bx + 16, by + 16, SysCoreUiTheme.BTN_HOVER_BG);
            gui.outline(bx, by, 16, 16, SysCoreUiTheme.ACCENT_CORE);
        } else {
            gui.fill(bx, by, bx + 16, by + 16, SysCoreUiTheme.SURFACE_ELEVATED);
            gui.fill(bx, by, bx + 16, by + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
            gui.fill(bx, by, bx + 1, by + 16, SysCoreUiTheme.BEVEL_HIGHLIGHT);
            gui.fill(bx, by + 15, bx + 16, by + 16, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(bx + 15, by + 1, bx + 16, by + 16, SysCoreUiTheme.BORDER_DEEP);
        }
        int iconColor = showPortConfig
                ? SysCoreUiTheme.ACCENT_GLOW
                : (hovered ? SysCoreUiTheme.BTN_HOVER_TEXT : SysCoreUiTheme.TEXT_PRIMARY);
        // Clean 16x16 pipe-manifold pictogram
        gui.fill(bx + 3, by + 7, bx + 13, by + 9, iconColor);
        gui.fill(bx + 7, by + 3, bx + 9, by + 13, iconColor);
        gui.fill(bx + 6, by + 6, bx + 10, by + 10, SysCoreUiTheme.SLOT_RECESSED);
        gui.fill(bx + 7, by + 7, bx + 9, by + 9, iconColor);
    }

    private void drawPortConfigPanel(GuiGraphicsExtractor gui, int px, int py, int mouseX, int mouseY) {
        SysCoreUiTheme.drawIndustrialFrame(gui, px, py, SIDE_PANEL_W, SIDE_PANEL_H);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, Component.translatable("ui.syscore.fluid_ports.title"), px, py);

        int rowW = SIDE_PANEL_W - 12;
        for (int i = 0; i < SIDE_ORDER.length; i++) {
            net.minecraft.core.Direction dir = SIDE_ORDER[i];
            ProcessMachineBlockEntity.FluidSideMode mode = menu.getFluidSideMode(dir);
            int rx = px + 6;
            int ry = py + 21 + i * 14;
            boolean hov = mouseX >= rx && mouseX < rx + rowW && mouseY >= ry && mouseY < ry + 13;

            int bg = mode == ProcessMachineBlockEntity.FluidSideMode.DISABLED
                    ? SysCoreUiTheme.BTN_DISABLED_BG
                    : (hov ? SysCoreUiTheme.BTN_HOVER_BG : SysCoreUiTheme.SURFACE_ELEVATED);
            gui.fill(rx, ry, rx + rowW, ry + 13, bg);

            int accent = switch (mode) {
                case AUTO -> SysCoreUiTheme.BEVEL_HIGHLIGHT;
                case INPUT_ONLY -> SysCoreUiTheme.ACCENT_CORE;
                case OUT_1, OUT_2, OUT_3, OUT_4 -> SysCoreUiTheme.STATUS_WARN;
                case DISABLED -> SysCoreUiTheme.BTN_DISABLED_BORDER;
            };
            gui.outline(rx, ry, rowW, 13, hov ? SysCoreUiTheme.ACCENT_CORE : accent);

            String dirShort = dir.getName().substring(0, 1).toUpperCase(Locale.ROOT) + ":";
            gui.text(this.font, dirShort, rx + 3, ry + 3, SysCoreUiTheme.TEXT_SECONDARY, false);

            String modeStr = Component.translatable("ui.syscore.fluid_side." + mode.id()).getString();
            int modeColor = switch (mode) {
                case AUTO -> SysCoreUiTheme.TEXT_PRIMARY;
                case INPUT_ONLY -> SysCoreUiTheme.ACCENT_GLOW;
                case OUT_1, OUT_2, OUT_3, OUT_4 -> SysCoreUiTheme.STATUS_WARN_HI;
                case DISABLED -> SysCoreUiTheme.BTN_DISABLED_TEXT;
            };
            gui.text(this.font, this.font.plainSubstrByWidth(modeStr, rowW - 18), rx + 16, ry + 3, modeColor, false);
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
        for (de.mts.syscore.registry.rubber.PolymerFluid pf : de.mts.syscore.registry.rubber.PolymerFluid.values()) {
            if (path.equals(pf.id()) || path.equals(pf.flowingId())) {
                return 0xFF000000 | pf.baseHex();
            }
        }
        for (de.mts.syscore.registry.alloy.IndustrialAlloy alloy : de.mts.syscore.registry.alloy.IndustrialAlloy.values()) {
            String mId = "molten_" + alloy.id();
            if (path.equals(mId) || path.equals("flowing_" + mId)) {
                return 0xFF000000 | alloy.baseHex();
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
        int x = this.leftPos;
        int y = this.topPos;

        // Fluid/Gas tank tooltips (shown even when holding a GasCanister/Bucket so the player sees which gas bar they're clicking!)
        for (int t = 0; t < ProcessMachineBlockEntity.TOTAL_FLUID_TANKS; t++) {
            int gx = x + FLUID_GAUGE_X[t];
            if (mouseX >= gx && mouseX < gx + 10 && mouseY >= y + GAUGE_Y && mouseY < y + GAUGE_Y + 52) {
                Fluid fluid = menu.getTankFluid(t);
                int amt = menu.getTankAmountMb(t);
                String slotLabel = t < 2 ? (" #" + (t + 1)) : (" #" + (t - 1));
                Component roleHeader = Component.translatable(t < 2 ? "ui.syscore.tank.input" : "ui.syscore.tank.output")
                        .append(Component.literal(slotLabel))
                        .withStyle(Style.EMPTY.withColor(t < 2 ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.STATUS_WARN_HI));
                Component fluidName = (fluid == Fluids.EMPTY || amt <= 0)
                        ? Component.translatable("tooltip.syscore.gas_cylinder.empty").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
                        : new FluidStack(fluid, amt).getHoverName().copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY));
                Component volLine = Component.literal(String.valueOf(amt))
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                        .append(Component.literal(" / " + ProcessMachineBlockEntity.TANK_CAPACITY_MB + " mB")
                                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
                Component clickHint = Component.translatable("ui.syscore.tank.click_container")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY));
                gui.setComponentTooltipForNextFrame(this.font, List.of(roleHeader, fluidName, volLine, clickHint), mouseX, mouseY);
                return;
            }
        }

        if (!this.menu.getCarried().isEmpty()) {
            return;
        }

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

        // Fluid-Port Side-Config toggle button tooltip
        if (mouseX >= x + IO_BTN_X && mouseX < x + IO_BTN_X + 16 && mouseY >= y + IO_BTN_Y && mouseY < y + IO_BTN_Y + 16) {
            gui.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.translatable("ui.syscore.fluid_ports.button")
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))),
                    mouseX,
                    mouseY
            );
            return;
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
        int x = this.leftPos;
        int y = this.topPos;
        if (event.button() == 0) {
            // 1. Click on any of the 6 vertical Fluid/Gas gauges with a carried GasCanister/Bucket/Ampoule
            if (!this.menu.getCarried().isEmpty()) {
                for (int t = 0; t < ProcessMachineBlockEntity.TOTAL_FLUID_TANKS; t++) {
                    int gx = x + FLUID_GAUGE_X[t];
                    if (event.x() >= gx && event.x() < gx + 10 && event.y() >= y + GAUGE_Y && event.y() < y + GAUGE_Y + 52) {
                        sendMenuButton(ProcessMachineMenu.BTN_TANK_INTERACT_BASE + t);
                        return true;
                    }
                }
            }

            // 2. Click on 16x16 Fluid-Port Side-Config toggle button
            if (event.x() >= x + IO_BTN_X && event.x() < x + IO_BTN_X + 16
                    && event.y() >= y + IO_BTN_Y && event.y() < y + IO_BTN_Y + 16) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                showPortConfig = !showPortConfig;
                return true;
            }

            // 3. Click inside docked Fluid-Port Side-Config panel
            if (showPortConfig) {
                int px = x - SIDE_PANEL_W - 2;
                int rowW = SIDE_PANEL_W - 12;
                for (int i = 0; i < SIDE_ORDER.length; i++) {
                    int rx = px + 6;
                    int ry = y + 21 + i * 14;
                    if (event.x() >= rx && event.x() < rx + rowW && event.y() >= ry && event.y() < ry + 13) {
                        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                        sendMenuButton(ProcessMachineMenu.BTN_CYCLE_SIDE_BASE + SIDE_ORDER[i].get3DDataValue());
                        return true;
                    }
                }
            }

            // 4. Click on process arrow -> open Recipe Browser
            if (openRecipesHook != null) {
                int ax = x + ARROW_X;
                int ay = y + ARROW_Y;
                if (event.x() >= ax && event.x() < ax + 22 && event.y() >= ay && event.y() < ay + 15) {
                    AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                    openRecipesHook.accept(menu.getMachineType().getId());
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void sendMenuButton(int buttonId) {
        var gameMode = Minecraft.getInstance().gameMode;
        if (gameMode != null) {
            gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }
}
