package de.mts.syscore.platform.client.screen;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.core.material.MaterialState;
import de.mts.syscore.platform.client.ui.PeriodicTableIcons;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Interactive 118-element IUPAC Periodic Table viewer built strictly on the Industrial Slate Design System:
 * - Clean 18-column Periodic Table without any bottom text strip
 * - Clicking any element opens an Industrial Slate Element Inspector Modal displaying:
 *   * Element emblem tile with Z, symbol, and physical material swatch
 *   * Melting point (K & °C) with 16x16 pixel-art Flame icon
 *   * Standard physical state with 16x16 Solid Block / Liquid Droplet / Gas Cloud icon
 *   * All Item, Fluid, and Gas variants with live ItemStacks or JAPPA-tinted 16x16 variant sprites.
 */
public class PeriodicTableScreen extends Screen {

    private static final int COLS = 18;
    private static final int CELL_W = 19;
    private static final int CELL_H = 18;
    private static final int PANEL_W = COLS * CELL_W + 16; // 358px
    private static final int PANEL_H = 24 + 9 * CELL_H + 4 + 8; // 198px (no bottom info row!)

    private static final int MODAL_W = 244;
    private static final int MODAL_H = 158;

    private static final List<MaterialForm> ORDERED_FORMS = List.of(
            MaterialForm.ORE,
            MaterialForm.DUST,
            MaterialForm.INGOT,
            MaterialForm.PLATE,
            MaterialForm.WIRE,
            MaterialForm.WAFER,
            MaterialForm.FLUID,
            MaterialForm.GAS
    );

    private final @Nullable Screen parentScreen;
    private final List<MaterialDefinition> elements;
    private @Nullable MaterialDefinition hoveredElement;
    private @Nullable MaterialDefinition selectedElement;

    private SysCoreButton backButton;
    private SysCoreButton closeModalButton;

    public PeriodicTableScreen(@Nullable Screen parentScreen) {
        super(Component.translatable("ui.syscore.periodic_table.title"));
        this.parentScreen = parentScreen;
        this.elements = MaterialRegistry.getInstance().getAllElements();
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Compact Back button nestled cleanly in the natural bottom-left gap next to Actinides (8px outer padding)
        backButton = addRenderableWidget(new SysCoreButton(
                left + 8,
                top + PANEL_H - 8 - 16,
                34,
                16,
                Component.literal("←"),
                b -> Minecraft.getInstance().setScreen(parentScreen)
        ));

        int mx = (this.width - MODAL_W) / 2;
        int my = (this.height - MODAL_H) / 2;
        closeModalButton = addRenderableWidget(new SysCoreButton(
                mx + MODAL_W - 8 - 66,
                my + MODAL_H - 8 - 16,
                66,
                16,
                Component.translatable("ui.syscore.periodic_table.close"),
                b -> setSelectedElement(null)
        ));

        syncWidgetVisibility();
    }

    private void setSelectedElement(@Nullable MaterialDefinition element) {
        this.selectedElement = element;
        syncWidgetVisibility();
    }

    private void syncWidgetVisibility() {
        boolean modalOpen = selectedElement != null;
        if (backButton != null) {
            backButton.visible = !modalOpen;
            backButton.active = !modalOpen;
        }
        if (closeModalButton != null) {
            closeModalButton.visible = modalOpen;
            closeModalButton.active = modalOpen;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        syncWidgetVisibility();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, PANEL_W, PANEL_H);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, this.title, left, top);
        SysCoreUiTheme.drawHeaderStatusLed(gui, left, top, PANEL_W, MachineState.RUNNING);

        int gridX = left + 8;
        int gridY = top + 24;
        hoveredElement = null;
        boolean modalOpen = selectedElement != null;

        MaterialRegistry reg = MaterialRegistry.getInstance();
        for (MaterialDefinition el : elements) {
            int[] rc = gridPositionForZ(el.atomicNumber());
            int cx = gridX + rc[1] * CELL_W;
            int cy = gridY + rc[0] * CELL_H + (rc[0] >= 7 ? 4 : 0);
            int cw = CELL_W - 1;
            int ch = CELL_H - 1;
            boolean active = reg.isMaterialActive(el.id());
            boolean hovered = !modalOpen && mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch;
            boolean isSelected = selectedElement != null && selectedElement.atomicNumber() == el.atomicNumber();
            if (hovered) {
                hoveredElement = el;
            }

            int bg;
            int borderTopLeft;
            int borderBottomRight;
            int textColor;

            if (hovered || isSelected) {
                bg = SysCoreUiTheme.BTN_HOVER_BG;
                borderTopLeft = SysCoreUiTheme.ACCENT_CORE;
                borderBottomRight = SysCoreUiTheme.ACCENT_CORE;
                textColor = SysCoreUiTheme.BTN_HOVER_TEXT;
            } else if (active) {
                bg = SysCoreUiTheme.ACCENT_DEEP;
                borderTopLeft = SysCoreUiTheme.ACCENT_CORE;
                borderBottomRight = SysCoreUiTheme.BORDER_DEEP;
                textColor = SysCoreUiTheme.TEXT_PRIMARY;
            } else {
                bg = SysCoreUiTheme.SLOT_RECESSED;
                borderTopLeft = SysCoreUiTheme.BORDER_DEEP;
                borderBottomRight = SysCoreUiTheme.SLOT_EDGE_LIGHT;
                textColor = SysCoreUiTheme.TEXT_SECONDARY;
            }

            gui.fill(cx, cy, cx + cw, cy + ch, bg);
            gui.fill(cx, cy, cx + cw, cy + 1, borderTopLeft);
            gui.fill(cx, cy, cx + 1, cy + ch, borderTopLeft);
            gui.fill(cx, cy + ch - 1, cx + cw, cy + ch, borderBottomRight);
            gui.fill(cx + cw - 1, cy + 1, cx + cw, cy + ch, borderBottomRight);

            // 2px Vanilla-aligned element color bar along bottom inner edge of cell
            gui.fill(cx + 2, cy + ch - 3, cx + cw - 2, cy + ch - 1, 0xFF000000 | (el.colorHex() & 0x00FFFFFF));
            gui.text(this.font, el.symbol(), cx + 3, cy + 3, textColor, false);
        }

        if (!modalOpen) {
            super.extractRenderState(gui, mouseX, mouseY, partialTick);
            if (backButton != null && backButton.isMouseOver(mouseX, mouseY)) {
                gui.setTooltipForNextFrame(this.font, Component.translatable("ui.syscore.manual.prev"), mouseX, mouseY);
            } else if (hoveredElement != null) {
                List<Component> hintLines = List.of(
                        Component.literal(hoveredElement.symbol() + " — ")
                                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY))
                                .append(getLocalizedElementName(hoveredElement)
                                        .copy()
                                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)))
                                .append(Component.literal(" (Z=" + hoveredElement.atomicNumber() + ")")
                                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))),
                        Component.translatable("ui.syscore.periodic_table.click_hint")
                                .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
                );
                gui.setComponentTooltipForNextFrame(this.font, hintLines, mouseX, mouseY);
            }
            return;
        }

        // Dimmed backdrop + elevated render stratum for Element Inspector Modal
        gui.nextStratum();
        gui.fill(0, 0, this.width, this.height, 0x9610151E);
        gui.nextStratum();

        drawElementInspectorModal(gui, selectedElement, mouseX, mouseY);
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    private void drawElementInspectorModal(GuiGraphicsExtractor gui, MaterialDefinition el, int mouseX, int mouseY) {
        int mx = (this.width - MODAL_W) / 2;
        int my = (this.height - MODAL_H) / 2;
        boolean active = MaterialRegistry.getInstance().isMaterialActive(el.id());

        SysCoreUiTheme.drawIndustrialFrame(gui, mx, my, MODAL_W, MODAL_H);
        SysCoreUiTheme.drawHeaderStatusLed(gui, mx, my, MODAL_W, active ? MachineState.RUNNING : MachineState.IDLE);

        String headerTitle = el.symbol() + " — " + getLocalizedElementName(el).getString() + " (Z=" + el.atomicNumber() + ")";
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, headerTitle, mx, my);

        // 1. Left Element Emblem Tile (40x40px)
        int tileX = mx + 8;
        int tileY = my + 24;
        gui.fill(tileX, tileY, tileX + 40, tileY + 40, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(tileX, tileY, 40, 40, active ? SysCoreUiTheme.ACCENT_CORE : SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.text(this.font, String.valueOf(el.atomicNumber()), tileX + 3, tileY + 3, SysCoreUiTheme.ACCENT_GLOW, false);

        gui.pose().pushMatrix();
        int symW = Math.round(this.font.width(el.symbol()) * 1.5f);
        gui.pose().translate(tileX + (40 - symW) / 2.0f, tileY + 15);
        gui.pose().scale(1.5f, 1.5f);
        gui.text(this.font, el.symbol(), 0, 0, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.pose().popMatrix();

        // 2px authentic physical material swatch bar along bottom of emblem tile
        gui.fill(tileX + 2, tileY + 36, tileX + 38, tileY + 38, 0xFF000000 | (el.colorHex() & 0x00FFFFFF));

        // 2. Right Property Rows (182px wide, 18px tall each, 4px vertical gap)
        int propX = mx + 54;
        int propW = MODAL_W - 54 - 8; // 182px

        // Row A: Melting Point + 16x16 Flame Icon
        int meltY = my + 24;
        drawRecessedBar(gui, propX, meltY, propW, 18);
        PeriodicTableIcons.drawMeltingPointFlame(gui, propX + 2, meltY + 1);

        String kFormatted = el.meltingPointK() < 10.0
                ? String.format(Locale.ROOT, "%.2f", el.meltingPointK())
                : String.format(Locale.ROOT, "%.0f", el.meltingPointK());
        long celsius = Math.round(el.meltingPointK() - 273.15);
        String cFormatted = String.format(Locale.ROOT, "%d", celsius);

        int tx = propX + 21;
        int ty = meltY + 5;
        Component meltLabel = Component.translatable("ui.syscore.periodic_table.melting_point");
        gui.text(this.font, meltLabel, tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);
        tx += this.font.width(meltLabel) + 4;
        gui.text(this.font, kFormatted, tx, ty, SysCoreUiTheme.ACCENT_GLOW, false);
        tx += this.font.width(kFormatted);
        gui.text(this.font, " K (", tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);
        tx += this.font.width(" K (");
        gui.text(this.font, cFormatted, tx, ty, SysCoreUiTheme.ACCENT_GLOW, false);
        tx += this.font.width(cFormatted);
        gui.text(this.font, " °C)", tx, ty, SysCoreUiTheme.TEXT_SECONDARY, false);

        // Row B: Standard Physical State + 16x16 State Icon (Block / Droplet / Gas Cloud)
        int stateY = my + 46;
        drawRecessedBar(gui, propX, stateY, propW, 18);
        PeriodicTableIcons.drawStateIcon(gui, propX + 2, stateY + 1, el.standardState());

        int stx = propX + 21;
        int sty = stateY + 5;
        Component stateLabel = Component.translatable("ui.syscore.periodic_table.state");
        gui.text(this.font, stateLabel, stx, sty, SysCoreUiTheme.TEXT_SECONDARY, false);
        stx += this.font.width(stateLabel) + 4;
        Component stateValue = getLocalizedStateName(el.standardState());
        gui.text(this.font, stateValue, stx, sty, SysCoreUiTheme.TEXT_PRIMARY, false);

        Component statusBadge = Component.translatable(active
                ? "ui.syscore.periodic_table.status_active"
                : "ui.syscore.periodic_table.status_addon");
        int badgeColor = active ? SysCoreUiTheme.STATUS_OK_HI : SysCoreUiTheme.TEXT_SECONDARY;
        gui.text(this.font, statusBadge, propX + propW - 4 - this.font.width(statusBadge), sty, badgeColor, false);

        // 3. Double horizontal divider
        SysCoreUiTheme.drawInventoryDivider(gui, mx, my + 70, MODAL_W);

        // 4. Variants Section (Items / Fluids / Gases)
        gui.text(
                this.font,
                Component.translatable("ui.syscore.periodic_table.variants_header"),
                mx + 8,
                my + 76,
                SysCoreUiTheme.TEXT_SECONDARY,
                false
        );

        List<MaterialForm> elementForms = new ArrayList<>();
        for (MaterialForm f : ORDERED_FORMS) {
            if (el.forms().contains(f)) {
                elementForms.add(f);
            }
        }

        int varY = my + 88;
        int cardW = elementForms.size() >= 8 ? 25 : 28;
        int cardGap = elementForms.size() >= 8 ? 3 : 4;
        int cardH = 34;

        MaterialForm hoveredForm = null;
        ItemStack hoveredRealStack = ItemStack.EMPTY;

        int itemCount = 0;
        int fluidCount = 0;
        int gasCount = 0;

        for (int i = 0; i < elementForms.size(); i++) {
            MaterialForm form = elementForms.get(i);
            if (form == MaterialForm.FLUID) {
                fluidCount++;
            } else if (form == MaterialForm.GAS) {
                gasCount++;
            } else {
                itemCount++;
            }

            int vx = mx + 8 + i * (cardW + cardGap);
            boolean vHover = mouseX >= vx && mouseX < vx + cardW && mouseY >= varY && mouseY < varY + cardH;

            int cardBg = vHover ? SysCoreUiTheme.BTN_HOVER_BG : SysCoreUiTheme.SURFACE_ELEVATED;
            gui.fill(vx, varY, vx + cardW, varY + cardH, cardBg);
            if (vHover) {
                gui.outline(vx, varY, cardW, cardH, SysCoreUiTheme.ACCENT_CORE);
            } else {
                gui.fill(vx, varY, vx + cardW, varY + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(vx, varY, vx + 1, varY + cardH, SysCoreUiTheme.BEVEL_HIGHLIGHT);
                gui.fill(vx, varY + cardH - 1, vx + cardW, varY + cardH, SysCoreUiTheme.BORDER_DEEP);
                gui.fill(vx + cardW - 1, varY + 1, vx + cardW, varY + cardH, SysCoreUiTheme.BORDER_DEEP);
            }

            int slotX = vx + (cardW - 16) / 2;
            int slotY = varY + 3;
            ItemStack realStack = resolveRegisteredMaterialItem(el, form);
            if (!realStack.isEmpty()) {
                SysCoreUiTheme.drawInputSlotFrame(gui, slotX, slotY);
                gui.fakeItem(realStack, slotX, slotY);
            } else {
                SysCoreUiTheme.drawSlotFrame(gui, slotX, slotY);
                PeriodicTableIcons.drawTintedFormIcon(gui, slotX, slotY, form, el.colorHex());
            }

            Component shortTag = Component.translatable("ui.syscore.form.short." + form.name().toLowerCase(Locale.ROOT));
            int tagColor = !realStack.isEmpty() ? SysCoreUiTheme.TEXT_PRIMARY : SysCoreUiTheme.TEXT_SECONDARY;
            gui.centeredText(this.font, shortTag, vx + cardW / 2, varY + 23, tagColor);

            if (vHover) {
                hoveredForm = form;
                hoveredRealStack = realStack;
            }
        }

        // 5. Footer Variant Category Summary (left of Close button)
        int fx = mx + 8;
        int fy = my + MODAL_H - 8 - 12;
        String itemsLbl = Component.translatable("ui.syscore.periodic_table.count_items").getString() + ": ";
        gui.text(this.font, itemsLbl, fx, fy, SysCoreUiTheme.TEXT_SECONDARY, false);
        fx += this.font.width(itemsLbl);
        String iStr = String.valueOf(itemCount);
        gui.text(this.font, iStr, fx, fy, SysCoreUiTheme.ACCENT_GLOW, false);
        fx += this.font.width(iStr);

        String fluidLbl = " | " + Component.translatable("ui.syscore.periodic_table.count_fluids").getString() + ": ";
        gui.text(this.font, fluidLbl, fx, fy, SysCoreUiTheme.TEXT_SECONDARY, false);
        fx += this.font.width(fluidLbl);
        String fStr = String.valueOf(fluidCount);
        gui.text(this.font, fStr, fx, fy, SysCoreUiTheme.ACCENT_GLOW, false);
        fx += this.font.width(fStr);

        String gasLbl = " | " + Component.translatable("ui.syscore.periodic_table.count_gases").getString() + ": ";
        gui.text(this.font, gasLbl, fx, fy, SysCoreUiTheme.TEXT_SECONDARY, false);
        fx += this.font.width(gasLbl);
        gui.text(this.font, String.valueOf(gasCount), fx, fy, SysCoreUiTheme.ACCENT_GLOW, false);

        // Variant hover tooltip
        if (hoveredForm != null) {
            List<Component> tip = buildVariantTooltip(el, hoveredForm, hoveredRealStack, active);
            gui.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private List<Component> buildVariantTooltip(
            MaterialDefinition el,
            MaterialForm form,
            ItemStack realStack,
            boolean elementActive
    ) {
        List<Component> lines = new ArrayList<>();
        String title;
        if (!realStack.isEmpty()) {
            title = realStack.getHoverName().getString();
        } else {
            String elName = getLocalizedElementName(el).getString();
            String formName = Component.translatable("ui.syscore.form.full." + form.name().toLowerCase(Locale.ROOT)).getString();
            title = elName + " — " + formName;
        }
        lines.add(Component.literal(title).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)));

        String catKey = switch (form) {
            case FLUID -> "ui.syscore.periodic_table.cat_fluid";
            case GAS -> "ui.syscore.periodic_table.cat_gas";
            default -> "ui.syscore.periodic_table.cat_item";
        };
        lines.add(Component.translatable(catKey).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)));

        if (!realStack.isEmpty()) {
            Identifier id = BuiltInRegistries.ITEM.getKey(realStack.getItem());
            lines.add(Component.literal(id.toString()).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
            String sourceKey = "minecraft".equals(id.getNamespace())
                    ? "ui.syscore.periodic_table.variant_vanilla"
                    : "ui.syscore.periodic_table.variant_unlocked";
            lines.add(Component.translatable(sourceKey)
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.STATUS_OK_HI)));
            lines.add(Component.translatable("ui.syscore.recipes.drilldown_hint")
                    .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW)));
        } else {
            String key = elementActive
                    ? "ui.syscore.periodic_table.variant_medium"
                    : "ui.syscore.periodic_table.variant_addon";
            lines.add(Component.translatable(key).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)));
        }
        return lines;
    }

    private static void drawRecessedBar(GuiGraphicsExtractor gui, int x, int y, int w, int h) {
        gui.fill(x, y, x + w, y + h, SysCoreUiTheme.SLOT_RECESSED);
        gui.fill(x, y, x + w, y + 1, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(x, y, x + 1, y + h, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(x, y + h - 1, x + w, y + h, SysCoreUiTheme.SLOT_EDGE_LIGHT);
        gui.fill(x + w - 1, y + 1, x + w, y + h, SysCoreUiTheme.SLOT_EDGE_LIGHT);
    }

    private static ItemStack resolveRegisteredMaterialItem(MaterialDefinition el, MaterialForm form) {
        if (form == MaterialForm.GAS) {
            var chemOpt = de.mts.syscore.registry.element.ChemicalElement.byId(el.id());
            if (chemOpt.isPresent()) {
                var fluidEntry = de.mts.syscore.registry.element.ElementRegistry.getFluidEntry(
                        chemOpt.get(),
                        de.mts.syscore.registry.element.ElementForm.GAS
                );
                if (fluidEntry.isPresent()) {
                    return de.mts.syscore.platform.item.GasCanisterItem.createFilled(
                            de.mts.syscore.platform.registry.ModItems.GAS_CANISTER.get(),
                            fluidEntry.get().source().get(),
                            de.mts.syscore.registry.element.FluidUnits.BUCKET_MB
                    );
                }
            }
            return ItemStack.EMPTY;
        }
        String fullId = MaterialRegistry.resolveItemId(el.id(), form);
        Identifier id = Identifier.parse(fullId);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static @Nullable String resolveRecipeLookupId(MaterialDefinition el, MaterialForm form) {
        if (form == MaterialForm.GAS) {
            var chemOpt = de.mts.syscore.registry.element.ChemicalElement.byId(el.id());
            if (chemOpt.isPresent() && chemOpt.get().has(de.mts.syscore.registry.element.ElementForm.GAS)) {
                return "syscore:" + el.id() + "_gas";
            }
            return null;
        }
        if (form == MaterialForm.FLUID) {
            var chemOpt = de.mts.syscore.registry.element.ChemicalElement.byId(el.id());
            if (chemOpt.isPresent()) {
                if (chemOpt.get().has(de.mts.syscore.registry.element.ElementForm.LIQUID_RT)) {
                    return "syscore:liquid_" + el.id();
                }
                if (chemOpt.get().has(de.mts.syscore.registry.element.ElementForm.MOLTEN)) {
                    return "syscore:molten_" + el.id();
                }
                if (chemOpt.get().has(de.mts.syscore.registry.element.ElementForm.CRYO_LIQUID)) {
                    return "syscore:liquid_" + el.id();
                }
            }
        }
        ItemStack st = resolveRegisteredMaterialItem(el, form);
        return st.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
    }

    private static Component getLocalizedElementName(MaterialDefinition el) {
        return Component.translatable("material.syscore." + el.id());
    }

    private static Component getLocalizedStateName(MaterialState state) {
        return Component.translatable("ui.syscore.state." + state.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0 && event.button() != 1) {
            return false;
        }

        if (selectedElement != null) {
            int mx = (this.width - MODAL_W) / 2;
            int my = (this.height - MODAL_H) / 2;

            // Check click on any unlocked variant card inside the Element Inspector Modal
            List<MaterialForm> elementForms = new ArrayList<>();
            for (MaterialForm f : ORDERED_FORMS) {
                if (selectedElement.forms().contains(f)) {
                    elementForms.add(f);
                }
            }
            int varY = my + 88;
            int cardW = elementForms.size() >= 8 ? 25 : 28;
            int cardGap = elementForms.size() >= 8 ? 3 : 4;
            int cardH = 34;
            for (int i = 0; i < elementForms.size(); i++) {
                int vx = mx + 8 + i * (cardW + cardGap);
                if (event.x() >= vx && event.x() < vx + cardW && event.y() >= varY && event.y() < varY + cardH) {
                    String lookupId = resolveRecipeLookupId(selectedElement, elementForms.get(i));
                    if (lookupId != null) {
                        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                        SysCoreRecipeBrowserScreen.Mode openMode = event.button() == 1
                                ? SysCoreRecipeBrowserScreen.Mode.CONSUMING
                                : SysCoreRecipeBrowserScreen.Mode.PRODUCING;
                        Minecraft.getInstance().setScreen(new SysCoreRecipeBrowserScreen(this, lookupId, openMode));
                        return true;
                    }
                }
            }

            if (event.button() == 0 && (event.x() < mx || event.x() >= mx + MODAL_W || event.y() < my || event.y() >= my + MODAL_H)) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                setSelectedElement(null);
                return true;
            }
            return true;
        }

        if (event.button() != 0) {
            return false;
        }

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int gridX = left + 8;
        int gridY = top + 24;

        for (MaterialDefinition el : elements) {
            int[] rc = gridPositionForZ(el.atomicNumber());
            int cx = gridX + rc[1] * CELL_W;
            int cy = gridY + rc[0] * CELL_H + (rc[0] >= 7 ? 4 : 0);
            if (event.x() >= cx && event.x() < cx + CELL_W - 1 && event.y() >= cy && event.y() < cy + CELL_H - 1) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                setSelectedElement(el);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && selectedElement != null) {
            setSelectedElement(null);
            return true;
        }
        return super.keyPressed(event);
    }

    /**
     * Maps IUPAC atomic number Z (1..118) to (row, col) in the standard 18-column Periodic Table.
     * Rows 0..6 are Periods 1..7; Row 7 is Lanthanides (57..71); Row 8 is Actinides (89..103).
     */
    public static int[] gridPositionForZ(int z) {
        if (z == 1) return new int[]{0, 0};
        if (z == 2) return new int[]{0, 17};
        if (z <= 4) return new int[]{1, z - 3};
        if (z <= 10) return new int[]{1, z + 7};
        if (z <= 12) return new int[]{2, z - 11};
        if (z <= 18) return new int[]{2, z - 1};
        if (z <= 36) return new int[]{3, z - 19};
        if (z <= 54) return new int[]{4, z - 37};
        if (z <= 56) return new int[]{5, z - 55};
        if (z <= 71) return new int[]{7, z - 55}; // Lanthanides (cols 2..16)
        if (z <= 86) return new int[]{5, z - 69};
        if (z <= 88) return new int[]{6, z - 87};
        if (z <= 103) return new int[]{8, z - 87}; // Actinides (cols 2..16)
        return new int[]{6, Math.min(17, z - 101)};
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
