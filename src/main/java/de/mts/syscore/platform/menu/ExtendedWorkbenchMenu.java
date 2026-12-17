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

    public static final int TOOL_RACK_SLOTS = de.mts.syscore.platform.crafting.ToolRackCategory.SLOT_COUNT; // 7 slots (100..106)
    public static final int TOOL_RACK_SLOT_START = ADJ_SLOT_START + ADJ_VISIBLE_SLOTS;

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
    public static final int TOOL_RACK_PANEL_HEIGHT = 26;
    public static final int TOOL_RACK_X = 26;  // 7 * 18 = 126px centered inside 176px (outer frame [25..151])
    public static final int TOOL_RACK_Y = -20; // outer frame [-21..-3] inside top-docked 26px bar at y - 25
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
            rows = Math.min(ADJ_MAX_ROWS, (totalSlots + ADJ_MAX_COLS - 1) / cols);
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
    private final ItemStacksResourceHandler toolRack;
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
        ItemStacksResourceHandler rack = be != null
                ? be.getToolRackHandler()
                : new ItemStacksResourceHandler(TOOL_RACK_SLOTS);
        return new ExtendedWorkbenchMenu(menuType, containerId, playerInventory, grid, rack, new SimpleContainerData(DATA_COUNT), be);
    }

    public ExtendedWorkbenchMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(
                menuType,
                containerId,
                playerInventory,
                new ItemStacksResourceHandler(GRID_SLOTS),
                new ItemStacksResourceHandler(TOOL_RACK_SLOTS),
                new SimpleContainerData(DATA_COUNT),
                null
        );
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
                blockEntity.getToolRackHandler(),
                createServerContainerData(blockEntity, playerInventory.player),
                blockEntity
        );
    }

    public ExtendedWorkbenchMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler craftingGrid,
            ItemStacksResourceHandler toolRack,
            ExtendedWorkbenchBlockEntity blockEntity
    ) {
        this(
                menuType,
                containerId,
                playerInventory,
                craftingGrid,
                toolRack,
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
        this(
                menuType,
                containerId,
                playerInventory,
                craftingGrid,
                blockEntity != null ? blockEntity.getToolRackHandler() : new ItemStacksResourceHandler(TOOL_RACK_SLOTS),
                data,
                blockEntity
        );
    }

    public ExtendedWorkbenchMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler craftingGrid,
            ItemStacksResourceHandler toolRack,
            ContainerData data,
            @Nullable ExtendedWorkbenchBlockEntity blockEntity
    ) {
        super(menuType, containerId);
        this.openingPlayer = playerInventory.player;
        this.data = data;
        this.craftingGrid = craftingGrid;
        this.toolRack = toolRack;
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

        // 100..106: Integrated 7-slot T0 Tool Rack docked directly above the Extended Workbench header
        de.mts.syscore.platform.crafting.ToolRackCategory[] categories = de.mts.syscore.platform.crafting.ToolRackCategory.values();
        for (int i = 0; i < TOOL_RACK_SLOTS; i++) {
            final de.mts.syscore.platform.crafting.ToolRackCategory cat = categories[i];
            addSlot(new ResourceHandlerSlot(toolRack, toolRack::set, i, TOOL_RACK_X + i * 18, TOOL_RACK_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return cat.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return 1;
                }

                @Override
                protected void setStackCopy(ItemStack stack) {
                    super.setStackCopy(stack);
                    updateCraftingResult();
                }

                @Override
                public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    updateCraftingResult();
                }
            });
        }

        updateCraftingResult();
    }

    public @Nullable ExtendedWorkbenchBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public ItemStacksResourceHandler getToolRackHandler() {
        return toolRack;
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

    private List<ItemStack> snapshotGridStacks() {
        List<ItemStack> items = new ArrayList<>(GRID_SLOTS);
        for (int i = 0; i < GRID_SLOTS; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = craftingGrid.getAmountAsInt(i);
            items.add(res.isEmpty() || amt <= 0 ? ItemStack.EMPTY : res.toStack(amt));
        }
        return items;
    }

    public void updateCraftingResult() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ItemStack> items = snapshotGridStacks();
        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, items);
        CraftingInput input = positioned.input();

        // 1. Standard 3x3 crafting check first (if player manually placed tools in the grid)
        Optional<RecipeHolder<CraftingRecipe>> match = input.isEmpty()
                ? Optional.empty()
                : serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (match.isPresent()) {
            ItemStack assembled = match.get().value().assemble(input);
            resultContainer.setRecipeUsed(match.get());
            resultContainer.setItem(0, assembled);
            broadcastChanges();
            return;
        }

        // 2. Fallback: Virtual Tool Rack resolution using tools parked in the 7-slot Tool Rack
        Optional<de.mts.syscore.platform.crafting.ToolRackRecipeResolver.VirtualToolMatch> virtualMatch =
                de.mts.syscore.platform.crafting.ToolRackRecipeResolver.resolve(
                        items,
                        de.mts.syscore.platform.crafting.ToolRackRecipeResolver.snapshotRack(toolRack),
                        serverLevel
                );
        if (virtualMatch.isPresent()) {
            resultContainer.setRecipeUsed(virtualMatch.get().recipeHolder());
            resultContainer.setItem(0, virtualMatch.get().assembledResult());
        } else {
            resultContainer.setRecipeUsed(null);
            resultContainer.setItem(0, ItemStack.EMPTY);
        }
        broadcastChanges();
    }

    private void consumeIngredients(Player player) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(GRID_SLOTS, ItemStack.EMPTY);
        List<Integer> virtualRackToolsToDamage = List.of();

        if (level instanceof ServerLevel serverLevel) {
            List<ItemStack> items = snapshotGridStacks();
            CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, items);
            CraftingInput input = positioned.input();
            Optional<RecipeHolder<CraftingRecipe>> directMatch = input.isEmpty()
                    ? Optional.empty()
                    : serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);

            if (directMatch.isPresent()) {
                NonNullList<ItemStack> rawRem = directMatch.get().value().getRemainingItems(input);
                for (int r = 0; r < input.height(); r++) {
                    for (int c = 0; c < input.width(); c++) {
                        int gridSlot = (positioned.top() + r) * 3 + (positioned.left() + c);
                        int remIdx = r * input.width() + c;
                        if (gridSlot >= 0 && gridSlot < GRID_SLOTS && remIdx < rawRem.size()) {
                            remainders.set(gridSlot, rawRem.get(remIdx));
                        }
                    }
                }
            } else {
                Optional<de.mts.syscore.platform.crafting.ToolRackRecipeResolver.VirtualToolMatch> virtualMatch =
                        de.mts.syscore.platform.crafting.ToolRackRecipeResolver.resolve(
                                items,
                                de.mts.syscore.platform.crafting.ToolRackRecipeResolver.snapshotRack(toolRack),
                                serverLevel
                        );
                if (virtualMatch.isPresent()) {
                    var vm = virtualMatch.get();
                    virtualRackToolsToDamage = vm.usedRackSlots();
                    CraftingInput vIn = vm.virtualInput();
                    CraftingInput.Positioned vPos = vm.virtualPositioned();
                    NonNullList<ItemStack> rawRem = vm.recipeHolder().value().getRemainingItems(vIn);
                    for (int r = 0; r < vIn.height(); r++) {
                        for (int c = 0; c < vIn.width(); c++) {
                            int gridSlot = (vPos.top() + r) * 3 + (vPos.left() + c);
                            int remIdx = r * vIn.width() + c;
                            // Only store remainders for slots that actually held real items in the 3x3 grid!
                            if (gridSlot >= 0 && gridSlot < GRID_SLOTS && !items.get(gridSlot).isEmpty() && remIdx < rawRem.size()) {
                                remainders.set(gridSlot, rawRem.get(remIdx));
                            }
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

        // Deduct 1 durability from each virtually utilized tool inside the 7-slot Tool Rack
        for (int rackSlot : virtualRackToolsToDamage) {
            de.mts.syscore.platform.crafting.ToolRackRecipeResolver.damageRackTool(toolRack, rackSlot);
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

        boolean[] usedRackSlot = new boolean[TOOL_RACK_SLOTS];

        // Pull 1 item per pattern slot from N/E/S/W adjacent chests first, then player inventory.
        // Phase 1.4: Skip pulling any T0 hand tool that is ALREADY present in the 7-slot Tool Rack!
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
            de.mts.syscore.platform.crafting.ToolRackCategory toolCat =
                    de.mts.syscore.platform.crafting.ToolRackCategory.forItem(item);
            if (toolCat != null) {
                int rIdx = toolCat.ordinal();
                if (!usedRackSlot[rIdx] && !toolRack.getResource(rIdx).isEmpty() && toolRack.getAmountAsInt(rIdx) > 0) {
                    usedRackSlot[rIdx] = true;
                    continue;
                }
            }

            ItemResource wanted = ItemResource.of(item);
            boolean acquired = blockEntity.pullFromAdjacent(wanted, 1, player) == 1;
            if (!acquired) {
                for (int pSlot = 0; pSlot < player.getInventory().getContainerSize(); pSlot++) {
                    ItemStack pStack = player.getInventory().getItem(pSlot);
                    if (!pStack.isEmpty() && pStack.getItem() == item) {
                        ItemStack single = pStack.copyWithCount(1);
                        pStack.shrink(1);
                        craftingGrid.set(i, ItemResource.of(single), 1);
                        acquired = true;
                        break;
                    }
                }
                if (acquired) {
                    continue;
                }
            }
            if (acquired) {
                craftingGrid.set(i, wanted, 1);
            }
        }
        blockEntity.markUpdated();
        updateCraftingResult();
    }

    /**
     * Server-side JEI Recipe Transfer entry point (Phase 2.3): populates the 3x3 crafting grid from adjacent N/E/S/W
     * chests AND the player's inventory while leaving T0 tool ingredients already present in {@link #toolRack} untouched.
     */
    public void applyJeiRecipeTransfer(Player player, List<Optional<net.minecraft.world.item.crafting.Ingredient>> gridIngredients) {
        if (level.isClientSide()) {
            return;
        }
        returnGridItemsToStorage(player);

        List<ItemStack> rackSnapshot = de.mts.syscore.platform.crafting.ToolRackRecipeResolver.snapshotRack(toolRack);
        boolean[] reservedRack = new boolean[TOOL_RACK_SLOTS];

        int limit = Math.min(GRID_SLOTS, gridIngredients.size());
        for (int i = 0; i < limit; i++) {
            Optional<net.minecraft.world.item.crafting.Ingredient> optIng = gridIngredients.get(i);
            if (optIng.isEmpty() || optIng.get().isEmpty()) {
                continue;
            }
            net.minecraft.world.item.crafting.Ingredient ing = optIng.get();

            // If this ingredient is a T0 tool already parked in the Tool Rack, skip placing it in the 3x3 grid!
            if (de.mts.syscore.platform.crafting.ToolRackCategory.isToolIngredient(ing)) {
                boolean satisfiedByRack = false;
                for (int r = 0; r < rackSnapshot.size(); r++) {
                    ItemStack rStack = rackSnapshot.get(r);
                    if (!reservedRack[r] && !rStack.isEmpty() && ing.test(rStack)) {
                        reservedRack[r] = true;
                        satisfiedByRack = true;
                        break;
                    }
                }
                if (satisfiedByRack) {
                    continue;
                }
            }

            ItemStack pulled = pullMatchingFromAdjacentOrPlayer(ing, player);
            if (!pulled.isEmpty()) {
                craftingGrid.set(i, ItemResource.of(pulled), 1);
            }
        }

        if (blockEntity != null) {
            blockEntity.markUpdated();
        }
        updateCraftingResult();
    }

    private ItemStack pullMatchingFromAdjacentOrPlayer(net.minecraft.world.item.crafting.Ingredient ing, Player player) {
        if (blockEntity != null) {
            for (ResourceHandler<ItemResource> handler : blockEntity.findAdjacentItemHandlers(player)) {
                for (int s = 0; s < handler.size(); s++) {
                    ItemResource res = handler.getResource(s);
                    int amt = handler.getAmountAsInt(s);
                    if (!res.isEmpty() && amt > 0) {
                        ItemStack candidate = res.toStack(1);
                        if (ing.test(candidate)) {
                            try (Transaction tx = Transaction.openRoot()) {
                                int extracted = handler.extract(s, res, 1, tx);
                                if (extracted == 1) {
                                    tx.commit();
                                    return candidate;
                                }
                            }
                        }
                    }
                }
            }
        }
        for (int pSlot = 0; pSlot < player.getInventory().getContainerSize(); pSlot++) {
            ItemStack pStack = player.getInventory().getItem(pSlot);
            if (!pStack.isEmpty() && ing.test(pStack)) {
                ItemStack single = pStack.copyWithCount(1);
                pStack.shrink(1);
                return single;
            }
        }
        return ItemStack.EMPTY;
    }

    private boolean canFitEntireStackInPlayerInventory(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        int remaining = stack.getCount();
        int max = stack.getMaxStackSize();
        for (int i = PLAYER_INV_START; i < PLAYER_INV_END && remaining > 0; i++) {
            ItemStack existing = this.slots.get(i).getItem();
            if (existing.isEmpty()) {
                remaining -= Math.min(max, remaining);
            } else if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < max) {
                remaining -= Math.min(max - existing.getCount(), remaining);
            }
        }
        return remaining <= 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            int adjEnd = ADJ_SLOT_START + ADJ_VISIBLE_SLOTS;
            int rackEnd = TOOL_RACK_SLOT_START + TOOL_RACK_SLOTS;

            if (index == RESULT_SLOT_INDEX) {
                if (!canFitEntireStackInPlayerInventory(stackInSlot)) {
                    return ItemStack.EMPTY;
                }
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, result);
            } else if (index < GRID_SLOTS) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= TOOL_RACK_SLOT_START && index < rackEnd) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= ADJ_SLOT_START && index < adjEnd) {
                if (!moveItemStackTo(stackInSlot, PLAYER_INV_START, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Shift-click from Player Inventory: route matching T0 hand tools directly to their dedicated Tool Rack slot first!
                de.mts.syscore.platform.crafting.ToolRackCategory toolCat =
                        de.mts.syscore.platform.crafting.ToolRackCategory.forStack(stackInSlot);
                boolean placedInRack = false;
                if (toolCat != null) {
                    int targetRackSlot = TOOL_RACK_SLOT_START + toolCat.ordinal();
                    placedInRack = moveItemStackTo(stackInSlot, targetRackSlot, targetRackSlot + 1, false);
                }
                if (!placedInRack && !moveItemStackTo(stackInSlot, 0, GRID_SLOTS, false)) {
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
