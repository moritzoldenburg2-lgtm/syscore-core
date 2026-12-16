package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic.RecipePreset;
import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreTabButton;
import de.mts.syscore.platform.client.ui.SysCoreTabButton.DockEdge;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tinkers'-Construct-inspired 3-panel Industrial Slate screen for the Extended Workbench:
 * - Left Panel (124px): Adjacent N/E/S/W inventories with directional icon tabs & scrollable 6x5 live slot view
 * - Center Panel (176px): Persistent 3x3 crafting grid, clear button, angular crafting arrow, 26x26 focus output, player inventory
 * - Right Panel (124px): Recipe Presets showing BOTH the 3x3 input items AND the resulting output item & count.
 */
public class ExtendedWorkbenchScreen extends AbstractContainerScreen<ExtendedWorkbenchMenu> {

    private static final int SIDE_PANEL_WIDTH = 124;
    private static final int MAIN_WIDTH = 176;
    private static final int MAIN_HEIGHT = 172;
    private static final int PRESETS_PER_PAGE = 4;
    private static final String[] SIDE_BADGES = {"N", "E", "S", "W"};

    private boolean saveMode = false;
    private int presetPage = 0; // 0 -> presets 1..4, 1 -> presets 5..8

    private final SysCoreTabButton[] sideTabs = new SysCoreTabButton[4];
    private SysCoreButton scrollUpButton;
    private SysCoreButton scrollDownButton;
    private SysCoreButton saveModeButton;
    private SysCoreButton page1Button;
    private SysCoreButton page2Button;
    private final SysCoreButton[] deletePresetButtons = new SysCoreButton[PRESETS_PER_PAGE];

    public ExtendedWorkbenchScreen(ExtendedWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, MAIN_WIDTH, MAIN_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        int leftX = x - SIDE_PANEL_WIDTH;
        int rightX = x + MAIN_WIDTH;

        // Left Panel: 4 directional tabs (NORTH, EAST, SOUTH, WEST) + Up/Down scroll buttons
        for (int i = 0; i < 4; i++) {
            final int sideIdx = i;
            Direction dir = ExtendedWorkbenchBlockEntity.HORIZONTAL_CHEST_SIDES.get(sideIdx);
            SysCoreTabButton tab = new SysCoreTabButton(
                    leftX + 6 + i * 21,
                    y + 22,
                    20,
                    21,
                    DockEdge.TOP,
                    Component.literal(SIDE_BADGES[i]),
                    b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_SELECT_SIDE_BASE + sideIdx)
            ).withSelected(() -> menu.isSideConnected(sideIdx) && menu.getSelectedSideIndex() == sideIdx)
             .withIcon(() -> {
                 ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
                 return (be != null && menu.isSideConnected(sideIdx)) ? be.getAdjacentBlockIcon(dir) : ItemStack.EMPTY;
             });
            sideTabs[i] = addRenderableWidget(tab);
        }

        scrollUpButton = addRenderableWidget(new SysCoreButton(
                leftX + 92, y + 24, 12, 16, Component.literal("▲"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_UP)
        ));
        scrollDownButton = addRenderableWidget(new SysCoreButton(
                leftX + 106, y + 24, 12, 16, Component.literal("▼"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_DOWN)
        ));

        // Center Panel: 16x16 Clear Grid button ('C') next to the 3x3 crafting grid
        addRenderableWidget(new SysCoreButton(
                x + 82, y + 23, 14, 14, Component.literal("C"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_CLEAR_GRID)
        ));

        // Right Panel: SAVE toggle + Page 1-4 / 5-8 selectors + per-row Delete ('x') buttons
        saveModeButton = addRenderableWidget(new SysCoreButton(
                rightX + 6, y + 21, 52, 15, Component.translatable("ui.syscore.workbench.save"),
                b -> saveMode = !saveMode
        ).withActiveToggle(() -> saveMode));

        page1Button = addRenderableWidget(new SysCoreButton(
                rightX + 62, y + 21, 26, 15, Component.literal("1-4"),
                b -> presetPage = 0
        ).withActiveToggle(() -> presetPage == 0));

        page2Button = addRenderableWidget(new SysCoreButton(
                rightX + 90, y + 21, 28, 15, Component.literal("5-8"),
                b -> presetPage = 1
        ).withActiveToggle(() -> presetPage == 1));

        for (int row = 0; row < PRESETS_PER_PAGE; row++) {
            final int localRow = row;
            int cardY = y + 39 + row * 32;
            deletePresetButtons[row] = addRenderableWidget(new SysCoreButton(
                    rightX + 104, cardY + 8, 12, 12, Component.literal("×"),
                    b -> {
                        int presetIdx = presetPage * PRESETS_PER_PAGE + localRow;
                        sendMenuButton(ExtendedWorkbenchMenu.BTN_DELETE_PRESET_BASE + presetIdx);
                    }
            ).withCriticalSemantic(true));
        }

        refreshWidgetStates();
    }

    private void refreshWidgetStates() {
        for (int i = 0; i < 4; i++) {
            if (sideTabs[i] != null) {
                sideTabs[i].active = menu.isSideConnected(i);
            }
        }
        if (scrollUpButton != null) {
            scrollUpButton.active = menu.getAdjScrollRow() > 0;
        }
        if (scrollDownButton != null) {
            scrollDownButton.active = menu.getAdjScrollRow() < menu.getMaxAdjScrollRow();
        }
        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        for (int row = 0; row < PRESETS_PER_PAGE; row++) {
            if (deletePresetButtons[row] != null) {
                int presetIdx = presetPage * PRESETS_PER_PAGE + row;
                boolean populated = be != null && be.hasPreset(presetIdx);
                deletePresetButtons[row].visible = populated;
                deletePresetButtons[row].active = populated;
            }
        }
    }

    private void sendMenuButton(int buttonId) {
        var gameMode = Minecraft.getInstance().gameMode;
        if (gameMode != null) {
            gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        refreshWidgetStates();
        // Center header title & player inventory label (Industrial Slate typography, no drop shadow)
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, ExtendedWorkbenchMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        drawLeftAdjacentPanel(gui, x - SIDE_PANEL_WIDTH, y, mouseX, mouseY);
        drawCenterWorkbenchPanel(gui, x, y);
        drawRightPresetsPanel(gui, x + MAIN_WIDTH, y, mouseX, mouseY);
    }

    private void drawLeftAdjacentPanel(GuiGraphicsExtractor gui, int lx, int ly, int mouseX, int mouseY) {
        SysCoreUiTheme.drawIndustrialFrame(gui, lx, ly, SIDE_PANEL_WIDTH, MAIN_HEIGHT);

        int connectedCount = menu.getAdjacentInventoryCount();
        MachineState connState = connectedCount > 0 ? MachineState.RUNNING : MachineState.IDLE;
        SysCoreUiTheme.drawHeaderStatusLed(gui, lx, ly, SIDE_PANEL_WIDTH, connState);

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        Component leftHeader;
        if (connectedCount > 0 && be != null) {
            Direction dir = menu.getSelectedDirection();
            String badge = SIDE_BADGES[menu.getSelectedSideIndex()];
            String blockTitle = be.getAdjacentBlockName(dir).getString();
            String combined = badge + ": " + blockTitle;
            if (this.font.width(combined) > 96) {
                while (combined.length() > 4 && this.font.width(combined + "…") > 96) {
                    combined = combined.substring(0, combined.length() - 1);
                }
                combined = combined + "…";
            }
            leftHeader = Component.literal(combined);
        } else {
            leftHeader = Component.translatable("ui.syscore.workbench.adjacent_title");
        }
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, leftHeader, lx, ly);

        // Divider below tab bar
        gui.fill(lx + 1, ly + 42, lx + SIDE_PANEL_WIDTH - 1, ly + 43, SysCoreUiTheme.BORDER_DEEP);

        int totalAdjSlots = menu.getSelectedAdjacentSlotCount();
        if (totalAdjSlots > 0) {
            for (int r = 0; r < ExtendedWorkbenchMenu.ADJ_ROWS; r++) {
                for (int c = 0; c < ExtendedWorkbenchMenu.ADJ_COLS; c++) {
                    int visIdx = r * ExtendedWorkbenchMenu.ADJ_COLS + c;
                    int sx = this.leftPos + ExtendedWorkbenchMenu.ADJ_SLOTS_X + c * 18;
                    int sy = this.topPos + ExtendedWorkbenchMenu.ADJ_SLOTS_Y + r * 18;
                    if (menu.isAdjacentVisualSlotActive(visIdx)) {
                        SysCoreUiTheme.drawSlotFrame(gui, sx, sy);
                    } else {
                        gui.fill(sx - 1, sy - 1, sx + 17, sy + 17, SysCoreUiTheme.BTN_DISABLED_BG);
                        gui.outline(sx - 1, sy - 1, 18, 18, SysCoreUiTheme.BORDER_DEEP);
                    }
                }
            }
            int firstSlot = menu.getAdjScrollRow() * ExtendedWorkbenchMenu.ADJ_COLS + 1;
            int lastSlot = Math.min(totalAdjSlots, firstSlot + ExtendedWorkbenchMenu.ADJ_VISIBLE_SLOTS - 1);
            String footer = firstSlot + "-" + lastSlot + " / " + totalAdjSlots;
            gui.text(this.font, footer, lx + 8, ly + 157, SysCoreUiTheme.TEXT_SECONDARY, false);

            String chestBadge = connectedCount + " N/E/S/W";
            gui.text(this.font, chestBadge, lx + SIDE_PANEL_WIDTH - 8 - this.font.width(chestBadge), ly + 157, SysCoreUiTheme.ACCENT_GLOW, false);
        } else {
            // Clean Industrial Slate N/E/S/W compass port diagram when no horizontal chest is connected
            int cx = lx + SIDE_PANEL_WIDTH / 2;
            int cy = ly + 96;
            gui.fill(cx - 10, cy - 10, cx + 10, cy + 10, SysCoreUiTheme.SURFACE_ELEVATED);
            gui.outline(cx - 10, cy - 10, 20, 20, SysCoreUiTheme.BORDER_DEEP);
            SysCoreUiTheme.drawGhostIcon(gui, cx - 8, cy - 8, GhostIcon.CRAFT_GRID);

            drawPortBox(gui, cx - 5, cy - 24, "N");
            drawPortBox(gui, cx - 5, cy + 14, "S");
            drawPortBox(gui, cx - 24, cy - 5, "W");
            drawPortBox(gui, cx + 14, cy - 5, "E");

            Component noChest = Component.translatable("ui.syscore.workbench.no_chest");
            gui.centeredText(this.font, noChest, cx, ly + 144, SysCoreUiTheme.TEXT_SECONDARY);
        }
    }

    private void drawPortBox(GuiGraphicsExtractor gui, int bx, int by, String label) {
        gui.fill(bx, by, bx + 10, by + 10, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(bx, by, 10, 10, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.text(this.font, label, bx + 2, by + 1, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    private void drawCenterWorkbenchPanel(GuiGraphicsExtractor gui, int x, int y) {
        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, MAIN_WIDTH, MAIN_HEIGHT);

        MachineState wbState = (menu.hasCraftingResult() || menu.getAdjacentInventoryCount() > 0)
                ? MachineState.RUNNING
                : MachineState.IDLE;
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, MAIN_WIDTH, wbState);

        // 3x3 persistent crafting grid input slots + Ghost-Icons when empty
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int slotIdx = r * 3 + c;
                int sx = x + ExtendedWorkbenchMenu.GRID_X + c * 18;
                int sy = y + ExtendedWorkbenchMenu.GRID_Y + r * 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
                if (!menu.getSlot(slotIdx).hasItem()) {
                    SysCoreUiTheme.drawGhostIcon(gui, sx, sy, GhostIcon.CRAFT_GRID);
                }
            }
        }

        // Angular 22x15 crafting progress/ready arrow
        SysCoreUiTheme.drawProgressArrow(gui, x + 95, y + 41, menu.hasCraftingResult() ? 1.0f : 0.0f);

        // 26x26 elevated focus Output-Slot with #E0A82E semantic output marker
        int outX = x + ExtendedWorkbenchMenu.RESULT_X;
        int outY = y + ExtendedWorkbenchMenu.RESULT_Y;
        SysCoreUiTheme.drawOutputSlotFrame(gui, outX, outY, true);
        if (!menu.getSlot(ExtendedWorkbenchMenu.RESULT_SLOT_INDEX).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, outX, outY, GhostIcon.OUTPUT_SPARK);
        }

        // Player inventory divider + 3x9 + 1x9 slots
        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, ExtendedWorkbenchMenu.PLAYER_INV_Y);
    }

    private void drawRightPresetsPanel(GuiGraphicsExtractor gui, int rx, int ry, int mouseX, int mouseY) {
        SysCoreUiTheme.drawIndustrialFrame(gui, rx, ry, SIDE_PANEL_WIDTH, MAIN_HEIGHT);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, Component.translatable("ui.syscore.workbench.presets_title"), rx, ry);

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        int savedTotal = be != null ? Integer.bitCount(be.getPresetMask()) : 0;
        String countLabel = savedTotal + "/" + ExtendedWorkbenchBlockEntity.PRESET_COUNT;
        gui.text(this.font, countLabel, rx + SIDE_PANEL_WIDTH - 8 - this.font.width(countLabel), ry + 5, SysCoreUiTheme.ACCENT_GLOW, false);

        for (int row = 0; row < PRESETS_PER_PAGE; row++) {
            int presetIdx = presetPage * PRESETS_PER_PAGE + row;
            int cardX = rx + 6;
            int cardY = ry + 39 + row * 32;
            int cardW = SIDE_PANEL_WIDTH - 12; // 112px
            int cardH = 29;

            boolean populated = be != null && be.hasPreset(presetIdx);
            boolean overDelete = deletePresetButtons[row] != null
                    && deletePresetButtons[row].visible
                    && deletePresetButtons[row].isMouseOver(mouseX, mouseY);
            boolean cardHovered = !overDelete
                    && mouseX >= cardX && mouseX < cardX + cardW
                    && mouseY >= cardY && mouseY < cardY + cardH;

            int cardBg = cardHovered ? SysCoreUiTheme.BTN_HOVER_BG : SysCoreUiTheme.SURFACE_ELEVATED;
            gui.fill(cardX, cardY, cardX + cardW, cardY + cardH, cardBg);
            if (cardHovered || saveMode) {
                int border = saveMode ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.ACCENT_CORE;
                gui.outline(cardX, cardY, cardW, cardH, border);
            } else {
                gui.fill(cardX, cardY, cardX + cardW, cardY + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(cardX, cardY, cardX + 1, cardY + cardH, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(cardX, cardY + cardH - 1, cardX + cardW, cardY + cardH, SysCoreUiTheme.BORDER_DEEP);
                gui.fill(cardX + cardW - 1, cardY + 1, cardX + cardW, cardY + cardH, SysCoreUiTheme.BORDER_DEEP);
            }

            // Preset number badge (#1..#8)
            String num = "#" + (presetIdx + 1);
            gui.text(this.font, num, cardX + 3, cardY + 10, populated ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.TEXT_SECONDARY, false);

            // 3x3 Mini Input Grid (24x24px recessed box showing ALL 9 input items in their exact positions!)
            int miniX = cardX + 18;
            int miniY = cardY + 2;
            gui.fill(miniX - 1, miniY - 1, miniX + 25, miniY + 25, SysCoreUiTheme.SLOT_RECESSED);
            gui.outline(miniX - 1, miniY - 1, 26, 26, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(miniX - 1, miniY + 24, miniX + 25, miniY + 25, SysCoreUiTheme.ACCENT_CORE);

            if (populated) {
                for (int gr = 0; gr < 3; gr++) {
                    for (int gc = 0; gc < 3; gc++) {
                        int cellX = miniX + gc * 8;
                        int cellY = miniY + gr * 8;
                        ItemStack inStack = be.getPresetInputStack(presetIdx, gr * 3 + gc);
                        if (!inStack.isEmpty()) {
                            gui.pose().pushMatrix();
                            gui.pose().translate(cellX, cellY);
                            gui.pose().scale(0.5f, 0.5f);
                            gui.fakeItem(inStack, 0, 0);
                            gui.pose().popMatrix();
                        } else {
                            gui.fill(cellX + 3, cellY + 3, cellX + 4, cellY + 4, SysCoreUiTheme.PANEL_BASE);
                        }
                    }
                }

                // Compact I/O arrow between 3x3 inputs and 16x16 output
                int arrowX = cardX + 47;
                int arrowY = cardY + 13;
                gui.fill(arrowX, arrowY, arrowX + 11, arrowY + 2, SysCoreUiTheme.ACCENT_CORE);
                gui.fill(arrowX + 8, arrowY - 2, arrowX + 10, arrowY + 4, SysCoreUiTheme.ACCENT_CORE);
                gui.fill(arrowX + 10, arrowY - 1, arrowX + 12, arrowY + 3, SysCoreUiTheme.ACCENT_GLOW);

                // Output item slot (18x18 recessed with #E0A82E semantic output marker + item icon & stack count)
                int outSlotX = cardX + 63;
                int outSlotY = cardY + 6;
                SysCoreUiTheme.drawOutputSlotFrame(gui, outSlotX, outSlotY, false);
                ItemStack outStack = be.getPresetOutputStack(presetIdx);
                if (!outStack.isEmpty()) {
                    gui.fakeItem(outStack, outSlotX, outSlotY);
                    gui.itemDecorations(this.font, outStack, outSlotX, outSlotY);
                } else {
                    gui.text(this.font, "?", outSlotX + 5, outSlotY + 4, SysCoreUiTheme.STATUS_WARN, false);
                }
            } else {
                // Empty preset slot hint
                Component emptyHint = Component.translatable(saveMode ? "ui.syscore.workbench.click_save" : "ui.syscore.workbench.preset_empty");
                gui.text(this.font, emptyHint, cardX + 48, cardY + 10, saveMode ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.TEXT_SECONDARY, false);
            }
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        if (be == null) {
            return;
        }
        int rx = this.leftPos + MAIN_WIDTH;
        int ry = this.topPos;
        for (int row = 0; row < PRESETS_PER_PAGE; row++) {
            int presetIdx = presetPage * PRESETS_PER_PAGE + row;
            int cardX = rx + 6;
            int cardY = ry + 39 + row * 32;
            int cardW = SIDE_PANEL_WIDTH - 12;
            int cardH = 29;

            boolean overDelete = deletePresetButtons[row] != null
                    && deletePresetButtons[row].visible
                    && deletePresetButtons[row].isMouseOver(mouseX, mouseY);
            if (overDelete) {
                gui.setTooltipForNextFrame(this.font, Component.translatable("ui.syscore.workbench.preset_delete"), mouseX, mouseY);
                return;
            }
            if (mouseX >= cardX && mouseX < cardX + cardW && mouseY >= cardY && mouseY < cardY + cardH) {
                List<Component> lines = buildPresetTooltip(be, presetIdx);
                if (!lines.isEmpty()) {
                    gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                }
                return;
            }
        }
    }

    private List<Component> buildPresetTooltip(ExtendedWorkbenchBlockEntity be, int presetIdx) {
        List<Component> lines = new ArrayList<>();
        RecipePreset preset = be.getPresetRecord(presetIdx);
        lines.add(Component.translatable("ui.syscore.workbench.preset_header", presetIdx + 1)
                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)));

        if (preset.isEmpty()) {
            lines.add(Component.translatable("ui.syscore.workbench.preset_save_hint")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
            return lines;
        }

        // Inputs section (Rein)
        lines.add(Component.translatable("ui.syscore.workbench.inputs_label")
                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_CORE)));
        for (Map.Entry<String, Integer> entry : preset.summarizeInputs().entrySet()) {
            ItemStack st = ExtendedWorkbenchBlockEntity.resolveItemStack(entry.getKey(), entry.getValue());
            String itemName = st.isEmpty() ? entry.getKey() : st.getHoverName().getString();
            lines.add(Component.literal("  " + entry.getValue() + "x ")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                    .append(Component.literal(itemName).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))));
        }

        // Output section (Heraus)
        ItemStack outStack = be.getPresetOutputStack(presetIdx);
        lines.add(Component.translatable("ui.syscore.workbench.output_label")
                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_WARN)));
        if (!outStack.isEmpty()) {
            lines.add(Component.literal("  -> " + outStack.getCount() + "x ")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_WARN_HI))
                    .append(Component.literal(outStack.getHoverName().getString())
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY))));
        } else {
            lines.add(Component.translatable("ui.syscore.workbench.no_recipe_output")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_CRIT_HI)));
        }

        lines.add(Component.translatable(saveMode
                        ? "ui.syscore.workbench.click_overwrite_hint"
                        : "ui.syscore.workbench.click_load_hint")
                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
        return lines;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0) {
            int rx = this.leftPos + MAIN_WIDTH;
            int ry = this.topPos;
            ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
            for (int row = 0; row < PRESETS_PER_PAGE; row++) {
                int presetIdx = presetPage * PRESETS_PER_PAGE + row;
                int cardX = rx + 6;
                int cardY = ry + 39 + row * 32;
                int cardW = SIDE_PANEL_WIDTH - 12;
                int cardH = 29;
                if (event.x() >= cardX && event.x() < cardX + cardW && event.y() >= cardY && event.y() < cardY + cardH) {
                    boolean populated = be != null && be.hasPreset(presetIdx);
                    boolean gridHasItems = be != null && be.hasAnyGridItems();
                    if (saveMode || (!populated && gridHasItems)) {
                        sendMenuButton(ExtendedWorkbenchMenu.BTN_SAVE_PRESET_BASE + presetIdx);
                        saveMode = false;
                        return true;
                    } else if (populated) {
                        sendMenuButton(ExtendedWorkbenchMenu.BTN_LOAD_PRESET_BASE + presetIdx);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int lx = this.leftPos - SIDE_PANEL_WIDTH;
        int rx = this.leftPos + MAIN_WIDTH;
        int y = this.topPos;
        if (mouseY >= y && mouseY < y + MAIN_HEIGHT && scrollY != 0) {
            if (mouseX >= lx && mouseX < this.leftPos) {
                sendMenuButton(scrollY > 0
                        ? ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_UP
                        : ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_DOWN);
                return true;
            }
            if (mouseX >= rx && mouseX < rx + SIDE_PANEL_WIDTH) {
                presetPage = scrollY > 0 ? 0 : 1;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        int totalLeft = guiLeft - SIDE_PANEL_WIDTH;
        int totalRight = guiLeft + MAIN_WIDTH + SIDE_PANEL_WIDTH;
        return mouseX < totalLeft || mouseY < guiTop || mouseX >= totalRight || mouseY >= guiTop + MAIN_HEIGHT;
    }
}
