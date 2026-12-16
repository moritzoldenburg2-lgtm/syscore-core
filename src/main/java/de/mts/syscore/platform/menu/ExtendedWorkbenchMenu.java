package de.mts.syscore.platform.menu;

import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ContainerMenu for the Extended Workbench exposing a persistent 3x3 crafting grid, live crafting result slot
 * (pulling refills from adjacent inventories when available), adjacent inventory count, and player inventory.
 */
public class ExtendedWorkbenchMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 1;
    public static final int GRID_SLOTS = 9;
    public static final int RESULT_SLOT_INDEX = 9;

    private final ContainerData data;
    private final ItemStacksResourceHandler craftingGrid;
    private final ResultContainer resultContainer = new ResultContainer();
    private final @Nullable ExtendedWorkbenchBlockEntity blockEntity;
    private final Level level;

    public ExtendedWorkbenchMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(menuType, containerId, playerInventory, new ItemStacksResourceHandler(GRID_SLOTS), new SimpleContainerData(DATA_COUNT), null);
    }

    public ExtendedWorkbenchMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler craftingGrid,
            ContainerData data,
            @Nullable ExtendedWorkbenchBlockEntity blockEntity
    ) {
        super(menuType, containerId);
        this.data = data;
        this.craftingGrid = craftingGrid;
        this.blockEntity = blockEntity;
        this.level = playerInventory.player.level();
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // 3x3 persistent crafting grid (indices 0..8)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = row * 3 + col;
                addSlot(new ResourceHandlerSlot(craftingGrid, craftingGrid::set, slotIdx, 30 + col * 18, 17 + row * 18) {
                    @Override
                    protected void setStackCopy(ItemStack stack) {
                        super.setStackCopy(stack);
                        updateCraftingResult();
                    }
                });
            }
        }

        // Result slot (index 9)
        addSlot(new Slot(resultContainer, 0, 124, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                consumeIngredients();
                super.onTake(player, stack);
                updateCraftingResult();
            }
        });

        // Player inventory (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        updateCraftingResult();
    }

    private void updateCraftingResult() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ItemStack> items = new ArrayList<>(GRID_SLOTS);
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = (int) craftingGrid.getAmountAsLong(i);
            items.add(res.isEmpty() || amt <= 0 ? ItemStack.EMPTY : res.toStack(amt));
        }
        CraftingInput input = CraftingInput.of(3, 3, items);
        Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (match.isPresent()) {
            ItemStack assembled = match.get().value().assemble(input);
            resultContainer.setItem(0, assembled);
        } else {
            resultContainer.setItem(0, ItemStack.EMPTY);
        }
        broadcastChanges();
    }

    private void consumeIngredients() {
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = (int) craftingGrid.getAmountAsLong(i);
            if (!res.isEmpty() && amt > 0) {
                if (amt == 1 && blockEntity != null && blockEntity.pullFromAdjacent(res, 1) == 1) {
                    // Refilled directly from adjacent inventory — grid stays populated!
                    continue;
                }
                int next = amt - 1;
                craftingGrid.set(i, next > 0 ? res : ItemResource.EMPTY, next);
            }
        }
        if (blockEntity != null) {
            blockEntity.setChanged();
        }
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        updateCraftingResult();
    }

    public int getAdjacentInventoryCount() {
        return data.get(0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (blockEntity == null) {
            return false;
        }
        // Buttons 0..7 = Load preset 1..8 (pulls ingredients from adjacent chests or player inventory)
        if (id >= 0 && id < ExtendedWorkbenchBlockEntity.PRESET_COUNT) {
            loadPresetIntoGrid(player, id);
            return true;
        }
        // Buttons 8..15 = Save current grid to preset 1..8
        if (id >= 8 && id < 8 + ExtendedWorkbenchBlockEntity.PRESET_COUNT) {
            blockEntity.savePreset(id - 8);
            return true;
        }
        return false;
    }

    private void loadPresetIntoGrid(Player player, int presetIndex) {
        String[] pattern = blockEntity.getPreset(presetIndex);
        // Return existing grid items to player inventory first
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource existing = craftingGrid.getResource(i);
            int amt = (int) craftingGrid.getAmountAsLong(i);
            if (!existing.isEmpty() && amt > 0) {
                ItemStack stack = existing.toStack(amt);
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
                craftingGrid.set(i, ItemResource.EMPTY, 0);
            }
        }
        // Pull 1 item per pattern slot from adjacent inventories first, then player inventory
        for (int i = 0; i < GRID_SLOTS; i++) {
            String itemId = pattern[i];
            if (itemId == null || itemId.isEmpty()) {
                continue;
            }
            net.minecraft.resources.Identifier parsed = net.minecraft.resources.Identifier.tryParse(itemId);
            if (parsed == null) {
                continue;
            }
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(parsed);
            if (item == net.minecraft.world.item.Items.AIR) {
                continue;
            }
            ItemResource wanted = ItemResource.of(item);
            boolean acquired = blockEntity.pullFromAdjacent(wanted, 1) == 1;
            if (!acquired) {
                // Fallback to player inventory
                for (int pSlot = 0; pSlot < player.getInventory().getContainerSize(); pSlot++) {
                    ItemStack pStack = player.getInventory().getItem(pSlot);
                    if (!pStack.isEmpty() && pStack.getItem() == item) {
                        pStack.shrink(1);
                        acquired = true;
                        break;
                    }
                }
            }
            if (acquired) {
                craftingGrid.set(i, wanted, 1);
            }
        }
        blockEntity.setChanged();
        updateCraftingResult();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            int playerStart = RESULT_SLOT_INDEX + 1;
            int playerEnd = this.slots.size();
            if (index == RESULT_SLOT_INDEX) {
                if (!moveItemStackTo(stackInSlot, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, result);
            } else if (index < GRID_SLOTS) {
                if (!moveItemStackTo(stackInSlot, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stackInSlot, 0, GRID_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stackInSlot.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stackInSlot);
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}


