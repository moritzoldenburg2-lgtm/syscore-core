package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualPage;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Bilingual in-game SysCore Manual screen displaying chapter sidebar, page navigation, and wrapped body text.
 */
public class SysCoreManualScreen extends Screen {

    private final List<ManualChapter> chapters;
    private int selectedChapterIndex = 0;
    private int selectedPageIndex = 0;

    public SysCoreManualScreen(String langCode) {
        super(Component.translatable("item.syscore.syscore_manual"));
        this.chapters = ManualRegistry.getInstance().getChapters(langCode);
    }

    @Override
    protected void init() {
        super.init();
        int panelW = 300;
        int panelH = 200;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Chapter sidebar buttons
        for (int i = 0; i < Math.min(chapters.size(), 8); i++) {
            final int idx = i;
            String label = chapters.get(i).title();
            if (label.length() > 14) {
                label = label.substring(0, 13) + "…";
            }
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                this.selectedChapterIndex = idx;
                this.selectedPageIndex = 0;
            }).bounds(left + 8, top + 24 + i * 20, 88, 18).build());
        }

        // Periodic Table (118 Elements) quick-access button
        addRenderableWidget(Button.builder(Component.translatable("ui.syscore.periodic_table.button"), b -> {
            net.minecraft.client.Minecraft.getInstance().setScreen(new PeriodicTableScreen(this));
        }).bounds(left + 8, top + panelH - 26, 88, 18).build());

        // Prev / Next page buttons
        addRenderableWidget(Button.builder(Component.translatable("ui.syscore.manual.prev"), b -> {
            if (selectedPageIndex > 0) {
                selectedPageIndex--;
            }
        }).bounds(left + 106, top + panelH - 26, 70, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("ui.syscore.manual.next"), b -> {
            ManualChapter ch = currentChapter();
            if (ch != null && selectedPageIndex + 1 < ch.pages().size()) {
                selectedPageIndex++;
            }
        }).bounds(left + panelW - 78, top + panelH - 26, 70, 18).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelW = 300;
        int panelH = 200;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, panelW, panelH);
        // Divider between sidebar and content
        gui.fill(left + 100, top + 6, left + 101, top + panelH - 6, SysCoreUiTheme.BORDER);
        gui.text(this.font, this.title, left + 10, top + 9, SysCoreUiTheme.ACCENT_BLUE, false);

        ManualChapter chapter = currentChapter();
        if (chapter != null && !chapter.pages().isEmpty()) {
            ManualPage page = chapter.pages().get(Math.clamp(selectedPageIndex, 0, chapter.pages().size() - 1));
            gui.text(this.font, page.title(), left + 108, top + 14, SysCoreUiTheme.TEXT_PRIMARY, false);

            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(page.body()), 182);
            int lineY = top + 30;
            for (FormattedCharSequence seq : wrapped) {
                if (lineY > top + panelH - 36) {
                    break;
                }
                gui.text(this.font, seq, left + 108, lineY, SysCoreUiTheme.TEXT_MUTED, false);
                lineY += 10;
            }
            String pageCounter = (selectedPageIndex + 1) + " / " + chapter.pages().size();
            gui.text(this.font, pageCounter, left + 190, top + panelH - 21, SysCoreUiTheme.TEXT_MUTED, false);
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
