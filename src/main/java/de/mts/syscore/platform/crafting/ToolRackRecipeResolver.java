package de.mts.syscore.platform.crafting;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cached virtual recipe resolver for the Extended Workbench's 7-slot T0 Tool Rack (Phase 1.4).
 * <p>
 * Caches all {@link CraftingRecipe}s containing at least one T0 tool ingredient per {@link RecipeMap} reload
 * (zero scanning overhead across 700+ standard recipes on grid edits) and resolves both {@link ShapedRecipe}
 * and {@link ShapelessRecipe} patterns when the required tool(s) sit in the Tool Rack rather than the 3x3 grid.
 */
public final class ToolRackRecipeResolver {

    public record VirtualToolMatch(
            RecipeHolder<CraftingRecipe> recipeHolder,
            CraftingInput virtualInput,
            CraftingInput.Positioned virtualPositioned,
            ItemStack assembledResult,
            List<Integer> usedRackSlots
    ) {
    }

    private static volatile @Nullable RecipeMap cachedRecipeMap;
    private static volatile List<RecipeHolder<CraftingRecipe>> cachedToolRecipes = List.of();

    private ToolRackRecipeResolver() {
    }

    public static List<RecipeHolder<CraftingRecipe>> getToolCraftingRecipes(ServerLevel level) {
        RecipeMap currentMap = level.getServer().getRecipeManager().recipeMap();
        if (currentMap == cachedRecipeMap) {
            return cachedToolRecipes;
        }
        synchronized (ToolRackRecipeResolver.class) {
            if (currentMap == cachedRecipeMap) {
                return cachedToolRecipes;
            }
            List<RecipeHolder<CraftingRecipe>> found = new ArrayList<>();
            for (RecipeHolder<CraftingRecipe> holder : currentMap.byType(RecipeType.CRAFTING)) {
                CraftingRecipe recipe = holder.value();
                if (recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe) {
                    boolean hasTool = false;
                    for (Ingredient ing : recipe.placementInfo().ingredients()) {
                        if (ToolRackCategory.isToolIngredient(ing)) {
                            hasTool = true;
                            break;
                        }
                    }
                    if (hasTool) {
                        found.add(holder);
                    }
                }
            }
            cachedToolRecipes = List.copyOf(found);
            cachedRecipeMap = currentMap;
            return cachedToolRecipes;
        }
    }

    public static List<ItemStack> snapshotRack(ItemStacksResourceHandler toolRack) {
        List<ItemStack> out = new ArrayList<>(ToolRackCategory.SLOT_COUNT);
        for (int i = 0; i < ToolRackCategory.SLOT_COUNT; i++) {
            if (i < toolRack.size()) {
                ItemResource res = toolRack.getResource(i);
                int amt = toolRack.getAmountAsInt(i);
                out.add((res.isEmpty() || amt <= 0) ? ItemStack.EMPTY : res.toStack(amt));
            } else {
                out.add(ItemStack.EMPTY);
            }
        }
        return out;
    }

    /**
     * Attempts to resolve a crafting recipe where all non-tool ingredients are in {@code grid9} (size 9)
     * and one or more missing tool ingredients are supplied by {@code rack7} (size 7).
     */
    public static Optional<VirtualToolMatch> resolve(
            List<ItemStack> grid9,
            List<ItemStack> rack7,
            ServerLevel level
    ) {
        if (grid9.size() != 9) {
            return Optional.empty();
        }
        boolean anyGridItem = false;
        for (ItemStack st : grid9) {
            if (!st.isEmpty()) {
                anyGridItem = true;
                break;
            }
        }
        if (!anyGridItem) {
            return Optional.empty();
        }
        boolean anyRackTool = false;
        for (ItemStack rt : rack7) {
            if (!rt.isEmpty()) {
                anyRackTool = true;
                break;
            }
        }
        if (!anyRackTool) {
            return Optional.empty();
        }

        for (RecipeHolder<CraftingRecipe> holder : getToolCraftingRecipes(level)) {
            CraftingRecipe recipe = holder.value();
            Optional<VirtualToolMatch> match = Optional.empty();
            if (recipe instanceof ShapelessRecipe shapeless) {
                match = tryMatchShapeless(holder, shapeless, grid9, rack7, level);
            } else if (recipe instanceof ShapedRecipe shaped) {
                match = tryMatchShaped(holder, shaped, grid9, rack7, level);
            }
            if (match.isPresent()) {
                return match;
            }
        }
        return Optional.empty();
    }

    private static Optional<VirtualToolMatch> tryMatchShapeless(
            RecipeHolder<CraftingRecipe> holder,
            ShapelessRecipe shapeless,
            List<ItemStack> grid9,
            List<ItemStack> rack7,
            ServerLevel level
    ) {
        List<Ingredient> reqs = shapeless.placementInfo().ingredients();
        List<ItemStack> nonEmptyGrid = new ArrayList<>(9);
        List<Integer> emptyGridSlots = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack st = grid9.get(i);
            if (!st.isEmpty()) {
                nonEmptyGrid.add(st);
            } else {
                emptyGridSlots.add(i);
            }
        }
        int missingCount = reqs.size() - nonEmptyGrid.size();
        if (missingCount <= 0 || missingCount > rack7.size() || missingCount > emptyGridSlots.size()) {
            return Optional.empty();
        }

        boolean[] usedGrid = new boolean[nonEmptyGrid.size()];
        boolean[] usedRack = new boolean[rack7.size()];
        List<Integer> matchedRackSlots = new ArrayList<>(2);

        if (!assignShapeless(0, reqs, nonEmptyGrid, rack7, usedGrid, usedRack, matchedRackSlots)) {
            return Optional.empty();
        }
        if (matchedRackSlots.isEmpty()) {
            return Optional.empty();
        }

        List<ItemStack> virtualGrid = new ArrayList<>(9);
        for (ItemStack st : grid9) {
            virtualGrid.add(st.isEmpty() ? ItemStack.EMPTY : st.copyWithCount(1));
        }
        for (int k = 0; k < matchedRackSlots.size(); k++) {
            int rackSlot = matchedRackSlots.get(k);
            int emptyGridIdx = emptyGridSlots.get(k);
            virtualGrid.set(emptyGridIdx, rack7.get(rackSlot).copyWithCount(1));
        }

        CraftingInput.Positioned pos = CraftingInput.ofPositioned(3, 3, virtualGrid);
        CraftingInput input = pos.input();
        if (!shapeless.matches(input, level)) {
            return Optional.empty();
        }
        ItemStack result = shapeless.assemble(input);
        if (result.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new VirtualToolMatch(holder, input, pos, result, List.copyOf(matchedRackSlots)));
    }

    private static boolean assignShapeless(
            int reqIdx,
            List<Ingredient> reqs,
            List<ItemStack> nonEmptyGrid,
            List<ItemStack> rack7,
            boolean[] usedGrid,
            boolean[] usedRack,
            List<Integer> matchedRackSlots
    ) {
        if (reqIdx >= reqs.size()) {
            for (boolean g : usedGrid) {
                if (!g) {
                    return false;
                }
            }
            return true;
        }
        Ingredient ing = reqs.get(reqIdx);
        // 1. Try matching against an unused stack already in the 3x3 crafting grid
        for (int g = 0; g < nonEmptyGrid.size(); g++) {
            if (!usedGrid[g] && ing.test(nonEmptyGrid.get(g))) {
                usedGrid[g] = true;
                if (assignShapeless(reqIdx + 1, reqs, nonEmptyGrid, rack7, usedGrid, usedRack, matchedRackSlots)) {
                    return true;
                }
                usedGrid[g] = false;
            }
        }
        // 2. Otherwise, if this ingredient is a T0 tool, try matching against an unused tool in the Tool Rack
        if (ToolRackCategory.isToolIngredient(ing)) {
            for (int r = 0; r < rack7.size(); r++) {
                ItemStack rackTool = rack7.get(r);
                if (!usedRack[r] && !rackTool.isEmpty() && ing.test(rackTool)) {
                    usedRack[r] = true;
                    matchedRackSlots.add(r);
                    if (assignShapeless(reqIdx + 1, reqs, nonEmptyGrid, rack7, usedGrid, usedRack, matchedRackSlots)) {
                        return true;
                    }
                    matchedRackSlots.remove(matchedRackSlots.size() - 1);
                    usedRack[r] = false;
                }
            }
        }
        return false;
    }

    private static Optional<VirtualToolMatch> tryMatchShaped(
            RecipeHolder<CraftingRecipe> holder,
            ShapedRecipe shaped,
            List<ItemStack> grid9,
            List<ItemStack> rack7,
            ServerLevel level
    ) {
        int w = shaped.getWidth();
        int h = shaped.getHeight();
        if (w <= 0 || h <= 0 || w > 3 || h > 3) {
            return Optional.empty();
        }
        List<Optional<Ingredient>> pattern = shaped.getIngredients();

        for (int offY = 0; offY <= 3 - h; offY++) {
            for (int offX = 0; offX <= 3 - w; offX++) {
                Optional<VirtualToolMatch> normal = tryMatchShapedAtOffset(holder, shaped, pattern, w, h, offX, offY, false, grid9, rack7, level);
                if (normal.isPresent()) {
                    return normal;
                }
                if (w > 1) {
                    Optional<VirtualToolMatch> mirrored = tryMatchShapedAtOffset(holder, shaped, pattern, w, h, offX, offY, true, grid9, rack7, level);
                    if (mirrored.isPresent()) {
                        return mirrored;
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<VirtualToolMatch> tryMatchShapedAtOffset(
            RecipeHolder<CraftingRecipe> holder,
            ShapedRecipe shaped,
            List<Optional<Ingredient>> pattern,
            int w,
            int h,
            int offX,
            int offY,
            boolean mirror,
            List<ItemStack> grid9,
            List<ItemStack> rack7,
            ServerLevel level
    ) {
        // 1. All grid cells outside [offX..offX+w-1] x [offY..offY+h-1] must be empty
        for (int gy = 0; gy < 3; gy++) {
            for (int gx = 0; gx < 3; gx++) {
                boolean inside = gx >= offX && gx < offX + w && gy >= offY && gy < offY + h;
                if (!inside && !grid9.get(gy * 3 + gx).isEmpty()) {
                    return Optional.empty();
                }
            }
        }

        boolean[] usedRack = new boolean[rack7.size()];
        List<Integer> matchedRackSlots = new ArrayList<>(2);
        List<ItemStack> virtualGrid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack st = grid9.get(i);
            virtualGrid.add(st.isEmpty() ? ItemStack.EMPTY : st.copyWithCount(1));
        }

        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int patX = mirror ? (w - 1 - px) : px;
                Optional<Ingredient> optIng = pattern.get(py * w + patX);
                int gridIdx = (offY + py) * 3 + (offX + px);
                ItemStack gs = grid9.get(gridIdx);

                if (optIng.isEmpty()) {
                    if (!gs.isEmpty()) {
                        return Optional.empty();
                    }
                } else {
                    Ingredient ing = optIng.get();
                    if (!gs.isEmpty()) {
                        if (!ing.test(gs)) {
                            return Optional.empty();
                        }
                    } else {
                        if (!ToolRackCategory.isToolIngredient(ing)) {
                            return Optional.empty();
                        }
                        int foundRack = -1;
                        for (int r = 0; r < rack7.size(); r++) {
                            ItemStack rackTool = rack7.get(r);
                            if (!usedRack[r] && !rackTool.isEmpty() && ing.test(rackTool)) {
                                foundRack = r;
                                break;
                            }
                        }
                        if (foundRack < 0) {
                            return Optional.empty();
                        }
                        usedRack[foundRack] = true;
                        matchedRackSlots.add(foundRack);
                        virtualGrid.set(gridIdx, rack7.get(foundRack).copyWithCount(1));
                    }
                }
            }
        }

        if (matchedRackSlots.isEmpty()) {
            return Optional.empty();
        }

        CraftingInput.Positioned pos = CraftingInput.ofPositioned(3, 3, virtualGrid);
        CraftingInput input = pos.input();
        if (!shaped.matches(input, level)) {
            return Optional.empty();
        }
        ItemStack result = shaped.assemble(input);
        if (result.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new VirtualToolMatch(holder, input, pos, result, List.copyOf(matchedRackSlots)));
    }

    /**
     * Applies {@link ItemStack#getCraftingRemainder()} to a tool stack inside {@code toolRack} at {@code rackSlot},
     * deducting 1 durability (or clearing the slot cleanly when the tool breaks at 0 remaining durability).
     */
    public static void damageRackTool(ItemStacksResourceHandler toolRack, int rackSlot) {
        if (rackSlot < 0 || rackSlot >= toolRack.size()) {
            return;
        }
        ItemResource res = toolRack.getResource(rackSlot);
        int amt = toolRack.getAmountAsInt(rackSlot);
        if (res.isEmpty() || amt <= 0) {
            return;
        }
        ItemStack current = res.toStack(1);
        ItemStackTemplate remTpl = current.getCraftingRemainder();
        if (remTpl == null) {
            toolRack.set(rackSlot, ItemResource.EMPTY, 0);
        } else {
            ItemStack next = remTpl.create();
            if (next.isEmpty()) {
                toolRack.set(rackSlot, ItemResource.EMPTY, 0);
            } else {
                toolRack.set(rackSlot, ItemResource.of(next), next.getCount());
            }
        }
    }
}
