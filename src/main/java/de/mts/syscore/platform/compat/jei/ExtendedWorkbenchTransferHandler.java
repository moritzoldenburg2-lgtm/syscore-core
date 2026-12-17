package de.mts.syscore.platform.compat.jei;

import de.mts.syscore.platform.crafting.ToolRackCategory;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import de.mts.syscore.platform.network.TransferWorkbenchRecipePayload;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JEI {@link IRecipeTransferHandler} for {@link ExtendedWorkbenchMenu} (Phase 2.3):
 * <ul>
 *     <li>Evaluates ingredient availability across the persistent 3x3 grid, player inventory,
 *         open adjacent N/E/S/W chest slots, AND the top 7-slot {@code Tool Rack}.</li>
 *     <li>T0 hand tools already present in the {@code Tool Rack} are marked satisfied and are never
 *         pulled into the 3x3 crafting grid.</li>
 * </ul>
 */
public final class ExtendedWorkbenchTransferHandler
        implements IRecipeTransferHandler<ExtendedWorkbenchMenu, RecipeHolder<CraftingRecipe>> {

    private final IRecipeTransferHandlerHelper transferHelper;

    public ExtendedWorkbenchTransferHandler(IRecipeTransferHandlerHelper transferHelper) {
        this.transferHelper = transferHelper;
    }

    @Override
    public Class<? extends ExtendedWorkbenchMenu> getContainerClass() {
        return ExtendedWorkbenchMenu.class;
    }

    @Override
    public Optional<MenuType<ExtendedWorkbenchMenu>> getMenuType() {
        return Optional.of(de.mts.syscore.platform.registry.ModMenus.EXTENDED_WORKBENCH.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            ExtendedWorkbenchMenu container,
            RecipeHolder<CraftingRecipe> recipeHolder,
            IRecipeSlotsView recipeSlots,
            Player player,
            boolean maxTransfer,
            boolean doTransfer
    ) {
        CraftingRecipe recipe = recipeHolder.value();
        List<Optional<Ingredient>> gridIngredients = TransferWorkbenchRecipePayload.build3x3Ingredients(recipe);

        // Snapshot available items from Tool Rack (separately) and regular storage slots (3x3 grid + player + visible adjacent chest)
        List<ItemStack> availableRack = new ArrayList<>(ToolRackCategory.SLOT_COUNT);
        List<ItemStack> availablePool = new ArrayList<>();
        for (Slot slot : container.slots) {
            ItemStack st = slot.getItem();
            if (st.isEmpty()) {
                continue;
            }
            if ((slot.index >= ExtendedWorkbenchMenu.TOOL_RACK_SLOT_START
                    && slot.index < ExtendedWorkbenchMenu.TOOL_RACK_SLOT_START + ExtendedWorkbenchMenu.TOOL_RACK_SLOTS)) {
                availableRack.add(st.copy());
            } else if (slot.index != 0) { // Exclude crafting result slot 0
                availablePool.add(st.copy());
            }
        }

        List<IRecipeSlotView> inputViews = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
        List<IRecipeSlotView> missingViews = new ArrayList<>();
        int viewCursor = 0;

        for (Optional<Ingredient> optIng : gridIngredients) {
            if (optIng.isEmpty() || optIng.get().isEmpty()) {
                continue;
            }
            Ingredient ing = optIng.get();
            IRecipeSlotView currentView = viewCursor < inputViews.size() ? inputViews.get(viewCursor) : null;
            // Advance viewCursor past non-empty JEI input slot views
            while (viewCursor < inputViews.size()) {
                IRecipeSlotView candidate = inputViews.get(viewCursor++);
                if (!candidate.isEmpty()) {
                    currentView = candidate;
                    break;
                }
            }

            boolean satisfied = false;
            if (ToolRackCategory.isToolIngredient(ing)) {
                for (int r = 0; r < availableRack.size(); r++) {
                    ItemStack rackStack = availableRack.get(r);
                    if (!rackStack.isEmpty() && ing.test(rackStack)) {
                        availableRack.set(r, ItemStack.EMPTY);
                        satisfied = true;
                        break;
                    }
                }
            }
            if (!satisfied) {
                for (ItemStack poolStack : availablePool) {
                    if (!poolStack.isEmpty() && ing.test(poolStack)) {
                        poolStack.shrink(1);
                        satisfied = true;
                        break;
                    }
                }
            }
            if (!satisfied && currentView != null) {
                missingViews.add(currentView);
            }
        }

        if (!missingViews.isEmpty() && !player.getAbilities().instabuild) {
            // Note: unselected N/E/S/W chests may hold extra items on the server, so allow clicking if only partial,
            // or show standard missing-slots tooltip when missing from current view.
            return transferHelper.createUserErrorForMissingSlots(
                    Component.translatable("jei.tooltip.error.recipe.transfer.missing"),
                    missingViews
            );
        }

        if (doTransfer) {
            ClientPacketDistributor.sendToServer(new TransferWorkbenchRecipePayload(recipeHolder.id().identifier()));
        }
        return null;
    }
}
