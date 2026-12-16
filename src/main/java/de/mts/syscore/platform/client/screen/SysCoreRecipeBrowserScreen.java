package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.recipe.RecipeCatalogService;
import de.mts.syscore.core.recipe.RecipeCatalogService.CatalogEntry;
import de.mts.syscore.core.recipe.RecipeCatalogService.StackEntry;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.registry.ModItems;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * In-Game Industrial Slate Recipe & Process Browser ({@code 276x202px} micro-chamfered frame):
 * <ul>
 *     <li>Dedicated-Server-safe via {@link RecipeCatalogService} ({@code assets/syscore/recipe_catalog.json})</li>
 *     <li>Tabs for <b>Production / Sourcing</b>, <b>Uses</b>, and <b>Workstation Recipes</b> across all 11 machines</li>
 *     <li>Interactive drill-down: Left-Click any item or fluid/gas to inspect how it is made; Right-Click to inspect its uses</li>
 * </ul>
 */
public class SysCoreRecipeBrowserScreen extends Screen {

    public enum Mode {
        PRODUCING,
        CONSUMING,
        WORKSTATION
    }

    private static final int PANEL_W = 276;
    private static final int PANEL_H = 202;
    private static final int CARDS_PER_PAGE = 3;
    private static final int CARD_H = 44;

    private record InteractiveSlotHit(int x, int y, int w, int h, String resourceId, List<Component> tooltip) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final @Nullable Screen parentScreen;
    private Mode mode;
    private String focusResourceId;
    private int workstationIndex = 0;
    private int page = 0;

    private List<CatalogEntry> activeEntries = List.of();
    private final List<InteractiveSlotHit> frameHits = new ArrayList<>();

    private SysCoreButton prevMachineBtn;
    private SysCoreButton nextMachineBtn;
    private SysCoreButton prevPageBtn;
    private SysCoreButton nextPageBtn;

    /**
     * Opens the browser focused on a specific Item, Fluid, or Gas ID (e.g. from {@link PeriodicTableScreen}).
     */
    public SysCoreRecipeBrowserScreen(@Nullable Screen parentScreen, String resourceId, Mode initialMode) {
        super(Component.translatable("ui.syscore.recipes.title"));
        this.parentScreen = parentScreen;
        this.focusResourceId = (resourceId == null || resourceId.isBlank()) ? "syscore:silver_ingot" : resourceId;
        this.mode = initialMode == null ? Mode.PRODUCING : initialMode;
        ensureClientCatalogLoaded();
        refreshEntries();
    }

    /**
     * Opens the browser filtered to a specific SysCore machine workstation (e.g. from {@link Tier1MachineScreen}
     * or {@link ProcessMachineScreen}).
     */
    public SysCoreRecipeBrowserScreen(@Nullable Screen parentScreen, String machineId) {
        super(Component.translatable("ui.syscore.recipes.title"));
        this.parentScreen = parentScreen;
        this.focusResourceId = "syscore:silver_ingot";
        this.mode = Mode.WORKSTATION;
        String norm = RecipeCatalogService.normalizeWorkstation(machineId);
        int idx = RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS.indexOf(norm);
        this.workstationIndex = Math.max(0, idx);
        ensureClientCatalogLoaded();
        refreshEntries();
    }

    private static void ensureClientCatalogLoaded() {
        Identifier resLoc = Identifier.fromNamespaceAndPath("syscore", "recipe_catalog.json");
        try {
            var opt = Minecraft.getInstance().getResourceManager().getResource(resLoc);
            if (opt.isPresent()) {
                try (var stream = opt.get().open();
                     var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    RecipeCatalogService loaded = RecipeCatalogService.fromJsonReader(reader);
                    if (!loaded.getAllEntries().isEmpty()) {
                        RecipeCatalogService.setDefault(loaded);
                    }
                }
            }
        } catch (Exception ignored) {
            RecipeCatalogService.getDefault();
        }
    }

    private void refreshEntries() {
        RecipeCatalogService svc = RecipeCatalogService.getDefault();
        this.activeEntries = switch (mode) {
            case PRODUCING -> svc.findProducing(focusResourceId);
            case CONSUMING -> svc.findConsuming(focusResourceId);
            case WORKSTATION -> svc.findForWorkstation(currentWorkstationId());
        };
        this.page = 0;
        updateButtonStates();
    }

    private String currentWorkstationId() {
        List<String> ws = RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS;
        return ws.get(Math.clamp(workstationIndex, 0, ws.size() - 1));
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Back button + 3 Mode tabs along top toolbar (y = top + 22, 8px outer padding, 4px gaps)
        addRenderableWidget(new SysCoreButton(
                left + 8, top + 22, 24, 16, Component.literal("←"),
                b -> Minecraft.getInstance().setScreen(parentScreen)
        ));

        addRenderableWidget(new SysCoreButton(
                left + 36, top + 22, 74, 16, Component.translatable("ui.syscore.recipes.tab_producing"),
                b -> {
                    this.mode = Mode.PRODUCING;
                    refreshEntries();
                }
        ).withActiveToggle(() -> mode == Mode.PRODUCING));

        addRenderableWidget(new SysCoreButton(
                left + 114, top + 22, 70, 16, Component.translatable("ui.syscore.recipes.tab_consuming"),
                b -> {
                    this.mode = Mode.CONSUMING;
                    refreshEntries();
                }
        ).withActiveToggle(() -> mode == Mode.CONSUMING));

        addRenderableWidget(new SysCoreButton(
                left + 188, top + 22, 80, 16, Component.translatable("ui.syscore.recipes.tab_machines"),
                b -> {
                    this.mode = Mode.WORKSTATION;
                    refreshEntries();
                }
        ).withActiveToggle(() -> mode == Mode.WORKSTATION));

        // Workstation selector buttons (< / >) when in WORKSTATION mode
        prevMachineBtn = addRenderableWidget(new SysCoreButton(
                left + PANEL_W - 8 - 36, top + 178, 16, 16, Component.literal("«"),
                b -> {
                    int n = RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS.size();
                    workstationIndex = (workstationIndex - 1 + n) % n;
                    refreshEntries();
                }
        ));
        nextMachineBtn = addRenderableWidget(new SysCoreButton(
                left + PANEL_W - 8 - 16, top + 178, 16, 16, Component.literal("»"),
                b -> {
                    int n = RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS.size();
                    workstationIndex = (workstationIndex + 1) % n;
                    refreshEntries();
                }
        ));

        // Page navigation buttons at bottom-left
        prevPageBtn = addRenderableWidget(new SysCoreButton(
                left + 8, top + 178, 16, 16, Component.literal("◀"),
                b -> {
                    if (page > 0) {
                        page--;
                        updateButtonStates();
                    }
                }
        ));
        nextPageBtn = addRenderableWidget(new SysCoreButton(
                left + 28, top + 178, 16, 16, Component.literal("▶"),
                b -> {
                    if (page < getMaxPage()) {
                        page++;
                        updateButtonStates();
                    }
                }
        ));

        updateButtonStates();
    }

    private int getMaxPage() {
        if (activeEntries.isEmpty()) {
            return 0;
        }
        return (activeEntries.size() - 1) / CARDS_PER_PAGE;
    }

    private void updateButtonStates() {
        boolean wsMode = mode == Mode.WORKSTATION;
        if (prevMachineBtn != null) {
            prevMachineBtn.visible = wsMode;
            prevMachineBtn.active = wsMode;
        }
        if (nextMachineBtn != null) {
            nextMachineBtn.visible = wsMode;
            nextMachineBtn.active = wsMode;
        }
        if (prevPageBtn != null) {
            prevPageBtn.active = page > 0;
        }
        if (nextPageBtn != null) {
            nextPageBtn.active = page < getMaxPage();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        updateButtonStates();
        frameHits.clear();

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        SysCoreUiTheme.drawIndustrialFrame(gui, left, top, PANEL_W, PANEL_H);
        SysCoreUiTheme.drawHeaderTitle(gui, this.font, this.title, left, top);
        SysCoreUiTheme.drawHeaderStatusLed(gui, left, top, PANEL_W, MachineState.RUNNING);

        // Context subject strip in footer center
        Component subjectLabel = mode == Mode.WORKSTATION
                ? resolveDisplayName(currentWorkstationId())
                : resolveDisplayName(focusResourceId);
        String pageInfo = (activeEntries.isEmpty() ? "0 / 0" : ((page + 1) + " / " + (getMaxPage() + 1)))
                + " (" + activeEntries.size() + ")";
        gui.text(this.font, pageInfo, left + 50, top + 182, SysCoreUiTheme.ACCENT_GLOW, false);
        int subjX = left + 50 + this.font.width(pageInfo) + 6;
        int maxSubjW = (mode == Mode.WORKSTATION ? (PANEL_W - 52 - subjX + left) : (PANEL_W - 12 - subjX + left));
        String clippedSubject = this.font.plainSubstrByWidth(subjectLabel.getString(), Math.max(24, maxSubjW));
        gui.text(this.font, clippedSubject, subjX, top + 182, SysCoreUiTheme.TEXT_PRIMARY, false);

        if (activeEntries.isEmpty()) {
            gui.text(
                    this.font,
                    Component.translatable("ui.syscore.recipes.empty"),
                    left + 16,
                    top + 96,
                    SysCoreUiTheme.TEXT_SECONDARY,
                    false
            );
        } else {
            int startIdx = page * CARDS_PER_PAGE;
            int endIdx = Math.min(activeEntries.size(), startIdx + CARDS_PER_PAGE);
            for (int i = startIdx; i < endIdx; i++) {
                int localRow = i - startIdx;
                int cardX = left + 8;
                int cardY = top + 42 + localRow * (CARD_H + 3);
                drawRecipeCard(gui, cardX, cardY, PANEL_W - 16, CARD_H, activeEntries.get(i), mouseX, mouseY);
            }
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);

        // Render hovered item/fluid tooltip on top
        for (InteractiveSlotHit hit : frameHits) {
            if (hit.contains(mouseX, mouseY)) {
                gui.setComponentTooltipForNextFrame(this.font, hit.tooltip(), mouseX, mouseY);
                break;
            }
        }
    }

    private void drawRecipeCard(
            GuiGraphicsExtractor gui,
            int x,
            int y,
            int w,
            int h,
            CatalogEntry entry,
            int mouseX,
            int mouseY
    ) {
        // Elevated card with Industrial Slate bevel
        gui.fill(x, y, x + w, y + h, SysCoreUiTheme.SURFACE_ELEVATED);
        gui.fill(x, y, x + w, y + 1, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        gui.fill(x, y, x + 1, y + h, SysCoreUiTheme.BEVEL_HIGHLIGHT);
        gui.fill(x, y + h - 1, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);
        gui.fill(x + w - 1, y + 1, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);

        // Top mini-bar: workstation icon + process title + FE & duration telemetry
        ItemStack wsStack = resolveIconStack(entry.workstationId());
        if (!wsStack.isEmpty()) {
            gui.fakeItem(wsStack, x + 3, y + 2);
        }
        String wsTitle = resolveDisplayName(entry.workstationId()).getString();
        if (!entry.subProcessId().equalsIgnoreCase(entry.kind())
                && !entry.workstationId().endsWith(entry.subProcessId())) {
            wsTitle = wsTitle + " [" + entry.subProcessId() + "]";
        }
        gui.text(this.font, this.font.plainSubstrByWidth(wsTitle, 148), x + 22, y + 5, SysCoreUiTheme.TEXT_PRIMARY, false);

        if (entry.energyFe() > 0 || entry.ticks() > 0) {
            String meta = (entry.energyFe() > 0 ? (entry.energyFe() + " FE") : "")
                    + (entry.energyFe() > 0 && entry.ticks() > 0 ? " | " : "")
                    + (entry.ticks() > 0 ? String.format(Locale.ROOT, "%.1fs", entry.ticks() / 20.0) : "");
            gui.text(this.font, meta, x + w - 4 - this.font.width(meta), y + 5, SysCoreUiTheme.ACCENT_GLOW, false);
        }

        // Inputs on left (x + 6 .. x + 104, y + 22)
        int inX = x + 6;
        int slotY = y + 22;
        for (StackEntry itemIn : entry.itemInputs()) {
            if (inX + 18 > x + 112) break;
            drawInteractiveItemSlot(gui, inX, slotY, itemIn, false, mouseX, mouseY);
            inX += 20;
        }
        for (StackEntry fluidIn : entry.fluidInputs()) {
            if (inX + 18 > x + 112) break;
            drawInteractiveFluidSlot(gui, inX, slotY, fluidIn, false, mouseX, mouseY);
            inX += 20;
        }
        if (entry.itemInputs().isEmpty() && entry.fluidInputs().isEmpty()) {
            gui.text(this.font, "Air (0 In)", x + 8, slotY + 4, SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        // Center angular 22x15 progress arrow at x + 116, y + 23
        SysCoreUiTheme.drawProgressArrow(gui, x + 114, y + 23, 1.0f);

        // Outputs on right (x + 142 .. x + w - 6, y + 22)
        int outX = x + 142;
        for (StackEntry itemOut : entry.itemOutputs()) {
            if (outX + 18 > x + w - 4) break;
            drawInteractiveItemSlot(gui, outX, slotY, itemOut, true, mouseX, mouseY);
            outX += 20;
        }
        for (StackEntry fluidOut : entry.fluidOutputs()) {
            if (outX + 18 > x + w - 4) break;
            drawInteractiveFluidSlot(gui, outX, slotY, fluidOut, true, mouseX, mouseY);
            outX += 20;
        }
    }

    private void drawInteractiveItemSlot(
            GuiGraphicsExtractor gui,
            int sx,
            int sy,
            StackEntry entry,
            boolean isOutput,
            int mouseX,
            int mouseY
    ) {
        if (isOutput) {
            SysCoreUiTheme.drawOutputSlotFrame(gui, sx, sy, false);
        } else {
            SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
        }
        if (mouseX >= sx - 1 && mouseX < sx + 17 && mouseY >= sy - 1 && mouseY < sy + 17) {
            gui.outline(sx - 1, sy - 1, 18, 18, SysCoreUiTheme.ACCENT_GLOW);
        }
        ItemStack stack = resolveItemStack(entry.id(), entry.amount());
        if (!stack.isEmpty()) {
            gui.fakeItem(stack, sx, sy);
            if (entry.amount() > 1) {
                gui.itemDecorations(this.font, stack, sx, sy);
            }
        }
        List<Component> tip = List.of(
                resolveDisplayName(entry.id()).copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                Component.literal(entry.amount() + "x  ").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                        .append(Component.literal(entry.id()).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                Component.translatable("ui.syscore.recipes.drilldown_hint")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
        );
        frameHits.add(new InteractiveSlotHit(sx - 1, sy - 1, 18, 18, entry.id(), tip));
    }

    private void drawInteractiveFluidSlot(
            GuiGraphicsExtractor gui,
            int sx,
            int sy,
            StackEntry entry,
            boolean isOutput,
            int mouseX,
            int mouseY
    ) {
        if (isOutput) {
            SysCoreUiTheme.drawOutputSlotFrame(gui, sx, sy, false);
        } else {
            SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
        }
        Fluid fluid = resolveFluid(entry.id());
        ItemStack containerPreview = resolveFluidContainerIcon(fluid);
        if (!containerPreview.isEmpty()) {
            gui.fakeItem(containerPreview, sx, sy);
        } else {
            int col = fluid != Fluids.EMPTY ? ProcessMachineScreen.resolveFluidDisplayColor(fluid) : SysCoreUiTheme.ACCENT_CORE;
            gui.fill(sx + 2, sy + 2, sx + 14, sy + 14, col);
            gui.fill(sx + 2, sy + 2, sx + 14, sy + 4, SysCoreUiTheme.ACCENT_GLOW);
        }
        if (mouseX >= sx - 1 && mouseX < sx + 17 && mouseY >= sy - 1 && mouseY < sy + 17) {
            gui.outline(sx - 1, sy - 1, 18, 18, SysCoreUiTheme.ACCENT_GLOW);
        }

        List<Component> tip = List.of(
                resolveDisplayName(entry.id()).copy().withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                Component.literal(entry.amount() + " mB  ").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                        .append(Component.literal(entry.id()).withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))),
                Component.translatable("ui.syscore.recipes.drilldown_hint")
                        .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY))
        );
        frameHits.add(new InteractiveSlotHit(sx - 1, sy - 1, 18, 18, entry.id(), tip));
    }

    private static ItemStack resolveIconStack(String workstationId) {
        if ("syscore:worldgen".equals(workstationId)) {
            return new ItemStack(Items.IRON_PICKAXE);
        }
        return resolveItemStack(workstationId, 1);
    }

    private static ItemStack resolveItemStack(String idStr, int count) {
        Identifier id = Identifier.tryParse(idStr);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, count));
    }

    private static Fluid resolveFluid(String idStr) {
        Identifier id = Identifier.tryParse(idStr);
        return id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(id);
    }

    private static ItemStack resolveFluidContainerIcon(Fluid fluid) {
        if (fluid == Fluids.EMPTY) {
            return ItemStack.EMPTY;
        }
        if (ElementRegistry.findElementForGasFluid(fluid).isPresent()) {
            return GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), fluid, FluidUnits.BUCKET_MB);
        }
        Item bucket = fluid.getBucket();
        return bucket != Items.AIR ? new ItemStack(bucket) : ItemStack.EMPTY;
    }

    private static Component resolveDisplayName(String idStr) {
        if ("syscore:worldgen".equals(idStr)) {
            return Component.translatable("ui.syscore.recipes.worldgen");
        }
        ItemStack st = resolveItemStack(idStr, 1);
        if (!st.isEmpty()) {
            return st.getHoverName();
        }
        Fluid fl = resolveFluid(idStr);
        if (fl != Fluids.EMPTY) {
            return new FluidStack(fl, 1000).getHoverName();
        }
        return Component.literal(idStr);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0 || event.button() == 1) {
            for (InteractiveSlotHit hit : frameHits) {
                if (hit.contains(event.x(), event.y())) {
                    AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                    this.focusResourceId = hit.resourceId();
                    this.mode = (event.button() == 1) ? Mode.CONSUMING : Mode.PRODUCING;
                    refreshEntries();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY < 0 && page < getMaxPage()) {
            page++;
            updateButtonStates();
            return true;
        } else if (scrollY > 0 && page > 0) {
            page--;
            updateButtonStates();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            Minecraft.getInstance().setScreen(parentScreen);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
