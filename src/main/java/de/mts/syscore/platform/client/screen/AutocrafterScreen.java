package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Self-explanatory extended 212x196px Industrial Slate screen for the 230V AC Autocrafter:
 * - Vertical 10x52px persistent 8,000 FE energy buffer gauge
 * - Labeled Zone 1 ("1. Vorlage" / "1. Pattern"): 3x3 recipe template + live crafted result preview + [x] Clear + [?] Help
 * - Labeled Zone 2 ("2. Rohstoffe" / "2. Input"): 3x3 input material storage buffer (Shift-click & pipe/hopper target)
 * - Labeled Zone 3 ("3. Out"): 2x2 crafted output buffer + AUTO toggle + live angular progress bar & 230V telemetry.
 */
public class AutocrafterScreen extends AbstractContainerScreen<AutocrafterMenu> {

    public static final int GUI_WIDTH = 212;
    public static final int GUI_HEIGHT = 196;

    private static final int ENERGY_X = 8;
    private static final int ENERGY_Y = 32;
    private static final int PREVIEW_X = 80;
    private static final int PREVIEW_Y = 31;
    private static final int CLEAR_X = 80;
    private static final int CLEAR_Y = 51;
    private static final int HELP_X = 80;
    private static final int HELP_Y = 69;
    private static final int AUTO_X = 167;
    private static final int AUTO_Y = 69;
    private static final int PROGRESS_X = 167;
    private static final int PROGRESS_Y = 92;

    private SysCoreButton autoToggleButton;
    private SysCoreButton clearPatternButton;
    private SysCoreButton helpGuideButton;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, GUI_WIDTH, GUI_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        autoToggleButton = addRenderableWidget(new SysCoreButton(
                this.leftPos + AUTO_X,
                this.topPos + AUTO_Y,
                38,
                16,
                getAutoLabel(),
                b -> {
                    var gm = Minecraft.getInstance().gameMode;
                    if (gm != null) {
                        gm.handleInventoryButtonClick(this.menu.containerId, 0);
                    }
                }
        ).withActiveToggle(menu::isEnabledFlag));

        clearPatternButton = addRenderableWidget(new SysCoreButton(
                this.leftPos + CLEAR_X,
                this.topPos + CLEAR_Y,
                18,
                16,
                Component.literal("x"),
                b -> {
                    var gm = Minecraft.getInstance().gameMode;
                    if (gm != null) {
                        gm.handleInventoryButtonClick(this.menu.containerId, 1);
                    }
                }
        ));

        helpGuideButton = addRenderableWidget(new SysCoreButton(
                this.leftPos + HELP_X,
                this.topPos + HELP_Y,
                18,
                16,
                Component.literal("?"),
                b -> Minecraft.getInstance().setScreen(new SysCoreManualScreen(this, "02_workbench_and_autocrafter"))
        ));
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

        // Clear numbered zone headings so every player immediately understands Pattern -> Input -> Output
        gui.text(this.font, Component.translatable("ui.syscore.autocrafter.zone_pattern"), AutocrafterMenu.PATTERN_X, 21, SysCoreUiTheme.ACCENT_GLOW, false);
        gui.text(this.font, Component.translatable("ui.syscore.autocrafter.zone_input"), AutocrafterMenu.INPUT_X, 21, SysCoreUiTheme.ACCENT_GLOW, false);
        gui.text(this.font, Component.translatable("ui.syscore.autocrafter.zone_output"), AutocrafterMenu.OUTPUT_X, 21, SysCoreUiTheme.STATUS_WARN_HI, false);

        gui.text(this.font, this.playerInventoryTitle, AutocrafterMenu.PLAYER_INV_X, AutocrafterMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, this.imageWidth, this.imageHeight);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, this.imageWidth, menu.getMachineState());

        // Vertical 10x52px persistent 230V AC energy capacitor gauge
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + ENERGY_X, y + ENERGY_Y, menu.getEnergyRatio());

        // Zone 1: 3x3 recipe pattern slots (standard recessed + PATTERN_MATRIX Ghost-Icons)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                int sx = x + AutocrafterMenu.PATTERN_X + c * 18;
                int sy = y + AutocrafterMenu.GRID_Y + r * 18;
                SysCoreUiTheme.drawSlotFrame(gui, sx, sy);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.PATTERN_MATRIX);
                }
            }
        }

        // Live Recipe Result Preview Box (18x18 at x+80, y+31)
        int px = x + PREVIEW_X;
        int py = y + PREVIEW_Y;
        int pState = menu.getPatternState();
        int borderCol = switch (pState) {
            case AutocrafterBlockEntity.PATTERN_VALID -> SysCoreUiTheme.STATUS_OK;
            case AutocrafterBlockEntity.PATTERN_INVALID -> SysCoreUiTheme.STATUS_CRIT;
            default -> SysCoreUiTheme.BORDER_DEEP;
        };
        gui.fill(px, py, px + 18, py + 18, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(px, py, 18, 18, borderCol);
        ItemStack preview = menu.getPreviewResultStack();
        if (pState == AutocrafterBlockEntity.PATTERN_VALID && !preview.isEmpty()) {
            gui.item(preview, px + 1, py + 1);
            gui.itemDecorations(this.font, preview, px + 1, py + 1);
        } else if (pState == AutocrafterBlockEntity.PATTERN_INVALID) {
            gui.text(this.font, "!", px + 7, py + 5, SysCoreUiTheme.STATUS_CRIT_HI, false);
        } else {
            gui.text(this.font, "=", px + 6, py + 5, SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        // Zone 2: 3x3 input material storage buffer (#3B8DF8 Input-Slots + CRAFT_GRID Ghost-Icons)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = AutocrafterMenu.PATTERN_COUNT + r * 3 + c;
                int sx = x + AutocrafterMenu.INPUT_X + c * 18;
                int sy = y + AutocrafterMenu.GRID_Y + r * 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.CRAFT_GRID);
                }
            }
        }

        // Flow chevron between Zone 2 (Input) and Zone 3 (Output)
        int chevColor = menu.getProgressRatio() > 0.0f ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.TEXT_SECONDARY;
        gui.text(this.font, ">", x + 158, y + 46, chevColor, false);

        // Zone 3: 2x2 crafted output buffer (#E0A82E Output-Slots + OUTPUT_SPARK Ghost-Icons)
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                int idx = AutocrafterMenu.PATTERN_COUNT + AutocrafterMenu.INPUT_COUNT + r * 2 + c;
                int sx = x + AutocrafterMenu.OUTPUT_X + c * 18;
                int sy = y + AutocrafterMenu.GRID_Y + r * 18;
                SysCoreUiTheme.drawOutputSlotFrame(gui, sx, sy, false);
                if (!menu.getSlot(idx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.OUTPUT_SPARK);
                }
            }
        }

        // 230V AC Telemetry / Lockout Strip + Angular Crafting Progress Bar (38x7px)
        if (menu.getLockoutReason() != LockoutReason.NONE) {
            SysCoreUiTheme.drawLockoutBanner(gui, this.font, x + 21, y + 89, 136, menu.getLockoutReason());
        } else {
            SysCoreUiTheme.drawTelemetryStrip(gui, this.font, x + 21, y + 89, 136, menu.getVoltageV(), menu.getCurrentA(), menu.getFrequencyHz());
        }
        SysCoreUiTheme.drawProgressBar(gui, x + PROGRESS_X, y + PROGRESS_Y, 38, 7, menu.getProgressRatio(), SysCoreUiTheme.ACCENT_CORE);

        // Double horizontal divider + centered 9x3 player inventory slot frames
        SysCoreUiTheme.drawInventoryDivider(gui, x, y + AutocrafterMenu.PLAYER_INV_Y - 12, this.imageWidth);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                SysCoreUiTheme.drawSlotFrame(gui, x + AutocrafterMenu.PLAYER_INV_X + col * 18, y + AutocrafterMenu.PLAYER_INV_Y + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            SysCoreUiTheme.drawSlotFrame(gui, x + AutocrafterMenu.PLAYER_INV_X + col * 18, y + AutocrafterMenu.HOTBAR_Y);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int x = this.leftPos;
        int y = this.topPos;

        // Energy buffer bar tooltip
        if (mouseX >= x + ENERGY_X && mouseX < x + ENERGY_X + 10 && mouseY >= y + ENERGY_Y && mouseY < y + ENERGY_Y + 52) {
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

        // Live recipe result preview box tooltip
        if (mouseX >= x + PREVIEW_X && mouseX < x + PREVIEW_X + 18 && mouseY >= y + PREVIEW_Y && mouseY < y + PREVIEW_Y + 18) {
            List<Component> lines = new ArrayList<>();
            int pState = menu.getPatternState();
            ItemStack preview = menu.getPreviewResultStack();
            if (pState == AutocrafterBlockEntity.PATTERN_VALID && !preview.isEmpty()) {
                lines.add(Component.translatable("ui.syscore.autocrafter.preview_valid")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_OK_HI)));
                lines.add(Component.literal(preview.getCount() + "x ")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                        .append(preview.getHoverName().copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY))));
            } else if (pState == AutocrafterBlockEntity.PATTERN_INVALID) {
                lines.add(Component.translatable("ui.syscore.autocrafter.preview_invalid")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_CRIT_HI)));
            } else {
                lines.add(Component.translatable("ui.syscore.autocrafter.preview_empty")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
            }
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }

        // Clear pattern button tooltip
        if (mouseX >= x + CLEAR_X && mouseX < x + CLEAR_X + 18 && mouseY >= y + CLEAR_Y && mouseY < y + CLEAR_Y + 16) {
            gui.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.translatable("ui.syscore.autocrafter.clear_pattern")
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY))),
                    mouseX,
                    mouseY
            );
            return;
        }

        // Quick-Guide [?] button tooltip (shows 3-step guide inline + click hint for Manual)
        if (mouseX >= x + HELP_X && mouseX < x + HELP_X + 18 && mouseY >= y + HELP_Y && mouseY < y + HELP_Y + 16) {
            List<Component> lines = List.of(
                    Component.translatable("ui.syscore.autocrafter.help_title").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                    Component.translatable("ui.syscore.autocrafter.help_step1").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)),
                    Component.translatable("ui.syscore.autocrafter.help_step2").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)),
                    Component.translatable("ui.syscore.autocrafter.help_step3").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_WARN_HI))
            );
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }

        // Zone header hover explanations
        if (mouseY >= y + 19 && mouseY <= y + 30) {
            if (mouseX >= x + AutocrafterMenu.PATTERN_X && mouseX < x + AutocrafterMenu.PATTERN_X + 54) {
                gui.setComponentTooltipForNextFrame(this.font,
                        List.of(Component.translatable("ui.syscore.autocrafter.help_step1").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                        mouseX, mouseY);
            } else if (mouseX >= x + AutocrafterMenu.INPUT_X && mouseX < x + AutocrafterMenu.INPUT_X + 54) {
                gui.setComponentTooltipForNextFrame(this.font,
                        List.of(Component.translatable("ui.syscore.autocrafter.help_step2").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                        mouseX, mouseY);
            } else if (mouseX >= x + AutocrafterMenu.OUTPUT_X && mouseX < x + AutocrafterMenu.OUTPUT_X + 36) {
                gui.setComponentTooltipForNextFrame(this.font,
                        List.of(Component.translatable("ui.syscore.autocrafter.help_step3").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                        mouseX, mouseY);
            }
        }
    }
}
