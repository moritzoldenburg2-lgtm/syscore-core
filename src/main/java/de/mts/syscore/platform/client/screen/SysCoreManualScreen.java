package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualPage;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Bilingual in-game SysCore Manual screen built strictly on the Industrial Slate Design System
 * (1px micro-chamfer frame, 18px SURFACE_ELEVATED header bar, SysCoreButton widgets).
 */
public class SysCoreManualScreen extends Screen {

    private static final int PANEL_W = 304;
    private static final int PANEL_H = 204;

    private final List<ManualChapter> chapters;
    private int selectedChapterIndex = 0;
    private int selectedPageIndex = 0;
    private SysCoreButton prevButton;
    private SysCoreButton nextButton;

    public SysCoreManualScreen(String langCode) {
        super(Component.translatable("item.syscore.syscore_manual"));
        this.chapters = ManualRegistry.getInstance().getChapters(langCode);
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Chapter sidebar buttons using Industrial Slate SysCoreButton with Active/On state
        for (int i = 0; i < Math.min(chapters.size(), 7); i++) {
            final int idx = i;
            String label = chapters.get(i).title();
            if (label.length() > 14) {
                label = label.substring(0, 13) + "…";
            }
            addRenderableWidget(new SysCoreButton(
                    left + 8,
                    top + 24 + i * 20,
                    88,
                    16,
                    Component.literal(label),
                    b -> {
                        this.selectedChapterIndex = idx;
                        this.selectedPageIndex = 0;
                        updatePagingButtons();
                    }
            ).withActiveToggle(() -> this.selectedChapterIndex == idx));
        }

        // In-Game Recipe & Process Browser quick-access button
        addRenderableWidget(new SysCoreButton(
                left + 8,
                top + PANEL_H - 44,
                88,
                16,
                Component.translatable("ui.syscore.recipes.button"),
                b -> Minecraft.getInstance().setScreen(new SysCoreRecipeBrowserScreen(this, "syscore:crusher"))
        ));

        // Periodic Table (118 Elements) quick-access button
        addRenderableWidget(new SysCoreButton(
                left + 8,
                top + PANEL_H - 24,
                88,
                16,
                Component.translatable("ui.syscore.periodic_table.button"),
                b -> Minecraft.getInstance().setScreen(new PeriodicTableScreen(this))
        ));

        // Prev / Next page buttons
        prevButton = addRenderableWidget(new SysCoreButton(
                left + 110,
                top + PANEL_H - 24,
                64,
                16,
                Component.translatable("ui.syscore.manual.prev"),
                b -> {
                    if (selectedPageIndex > 0) {
                        selectedPageIndex--;
                        updatePagingButtons();
                    }
                }
        ));

        nextButton = addRenderableWidget(new SysCoreButton(
                left + PANEL_W - 72,
                top + PANEL_H - 24,
                64,
                16,
                Component.translatable("ui.syscore.manual.next"),
                b -> {
                    ManualChapter ch = currentChapter();
                    if (ch != null && selectedPageIndex + 1 < ch.pages().size()) {
                        selectedPageIndex++;
                        updatePagingButtons();
                    }
                }
        ));

        updatePagingButtons();
    }

    private void updatePagingButtons() {
        ManualChapter ch = currentChapter();
        int totalPages = (ch == null) ? 0 : ch.pages().size();
        if (prevButton != null) {
            prevButton.active = selectedPageIndex > 0;
        }
        if (nextButton != null) {
            nextButton.active = selectedPageIndex + 1 < totalPages;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        updatePagingButtons();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, PANEL_W, PANEL_H);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, this.title, left, top);
        SysCoreUiTheme.drawHeaderStatusLed(gui, left, top, PANEL_W, MachineState.RUNNING);

        // Vertical double-bevel divider between sidebar and content
        gui.fill(left + 102, top + SysCoreUiTheme.HEADER_HEIGHT + 1, left + 103, top + PANEL_H - 2, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(left + 103, top + SysCoreUiTheme.HEADER_HEIGHT + 1, left + 104, top + PANEL_H - 2, SysCoreUiTheme.SLOT_EDGE_LIGHT);

        // Recessed reading pane
        gui.fill(left + 108, top + 23, left + PANEL_W - 8, top + PANEL_H - 28, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(left + 108, top + 23, PANEL_W - 116, PANEL_H - 51, SysCoreUiTheme.BORDER_DEEP);

        ManualChapter chapter = currentChapter();
        if (chapter != null && !chapter.pages().isEmpty()) {
            ManualPage page = chapter.pages().get(Math.clamp(selectedPageIndex, 0, chapter.pages().size() - 1));
            gui.text(this.font, page.title(), left + 114, top + 28, SysCoreUiTheme.TEXT_PRIMARY, false);
            gui.fill(left + 114, top + 38, left + PANEL_W - 14, top + 39, SysCoreUiTheme.ACCENT_CORE);

            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(page.body()), PANEL_W - 128);
            int lineY = top + 44;
            for (FormattedCharSequence seq : wrapped) {
                if (lineY > top + PANEL_H - 40) {
                    break;
                }
                gui.text(this.font, seq, left + 114, lineY, SysCoreUiTheme.TEXT_SECONDARY, false);
                lineY += 10;
            }
            String curStr = String.valueOf(selectedPageIndex + 1);
            String sepStr = " / " + chapter.pages().size();
            int totalW = this.font.width(curStr) + this.font.width(sepStr);
            int cx = left + 110 + (PANEL_W - 118 - totalW) / 2;
            gui.text(this.font, curStr, cx, top + PANEL_H - 20, SysCoreUiTheme.ACCENT_GLOW, false);
            gui.text(this.font, sepStr, cx + this.font.width(curStr), top + PANEL_H - 20, SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    private ManualChapter currentChapter() {
        if (chapters.isEmpty()) {
            return null;
        }
        return chapters.get(Math.clamp(selectedChapterIndex, 0, chapters.size() - 1));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
