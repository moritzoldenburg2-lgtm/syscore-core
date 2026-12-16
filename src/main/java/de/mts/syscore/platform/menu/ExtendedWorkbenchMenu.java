package de.mts.syscore.platform.menu;

import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.world.inventory.StackCopySlot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tinkers'-Construct-inspired ContainerMenu for the Extended Workbench:
 * - Center: Persistent 3x3 crafting grid (0..8), live crafting output slot (9), player inventory (10..45)
 * - Left docked panel: Dynamic 9x6 (up to 54 slots on one page without scrolling!) live slot window (46..99)
 *   into connected North/East/South/West inventories (including Double Chests, Furnaces, Hoppers & Ender Chests!)
 * - Right docked panel: All 8 Recipe Presets stacked vertically (Load, Save inputs+output, Delete) + Clear Grid.
 */
public class ExtendedWorkbenchMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 5;
    public static final int GRID_SLOTS = 9;
    public static final int RESULT_SLOT_INDEX = 9;
    public static final int PLAYER_INV_START = 10;
    public static final int PLAYER_INV_END = 46; // exclusive (36 slots: 10..45)

    public static final int ADJ_MAX_COLS = 9;
    public static final int ADJ_MAX_ROWS = 6;
    public static final int ADJ_VISIBLE_SLOTS = ADJ_MAX_COLS * ADJ_MAX_ROWS; // 54 slots = full Double Chest without scrolling!
    public static final int ADJ_SLOT_START = PLAYER_INV_END;

    // Menu button IDs
    public static final int BTN_LOAD_PRESET_BASE = 0;    // 0..7
    public static final int BTN_SAVE_PRESET_BASE = 8;    // 8..15
    public static final int BTN_DELETE_PRESET_BASE = 16; // 16..23
    public static final int BTN_SELECT_SIDE_BASE = 24;   // 24..27 (N, E, S, W)
    public static final int BTN_ADJ_SCROLL_UP = 28;
    public static final int BTN_ADJ_SCROLL_DOWN = 29;
    public static final int BTN_CLEAR_GRID = 30;

    // Layout coordinates relative to main 176x188 center panel
    public static final int MAIN_WIDTH = 176;
    public static final int MAIN_HEIGHT = 188;
    public static final int GRID_X = 26;
    public static final int GRID_Y = 29;
    public static final int RESULT_X = 130;
    public static final int RESULT_Y = 47;
    public static final int PLAYER_INV_Y = 106;
    public static final int HOTBAR_Y = 164;

    // Rightmost adjacent column (gridCol=8) sits at x=-25 (outer slot frame [-26..-8], leaving exact 8px margin to leftPos!)
    public static final int ADJ_RIGHTMOST_SLOT_X = -25;
    public static final int ADJ_SLOTS_Y = 28; // 18px header + 1px divider + 8px padding + 1px slot border

    public record AdjacentGridShape(int cols, int rows, int startCol, int panelWidth, int panelHeight, boolean scrollable) {
    }

    public static AdjacentGridShape computeAdjacentGridShape(int totalSlots) {
        if (totalSlots <= 0) {
            return new AdjacentGridShape(0, 0, 9, 116, 118, false);
        }
        int cols;
        int rows;
        if (totalSlots <= 3) {
            cols = totalSlots;
            rows = 1;
        } else if (totalSlots == 5) {
            cols = 5;
            rows = 1;
        } else if (totalSlots == 9) {
            cols = 3;
            rows = 3;
        } else {
            cols = Math.min(ADJ_MAX_COLS, totalSlots);
            rows = Math.min(ADJ_MAX_ROWS, (totalSlots + cols - 1) / cols);
        }
        int startCol = ADJ_MAX_COLS - cols;
        boolean scrollable = totalSlots > ADJ_VISIBLE_SLOTS;
        int panelWidth = 16 + cols * 18; // exact 8px left + 8px right outer padding
        int panelHeight = 35 + rows * 18 + (scrollable ? 20 : 0); // 19px header + 8px top + rows*18 + 8px bottom
        return new AdjacentGridShape(cols, rows, startCol, panelWidth, panelHeight, scrollable);
    }

    private final Player openingPlayer;
    private final ContainerData data;
    private final ItemStacksResourceHandler craftingGrid;
    private final ResultContainer resultContainer = new ResultContainer();
    private final SimpleContainer clientAdjacentCache = new SimpleContainer(ADJ_VISIBLE_SLOTS);
    private final @Nullable ExtendedWorkbenchBlockEntity blockEntity;
    private final Level level;

    public static ExtendedWorkbenchMenu createClientMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            @Nullable RegistryFriendlyByteBuf extraData
    ) {
        ExtendedWorkbenchBlockEntity be = null;
        if (extraData != null && extraData.readableBytes() >= 8) {
            BlockPos pos = extraData.readBlockPos();
            if (playerInventory.player.level().getBlockEntity(pos) instanceof ExtendedWorkbenchBlockEntity found) {
                be = found;
            }
        }
        ItemStacksResourceHandler grid = be != null
                ? be.getCraftingGridHandler()
                : new ItemStacksResourceHandler(GRID_SLOTS);
        return new ExtendedWorkbenchMenu(menuType, containerId, playerInventory, grid, new SimpleContainerData(DATA_COUNT), be);
    }

    public ExtendedWorkbenchMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(menuType, containerId, playerInventory, new ItemStacksResourceHandler(GRID_SLOTS), new SimpleContainerData(DATA_COUNT), null);
    }

    public ExtendedWorkbenchMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler craftingGrid,
            ExtendedWorkbenchBlockEntity blockEntity
    ) {
        this(
                menuType,
                containerId,
                playerInventory,
                craftingGrid,
                createServerContainerData(blockEntity, playerInventory.player),
                blockEntity
        );
    }

    private static ContainerData createServerContainerData(ExtendedWorkbenchBlockEntity be, Player player) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> be.countAdjacentInventories();
                    case 1 -> be.getConnectedSideMask();
                    case 2 -> be.getEffectiveSelectedSideIndex();
                    case 3 -> be.getSelectedAdjacentSlotCount(player);
                    case 4 -> be.getAdjScrollRow(player);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 2) {
                    be.setSelectedSideIndex(value);
                } else if (index == 4) {
                    be.setAdjScrollRow(value, player);
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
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
        this.openingPlayer = playerInventory.player;
        this.data = data;
        this.craftingGrid = craftingGrid;
        this.blockEntity = blockEntity;
        this.level = playerInventory.player.level();
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // 0..8: 3x3 persistent crafting grid
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = row * 3 + col;
                addSlot(new ResourceHandlerSlot(craftingGrid, craftingGrid::set, slotIdx, GRID_X + col * 18, GRID_Y + row * 18) {
                    @Override
                    protected void setStackCopy(ItemStack stack) {
                        super.setStackCopy(stack);
                        updateCraftingResult();
                    }
                });
            }
        }

        // 9: Crafting result slot
        addSlot(new Slot(resultContainer, 0, RESULT_X, RESULT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                consumeIngredients(player);
                super.onTake(player, stack);
                updateCraftingResult();
            }
        });

        // 10..36: Player inventory (3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        // 37..45: Player hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, HOTBAR_Y));
        }

        // 46..99: 9x6 dynamic window (up to 54 slots without scrolling!) right-aligned flush against leftPos
        for (int row = 0; row < ADJ_MAX_ROWS; row++) {
            for (int col = 0; col < ADJ_MAX_COLS; col++) {
                int visualIdx = row * ADJ_MAX_COLS + col;
                int sx = ADJ_RIGHTMOST_SLOT_X - (ADJ_MAX_COLS - 1 - col) * 18;
                int sy = ADJ_SLOTS_Y + row * 18;
                addSlot(new AdjacentInventorySlot(visualIdx, row, col, sx, sy));
            }
        }

        updateCraftingResult();
    }

    public @Nullable ExtendedWorkbenchBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public int getAdjacentInventoryCount() {
        return data.get(0);
    }

    public int getConnectedSideMask() {
        return data.get(1);
    }

    public boolean isSideConnected(int sideIndex) {
        return (getConnectedSideMask() & (1 << sideIndex)) != 0;
    }

    public int getSelectedSideIndex() {
        return Math.clamp(data.get(2), 0, 3);
    }

    public Direction getSelectedDirection() {
        return ExtendedWorkbenchBlockEntity.HORIZONTAL_CHEST_SIDES.get(getSelectedSideIndex());
    }

    public int getSelectedAdjacentSlotCount() {
        return Math.max(0, data.get(3));
    }

    public AdjacentGridShape getCurrentAdjacentGridShape() {
        int total = (!level.isClientSide() && blockEntity != null)
                ? blockEntity.getSelectedAdjacentSlotCount(openingPlayer)
                : getSelectedAdjacentSlotCount();
        return computeAdjacentGridShape(total);
    }

    public int getAdjScrollRow() {
        return Math.max(0, data.get(4));
    }

    public int getMaxAdjScrollRow() {
        int totalSlots = getSelectedAdjacentSlotCount();
        if (totalSlots <= ADJ_VISIBLE_SLOTS) {
            return 0;
        }
        int totalRows = (totalSlots + ADJ_MAX_COLS - 1) / ADJ_MAX_COLS;
        return Math.max(0, totalRows - ADJ_MAX_ROWS);
    }

    public boolean hasAnyGridItems() {
        for (int i = 0; i < GRID_SLOTS; i++) {
            if (this.slots.get(i).hasItem()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasCraftingResult() {
        return this.slots.get(RESULT_SLOT_INDEX).hasItem();
    }

    private void updateCraftingResult() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ItemStack> items = new ArrayList<>(GRID_SLOTS);
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = craftingGrid.getAmountAsInt(i);
            items.add(res.isEmpty() || amt <= 0 ? ItemStack.EMPTY : res.toStack(amt));
        }
        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, items);
        CraftingInput input = positioned.input();
        Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (match.isPresent()) {
            ItemStack assembled = match.get().value().assemble(input);
            resultContainer.setRecipeUsed(match.get());
            resultContainer.setItem(0, assembled);
        } else {
            resultContainer.setRecipeUsed(null);
            resultContainer.setItem(0, ItemStack.EMPTY);
        }
        broadcastChanges();
    }

    private void consumeIngredients(Player player) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(GRID_SLOTS, ItemStack.EMPTY);
        if (level instanceof ServerLevel serverLevel) {
            List<ItemStack> items = new ArrayList<>(GRID_SLOTS);
            for (int i = 0; i < GRID_SLOTS; i++) {
                ItemResource res = craftingGrid.getResource(i);
                int amt = craftingGrid.getAmountAsInt(i);
                items.add(res.isEmpty() || amt <= 0 ? ItemStack.EMPTY : res.toStack(amt));
            }
            CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, items);
            CraftingInput input = positioned.input();
            Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
            if (match.isPresent()) {
                NonNullList<ItemStack> rawRem = match.get().value().getRemainingItems(input);
                for (int r = 0; r < input.height(); r++) {
                    for (int c = 0; c < input.width(); c++) {
                        int gridSlot = (positioned.top() + r) * 3 + (positioned.left() + c);
                        int remIdx = r * input.width() + c;
                        if (gridSlot >= 0 && gridSlot < GRID_SLOTS && remIdx < rawRem.size()) {
                            remainders.set(gridSlot, rawRem.get(remIdx));
                        }
                    }
                }
            }
        }

        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = craftingGrid.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                ItemStack remainder = remainders.get(i);
                if (amt == 1 && remainder.isEmpty() && blockEntity != null && blockEntity.pullFromAdjacent(res, 1, player) == 1) {
                    continue;
                }
                int next = amt - 1;
                if (next > 0) {
                    craftingGrid.set(i, res, next);
                    if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
                        player.drop(remainder, false);
                    }
                } else if (!remainder.isEmpty()) {
                    craftingGrid.set(i, ItemResource.of(remainder), remainder.getCount());
                } else {
                    craftingGrid.set(i, ItemResource.EMPTY, 0);
                }
            }
        }
        if (blockEntity != null) {
            blockEntity.markUpdated();
        }
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        updateCraftingResult();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (blockEntity == null) {
            return false;
        }
        // 0..7: Load preset 1..8
        if (id >= BTN_LOAD_PRESET_BASE && id < BTN_LOAD_PRESET_BASE + ExtendedWorkbenchBlockEntity.PRESET_COUNT) {
            loadPresetIntoGrid(player, id - BTN_LOAD_PRESET_BASE);
            return true;
        }
        // 8..15: Save current grid + crafting output into preset 1..8
        if (id >= BTN_SAVE_PRESET_BASE && id < BTN_SAVE_PRESET_BASE + ExtendedWorkbenchBlockEntity.PRESET_COUNT) {
            updateCraftingResult();
            blockEntity.savePreset(id - BTN_SAVE_PRESET_BASE, resultContainer.getItem(0));
            broadcastChanges();
            return true;
        }
        // 16..23: Delete / clear preset 1..8
        if (id >= BTN_DELETE_PRESET_BASE && id < BTN_DELETE_PRESET_BASE + ExtendedWorkbenchBlockEntity.PRESET_COUNT) {
            blockEntity.clearPreset(id - BTN_DELETE_PRESET_BASE);
            broadcastChanges();
            return true;
        }
        // 24..27: Switch selected adjacent chest side (N, E, S, W)
        if (id >= BTN_SELECT_SIDE_BASE && id < BTN_SELECT_SIDE_BASE + 4) {
            int sideIdx = id - BTN_SELECT_SIDE_BASE;
            if ((blockEntity.getConnectedSideMask() & (1 << sideIdx)) != 0) {
                blockEntity.setSelectedSideIndex(sideIdx);
                clearAdjacentSlotCaches();
                broadcastChanges();
                return true;
            }
            return false;
        }
        // 28: Scroll adjacent inventory up (only used for >54-slot modded crates)
        if (id == BTN_ADJ_SCROLL_UP) {
            blockEntity.setAdjScrollRow(blockEntity.getAdjScrollRow(player) - 1, player);
            clearAdjacentSlotCaches();
            broadcastChanges();
            return true;
        }
        // 29: Scroll adjacent inventory down (only used for >54-slot modded crates)
        if (id == BTN_ADJ_SCROLL_DOWN) {
            blockEntity.setAdjScrollRow(blockEntity.getAdjScrollRow(player) + 1, player);
            clearAdjacentSlotCaches();
            broadcastChanges();
            return true;
        }
        // 30: Clear 3x3 crafting grid back to player inventory / connected chest
        if (id == BTN_CLEAR_GRID) {
            returnGridItemsToStorage(player);
            blockEntity.markUpdated();
            updateCraftingResult();
            return true;
        }
        return false;
    }

    private void clearAdjacentSlotCaches() {
        for (int i = ADJ_SLOT_START; i < ADJ_SLOT_START + ADJ_VISIBLE_SLOTS && i < this.slots.size(); i++) {
            if (this.slots.get(i) instanceof AdjacentInventorySlot adjSlot) {
                adjSlot.resetCache();
            }
        }
    }

    private void returnGridItemsToStorage(Player player) {
        ResourceHandler<ItemResource> selectedChest = blockEntity != null ? blockEntity.getSelectedAdjacentHandler(player) : null;
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource existing = craftingGrid.getResource(i);
            int amt = craftingGrid.getAmountAsInt(i);
            if (!existing.isEmpty() && amt > 0) {
                int remaining = amt;
                ItemStack toPlayer = existing.toStack(remaining);
                player.getInventory().add(toPlayer);
                remaining = toPlayer.getCount();
                if (remaining > 0 && selectedChest != null && !level.isClientSide()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int inserted = selectedChest.insert(existing, remaining, tx);
                        if (inserted > 0) {
                            remaining -= inserted;
                            tx.commit();
                        }
                    }
                }
                if (remaining > 0) {
                    player.drop(existing.toStack(remaining), false);
                }
                craftingGrid.set(i, ItemResource.EMPTY, 0);
            }
        }
    }

    private void loadPresetIntoGrid(Player player, int presetIndex) {
        if (blockEntity == null || !blockEntity.hasPreset(presetIndex)) {
            return;
        }
        String[] pattern = blockEntity.getPreset(presetIndex);
        returnGridItemsToStorage(player);

        // Pull 1 item per pattern slot from N/E/S/W adjacent chests (including Ender Chest!) first, then player inventory
        for (int i = 0; i < GRID_SLOTS; i++) {
            String itemId = pattern[i];
            if (itemId == null || itemId.isEmpty()) {
                continue;
            }
            Identifier parsed = Identifier.tryParse(itemId);
            if (parsed == null) {
                continue;
            }
            var item = BuiltInRegistries.ITEM.getValue(parsed);
            if (item == Items.AIR) {
                continue;
            }
            ItemResource wanted = ItemResource.of(item);
            boolean acquired = blockEntity.pullFromAdjacent(wanted, 1, player) == 1;
            if (!acquired) {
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
        blockEntity.markUpdated();
        updateCraftingResult();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            int adjEnd = ADJ_SLOT_START + ADJ_VISIBLE_SLOTS;

            if (index == RESULT_SLOT_INDEX) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, result);
            } else if (index < GRID_SLOTS) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= ADJ_SLOT_START && index < adjEnd) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!moveItemStackTo(stackInSlot, 0, GRID_SLOTS, false)) {
                    if (getSelectedAdjacentSlotCount() == 0
                            || !moveItemStackTo(stackInSlot, ADJ_SLOT_START, adjEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                }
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
        if (blockEntity == null || blockEntity.isRemoved()) {
            return blockEntity == null;
        }
        return player.distanceToSqr(
                blockEntity.getBlockPos().getX() + 0.5,
                blockEntity.getBlockPos().getY() + 0.5,
                blockEntity.getBlockPos().getZ() + 0.5
        ) <= 64.0;
    }

    /**
     * Dynamic right-aligned slot mapping into the active {@link AdjacentGridShape} (e.g. 3x1 Furnace, 5x1 Hopper,
     * 3x3 Dispenser, 9x3 Single/Ender Chest, or 9x6 54-slot Double Chest without scrolling).
     */
    public final class AdjacentInventorySlot extends StackCopySlot {

        private final int visualIndex;
        private final int gridRow;
        private final int gridCol;

        AdjacentInventorySlot(int visualIndex, int gridRow, int gridCol, int x, int y) {
            super(visualIndex, x, y);
            this.visualIndex = visualIndex;
            this.gridRow = gridRow;
            this.gridCol = gridCol;
        }

        public int getGridRow() {
            return gridRow;
        }

        public int getGridCol() {
            return gridCol;
        }

        void resetCache() {
            clearCachedReturnStack();
        }

        private int targetHandlerIndex() {
            AdjacentGridShape shape = getCurrentAdjacentGridShape();
            if (shape.cols() <= 0 || shape.rows() <= 0) {
                return -1;
            }
            if (gridRow >= shape.rows() || gridCol < shape.startCol()) {
                return -1;
            }
            int localCol = gridCol - shape.startCol();
            int rowOffset = shape.scrollable()
                    ? ((!level.isClientSide() && blockEntity != null) ? blockEntity.getAdjScrollRow(openingPlayer) : getAdjScrollRow())
                    : 0;
            return (rowOffset + gridRow) * shape.cols() + localCol;
        }

        @Override
        public boolean isActive() {
            int idx = targetHandlerIndex();
            if (idx < 0) {
                return false;
            }
            if (!level.isClientSide() && blockEntity != null) {
                ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
                return handler != null && idx < handler.size();
            }
            return idx < getSelectedAdjacentSlotCount();
        }

        @Override
        protected ItemStack getStackCopy() {
            if (level.isClientSide() || blockEntity == null) {
                return clientAdjacentCache.getItem(visualIndex);
            }
            ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
            int idx = targetHandlerIndex();
            if (handler == null || idx < 0 || idx >= handler.size()) {
                return ItemStack.EMPTY;
            }
            ItemResource res = handler.getResource(idx);
            int amt = handler.getAmountAsInt(idx);
            return (res.isEmpty() || amt <= 0) ? ItemStack.EMPTY : res.toStack(amt);
        }

        @Override
        protected void setStackCopy(ItemStack stack) {
            if (level.isClientSide() || blockEntity == null) {
                clientAdjacentCache.setItem(visualIndex, stack.copy());
                return;
            }
            ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
            int idx = targetHandlerIndex();
            if (handler == null || idx < 0 || idx >= handler.size()) {
                return;
            }
            try (Transaction tx = Transaction.openRoot()) {
                ItemResource currentRes = handler.getResource(idx);
                int currentAmt = handler.getAmountAsInt(idx);
                if (!currentRes.isEmpty() && currentAmt > 0) {
                    handler.extract(idx, currentRes, currentAmt, tx);
                }
                if (!stack.isEmpty()) {
                    handler.insert(idx, ItemResource.of(stack), stack.getCount(), tx);
                }
                tx.commit();
            }
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (stack.isEmpty() || !isActive()) {
                return false;
            }
            if (level.isClientSide() || blockEntity == null) {
                return true;
            }
            ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
            int idx = targetHandlerIndex();
            return handler != null && idx >= 0 && idx < handler.size() && handler.isValid(idx, ItemResource.of(stack));
        }

        @Override
        public boolean mayPickup(Player player) {
            if (!isActive()) {
                return false;
            }
            if (level.isClientSide() || blockEntity == null) {
                return !clientAdjacentCache.getItem(visualIndex).isEmpty();
            }
            ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
            int idx = targetHandlerIndex();
            if (handler == null || idx < 0 || idx >= handler.size()) {
                return false;
            }
            ItemResource res = handler.getResource(idx);
            if (res.isEmpty() || handler.getAmountAsInt(idx) <= 0) {
                return false;
            }
            try (Transaction tx = Transaction.openRoot()) {
                return handler.extract(idx, res, 1, tx) > 0;
            }
        }

        @Override
        public int getMaxStackSize() {
            if (!level.isClientSide() && blockEntity != null) {
                ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
                int idx = targetHandlerIndex();
                if (handler != null && idx >= 0 && idx < handler.size()) {
                    return Math.max(1, handler.getCapacityAsInt(idx, ItemResource.EMPTY));
                }
            }
            return 64;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            if (!level.isClientSide() && blockEntity != null && !stack.isEmpty()) {
                ResourceHandler<ItemResource> handler = blockEntity.getSelectedAdjacentHandler(openingPlayer);
                int idx = targetHandlerIndex();
                if (handler != null && idx >= 0 && idx < handler.size()) {
                    return Math.max(1, handler.getCapacityAsInt(idx, ItemResource.of(stack)));
                }
            }
            return stack.getMaxStackSize();
        }
    }
}
