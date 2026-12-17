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
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu.AdjacentGridShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tinkers'-Construct-inspired 3-panel Industrial Slate screen for the Extended Workbench:
 * - Left Panel (Dynamic size, flush against center): Up to 9x6 (54 slots = full Double Chest on 1 page without scrolling!),
 *   dynamically shrinking to 9x3 (Single/Ender Chest), 5x1 (Hopper), 3x1 (Furnace), or 3x3 (Dispenser).
 * - Center Panel (176x188): Persistent 3x3 crafting grid, Clear button, 22x15 arrow, 26x26 focus output.
 * - Right Panel (132x188): All 8 Recipe Presets (#1..#8) stacked vertically on one page with clear Input -> Output icons,
 *   instant 1-click Save/Overwrite, and full JEI exclusion bounds via {@link #getExtraGuiAreas()}.
 */
public class ExtendedWorkbenchScreen extends AbstractContainerScreen<ExtendedWorkbenchMenu> {

    public static final int RIGHT_PANEL_WIDTH = 132;
    private static final int MAIN_WIDTH = ExtendedWorkbenchMenu.MAIN_WIDTH;
    private static final int MAIN_HEIGHT = ExtendedWorkbenchMenu.MAIN_HEIGHT;
    private static final int TAB_SIZE = 22;
    private static final int PRESET_COUNT = ExtendedWorkbenchBlockEntity.PRESET_COUNT; // All 8 stacked vertically!
    private static final int PRESET_START_Y = 37;
    private static final int PRESET_ROW_STEP = 18;
    private static final int PRESET_CARD_H = 16;
    private static final String[] SIDE_BADGES = {"N", "E", "S", "W"};

    private boolean saveMode = false;
    private boolean sideDockedTabs = true;

    private final SysCoreTabButton[] sideTabs = new SysCoreTabButton[4];
    private SysCoreButton scrollUpButton;
    private SysCoreButton scrollDownButton;
    private final SysCoreButton[] deletePresetButtons = new SysCoreButton[PRESET_COUNT];

    public ExtendedWorkbenchScreen(ExtendedWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, MAIN_WIDTH, MAIN_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        int rightX = x + MAIN_WIDTH;

        // N/E/S/W 22x22px side tabs dynamically repositioned in refreshWidgetPositions() to hug the dynamic Left Panel!
        for (int i = 0; i < 4; i++) {
            final int sideIdx = i;
            Direction dir = ExtendedWorkbenchBlockEntity.HORIZONTAL_CHEST_SIDES.get(sideIdx);
            SysCoreTabButton tab = new SysCoreTabButton(
                    x - 116 - TAB_SIZE + 1,
                    y + 22 + i * (TAB_SIZE + 2),
                    TAB_SIZE,
                    TAB_SIZE,
                    DockEdge.LEFT,
                    Component.literal(SIDE_BADGES[i]),
                    b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_SELECT_SIDE_BASE + sideIdx)
            ).withSelected(() -> menu.isSideConnected(sideIdx) && menu.getSelectedSideIndex() == sideIdx)
             .withIcon(() -> {
                 ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
                 return (be != null && menu.isSideConnected(sideIdx)) ? be.getAdjacentBlockIcon(dir) : ItemStack.EMPTY;
             });
            sideTabs[i] = addRenderableWidget(tab);
        }

        // Scroll buttons (ONLY visible when a >54-slot modded crate is connected!)
        scrollUpButton = addRenderableWidget(new SysCoreButton(
                x - 44, y + 146, 16, 16, Component.literal("▲"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_UP)
        ));
        scrollDownButton = addRenderableWidget(new SysCoreButton(
                x - 24, y + 146, 16, 16, Component.literal("▼"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_DOWN)
        ));

        // Center Panel: 16x16px Clear Grid icon-button ('C')
        addRenderableWidget(new SysCoreButton(
                x + 98, y + 28, 16, 16, Component.literal("C"),
                b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_CLEAR_GRID)
        ));

        // Right Panel: Full-width Save toggle button in toolbar above the 8 stacked preset rows
        addRenderableWidget(new SysCoreButton(
                rightX + 8, y + 21, RIGHT_PANEL_WIDTH - 16, 14, Component.translatable("ui.syscore.workbench.save"),
                b -> saveMode = !saveMode
        ).withActiveToggle(() -> saveMode));

        // Compact 12x12px Delete ('×') button on each of the 8 vertical preset rows
        for (int row = 0; row < PRESET_COUNT; row++) {
            final int presetIdx = row;
            int cardX = rightX + 8;
            int cardY = y + PRESET_START_Y + row * PRESET_ROW_STEP;
            deletePresetButtons[row] = addRenderableWidget(new SysCoreButton(
                    cardX + 102, cardY + 2, 12, 12, Component.literal("×"),
                    b -> sendMenuButton(ExtendedWorkbenchMenu.BTN_DELETE_PRESET_BASE + presetIdx)
            ).withCriticalSemantic(true));
        }

        refreshWidgetStates();
    }

    private void refreshWidgetStates() {
        AdjacentGridShape shape = menu.getCurrentAdjacentGridShape();
        int leftPanelW = shape.panelWidth();
        int leftX = this.leftPos - leftPanelW;
        int y = this.topPos;

        // Dock N/E/S/W tabs on TOP of Left Panel when Left Panel is narrow/short or near left screen edge, else LEFT edge
        this.sideDockedTabs = shape.panelHeight() >= 114 && (leftX - TAB_SIZE) >= 2;
        for (int i = 0; i < 4; i++) {
            if (sideTabs[i] != null) {
                sideTabs[i].active = menu.isSideConnected(i);
                int tx = sideDockedTabs ? (leftX - TAB_SIZE + 1) : (leftX + 4 + i * (TAB_SIZE + 2));
                int ty = sideDockedTabs ? (y + 20 + i * (TAB_SIZE + 2)) : (y - TAB_SIZE + 1);
                sideTabs[i].setPosition(tx, ty);
            }
        }

        boolean showScroll = shape.scrollable();
        if (scrollUpButton != null) {
            scrollUpButton.visible = showScroll;
            scrollUpButton.active = showScroll && menu.getAdjScrollRow() > 0;
            scrollUpButton.setPosition(this.leftPos - 44, y + shape.panelHeight() - 20);
        }
        if (scrollDownButton != null) {
            scrollDownButton.visible = showScroll;
            scrollDownButton.active = showScroll && menu.getAdjScrollRow() < menu.getMaxAdjScrollRow();
            scrollDownButton.setPosition(this.leftPos - 24, y + shape.panelHeight() - 20);
        }

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        for (int row = 0; row < PRESET_COUNT; row++) {
            if (deletePresetButtons[row] != null) {
                boolean populated = be != null && be.hasPreset(row);
                deletePresetButtons[row].visible = populated;
                deletePresetButtons[row].active = populated;
            }
        }
    }

    /**
     * Exposes the dynamic Left Adjacent Inventory Panel (+ N/E/S/W tabs), Top Tool Rack Bar, and Right Recipe Presets Panel
     * so JEI shifts its item list overlay cleanly out of the way!
     */
    public List<Rect2i> getExtraGuiAreas() {
        AdjacentGridShape shape = menu.getCurrentAdjacentGridShape();
        int leftX = this.leftPos - shape.panelWidth();
        int tabPadLeft = sideDockedTabs ? TAB_SIZE : 0;
        int tabPadTop = sideDockedTabs ? 0 : TAB_SIZE;
        List<Rect2i> areas = new ArrayList<>(3);
        areas.add(new Rect2i(
                leftX - tabPadLeft,
                this.topPos - tabPadTop,
                shape.panelWidth() + tabPadLeft,
                Math.max(shape.panelHeight(), sideDockedTabs ? 114 : shape.panelHeight()) + tabPadTop
        ));
        areas.add(new Rect2i(this.leftPos, this.topPos - 25, MAIN_WIDTH, 25));
        areas.add(new Rect2i(this.leftPos + MAIN_WIDTH, this.topPos, RIGHT_PANEL_WIDTH, MAIN_HEIGHT));
        return areas;
    }

    private static final GhostIcon[] TOOL_RACK_GHOST_ICONS = {
            GhostIcon.TOOL_HAMMER,
            GhostIcon.TOOL_WIRE_CUTTER,
            GhostIcon.TOOL_FILE,
            GhostIcon.TOOL_MORTAR,
            GhostIcon.TOOL_SAW,
            GhostIcon.TOOL_WRENCH,
            GhostIcon.TOOL_SCREWDRIVER
    };

    private void sendMenuButton(int buttonId) {
        var gameMode = Minecraft.getInstance().gameMode;
        if (gameMode != null) {
            gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        refreshWidgetStates();
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, ExtendedWorkbenchMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        drawLeftAdjacentPanel(gui, x, y);
        drawCenterWorkbenchPanel(gui, x, y);
        drawRightPresetsPanel(gui, x + MAIN_WIDTH, y, mouseX, mouseY);
    }

    private void drawLeftAdjacentPanel(GuiGraphicsExtractor gui, int centerLeftX, int ly) {
        AdjacentGridShape shape = menu.getCurrentAdjacentGridShape();
        int panelW = shape.panelWidth();
        int panelH = shape.panelHeight();
        int lx = centerLeftX - panelW;

        SysCoreUiTheme.drawIndustrialFrame(gui, lx, ly, panelW, panelH);

        int connectedCount = menu.getAdjacentInventoryCount();
        MachineState connState = connectedCount > 0 ? MachineState.RUNNING : MachineState.IDLE;
        SysCoreUiTheme.drawHeaderStatusLed(gui, lx, ly, panelW, connState);

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        Component leftHeader;
        int maxTitleW = Math.max(24, panelW - 24);
        if (connectedCount > 0 && be != null) {
            Direction dir = menu.getSelectedDirection();
            String badge = SIDE_BADGES[menu.getSelectedSideIndex()];
            String blockTitle = be.getAdjacentBlockName(dir).getString();
            String combined = badge + ": " + blockTitle;
            if (this.font.width(combined) > maxTitleW) {
                while (combined.length() > 3 && this.font.width(combined + "…") > maxTitleW) {
                    combined = combined.substring(0, combined.length() - 1);
                }
                combined = combined + "…";
            }
            leftHeader = Component.literal(combined);
        } else {
            leftHeader = Component.translatable("ui.syscore.workbench.adjacent_title");
        }
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, leftHeader, lx, ly);

        int totalAdjSlots = menu.getSelectedAdjacentSlotCount();
        if (totalAdjSlots > 0 && shape.cols() > 0) {
            // Draw ONLY the active container slots (e.g. 3 for Furnace, 5 for Hopper, 27 for Chest/EnderChest, 54 for Double Chest!)
            for (int i = ExtendedWorkbenchMenu.ADJ_SLOT_START;
                 i < ExtendedWorkbenchMenu.ADJ_SLOT_START + ExtendedWorkbenchMenu.ADJ_VISIBLE_SLOTS && i < menu.slots.size();
                 i++) {
                Slot slot = menu.slots.get(i);
                if (slot.isActive()) {
                    SysCoreUiTheme.drawSlotFrame(gui, this.leftPos + slot.x, this.topPos + slot.y);
                }
            }
            if (shape.scrollable()) {
                int firstSlot = menu.getAdjScrollRow() * shape.cols() + 1;
                int lastSlot = Math.min(totalAdjSlots, firstSlot + ExtendedWorkbenchMenu.ADJ_VISIBLE_SLOTS - 1);
                gui.text(this.font, firstSlot + "-" + lastSlot + "/" + totalAdjSlots, lx + 8, ly + panelH - 16, SysCoreUiTheme.TEXT_SECONDARY, false);
            }
        } else {
            int cx = lx + panelW / 2;
            int cy = ly + 62;
            gui.fill(cx - 10, cy - 10, cx + 10, cy + 10, SysCoreUiTheme.SURFACE_ELEVATED);
            gui.outline(cx - 10, cy - 10, 20, 20, SysCoreUiTheme.BORDER_DEEP);
            SysCoreUiTheme.drawGhostIcon(gui, cx - 8, cy - 8, GhostIcon.CRAFT_GRID);

            drawPortBox(gui, cx - 5, cy - 24, "N");
            drawPortBox(gui, cx - 5, cy + 14, "S");
            drawPortBox(gui, cx - 24, cy - 5, "W");
            drawPortBox(gui, cx + 14, cy - 5, "E");

            Component noChest = Component.translatable("ui.syscore.workbench.no_chest");
            gui.centeredText(this.font, noChest, cx, ly + 96, SysCoreUiTheme.TEXT_SECONDARY);
        }
    }

    private void drawPortBox(GuiGraphicsExtractor gui, int bx, int by, String label) {
        gui.fill(bx, by, bx + 10, by + 10, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(bx, by, 10, 10, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.text(this.font, label, bx + 2, by + 1, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    private void drawCenterWorkbenchPanel(GuiGraphicsExtractor gui, int x, int y) {
        // Integrated 176x26px T0 Tool Rack docked seamlessly directly above the Extended Workbench header bar
        SysCoreUiTheme.drawTopDockedPanel(gui, x, y - 25, MAIN_WIDTH, ExtendedWorkbenchMenu.TOOL_RACK_PANEL_HEIGHT);
        for (int i = 0; i < ExtendedWorkbenchMenu.TOOL_RACK_SLOTS; i++) {
            int sx = x + ExtendedWorkbenchMenu.TOOL_RACK_X + i * 18;
            int sy = y + ExtendedWorkbenchMenu.TOOL_RACK_Y;
            SysCoreUiTheme.drawSlotFrame(gui, sx, sy);
            int menuSlotIdx = ExtendedWorkbenchMenu.TOOL_RACK_SLOT_START + i;
            if (menuSlotIdx < menu.slots.size() && !menu.getSlot(menuSlotIdx).hasItem()) {
                SysCoreUiTheme.drawGhostIcon(gui, sx, sy, TOOL_RACK_GHOST_ICONS[i]);
            }
        }

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, MAIN_WIDTH, MAIN_HEIGHT);

        MachineState wbState = (menu.hasCraftingResult() || menu.getAdjacentInventoryCount() > 0)
                ? MachineState.RUNNING
                : MachineState.IDLE;
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, MAIN_WIDTH, wbState);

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

        SysCoreUiTheme.drawProgressArrow(gui, x + 95, y + 48, menu.hasCraftingResult() ? 1.0f : 0.0f);

        int outX = x + ExtendedWorkbenchMenu.RESULT_X;
        int outY = y + ExtendedWorkbenchMenu.RESULT_Y;
        SysCoreUiTheme.drawOutputSlotFrame(gui, outX, outY, true);
        if (!menu.getSlot(ExtendedWorkbenchMenu.RESULT_SLOT_INDEX).hasItem()) {
            SysCoreUiTheme.drawGhostIcon(gui, outX, outY, GhostIcon.OUTPUT_SPARK);
        }

        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, ExtendedWorkbenchMenu.PLAYER_INV_Y);
    }

    private void drawRightPresetsPanel(GuiGraphicsExtractor gui, int rx, int ry, int mouseX, int mouseY) {
        SysCoreUiTheme.drawIndustrialFrame(gui, rx, ry, RIGHT_PANEL_WIDTH, MAIN_HEIGHT);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, Component.translatable("ui.syscore.workbench.presets_title"), rx, ry);

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        int savedTotal = be != null ? Integer.bitCount(be.getPresetMask()) : 0;
        String countLabel = savedTotal + "/" + PRESET_COUNT;
        gui.text(this.font, countLabel, rx + RIGHT_PANEL_WIDTH - 8 - this.font.width(countLabel), ry + 5, SysCoreUiTheme.ACCENT_GLOW, false);

        boolean gridReady = menu.hasAnyGridItems();

        // All 8 Presets (#1..#8) stacked vertically!
        int cardW = RIGHT_PANEL_WIDTH - 16; // 116px
        for (int row = 0; row < PRESET_COUNT; row++) {
            int cardX = rx + 8;
            int cardY = ry + PRESET_START_Y + row * PRESET_ROW_STEP;

            boolean populated = be != null && be.hasPreset(row);
            boolean overDelete = deletePresetButtons[row] != null
                    && deletePresetButtons[row].visible
                    && deletePresetButtons[row].isMouseOver(mouseX, mouseY);
            boolean cardHovered = !overDelete
                    && mouseX >= cardX && mouseX < cardX + cardW
                    && mouseY >= cardY && mouseY < cardY + PRESET_CARD_H;

            int cardBg = cardHovered ? SysCoreUiTheme.BTN_HOVER_BG : SysCoreUiTheme.SURFACE_ELEVATED;
            gui.fill(cardX, cardY, cardX + cardW, cardY + PRESET_CARD_H, cardBg);
            if (cardHovered || saveMode) {
                int border = saveMode ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.ACCENT_CORE;
                gui.outline(cardX, cardY, cardW, PRESET_CARD_H, border);
            } else {
                gui.fill(cardX, cardY, cardX + cardW, cardY + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(cardX, cardY, cardX + 1, cardY + PRESET_CARD_H, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(cardX, cardY + PRESET_CARD_H - 1, cardX + cardW, cardY + PRESET_CARD_H, SysCoreUiTheme.BORDER_DEEP);
                gui.fill(cardX + cardW - 1, cardY + 1, cardX + cardW, cardY + PRESET_CARD_H, SysCoreUiTheme.BORDER_DEEP);
            }

            String num = "#" + (row + 1);
            gui.text(this.font, num, cardX + 2, cardY + 4, populated ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.TEXT_SECONDARY, false);

            if (populated) {
                // Summarized input icons (up to 3 distinct input items at 12x12px inside a recessed input strip!)
                int inBoxX = cardX + 16;
                int inBoxY = cardY + 1;
                gui.fill(inBoxX, inBoxY, inBoxX + 44, inBoxY + 14, SysCoreUiTheme.SLOT_RECESSED);
                gui.fill(inBoxX, inBoxY + 13, inBoxX + 44, inBoxY + 14, SysCoreUiTheme.ACCENT_CORE);

                int drawn = 0;
                for (Map.Entry<String, Integer> entry : be.getPresetRecord(row).summarizeInputs().entrySet()) {
                    if (drawn >= 3) break;
                    ItemStack inSt = ExtendedWorkbenchBlockEntity.resolveItemStack(entry.getKey(), entry.getValue());
                    if (!inSt.isEmpty()) {
                        int ix = inBoxX + 1 + drawn * 14;
                        int iy = inBoxY + 1;
                        drawScaledItem(gui, inSt, ix, iy, 0.75f);
                        drawn++;
                    }
                }

                // Signal-Blau I/O arrow ->
                int arrowX = cardX + 63;
                int arrowY = cardY + 7;
                gui.fill(arrowX, arrowY, arrowX + 9, arrowY + 2, SysCoreUiTheme.ACCENT_CORE);
                gui.fill(arrowX + 6, arrowY - 2, arrowX + 8, arrowY + 4, SysCoreUiTheme.ACCENT_CORE);
                gui.fill(arrowX + 8, arrowY - 1, arrowX + 10, arrowY + 3, SysCoreUiTheme.ACCENT_GLOW);

                // Output item box (16x14 recessed with #E0A82E semantic output bar + icon & count)
                int outBoxX = cardX + 76;
                int outBoxY = cardY + 1;
                gui.fill(outBoxX, outBoxY, outBoxX + 23, outBoxY + 14, SysCoreUiTheme.SLOT_RECESSED);
                gui.fill(outBoxX, outBoxY + 13, outBoxX + 23, outBoxY + 14, SysCoreUiTheme.STATUS_WARN);
                ItemStack outStack = be.getPresetOutputStack(row);
                if (!outStack.isEmpty()) {
                    drawScaledItem(gui, outStack, outBoxX + 1, outBoxY + 1, 0.75f);
                    if (outStack.getCount() > 1) {
                        gui.pose().pushMatrix();
                        gui.pose().translate(outBoxX + 13, outBoxY + 6);
                        gui.pose().scale(0.75f, 0.75f);
                        gui.text(this.font, String.valueOf(outStack.getCount()), 0, 0, SysCoreUiTheme.STATUS_WARN_HI, false);
                        gui.pose().popMatrix();
                    }
                } else {
                    gui.text(this.font, "?", outBoxX + 8, outBoxY + 3, SysCoreUiTheme.STATUS_WARN, false);
                }
            } else {
                boolean canDirectSave = saveMode || gridReady;
                Component emptyHint = Component.translatable(canDirectSave
                        ? "ui.syscore.workbench.click_save"
                        : "ui.syscore.workbench.preset_empty");
                gui.text(this.font, emptyHint, cardX + 22, cardY + 4,
                        canDirectSave ? SysCoreUiTheme.ACCENT_GLOW : SysCoreUiTheme.TEXT_SECONDARY, false);
            }
        }
    }

    private void drawScaledItem(GuiGraphicsExtractor gui, ItemStack stack, int x, int y, float scale) {
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(scale, scale);
        gui.fakeItem(stack, 0, 0);
        gui.pose().popMatrix();
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }

        // Empty Tool Rack category orientation tooltip
        de.mts.syscore.platform.crafting.ToolRackCategory[] categories = de.mts.syscore.platform.crafting.ToolRackCategory.values();
        for (int i = 0; i < ExtendedWorkbenchMenu.TOOL_RACK_SLOTS; i++) {
            int sx = this.leftPos + ExtendedWorkbenchMenu.TOOL_RACK_X + i * 18;
            int sy = this.topPos + ExtendedWorkbenchMenu.TOOL_RACK_Y;
            int menuSlotIdx = ExtendedWorkbenchMenu.TOOL_RACK_SLOT_START + i;
            if (mouseX >= sx - 1 && mouseX < sx + 17 && mouseY >= sy - 1 && mouseY < sy + 17) {
                if (menuSlotIdx < menu.slots.size() && !menu.getSlot(menuSlotIdx).hasItem()) {
                    List<Component> tip = List.of(
                            Component.translatable(categories[i].tooltipKey())
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                            Component.translatable("ui.syscore.workbench.tool_slot.hint")
                                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
                    );
                    gui.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            }
        }

        ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
        if (be == null) {
            return;
        }
        int rx = this.leftPos + MAIN_WIDTH;
        int ry = this.topPos;
        int cardW = RIGHT_PANEL_WIDTH - 16;
        for (int row = 0; row < PRESET_COUNT; row++) {
            int cardX = rx + 8;
            int cardY = ry + PRESET_START_Y + row * PRESET_ROW_STEP;

            boolean overDelete = deletePresetButtons[row] != null
                    && deletePresetButtons[row].visible
                    && deletePresetButtons[row].isMouseOver(mouseX, mouseY);
            if (overDelete) {
                gui.setTooltipForNextFrame(this.font, Component.translatable("ui.syscore.workbench.preset_delete"), mouseX, mouseY);
                return;
            }
            if (mouseX >= cardX && mouseX < cardX + cardW && mouseY >= cardY && mouseY < cardY + PRESET_CARD_H) {
                List<Component> lines = buildPresetTooltip(be, row);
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

        lines.add(Component.translatable("ui.syscore.workbench.inputs_label")
                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_CORE)));
        for (Map.Entry<String, Integer> entry : preset.summarizeInputs().entrySet()) {
            ItemStack st = ExtendedWorkbenchBlockEntity.resolveItemStack(entry.getKey(), entry.getValue());
            String itemName = st.isEmpty() ? entry.getKey() : st.getHoverName().getString();
            lines.add(Component.literal("  " + entry.getValue() + "x ")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                    .append(Component.literal(itemName).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))));
        }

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
        // IMPORTANT: Handle preset card clicks BEFORE super.mouseClicked, because AbstractContainerScreen.mouseClicked
        // unconditionally returns true for clicks inside !hasClickedOutside!
        if (event.button() == 0) {
            int rx = this.leftPos + MAIN_WIDTH;
            int ry = this.topPos;
            int cardW = RIGHT_PANEL_WIDTH - 16;
            ExtendedWorkbenchBlockEntity be = menu.getBlockEntity();
            for (int row = 0; row < PRESET_COUNT; row++) {
                // Let the '×' delete button handle clicks on its own bounds
                if (deletePresetButtons[row] != null
                        && deletePresetButtons[row].visible
                        && deletePresetButtons[row].isMouseOver(event.x(), event.y())) {
                    return super.mouseClicked(event, doubleClick);
                }
                int cardX = rx + 8;
                int cardY = ry + PRESET_START_Y + row * PRESET_ROW_STEP;
                if (event.x() >= cardX && event.x() < cardX + cardW && event.y() >= cardY && event.y() < cardY + PRESET_CARD_H) {
                    boolean populated = be != null && be.hasPreset(row);
                    boolean gridHasItems = menu.hasAnyGridItems();
                    if (saveMode || (!populated && gridHasItems)) {
                        if (gridHasItems) {
                            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                            sendMenuButton(ExtendedWorkbenchMenu.BTN_SAVE_PRESET_BASE + row);
                            saveMode = false;
                            return true;
                        }
                    } else if (populated) {
                        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                        sendMenuButton(ExtendedWorkbenchMenu.BTN_LOAD_PRESET_BASE + row);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        AdjacentGridShape shape = menu.getCurrentAdjacentGridShape();
        int lx = this.leftPos - shape.panelWidth();
        int y = this.topPos;
        if (shape.scrollable() && mouseX >= lx && mouseX < this.leftPos && mouseY >= y && mouseY < y + shape.panelHeight() && scrollY != 0) {
            sendMenuButton(scrollY > 0
                    ? ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_UP
                    : ExtendedWorkbenchMenu.BTN_ADJ_SCROLL_DOWN);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        AdjacentGridShape shape = menu.getCurrentAdjacentGridShape();
        int leftX = guiLeft - shape.panelWidth() - (sideDockedTabs ? TAB_SIZE : 0);
        int topY = guiTop - (sideDockedTabs ? 0 : TAB_SIZE);
        int rightX = guiLeft + MAIN_WIDTH + RIGHT_PANEL_WIDTH;
        if (mouseX >= leftX && mouseX < guiLeft && mouseY >= topY && mouseY < guiTop + Math.max(shape.panelHeight(), 114)) {
            return false;
        }
        if (mouseX >= guiLeft && mouseX < guiLeft + MAIN_WIDTH && mouseY >= guiTop - 25 && mouseY < guiTop) {
            return false;
        }
        if (mouseX >= guiLeft && mouseX < rightX && mouseY >= guiTop && mouseY < guiTop + MAIN_HEIGHT) {
            return false;
        }
        return true;
    }
}
