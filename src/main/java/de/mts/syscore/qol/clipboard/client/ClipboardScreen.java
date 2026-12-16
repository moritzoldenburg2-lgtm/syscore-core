package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import de.mts.syscore.qol.clipboard.data.ClipboardEntry;
import de.mts.syscore.qol.clipboard.data.ClipboardLimits;
import de.mts.syscore.qol.clipboard.data.ClipboardPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Full-screen Industrial Slate editor for the Engineer's Clipboard held in a given inventory slot. */
public class ClipboardScreen extends Screen {

    private static final int W = 224;
    private static final int H = 210;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 40;
    private static final int LIST_W = 208;
    private static final int ROW_H = 20;
    private static final int ROWS = 6;
    private static final int LIST_H = ROW_H * ROWS;
    private static final int SCROLLBAR_W = 4;
    private static final int GRID_COLS = 9;
    private static final int GRID_ROWS = 4;

    private enum Mode { LIST, PICKER, TASK }

    private final int slot;
    private int left;
    private int top;
    private Mode mode = Mode.LIST;
    private int listScroll;
    private int pickerScroll;
    private int shownPage = -1;

    private EditBox titleBox;
    private EditBox taskBox;
    private EditBox searchBox;

    private List<ItemStack> allItems;
    private List<ItemStack> filtered = List.of();

    public ClipboardScreen(int slot) {
        super(Component.translatable("item.syscore.engineers_clipboard"));
        this.slot = slot;
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected void init() {
        super.init();
        left = (width - W) / 2;
        top = (height - H) / 2;

        titleBox = new EditBox(font, left + 8, top + 5, 120, 10, Component.translatable("ui.syscore.clipboard.title_hint"));
        titleBox.setBordered(false);
        titleBox.setMaxLength(ClipboardLimits.MAX_TITLE);
        titleBox.setTextColor(SysCoreUiTheme.TEXT_PRIMARY);
        ClipboardData data = data();
        if (data != null) {
            titleBox.setValue(data.page().title());
            shownPage = data.safeActivePage();
        }
        titleBox.setResponder(value -> {
            ClipboardData d = data();
            if (d != null && !value.equals(d.page().title())) {
                ClipboardClientActions.apply(slot, d.withPage(d.page().withTitle(value)));
            }
        });
        addRenderableWidget(titleBox);

        taskBox = new EditBox(font, left + LIST_X + 2, top + 167, LIST_W - 4, 14, Component.translatable("ui.syscore.clipboard.task_hint"));
        taskBox.setMaxLength(ClipboardLimits.MAX_TEXT);
        taskBox.setHint(Component.translatable("ui.syscore.clipboard.task_hint"));
        taskBox.visible = false;
        addRenderableWidget(taskBox);

        searchBox = new EditBox(font, left + LIST_X + 3, top + LIST_Y + 3, LIST_W - 6, 12, Component.translatable("ui.syscore.clipboard.search"));
        searchBox.setMaxLength(48);
        searchBox.setHint(Component.translatable("ui.syscore.clipboard.search"));
        searchBox.setResponder(v -> {
            pickerScroll = 0;
            refilter();
        });
        searchBox.visible = false;
        addRenderableWidget(searchBox);
        setMode(mode);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private ClipboardData data() {
        return ClipboardClientActions.dataAt(slot);
    }

    private void apply(ClipboardData d) {
        ClipboardClientActions.apply(slot, d);
    }

    private void setMode(Mode m) {
        mode = m;
        taskBox.visible = m == Mode.TASK;
        searchBox.visible = m == Mode.PICKER;
        if (m == Mode.TASK) {
            taskBox.setValue("");
            setFocused(taskBox);
            taskBox.setFocused(true);
        } else if (m == Mode.PICKER) {
            if (allItems == null) {
                allItems = new ArrayList<>();
                for (Item item : BuiltInRegistries.ITEM) {
                    if (item != Items.AIR) {
                        allItems.add(new ItemStack(item));
                    }
                }
            }
            searchBox.setValue("");
            pickerScroll = 0;
            refilter();
            setFocused(searchBox);
            searchBox.setFocused(true);
        } else {
            taskBox.setFocused(false);
            searchBox.setFocused(false);
            setFocused(null);
        }
    }

    private void refilter() {
        if (allItems == null) {
            return;
        }
        String q = searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            filtered = allItems;
            return;
        }
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : allItems) {
            if (s.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || BuiltInRegistries.ITEM.getKey(s.getItem()).toString().contains(q)) {
                out.add(s);
            }
        }
        filtered = out;
    }

    /** Area accepting JEI ghost drops (screen coordinates). */
    public Rect2i listArea() {
        return new Rect2i(left + LIST_X, top + LIST_Y, LIST_W, LIST_H);
    }

    /** Adds an item to the active page (+1 if already present). */
    public void addItem(Identifier id) {
        ClipboardData d = data();
        if (d != null && id != null) {
            apply(d.withItemAdded(id, 1));
            ClipboardClientActions.playClick();
        }
    }

    private List<Integer> visibleIndices(ClipboardData d) {
        List<Integer> out = new ArrayList<>();
        List<ClipboardEntry> entries = d.page().entries();
        for (int i = 0; i < entries.size(); i++) {
            if (!d.hideCompleted() || !ClipboardOverlayRenderer.done(entries.get(i))) {
                out.add(i);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ geometry

    private int[] pinBtn() {
        return new int[]{left + W - 52, top + 1, 16, 16};
    }

    private int[] filterBtn() {
        return new int[]{left + W - 34, top + 1, 16, 16};
    }

    private int[] tabBtn(int i) {
        return new int[]{left + 8 + i * 20, top + 21, 18, 14};
    }

    private int[] footerBtn(int i) {
        int[][] b = {{left + 8, top + 189, 72, 14}, {left + 84, top + 189, 72, 14}, {left + 160, top + 189, 56, 14}};
        return b[i];
    }

    private int rowsAreaRight() {
        return left + LIST_X + LIST_W - SCROLLBAR_W - 1;
    }

    private int[] rowBtn(int rowY, int which) {
        // which: 0 = X, 1 = +, 2 = - (from right to left)
        int x = rowsAreaRight() - 3 - 12 - which * 14;
        return new int[]{x, rowY + 4, 12, 12};
    }

    private static boolean hit(int[] r, double mx, double my) {
        return ClipboardOverlayRenderer.Layout.hit(r, mx, my);
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mx, int my, float pt) {
        ClipboardData d = data();
        if (d == null) {
            onClose();
            return;
        }
        if (d.safeActivePage() != shownPage) {
            shownPage = d.safeActivePage();
            titleBox.setValue(d.page().title());
            listScroll = 0;
        }
        SysCoreUiTheme.drawMicroChamferPanel(gui, left, top, W, H, true);

        // Header: pin, filter, LED.
        drawIconButton(gui, pinBtn(), d.pinnedToHud(), mx, my, 0);
        drawIconButton(gui, filterBtn(), d.hideCompleted(), mx, my, 1);
        ClipboardPage page = d.page();
        int total = page.entries().size();
        int doneCount = 0;
        for (ClipboardEntry e : page.entries()) {
            if (ClipboardOverlayRenderer.done(e)) {
                doneCount++;
            }
        }
        int led = total == 0 ? SysCoreUiTheme.TEXT_SECONDARY : doneCount == total ? SysCoreUiTheme.STATUS_OK : SysCoreUiTheme.ACCENT_CORE;
        gui.fill(left + W - 12, top + 7, left + W - 8, top + 11, led);

        // Tab bar.
        for (int i = 0; i < d.pages().size(); i++) {
            drawTextButton(gui, tabBtn(i), String.valueOf(i + 1), i == d.safeActivePage(), true, mx, my);
        }
        if (d.pages().size() < ClipboardLimits.MAX_PAGES) {
            drawTextButton(gui, tabBtn(d.pages().size()), "+", false, true, mx, my);
        }
        String progress = doneCount + " / " + total;
        gui.text(font, progress, left + W - 8 - font.width(progress), top + 24, SysCoreUiTheme.ACCENT_GLOW, false);

        // List well.
        int lx = left + LIST_X, ly = top + LIST_Y;
        gui.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + LIST_H + 1, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.fill(lx - 1, ly - 1, lx + LIST_W, ly + LIST_H, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(lx, ly, lx + LIST_W, ly + LIST_H, SysCoreUiTheme.SLOT_RECESSED);

        if (mode == Mode.PICKER) {
            renderPicker(gui, mx, my);
        } else {
            renderList(gui, d, mx, my);
        }

        // Footer.
        boolean full = total >= ClipboardLimits.MAX_ENTRIES;
        drawTextButton(gui, footerBtn(0), Component.translatable("ui.syscore.clipboard.add_material").getString(), mode == Mode.PICKER, !full, mx, my);
        drawTextButton(gui, footerBtn(1), Component.translatable("ui.syscore.clipboard.add_task").getString(), mode == Mode.TASK, !full, mx, my);
        drawTextButton(gui, footerBtn(2), Component.translatable("ui.syscore.clipboard.clear").getString(), false, total > 0, mx, my);

        super.extractRenderState(gui, mx, my, pt);
    }

    private void renderList(GuiGraphicsExtractor gui, ClipboardData d, int mx, int my) {
        List<Integer> vis = visibleIndices(d);
        int maxScroll = Math.max(0, vis.size() - ROWS);
        listScroll = Math.max(0, Math.min(listScroll, maxScroll));
        int lx = left + LIST_X, ly = top + LIST_Y;
        if (vis.isEmpty()) {
            gui.text(font, Component.translatable("ui.syscore.clipboard.empty"), lx + 6, ly + 6, SysCoreUiTheme.TEXT_SECONDARY, false);
        }
        List<ClipboardEntry> entries = d.page().entries();
        for (int r = 0; r < ROWS && r + listScroll < vis.size(); r++) {
            ClipboardEntry e = entries.get(vis.get(r + listScroll));
            int ry = ly + r * ROW_H;
            boolean hover = mx >= lx && mx < rowsAreaRight() && my >= ry && my < ry + ROW_H;
            if (r > 0) {
                gui.fill(lx + 2, ry, rowsAreaRight() - 2, ry + 1, SysCoreUiTheme.PANEL_BASE);
            }
            int owned = ClipboardOverlayRenderer.owned(e);
            boolean done = e.isDone(owned);
            ClipboardOverlayRenderer.drawCheckbox(gui, lx + 4, ry + 5, 10, done, hover && mx < lx + 16);
            int[] xb = rowBtn(ry, 0);
            if (e.isItem()) {
                ItemStack stack = e.itemId().flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new).orElse(ItemStack.EMPTY);
                gui.fakeItem(stack, lx + 18, ry + 2);
                int[] plus = rowBtn(ry, 1), minus = rowBtn(ry, 2);
                drawTextButton(gui, minus, "-", false, e.targetCount() > ClipboardLimits.MIN_TARGET, mx, my);
                drawTextButton(gui, plus, "+", false, e.targetCount() < ClipboardLimits.MAX_TARGET, mx, my);
                String counter = owned + "/" + e.targetCount();
                int cw = font.width(counter);
                int cx = minus[0] - 4 - cw;
                gui.text(font, counter, cx, ry + 4, done ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.ACCENT_GLOW, false);
                int nameX = lx + 38;
                String name = font.plainSubstrByWidth(stack.getHoverName().getString(), Math.max(10, cx - 4 - nameX));
                gui.text(font, name, nameX, ry + 4, done ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.TEXT_PRIMARY, false);
                // 2px progress bar.
                int barX0 = nameX, barX1 = minus[0] - 4, barY = ry + 15;
                gui.fill(barX0, barY, barX1, barY + 2, done ? 0x4036B34E : SysCoreUiTheme.PANEL_BASE);
                if (!done) {
                    int fillW = (int) ((barX1 - barX0) * Math.min(1.0, owned / (double) Math.max(1, e.targetCount())));
                    gui.fill(barX0, barY, barX0 + fillW, barY + 2, SysCoreUiTheme.ACCENT_CORE);
                } else {
                    gui.fill(barX0, barY, barX1, barY + 2, SysCoreUiTheme.STATUS_OK);
                }
            } else {
                String text = font.plainSubstrByWidth(e.text(), Math.max(10, xb[0] - 4 - (lx + 18)));
                gui.text(font, text, lx + 18, ry + 6, done ? SysCoreUiTheme.TEXT_SECONDARY : SysCoreUiTheme.TEXT_PRIMARY, false);
            }
            drawTextButton(gui, xb, "x", false, true, mx, my);
        }
        // Scrollbar.
        int sx = left + LIST_X + LIST_W - SCROLLBAR_W;
        gui.fill(sx, ly, sx + SCROLLBAR_W, ly + LIST_H, SysCoreUiTheme.BORDER_DEEP);
        if (vis.size() > ROWS) {
            int thumbH = Math.max(8, LIST_H * ROWS / vis.size());
            int thumbY = ly + (LIST_H - thumbH) * listScroll / maxScroll;
            gui.fill(sx, thumbY, sx + SCROLLBAR_W, thumbY + thumbH, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        }
    }

    private List<ItemStack> inventoryItems() {
        Player player = Minecraft.getInstance().player;
        Set<Item> seen = new LinkedHashSet<>();
        if (player != null) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && !(s.getItem() instanceof de.mts.syscore.qol.clipboard.EngineersClipboardItem)) {
                    seen.add(s.getItem());
                }
            }
        }
        List<ItemStack> out = new ArrayList<>();
        for (Item item : seen) {
            out.add(new ItemStack(item));
        }
        return out;
    }

    private int pickerGridY() {
        return top + LIST_Y + 46;
    }

    private int pickerGridX() {
        return left + LIST_X + (LIST_W - GRID_COLS * 18) / 2;
    }

    private void renderPicker(GuiGraphicsExtractor gui, int mx, int my) {
        int lx = left + LIST_X, ly = top + LIST_Y;
        gui.text(font, Component.translatable("ui.syscore.clipboard.from_inventory"), lx + 4, ly + 18, SysCoreUiTheme.TEXT_SECONDARY, false);
        List<ItemStack> inv = inventoryItems();
        for (int i = 0; i < Math.min(inv.size(), 11); i++) {
            int ix = lx + 4 + i * 18, iy = ly + 27;
            if (mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16) {
                gui.fill(ix - 1, iy - 1, ix + 17, iy + 17, SysCoreUiTheme.ACCENT_CORE);
                gui.fill(ix, iy, ix + 16, iy + 16, SysCoreUiTheme.SLOT_RECESSED);
            }
            gui.fakeItem(inv.get(i), ix, iy);
        }
        gui.fill(lx + 2, ly + 44, lx + LIST_W - 2, ly + 45, SysCoreUiTheme.PANEL_BASE);
        int gx = pickerGridX(), gy = pickerGridY();
        int maxScroll = Math.max(0, (filtered.size() + GRID_COLS - 1) / GRID_COLS - GRID_ROWS);
        pickerScroll = Math.max(0, Math.min(pickerScroll, maxScroll));
        for (int r = 0; r < GRID_ROWS; r++) {
            for (int c = 0; c < GRID_COLS; c++) {
                int idx = (r + pickerScroll) * GRID_COLS + c;
                int sx = gx + c * 18, sy = gy + r * 18;
                SysCoreUiTheme.drawSlotFrame(gui, sx, sy);
                if (idx < filtered.size()) {
                    if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                        gui.fill(sx + 1, sy + 1, sx + 17, sy + 17, SysCoreUiTheme.SURFACE_ELEVATED);
                    }
                    gui.fakeItem(filtered.get(idx), sx + 1, sy + 1);
                }
            }
        }
    }

    private void drawTextButton(GuiGraphicsExtractor gui, int[] r, String label, boolean active, boolean enabled, int mx, int my) {
        int x = r[0], y = r[1], w = r[2], h = r[3];
        boolean hover = enabled && hit(r, mx, my);
        int textColor;
        if (!enabled) {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.BTN_DISABLED_BORDER);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.BTN_DISABLED_BG);
            textColor = SysCoreUiTheme.BTN_DISABLED_TEXT;
        } else if (active) {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.ACCENT_CORE);
            gui.fill(x, y, x + w - 1, y + h - 1, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.ACCENT_DEEP);
            textColor = SysCoreUiTheme.ACCENT_GLOW;
        } else if (hover) {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.ACCENT_CORE);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.BTN_HOVER_BG);
            textColor = SysCoreUiTheme.BTN_HOVER_TEXT;
        } else {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(x, y, x + w - 1, y + h - 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.SURFACE_ELEVATED);
            textColor = SysCoreUiTheme.TEXT_PRIMARY;
        }
        String s = font.plainSubstrByWidth(label, w - 2);
        gui.text(font, s, x + (w - font.width(s) + 1) / 2, y + (h - 8) / 2 + 1, textColor, false);
    }

    /** icon 0 = pin, 1 = filter (pixel pictograms). */
    private void drawIconButton(GuiGraphicsExtractor gui, int[] r, boolean active, int mx, int my, int icon) {
        drawTextButton(gui, r, "", active, true, mx, my);
        int c = active ? SysCoreUiTheme.ACCENT_GLOW : hit(r, mx, my) ? SysCoreUiTheme.BTN_HOVER_TEXT : SysCoreUiTheme.TEXT_PRIMARY;
        int x = r[0], y = r[1];
        if (icon == 0) {
            gui.fill(x + 5, y + 3, x + 11, y + 4, c);
            gui.fill(x + 6, y + 4, x + 10, y + 8, c);
            gui.fill(x + 4, y + 8, x + 12, y + 9, c);
            gui.fill(x + 7, y + 9, x + 9, y + 13, c);
        } else {
            gui.fill(x + 3, y + 4, x + 13, y + 5, c);
            gui.fill(x + 4, y + 5, x + 12, y + 6, c);
            gui.fill(x + 5, y + 6, x + 11, y + 7, c);
            gui.fill(x + 6, y + 7, x + 10, y + 8, c);
            gui.fill(x + 7, y + 8, x + 9, y + 12, c);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        ClipboardData d = data();
        if (d == null || event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        if (hit(pinBtn(), mx, my)) {
            apply(d.withPinned(!d.pinnedToHud()));
            return click();
        }
        if (hit(filterBtn(), mx, my)) {
            apply(d.withHideCompleted(!d.hideCompleted()));
            return click();
        }
        for (int i = 0; i < d.pages().size(); i++) {
            if (hit(tabBtn(i), mx, my)) {
                apply(d.withActivePage(i));
                setMode(Mode.LIST);
                return click();
            }
        }
        if (d.pages().size() < ClipboardLimits.MAX_PAGES && hit(tabBtn(d.pages().size()), mx, my)) {
            apply(d.withNewPage());
            return click();
        }
        boolean full = d.page().entries().size() >= ClipboardLimits.MAX_ENTRIES;
        if (hit(footerBtn(0), mx, my) && !full) {
            setMode(mode == Mode.PICKER ? Mode.LIST : Mode.PICKER);
            return click();
        }
        if (hit(footerBtn(1), mx, my) && !full) {
            setMode(mode == Mode.TASK ? Mode.LIST : Mode.TASK);
            return click();
        }
        if (hit(footerBtn(2), mx, my) && !d.page().entries().isEmpty()) {
            List<ClipboardEntry> keep = new ArrayList<>();
            if (!Minecraft.getInstance().hasShiftDown()) {
                for (ClipboardEntry e : d.page().entries()) {
                    if (!ClipboardOverlayRenderer.done(e)) {
                        keep.add(e);
                    }
                }
            }
            apply(d.withPage(d.page().withEntries(keep)));
            return click();
        }
        if (mode == Mode.PICKER && clickPicker(mx, my)) {
            return true;
        }
        if (mode != Mode.PICKER && clickList(d, mx, my)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean click() {
        ClipboardClientActions.playClick();
        return true;
    }

    private boolean clickPicker(double mx, double my) {
        int lx = left + LIST_X, ly = top + LIST_Y;
        List<ItemStack> inv = inventoryItems();
        for (int i = 0; i < Math.min(inv.size(), 11); i++) {
            int ix = lx + 4 + i * 18, iy = ly + 27;
            if (mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16) {
                addItem(BuiltInRegistries.ITEM.getKey(inv.get(i).getItem()));
                setMode(Mode.LIST);
                return true;
            }
        }
        int gx = pickerGridX(), gy = pickerGridY();
        if (mx >= gx && mx < gx + GRID_COLS * 18 && my >= gy && my < gy + GRID_ROWS * 18) {
            int idx = ((int) (my - gy) / 18 + pickerScroll) * GRID_COLS + (int) (mx - gx) / 18;
            if (idx < filtered.size()) {
                addItem(BuiltInRegistries.ITEM.getKey(filtered.get(idx).getItem()));
                setMode(Mode.LIST);
            }
            return true;
        }
        return false;
    }

    private boolean clickList(ClipboardData d, double mx, double my) {
        int lx = left + LIST_X, ly = top + LIST_Y;
        if (mx < lx || mx >= rowsAreaRight() || my < ly || my >= ly + LIST_H) {
            return false;
        }
        List<Integer> vis = visibleIndices(d);
        int r = (int) (my - ly) / ROW_H;
        if (r + listScroll >= vis.size()) {
            return true;
        }
        int idx = vis.get(r + listScroll);
        ClipboardEntry e = d.page().entries().get(idx);
        int ry = ly + r * ROW_H;
        ClipboardPage page = d.page();
        if (hit(rowBtn(ry, 0), mx, my)) {
            apply(d.withPage(page.withoutEntry(idx)));
        } else if (e.isItem() && hit(rowBtn(ry, 1), mx, my)) {
            apply(d.withPage(page.withEntry(idx, e.withTarget(e.targetCount() + step()))));
        } else if (e.isItem() && hit(rowBtn(ry, 2), mx, my)) {
            apply(d.withPage(page.withEntry(idx, e.withTarget(e.targetCount() - step()))));
        } else if (mx < lx + 16 || !e.isItem()) {
            apply(d.withPage(page.withEntry(idx, e.withChecked(!e.checked()))));
        } else {
            return true;
        }
        return click();
    }

    private static int step() {
        Minecraft mc = Minecraft.getInstance();
        return mc.hasControlDown() ? 64 : mc.hasShiftDown() ? 16 : 1;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        ClipboardData d = data();
        int lx = left + LIST_X, ly = top + LIST_Y;
        boolean inList = d != null && mx >= lx && mx < lx + LIST_W && my >= ly && my < ly + LIST_H;
        if (!inList || sy == 0) {
            return super.mouseScrolled(mx, my, sx, sy);
        }
        int dir = sy > 0 ? 1 : -1;
        if (mode == Mode.PICKER) {
            pickerScroll -= dir;
            return true;
        }
        // Wheel over the counter/button zone of a material row adjusts its target; elsewhere it scrolls.
        List<Integer> vis = visibleIndices(d);
        int r = (int) (my - ly) / ROW_H;
        if (r + listScroll < vis.size() && mx >= lx + 110 && mx < rowsAreaRight()) {
            int idx = vis.get(r + listScroll);
            ClipboardEntry e = d.page().entries().get(idx);
            if (e.isItem()) {
                apply(d.withPage(d.page().withEntry(idx, e.withTarget(e.targetCount() + dir * step()))));
                return true;
            }
        }
        listScroll -= dir;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (mode == Mode.TASK && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            String text = taskBox.getValue().trim();
            ClipboardData d = data();
            if (!text.isEmpty() && d != null) {
                apply(d.withPage(d.page().withAppended(ClipboardEntry.text(text))));
                ClipboardClientActions.playClick();
            }
            setMode(Mode.LIST);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && mode != Mode.LIST) {
            setMode(Mode.LIST);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && titleBox.isFocused()) {
            titleBox.setFocused(false);
            setFocused(null);
            return true;
        }
        boolean typing = titleBox.isFocused() || taskBox.isFocused() || searchBox.isFocused();
        if (typing) {
            // Swallow inventory key etc. while typing.
            super.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }
}
