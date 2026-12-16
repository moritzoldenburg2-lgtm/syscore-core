package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.qol.clipboard.ClipboardConfig;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import de.mts.syscore.qol.clipboard.data.ClipboardEntry;
import de.mts.syscore.qol.clipboard.data.ClipboardPage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Shared top-left checklist renderer used by the passive HUD and the interactive menu overlay. */
public final class ClipboardOverlayRenderer {

    public static final int WIDTH = 152;
    public static final int HEADER = 16;
    public static final int ROW = 14;
    public static final int FOOTER = 12;

    private static final int HUD_BG = 0xD1191F28;
    private static final int MENU_BG = 0xEB191F28;

    /** Computed geometry for one frame. Button rects are {x, y, w, h} or null when absent. */
    public record Layout(int x, int y, int width, int height, boolean interactive, List<Integer> visible,
                         int hiddenCount, int[] collapseBtn, int[] prevBtn, int[] nextBtn, int[] openBtn) {

        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }

        public int rowY(int visibleIndex) {
            return y + HEADER + visibleIndex * ROW;
        }

        /** Returns the entry index under the mouse or -1. */
        public int entryAt(double mx, double my) {
            if (mx < x || mx >= x + width) {
                return -1;
            }
            for (int i = 0; i < visible.size(); i++) {
                int ry = rowY(i);
                if (my >= ry && my < ry + ROW) {
                    return visible.get(i);
                }
            }
            return -1;
        }

        public static boolean hit(int[] r, double mx, double my) {
            return r != null && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
        }
    }

    private ClipboardOverlayRenderer() {
    }

    public static int owned(ClipboardEntry e) {
        return e.isItem() && e.itemId().isPresent() ? InventoryCountHelper.count(e.itemId().get()) : 0;
    }

    public static boolean done(ClipboardEntry e) {
        return e.isDone(owned(e));
    }

    /** Undone entries first, then completed ones (omitted when hideCompleted). */
    public static List<Integer> orderedIndices(ClipboardData data) {
        List<ClipboardEntry> entries = data.page().entries();
        List<Integer> open = new ArrayList<>();
        List<Integer> closed = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            (done(entries.get(i)) ? closed : open).add(i);
        }
        if (!data.hideCompleted()) {
            open.addAll(closed);
        }
        return open;
    }

    public static Layout layout(ClipboardData data, boolean interactive, int scrollOffset) {
        int x = 8 + ClipboardConfig.offsetX();
        int y = 8 + ClipboardConfig.offsetY();
        List<Integer> ordered = orderedIndices(data);
        List<Integer> visible = new ArrayList<>();
        int hidden = 0;
        if (!data.overlayCollapsed()) {
            int max = ClipboardConfig.maxEntries();
            int start = Math.max(0, Math.min(scrollOffset, Math.max(0, ordered.size() - max)));
            for (int i = start; i < ordered.size() && visible.size() < max; i++) {
                visible.add(ordered.get(i));
            }
            hidden = ordered.size() - visible.size();
        }
        int height = HEADER + visible.size() * ROW + (hidden > 0 ? FOOTER : 0);
        if (!data.overlayCollapsed() && ordered.isEmpty()) {
            height += ROW;
        }
        int[] collapse = null, prev = null, next = null, open = null;
        if (interactive) {
            collapse = new int[]{x + 3, y + 3, 10, 10};
            open = new int[]{x + WIDTH - 13, y + 3, 10, 10};
            if (data.pages().size() > 1) {
                next = new int[]{x + WIDTH - 25, y + 3, 10, 10};
                prev = new int[]{x + WIDTH - 37, y + 3, 10, 10};
            }
        }
        return new Layout(x, y, WIDTH, height, interactive, visible, hidden, collapse, prev, next, open);
    }

    public static void render(GuiGraphicsExtractor gui, Font font, Layout l, ClipboardData data, int mx, int my) {
        int x = l.x(), y = l.y(), w = l.width(), h = l.height();
        // Background with 1px micro-chamfer border (corner pixels transparent).
        gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, l.interactive() ? MENU_BG : HUD_BG);
        int border = SysCoreUiTheme.SLOT_EDGE_LIGHT;
        gui.fill(x + 1, y, x + w - 1, y + 1, border);
        gui.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        gui.fill(x, y + 1, x + 1, y + h - 1, border);
        gui.fill(x + w - 1, y + 1, x + w, y + h - 1, border);

        // Header.
        gui.fill(x + 1, y + 1, x + w - 1, y + HEADER, l.interactive() ? SysCoreUiTheme.SURFACE_ELEVATED : SysCoreUiTheme.PANEL_BASE);
        gui.fill(x + 1, y + HEADER - 1, x + w - 1, y + HEADER, SysCoreUiTheme.BORDER_DEEP);

        ClipboardPage page = data.page();
        int total = page.entries().size();
        int doneCount = 0;
        for (ClipboardEntry e : page.entries()) {
            if (done(e)) {
                doneCount++;
            }
        }
        String counter = doneCount + "/" + total;
        int counterColor = total > 0 && doneCount == total ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.ACCENT_GLOW;

        int titleX = x + 5;
        int rightEdge = x + w - 5;
        if (l.interactive()) {
            drawGlyphButton(gui, font, l.collapseBtn(), data.overlayCollapsed() ? "+" : "-", mx, my);
            drawGlyphButton(gui, font, l.openBtn(), "O", mx, my);
            drawGlyphButton(gui, font, l.prevBtn(), "<", mx, my);
            drawGlyphButton(gui, font, l.nextBtn(), ">", mx, my);
            titleX = x + 16;
            rightEdge = (l.prevBtn() != null ? l.prevBtn()[0] : l.openBtn()[0]) - 3;
        }
        int cw = font.width(counter);
        gui.text(font, counter, rightEdge - cw, y + 4, counterColor, false);
        String title = font.plainSubstrByWidth(page.title(), Math.max(10, rightEdge - cw - 4 - titleX));
        gui.text(font, title, titleX, y + 4, SysCoreUiTheme.TEXT_PRIMARY, false);

        if (data.overlayCollapsed()) {
            return;
        }
        if (total == 0 || l.visible().isEmpty()) {
            if (l.visible().isEmpty() && l.hiddenCount() == 0) {
                gui.text(font, Component.translatable("ui.syscore.clipboard.empty"), x + 6, y + HEADER + 3,
                        SysCoreUiTheme.TEXT_SECONDARY, false);
            }
        }
        for (int i = 0; i < l.visible().size(); i++) {
            int idx = l.visible().get(i);
            ClipboardEntry e = page.entries().get(idx);
            int ry = l.rowY(i);
            boolean hover = l.interactive() && mx >= x && mx < x + w && my >= ry && my < ry + ROW;
            if (hover) {
                gui.fill(x + 1, ry, x + w - 1, ry + ROW, SysCoreUiTheme.SLOT_RECESSED);
            }
            int owned = owned(e);
            boolean isDone = e.isDone(owned);
            int box = l.interactive() ? 9 : 8;
            int bx = x + 4, by = ry + (ROW - box) / 2;
            drawCheckbox(gui, bx, by, box, isDone, hover);
            int tx = bx + box + 3;
            if (e.isItem()) {
                ItemStack stack = e.itemId().flatMap(BuiltInRegistries.ITEM::getOptional)
                        .map(ItemStack::new).orElse(ItemStack.EMPTY);
                gui.pose().pushMatrix();
                gui.pose().translate(tx, ry + 1);
                gui.pose().scale(0.75f, 0.75f);
                gui.fakeItem(stack, 0, 0);
                gui.pose().popMatrix();
                tx += 14;
                String count = owned + "/" + e.targetCount();
                int countW = font.width(count);
                gui.text(font, count, x + w - 5 - countW, ry + 3,
                        isDone ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.ACCENT_GLOW, false);
                String name = font.plainSubstrByWidth(stack.getHoverName().getString(), x + w - 9 - countW - tx);
                gui.text(font, name, tx, ry + 3, isDone ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.TEXT_PRIMARY, false);
            } else {
                String text = font.plainSubstrByWidth(e.text(), x + w - 5 - tx);
                gui.text(font, text, tx, ry + 3, isDone ? SysCoreUiTheme.TEXT_SECONDARY : SysCoreUiTheme.TEXT_PRIMARY, false);
            }
        }
        if (l.hiddenCount() > 0) {
            int fy = y + HEADER + l.visible().size() * ROW + 2;
            gui.text(font, Component.translatable("ui.syscore.clipboard.more", l.hiddenCount()), x + 6, fy,
                    SysCoreUiTheme.TEXT_SECONDARY, false);
        }
    }

    public static void drawCheckbox(GuiGraphicsExtractor gui, int x, int y, int size, boolean checked, boolean hover) {
        int frame = hover ? SysCoreUiTheme.ACCENT_CORE : SysCoreUiTheme.SLOT_EDGE_LIGHT;
        gui.fill(x, y, x + size, y + size, frame);
        gui.fill(x + 1, y + 1, x + size - 1, y + size - 1, SysCoreUiTheme.SLOT_RECESSED);
        if (checked) {
            gui.fill(x + 2, y + 2, x + size - 2, y + size - 2, SysCoreUiTheme.STATUS_OK);
        }
    }

    public static void drawGlyphButton(GuiGraphicsExtractor gui, Font font, int[] r, String glyph, int mx, int my) {
        if (r == null) {
            return;
        }
        boolean hover = Layout.hit(r, mx, my);
        int x = r[0], y = r[1], w = r[2], h = r[3];
        if (hover) {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.ACCENT_CORE);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.BTN_HOVER_BG);
        } else {
            gui.fill(x, y, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);
            gui.fill(x, y, x + w - 1, y + h - 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
            gui.fill(x + 1, y + 1, x + w - 1, y + h - 1, SysCoreUiTheme.SURFACE_ELEVATED);
        }
        int gw = font.width(glyph);
        gui.text(font, glyph, x + (w - gw + 1) / 2, y + (h - 8) / 2 + 1,
                hover ? SysCoreUiTheme.BTN_HOVER_TEXT : SysCoreUiTheme.TEXT_PRIMARY, false);
    }
}
