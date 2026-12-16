package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualPage;
import de.mts.syscore.core.manual.ManualPage.ShowcaseCard;
import de.mts.syscore.core.manual.ManualRegistry;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Illustrated Website-Style Bilingual SysCore Manual screen built strictly on the Industrial Slate Design System:
 * - Spacious 380x226px 1px micro-chamfered frame with 114px navigation sidebar (zero truncated chapter buttons)
 * - Word-wrapped hero header banner with live 16x16 block/item icon (zero overflowing page titles)
 * - Interactive 2-column Industrial Slate showcase cards rendering live 16x16 items/machines that open
 *   {@link SysCoreRecipeBrowserScreen} on click
 * - Smooth mouse-wheel scrolling body area so long step-by-step tutorials never clip.
 */
public class SysCoreManualScreen extends Screen {

    private static final int PANEL_W = 380;
    private static final int PANEL_H = 226;
    private static final int SIDEBAR_W = 114;
    private static final int CONTENT_X = 128;
    private static final int CONTENT_Y = 23;
    private static final int CONTENT_W = PANEL_W - CONTENT_X - 8; // 244px
    private static final int CONTENT_H = PANEL_H - CONTENT_Y - 28; // 175px

    private record CardHitbox(int x, int y, int w, int h, String itemId, ItemStack stack) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final @Nullable Screen parent;
    private final List<ManualChapter> chapters;
    private int selectedChapterIndex = 0;
    private int selectedPageIndex = 0;
    private int scrollPixels = 0;
    private int maxScrollPixels = 0;
    private final List<CardHitbox> activeCardHitboxes = new ArrayList<>();

    private SysCoreButton prevButton;
    private SysCoreButton nextButton;

    public SysCoreManualScreen() {
        this(null, Minecraft.getInstance().getLanguageManager().getSelected(), null);
    }

    public SysCoreManualScreen(String langCode) {
        this(null, langCode, null);
    }

    public SysCoreManualScreen(@Nullable Screen parent, @Nullable String initialChapterId) {
        this(parent, Minecraft.getInstance().getLanguageManager().getSelected(), initialChapterId);
    }

    public SysCoreManualScreen(@Nullable Screen parent, String langCode, @Nullable String initialChapterId) {
        super(Component.translatable("item.syscore.syscore_manual"));
        this.parent = parent;
        this.chapters = ManualRegistry.getInstance().getChapters(langCode);
        if (initialChapterId != null && !initialChapterId.isBlank()) {
            for (int i = 0; i < this.chapters.size(); i++) {
                String cid = this.chapters.get(i).chapterId();
                if (cid.equals(initialChapterId) || cid.endsWith(":" + initialChapterId)) {
                    this.selectedChapterIndex = i;
                    break;
                }
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Chapter sidebar buttons (114px wide -> fits clean German & English chapter titles without ugly cutting)
        for (int i = 0; i < Math.min(chapters.size(), 7); i++) {
            final int idx = i;
            String label = trimToPixels(chapters.get(i).title(), SIDEBAR_W - 10);
            addRenderableWidget(new SysCoreButton(
                    left + 8,
                    top + 24 + i * 20,
                    SIDEBAR_W,
                    17,
                    Component.literal(label),
                    b -> {
                        this.selectedChapterIndex = idx;
                        this.selectedPageIndex = 0;
                        this.scrollPixels = 0;
                        updatePagingButtons();
                    }
            ).withActiveToggle(() -> this.selectedChapterIndex == idx));
        }

        // Quick-access button: In-Game Recipe & Process Browser
        addRenderableWidget(new SysCoreButton(
                left + 8,
                top + PANEL_H - 44,
                SIDEBAR_W,
                16,
                Component.translatable("ui.syscore.recipes.button"),
                b -> Minecraft.getInstance().setScreen(new SysCoreRecipeBrowserScreen(this, "syscore:crusher"))
        ));

        // Quick-access button: Periodic Table (118 Elements)
        addRenderableWidget(new SysCoreButton(
                left + 8,
                top + PANEL_H - 24,
                SIDEBAR_W,
                16,
                Component.translatable("ui.syscore.periodic_table.button"),
                b -> Minecraft.getInstance().setScreen(new PeriodicTableScreen(this))
        ));

        if (parent != null) {
            addRenderableWidget(new SysCoreButton(
                    left + PANEL_W - 28,
                    top + 2,
                    14,
                    14,
                    Component.literal("←"),
                    b -> Minecraft.getInstance().setScreen(parent)
            ));
        }

        // Prev / Next page buttons
        prevButton = addRenderableWidget(new SysCoreButton(
                left + CONTENT_X,
                top + PANEL_H - 24,
                68,
                16,
                Component.translatable("ui.syscore.manual.prev"),
                b -> {
                    if (selectedPageIndex > 0) {
                        selectedPageIndex--;
                        scrollPixels = 0;
                        updatePagingButtons();
                    }
                }
        ));

        nextButton = addRenderableWidget(new SysCoreButton(
                left + PANEL_W - 76,
                top + PANEL_H - 24,
                68,
                16,
                Component.translatable("ui.syscore.manual.next"),
                b -> {
                    ManualChapter ch = currentChapter();
                    if (ch != null && selectedPageIndex + 1 < ch.pages().size()) {
                        selectedPageIndex++;
                        scrollPixels = 0;
                        updatePagingButtons();
                    }
                }
        ));

        updatePagingButtons();
    }

    private String trimToPixels(String raw, int maxPx) {
        if (this.font.width(raw) <= maxPx) {
            return raw;
        }
        return this.font.plainSubstrByWidth(raw, Math.max(12, maxPx - this.font.width("…"))) + "…";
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
        activeCardHitboxes.clear();

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, PANEL_W, PANEL_H);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, this.title, left, top);
        SysCoreUiTheme.drawHeaderStatusLed(gui, left, top, PANEL_W, MachineState.RUNNING);

        // Vertical double-bevel divider between sidebar and tutorial reading pane
        int divX = left + SIDEBAR_W + 10;
        gui.fill(divX, top + SysCoreUiTheme.HEADER_HEIGHT + 1, divX + 1, top + PANEL_H - 2, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(divX + 1, top + SysCoreUiTheme.HEADER_HEIGHT + 1, divX + 2, top + PANEL_H - 2, SysCoreUiTheme.SLOT_EDGE_LIGHT);

        // Recessed reading pane
        int paneX = left + CONTENT_X;
        int paneY = top + CONTENT_Y;
        gui.fill(paneX, paneY, paneX + CONTENT_W, paneY + CONTENT_H, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(paneX, paneY, CONTENT_W, CONTENT_H, SysCoreUiTheme.BORDER_DEEP);

        ManualChapter chapter = currentChapter();
        if (chapter != null && !chapter.pages().isEmpty()) {
            ManualPage page = chapter.pages().get(Math.clamp(selectedPageIndex, 0, chapter.pages().size() - 1));
            renderIllustratedTutorialPage(gui, page, paneX, paneY, mouseX, mouseY);

            String curStr = String.valueOf(selectedPageIndex + 1);
            String sepStr = " / " + chapter.pages().size();
            int totalW = this.font.width(curStr) + this.font.width(sepStr);
            int cx = paneX + (CONTENT_W - totalW) / 2;
            gui.text(this.font, curStr, cx, top + PANEL_H - 20, SysCoreUiTheme.ACCENT_GLOW, false);
            gui.text(this.font, sepStr, cx + this.font.width(curStr), top + PANEL_H - 20, SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);

        // Render card hover tooltip on top
        for (CardHitbox hit : activeCardHitboxes) {
            if (hit.contains(mouseX, mouseY)) {
                List<Component> lines = new ArrayList<>();
                if (!hit.stack().isEmpty()) {
                    lines.add(hit.stack().getHoverName().copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)));
                }
                lines.add(Component.translatable("ui.syscore.manual.click_for_recipe")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)));
                gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                break;
            }
        }
    }

    private void renderIllustratedTutorialPage(
            GuiGraphicsExtractor gui,
            ManualPage page,
            int paneX,
            int paneY,
            int mouseX,
            int mouseY
    ) {
        // 1. Fixed Hero Banner at top of reading pane (word-wrapped title + live 16x16 icon!)
        ItemStack heroStack = page.iconItemId().map(SysCoreManualScreen::resolveItemStack).orElse(ItemStack.EMPTY);
        boolean hasHeroIcon = !heroStack.isEmpty();
        int titleAvailW = CONTENT_W - (hasHeroIcon ? 36 : 14);
        List<FormattedCharSequence> titleLines = this.font.split(Component.literal(page.title()), titleAvailW);
        int bannerH = Math.max(24, 8 + titleLines.size() * 10);

        gui.fill(paneX + 1, paneY + 1, paneX + CONTENT_W - 1, paneY + bannerH, SysCoreUiTheme.SURFACE_ELEVATED);
        gui.fill(paneX + 1, paneY + bannerH, paneX + CONTENT_W - 1, paneY + bannerH + 1, SysCoreUiTheme.ACCENT_CORE);

        int titleStartX = paneX + 6;
        if (hasHeroIcon) {
            int iconBoxX = paneX + 5;
            int iconBoxY = paneY + (bannerH - 18) / 2;
            String heroId = page.iconItemId().orElse("");
            CardHitbox heroHit = new CardHitbox(iconBoxX, iconBoxY, 18, 18, heroId, heroStack);
            boolean hoverHero = heroHit.contains(mouseX, mouseY);
            SysCoreUiTheme.drawSlotFrame(gui, iconBoxX + 1, iconBoxY + 1);
            if (hoverHero) {
                gui.outline(iconBoxX, iconBoxY, 18, 18, SysCoreUiTheme.ACCENT_CORE);
            }
            gui.item(heroStack, iconBoxX + 1, iconBoxY + 1);
            activeCardHitboxes.add(heroHit);
            titleStartX = paneX + 27;
        }

        int ty = paneY + (bannerH - titleLines.size() * 10) / 2 + 1;
        for (FormattedCharSequence line : titleLines) {
            gui.text(this.font, line, titleStartX, ty, SysCoreUiTheme.TEXT_PRIMARY, false);
            ty += 10;
        }

        // 2. Scrollable Body + Interactive Showcase Cards inside scissor viewport
        int viewX = paneX + 1;
        int viewY = paneY + bannerH + 2;
        int viewW = CONTENT_W - 2;
        int viewH = CONTENT_H - bannerH - 3;

        List<ShowcaseCard> cards = page.cards();
        int cardRows = (cards.size() + 1) / 2;
        int cardsBlockH = cardRows > 0 ? (cardRows * 26 + 4) : 0;

        List<FormattedCharSequence> bodyLines = this.font.split(Component.literal(page.body()), viewW - 14);
        int totalContentH = 4 + cardsBlockH + bodyLines.size() * 10 + 6;
        this.maxScrollPixels = Math.max(0, totalContentH - viewH);
        this.scrollPixels = Math.clamp(this.scrollPixels, 0, this.maxScrollPixels);

        gui.enableScissor(viewX, viewY, viewX + viewW, viewY + viewH);

        int curY = viewY + 4 - this.scrollPixels;

        // Render 2-column Website-style Illustrated Showcase Cards
        if (!cards.isEmpty()) {
            int cardW = (viewW - 14) / 2; // 114px each
            for (int i = 0; i < cards.size(); i++) {
                ShowcaseCard card = cards.get(i);
                int col = i % 2;
                int row = i / 2;
                int cx = viewX + 5 + col * (cardW + 4);
                int cy = curY + row * 26;
                int ch = 23;

                ItemStack stack = resolveItemStack(card.itemId());
                CardHitbox hb = new CardHitbox(cx, cy, cardW, ch, card.itemId(), stack);
                boolean hovered = cy + ch > viewY && cy < viewY + viewH && hb.contains(mouseX, mouseY);
                if (cy + ch > viewY && cy < viewY + viewH) {
                    activeCardHitboxes.add(hb);
                }

                gui.fill(cx, cy, cx + cardW, cy + ch, hovered ? SysCoreUiTheme.BTN_HOVER_BG : SysCoreUiTheme.PANEL_BASE);
                gui.outline(cx, cy, cardW, ch, hovered ? SysCoreUiTheme.ACCENT_CORE : SysCoreUiTheme.SLOT_EDGE_LIGHT);

                SysCoreUiTheme.drawSlotFrame(gui, cx + 3, cy + 3);
                if (!stack.isEmpty()) {
                    gui.item(stack, cx + 3, cy + 3);
                }
                int textMaxW = cardW - 24;
                gui.text(this.font, trimToPixels(card.label(), textMaxW), cx + 22, cy + 3, SysCoreUiTheme.ACCENT_GLOW, false);
                if (!card.subtitle().isBlank()) {
                    gui.text(this.font, trimToPixels(card.subtitle(), textMaxW), cx + 22, cy + 13, SysCoreUiTheme.TEXT_SECONDARY, false);
                }
            }
            curY += cardsBlockH;
        }

        // Render wrapped tutorial prose
        for (FormattedCharSequence seq : bodyLines) {
            if (curY + 9 >= viewY && curY <= viewY + viewH) {
                gui.text(this.font, seq, viewX + 6, curY, SysCoreUiTheme.TEXT_SECONDARY, false);
            }
            curY += 10;
        }

        gui.disableScissor();

        // Sleek 3px Industrial Slate scrollbar when page has extra scroll content
        if (this.maxScrollPixels > 0) {
            int trackX = paneX + CONTENT_W - 5;
            int trackY = viewY + 2;
            int trackH = viewH - 4;
            gui.fill(trackX, trackY, trackX + 3, trackY + trackH, SysCoreUiTheme.BORDER_DEEP);
            int thumbH = Math.max(14, Math.round(trackH * ((float) viewH / (float) totalContentH)));
            int thumbY = trackY + Math.round((trackH - thumbH) * ((float) this.scrollPixels / (float) this.maxScrollPixels));
            gui.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, SysCoreUiTheme.ACCENT_CORE);
        }
    }

    private static ItemStack resolveItemStack(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return ItemStack.EMPTY;
        }
        Identifier id = Identifier.tryParse(rawId.contains(":") ? rawId : ("syscore:" + rawId));
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.maxScrollPixels > 0) {
            int delta = (int) Math.round(-scrollY * 14.0);
            this.scrollPixels = Math.clamp(this.scrollPixels + delta, 0, this.maxScrollPixels);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 || event.button() == 1) {
            for (CardHitbox hit : activeCardHitboxes) {
                if (hit.contains(event.x(), event.y()) && !hit.itemId().isBlank()) {
                    AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                    String norm = hit.itemId().contains(":") ? hit.itemId() : ("syscore:" + hit.itemId());
                    SysCoreRecipeBrowserScreen browser;
                    if (event.button() == 1 && de.mts.syscore.core.recipe.RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS.contains(norm)) {
                        browser = new SysCoreRecipeBrowserScreen(this, norm);
                    } else {
                        browser = new SysCoreRecipeBrowserScreen(
                                this,
                                norm,
                                event.button() == 1 ? SysCoreRecipeBrowserScreen.Mode.CONSUMING : SysCoreRecipeBrowserScreen.Mode.PRODUCING
                        );
                    }
                    Minecraft.getInstance().setScreen(browser);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private ManualChapter currentChapter() {
        if (chapters.isEmpty()) {
            return null;
        }
        return chapters.get(Math.clamp(selectedChapterIndex, 0, chapters.size() - 1));
    }

    @Override
    public void onClose() {
        if (parent != null) {
            Minecraft.getInstance().setScreen(parent);
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
