package de.mts.syscore.platform.compat.jei;

import de.mts.syscore.core.recipe.RecipeCatalogService.CatalogEntry;
import de.mts.syscore.core.recipe.RecipeCatalogService.StackEntry;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme.GhostIcon;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.registry.ModItems;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Locale;

/**
 * Industrial Slate JEI {@link IRecipeCategory} for each of the 11 SysCore Tier-1 mechanical and
 * chemical/thermal/cryo/nuclear process machines (100% Industrial Slate palette, zero Vanilla #C6C6C6 gray).
 */
public class SysCoreMachineJeiCategory implements IRecipeCategory<CatalogEntry> {

    public static final int WIDTH = 172;
    public static final int HEIGHT = 66;

    private final IRecipeType<CatalogEntry> recipeType;
    private final Component title;
    private final IDrawable icon;
    private final boolean showFluidColumns;

    public SysCoreMachineJeiCategory(
            IGuiHelper guiHelper,
            IRecipeType<CatalogEntry> recipeType,
            ItemLike machineBlock,
            String translationKey,
            boolean showFluidColumns
    ) {
        this.recipeType = recipeType;
        this.title = Component.translatable(translationKey);
        this.icon = guiHelper.createDrawableItemLike(machineBlock);
        this.showFluidColumns = showFluidColumns;
    }

    @Override
    public IRecipeType<CatalogEntry> getRecipeType() {
        return recipeType;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public boolean needsRecipeBorder() {
        return false;
    }

    @Override
    public Identifier getIdentifier(CatalogEntry recipe) {
        Identifier parsed = Identifier.tryParse(recipe.recipeId());
        return parsed != null ? parsed : Identifier.fromNamespaceAndPath("syscore", "generated_recipe");
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CatalogEntry recipe, IFocusGroup focuses) {
        List<StackEntry> itemIns = recipe.itemInputs();
        List<StackEntry> fluidIns = recipe.fluidInputs();
        List<StackEntry> itemOuts = recipe.itemOutputs();
        List<StackEntry> fluidOuts = recipe.fluidOutputs();

        if (!showFluidColumns && (itemIns.size() > 2 || !fluidIns.isEmpty())) {
            // Compact 3x2 item input grid (x=6..60, y=8..44) + up to 2 fluid input slots (x=62) for Assembler & Plate Bender
            for (int i = 0; i < Math.min(6, itemIns.size()); i++) {
                StackEntry entry = itemIns.get(i);
                List<ItemStack> stacks = resolveItemStacks(entry);
                if (!stacks.isEmpty()) {
                    int sx = 6 + (i % 3) * 18;
                    int sy = itemIns.size() > 3 ? (8 + (i / 3) * 18) : 18;
                    builder.addInputSlot(sx, sy).addItemStacks(stacks);
                }
            }
            for (int i = 0; i < Math.min(2, fluidIns.size()); i++) {
                StackEntry entry = fluidIns.get(i);
                List<Fluid> fluids = resolveFluids(entry);
                if (!fluids.isEmpty()) {
                    long cap = Math.max(1000L, entry.amount());
                    var slot = builder.addInputSlot(62, 8 + i * 18)
                            .setFluidRenderer(cap, false, 16, 16);
                    for (Fluid fluid : fluids) {
                        slot.add(fluid, entry.amount());
                        addContainerAlias(builder.addInvisibleIngredients(RecipeIngredientRole.INPUT), fluid);
                    }
                }
            }
            for (int i = 0; i < Math.min(4, itemOuts.size()); i++) {
                StackEntry entry = itemOuts.get(i);
                ItemStack stack = resolveItemStack(entry.id(), entry.amount());
                if (!stack.isEmpty()) {
                    int ox = 114 + (i % 2) * 19;
                    int oy = itemOuts.size() > 2 ? (8 + (i / 2) * 18) : 18;
                    builder.addOutputSlot(ox, oy).add(stack);
                }
            }
            return;
        }

        // 1. Item Inputs (up to 2 slots, with full #c: tag cycling)
        for (int i = 0; i < Math.min(2, itemIns.size()); i++) {
            StackEntry entry = itemIns.get(i);
            List<ItemStack> stacks = resolveItemStacks(entry);
            if (!stacks.isEmpty()) {
                int sx = showFluidColumns ? (8 + i * 19) : (16 + i * 20);
                builder.addInputSlot(sx, 18).addItemStacks(stacks);
            }
        }

        // 2. Fluid / Gas Inputs (up to 2 tanks, with full #c: tag cycling) + invisible Bucket / Gas Canister lookup aliases
        for (int i = 0; i < Math.min(2, fluidIns.size()); i++) {
            StackEntry entry = fluidIns.get(i);
            List<Fluid> fluids = resolveFluids(entry);
            if (!fluids.isEmpty()) {
                int fx = 48;
                int fy = 8 + i * 20;
                long cap = Math.max(1000L, entry.amount());
                var slot = builder.addInputSlot(fx, fy)
                        .setFluidRenderer(cap, false, 16, 16);
                for (Fluid fluid : fluids) {
                    slot.add(fluid, entry.amount());
                    addContainerAlias(builder.addInvisibleIngredients(RecipeIngredientRole.INPUT), fluid);
                }
            }
        }

        // 3. Item Outputs (up to 4 in 2x2 grid)
        for (int i = 0; i < Math.min(4, itemOuts.size()); i++) {
            StackEntry entry = itemOuts.get(i);
            ItemStack stack = resolveItemStack(entry.id(), entry.amount());
            if (!stack.isEmpty()) {
                int col = i % 2;
                int row = i / 2;
                int ox = showFluidColumns ? (94 + col * 19) : (108 + col * 20);
                int oy = (itemOuts.size() > 2 || showFluidColumns) ? (8 + row * 20) : 18;
                builder.addOutputSlot(ox, oy).add(stack);
            }
        }

        // 4. Fluid / Gas Outputs (up to 4 in 2x2 grid) + invisible Bucket / Gas Canister lookup aliases
        for (int i = 0; i < Math.min(4, fluidOuts.size()); i++) {
            StackEntry entry = fluidOuts.get(i);
            Fluid fluid = resolveFluid(entry.id());
            if (fluid != Fluids.EMPTY) {
                int col = i % 2;
                int row = i / 2;
                int fx = 133 + col * 18;
                int fy = 8 + row * 20;
                long cap = Math.max(1000L, entry.amount());
                builder.addOutputSlot(fx, fy)
                        .setFluidRenderer(cap, false, 16, 16)
                        .add(fluid, entry.amount());
                addContainerAlias(builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT), fluid);
            }
        }
    }

    private static void addContainerAlias(IIngredientAcceptor<?> acceptor, Fluid fluid) {
        if (ElementRegistry.findElementForGasFluid(fluid).isPresent()) {
            acceptor.add(GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), fluid, FluidUnits.BUCKET_MB));
        } else if (fluid.getBucket() != Items.AIR) {
            acceptor.add(new ItemStack(fluid.getBucket()));
        }
    }

    @Override
    public void draw(
            CatalogEntry recipe,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphicsExtractor gui,
            double mouseX,
            double mouseY
    ) {
        // 1px micro-chamfered Industrial Slate card
        SysCoreUiTheme.drawMicroChamferPanel(gui, 0, 0, WIDTH, HEIGHT, false);

        if (showFluidColumns) {
            for (int i = 0; i < 2; i++) {
                SysCoreUiTheme.drawInputSlotFrame(gui, 8 + i * 19, 18);
                if (i >= recipe.itemInputs().size()) {
                    SysCoreUiTheme.drawGhostIcon(gui, 8 + i * 19, 18, GhostIcon.INPUT_INGOT);
                }
            }
            for (int i = 0; i < 2; i++) {
                SysCoreUiTheme.drawInputSlotFrame(gui, 48, 8 + i * 20);
            }
            SysCoreUiTheme.drawProgressArrow(gui, 68, 19, animatedArrowRatio());
            for (int i = 0; i < 4; i++) {
                int ox = 94 + (i % 2) * 19;
                int oy = 8 + (i / 2) * 20;
                SysCoreUiTheme.drawOutputSlotFrame(gui, ox, oy, false);
                if (i >= recipe.itemOutputs().size()) {
                    SysCoreUiTheme.drawGhostIcon(gui, ox, oy, GhostIcon.OUTPUT_SPARK);
                }
            }
            for (int i = 0; i < 4; i++) {
                int fx = 133 + (i % 2) * 18;
                int fy = 8 + (i / 2) * 20;
                SysCoreUiTheme.drawOutputSlotFrame(gui, fx, fy, false);
            }
        } else if (recipe.itemInputs().size() > 2 || !recipe.fluidInputs().isEmpty()) {
            int inSlots = Math.min(6, recipe.itemInputs().size());
            for (int i = 0; i < inSlots; i++) {
                int sx = 6 + (i % 3) * 18;
                int sy = recipe.itemInputs().size() > 3 ? (8 + (i / 3) * 18) : 18;
                SysCoreUiTheme.drawInputSlotFrame(gui, sx, sy);
            }
            for (int i = 0; i < Math.min(2, recipe.fluidInputs().size()); i++) {
                SysCoreUiTheme.drawInputSlotFrame(gui, 62, 8 + i * 18);
            }
            SysCoreUiTheme.drawProgressArrow(gui, 84, 19, animatedArrowRatio());
            int outSlots = Math.max(2, Math.min(4, recipe.itemOutputs().size()));
            for (int i = 0; i < outSlots; i++) {
                int ox = 114 + (i % 2) * 19;
                int oy = recipe.itemOutputs().size() > 2 ? (8 + (i / 2) * 18) : 18;
                SysCoreUiTheme.drawOutputSlotFrame(gui, ox, oy, false);
            }
        } else {
            int inSlots = Math.max(1, Math.min(2, recipe.itemInputs().size()));
            for (int i = 0; i < inSlots; i++) {
                SysCoreUiTheme.drawInputSlotFrame(gui, 16 + i * 20, 18);
            }
            SysCoreUiTheme.drawProgressArrow(gui, 68, 19, animatedArrowRatio());
            int outSlots = Math.max(2, Math.min(4, recipe.itemOutputs().size()));
            for (int i = 0; i < outSlots; i++) {
                int ox = 108 + (i % 2) * 20;
                int oy = recipe.itemOutputs().size() > 2 ? (8 + (i / 2) * 20) : 18;
                SysCoreUiTheme.drawOutputSlotFrame(gui, ox, oy, false);
            }
        }

        // Bottom telemetry line: sub-process + energy (FE) + duration (seconds)
        Font font = Minecraft.getInstance().font;
        gui.fill(4, 50, WIDTH - 4, 51, SysCoreUiTheme.BORDER_DEEP);

        String sub = "[" + recipe.subProcessId() + "]";
        gui.text(font, sub, 6, 54, SysCoreUiTheme.TEXT_SECONDARY, false);

        String stats = formatStats(recipe.energyFe(), recipe.ticks());
        int statsW = font.width(stats);
        gui.text(font, stats, WIDTH - 6 - statsW, 54, SysCoreUiTheme.ACCENT_GLOW, false);
    }

    private static float animatedArrowRatio() {
        long ms = System.currentTimeMillis() % 2000L;
        return (float) ms / 2000.0f;
    }

    private static String formatStats(int energyFe, int ticks) {
        double secs = ticks / 20.0;
        if (energyFe > 0 && ticks > 0) {
            return String.format(Locale.ROOT, "%,d FE | %.1fs", energyFe, secs);
        }
        if (energyFe > 0) {
            return String.format(Locale.ROOT, "%,d FE", energyFe);
        }
        if (ticks > 0) {
            return String.format(Locale.ROOT, "%.1fs", secs);
        }
        return "230V AC";
    }

    private static List<ItemStack> resolveItemStacks(StackEntry entry) {
        int count = Math.max(1, entry.amount());
        if (!entry.tag().isEmpty()) {
            Identifier tagLoc = Identifier.tryParse(entry.tag());
            if (tagLoc != null) {
                var tagKey = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, tagLoc);
                var optSet = BuiltInRegistries.ITEM.get(tagKey);
                if (optSet.isPresent()) {
                    List<ItemStack> list = new java.util.ArrayList<>();
                    for (var holder : optSet.get()) {
                        if (holder.value() != Items.AIR) {
                            list.add(new ItemStack(holder.value(), count));
                        }
                    }
                    if (!list.isEmpty()) {
                        return list;
                    }
                }
            }
        }
        ItemStack single = resolveItemStack(entry.id(), count);
        return single.isEmpty() ? List.of() : List.of(single);
    }

    private static List<Fluid> resolveFluids(StackEntry entry) {
        if (!entry.tag().isEmpty()) {
            Identifier tagLoc = Identifier.tryParse(entry.tag());
            if (tagLoc != null) {
                var tagKey = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, tagLoc);
                var optSet = BuiltInRegistries.FLUID.get(tagKey);
                if (optSet.isPresent()) {
                    List<Fluid> list = new java.util.ArrayList<>();
                    for (var holder : optSet.get()) {
                        Fluid f = holder.value();
                        if (f != Fluids.EMPTY && f.isSource(f.defaultFluidState())) {
                            list.add(f);
                        }
                    }
                    if (!list.isEmpty()) {
                        return list;
                    }
                }
            }
        }
        Fluid single = resolveFluid(entry.id());
        return single == Fluids.EMPTY ? List.of() : List.of(single);
    }

    private static ItemStack resolveItemStack(String rawId, int count) {
        if (rawId == null || rawId.isBlank()) {
            return ItemStack.EMPTY;
        }
        if (rawId.startsWith("#")) {
            rawId = de.mts.syscore.core.recipe.RecipeCatalogService.resolveTagOrItemPreview(rawId);
        }
        Identifier id = Identifier.tryParse(rawId.contains(":") ? rawId : ("syscore:" + rawId));
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, count));
    }

    private static Fluid resolveFluid(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return Fluids.EMPTY;
        }
        if (rawId.startsWith("#")) {
            rawId = de.mts.syscore.core.recipe.RecipeCatalogService.resolveTagOrItemPreview(rawId);
        }
        Identifier id = Identifier.tryParse(rawId.contains(":") ? rawId : ("syscore:" + rawId));
        if (id == null) {
            return Fluids.EMPTY;
        }
        return BuiltInRegistries.FLUID.getValue(id);
    }
}
