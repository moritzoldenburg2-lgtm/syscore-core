package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic;
import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic.RecipePreset;
import de.mts.syscore.platform.block.ExtendedWorkbenchBlock;
import de.mts.syscore.platform.menu.ContainerResourceHandlerAdapter;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * BlockEntity for the Extended Workbench:
 * - Persists the 3x3 crafting grid and syncs changes live to clients so items visually render dead-center on top
 * - Drops stored crafting grid items when the block is broken
 * - Connects strictly to adjacent inventories on North, East, South, and West sides — including Vanilla Ender Chests!
 * - Persists and syncs 8 structured RecipePresets (both 3x3 inputs AND crafting output item & count).
 */
public class ExtendedWorkbenchBlockEntity extends AbstractSysCoreBlockEntity implements MenuProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExtendedWorkbenchBlockEntity.class);

    public static final int GRID_SIZE = ExtendedWorkbenchLogic.GRID_SIZE;
    public static final int TOOL_RACK_SIZE = de.mts.syscore.platform.crafting.ToolRackCategory.SLOT_COUNT;
    public static final int PRESET_COUNT = ExtendedWorkbenchLogic.MAX_PRESETS;
    public static final int ENDER_CHEST_SLOTS = 27;

    /**
     * Strictly horizontal cardinal directions (North, East, South, West) eligible for chest connections.
     */
    public static final List<Direction> HORIZONTAL_CHEST_SIDES = List.of(
            Direction.NORTH,
            Direction.EAST,
            Direction.SOUTH,
            Direction.WEST
    );

    private final ExtendedWorkbenchLogic logic = new ExtendedWorkbenchLogic();

    private final ItemStacksResourceHandler craftingGrid = new ItemStacksResourceHandler(GRID_SIZE) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            super.onContentsChanged(index, previousContents);
            syncSlotToLogic(index);
            markUpdated();
        }
    };

    private final ItemStacksResourceHandler toolRack = new ItemStacksResourceHandler(TOOL_RACK_SIZE) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            super.onContentsChanged(index, previousContents);
            markUpdated();
        }
    };

    private final @Nullable Supplier<? extends MenuType<ExtendedWorkbenchMenu>> menuTypeSupplier;
    private int selectedSideIndex = 0;
    private int adjScrollRow = 0;

    public ExtendedWorkbenchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof ExtendedWorkbenchBlock b ? b::getMenuType : null
        );
    }

    public ExtendedWorkbenchBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            @Nullable Supplier<? extends MenuType<ExtendedWorkbenchMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.menuTypeSupplier = menuTypeSupplier;
    }

    public ItemStacksResourceHandler getCraftingGridHandler() {
        return craftingGrid;
    }

    public ItemStacksResourceHandler getToolRackHandler() {
        return toolRack;
    }

    public ItemStack getToolRackStack(int slot) {
        if (slot < 0 || slot >= TOOL_RACK_SIZE) {
            return ItemStack.EMPTY;
        }
        ItemResource res = toolRack.getResource(slot);
        int amt = toolRack.getAmountAsInt(slot);
        return (res.isEmpty() || amt <= 0) ? ItemStack.EMPTY : res.toStack(amt);
    }

    public boolean hasToolInRack(de.mts.syscore.platform.crafting.ToolRackCategory category) {
        int idx = category.ordinal();
        return !toolRack.getResource(idx).isEmpty() && toolRack.getAmountAsInt(idx) > 0;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return craftingGrid;
    }

    public ExtendedWorkbenchLogic getLogic() {
        return logic;
    }

    public ItemStack getGridStack(int slot) {
        if (slot < 0 || slot >= GRID_SIZE) {
            return ItemStack.EMPTY;
        }
        ItemResource res = craftingGrid.getResource(slot);
        int amt = craftingGrid.getAmountAsInt(slot);
        return (res.isEmpty() || amt <= 0) ? ItemStack.EMPTY : res.toStack(amt);
    }

    public boolean hasAnyGridItems() {
        for (int i = 0; i < GRID_SIZE; i++) {
            if (!craftingGrid.getResource(i).isEmpty() && craftingGrid.getAmountAsInt(i) > 0) {
                return true;
            }
        }
        return false;
    }

    private void syncSlotToLogic(int index) {
        if (index < 0 || index >= GRID_SIZE) {
            return;
        }
        ItemResource res = craftingGrid.getResource(index);
        int amt = craftingGrid.getAmountAsInt(index);
        if (!res.isEmpty() && amt > 0) {
            logic.setSlot(index, BuiltInRegistries.ITEM.getKey(res.getItem()).toString());
        } else {
            logic.setSlot(index, null);
        }
    }

    private void syncAllSlotsToLogic() {
        for (int i = 0; i < GRID_SIZE; i++) {
            syncSlotToLogic(i);
        }
    }

    public void markUpdated() {
        setChanged();
        refreshStatusFlags();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    public void refreshStatusFlags() {
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean active = hasAnyGridItems() || countAdjacentInventories() > 0;
        this.machineState = active ? MachineState.RUNNING : MachineState.IDLE;
        updateBlockStateFlags(active, false);
    }

    public boolean isEnderChestSide(@Nullable Direction side) {
        if (level == null || side == null || !side.getAxis().isHorizontal()) {
            return false;
        }
        return level.getBlockState(worldPosition.relative(side)).is(Blocks.ENDER_CHEST);
    }

    public @Nullable ResourceHandler<ItemResource> getAdjacentItemHandler(Direction side) {
        return getAdjacentItemHandler(side, null);
    }

    /**
     * Queries an adjacent inventory strictly on horizontal cardinal directions (NORTH, EAST, SOUTH, WEST),
     * including per-player Vanilla {@link Blocks#ENDER_CHEST} inventories when {@code player} is supplied.
     */
    public @Nullable ResourceHandler<ItemResource> getAdjacentItemHandler(Direction side, @Nullable Player player) {
        if (level == null || side == null || !side.getAxis().isHorizontal()) {
            return null;
        }
        BlockPos neighborPos = worldPosition.relative(side);
        if (level.getBlockEntity(neighborPos) instanceof ExtendedWorkbenchBlockEntity) {
            return null;
        }
        ResourceHandler<ItemResource> cap = level.getCapability(Capabilities.Item.BLOCK, neighborPos, side.getOpposite());
        if (cap == null) {
            cap = level.getCapability(Capabilities.Item.BLOCK, neighborPos, null);
        }
        if (cap != null && cap.size() > 0) {
            return cap;
        }
        if (player != null && level.getBlockState(neighborPos).is(Blocks.ENDER_CHEST)) {
            return new ContainerResourceHandlerAdapter(player.getEnderChestInventory());
        }
        return null;
    }

    public boolean isHorizontalSideConnected(Direction side) {
        return getAdjacentItemHandler(side, null) != null || isEnderChestSide(side);
    }

    public List<ResourceHandler<ItemResource>> findAdjacentItemHandlers() {
        return findAdjacentItemHandlers(null);
    }

    public List<ResourceHandler<ItemResource>> findAdjacentItemHandlers(@Nullable Player player) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>(4);
        for (Direction side : HORIZONTAL_CHEST_SIDES) {
            ResourceHandler<ItemResource> cap = getAdjacentItemHandler(side, player);
            if (cap != null) {
                handlers.add(cap);
            }
        }
        return handlers;
    }

    public int countAdjacentInventories() {
        return Integer.bitCount(getConnectedSideMask());
    }

    /**
     * Bitmask of connected horizontal sides: bit 0 = NORTH, bit 1 = EAST, bit 2 = SOUTH, bit 3 = WEST.
     */
    public int getConnectedSideMask() {
        int mask = 0;
        for (int i = 0; i < HORIZONTAL_CHEST_SIDES.size(); i++) {
            if (isHorizontalSideConnected(HORIZONTAL_CHEST_SIDES.get(i))) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    public int getEffectiveSelectedSideIndex() {
        int clamped = Math.clamp(selectedSideIndex, 0, HORIZONTAL_CHEST_SIDES.size() - 1);
        int mask = getConnectedSideMask();
        if (mask != 0 && (mask & (1 << clamped)) == 0) {
            for (int i = 0; i < HORIZONTAL_CHEST_SIDES.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    selectedSideIndex = i;
                    adjScrollRow = 0;
                    return i;
                }
            }
        }
        return clamped;
    }

    public void setSelectedSideIndex(int index) {
        int clamped = Math.clamp(index, 0, HORIZONTAL_CHEST_SIDES.size() - 1);
        if (this.selectedSideIndex != clamped) {
            this.selectedSideIndex = clamped;
            this.adjScrollRow = 0;
        }
    }

    public Direction getSelectedSide() {
        return HORIZONTAL_CHEST_SIDES.get(getEffectiveSelectedSideIndex());
    }

    public @Nullable ResourceHandler<ItemResource> getSelectedAdjacentHandler(@Nullable Player player) {
        return getAdjacentItemHandler(getSelectedSide(), player);
    }

    public int getSelectedAdjacentSlotCount(@Nullable Player player) {
        Direction side = getSelectedSide();
        ResourceHandler<ItemResource> handler = getAdjacentItemHandler(side, player);
        if (handler != null) {
            return handler.size();
        }
        return isEnderChestSide(side) ? ENDER_CHEST_SLOTS : 0;
    }

    public int getMaxAdjScrollRow(@Nullable Player player) {
        int totalSlots = getSelectedAdjacentSlotCount(player);
        if (totalSlots <= ExtendedWorkbenchMenu.ADJ_VISIBLE_SLOTS) {
            return 0;
        }
        int totalRows = (totalSlots + ExtendedWorkbenchMenu.ADJ_MAX_COLS - 1) / ExtendedWorkbenchMenu.ADJ_MAX_COLS;
        return Math.max(0, totalRows - ExtendedWorkbenchMenu.ADJ_MAX_ROWS);
    }

    public int getAdjScrollRow(@Nullable Player player) {
        int max = getMaxAdjScrollRow(player);
        if (adjScrollRow > max) {
            adjScrollRow = max;
        }
        return adjScrollRow;
    }

    public void setAdjScrollRow(int row, @Nullable Player player) {
        this.adjScrollRow = Math.clamp(row, 0, Math.max(0, getMaxAdjScrollRow(player)));
    }

    public ItemStack getAdjacentBlockIcon(Direction side) {
        if (level == null || !side.getAxis().isHorizontal()) {
            return ItemStack.EMPTY;
        }
        BlockState neighborState = level.getBlockState(worldPosition.relative(side));
        Item asItem = neighborState.getBlock().asItem();
        return asItem == Items.AIR ? ItemStack.EMPTY : new ItemStack(asItem);
    }

    public Component getAdjacentBlockName(Direction side) {
        if (level == null || !side.getAxis().isHorizontal()) {
            return Component.empty();
        }
        BlockState neighborState = level.getBlockState(worldPosition.relative(side));
        return neighborState.getBlock().getName();
    }

    public int pullFromAdjacent(ItemResource resource, int amount) {
        return pullFromAdjacent(resource, amount, null);
    }

    /**
     * Pulls up to {@code amount} of {@code resource} from connected N/E/S/W inventories (including Ender Chests)
     * inside a NeoForge Transaction.
     */
    public int pullFromAdjacent(ItemResource resource, int amount, @Nullable Player player) {
        if (level == null || level.isClientSide() || resource == null || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        int remaining = amount;
        try (Transaction tx = Transaction.openRoot()) {
            for (ResourceHandler<ItemResource> handler : findAdjacentItemHandlers(player)) {
                if (remaining <= 0) {
                    break;
                }
                int extracted = handler.extract(resource, remaining, tx);
                remaining -= extracted;
            }
            if (remaining < amount) {
                tx.commit();
            }
        }
        return amount - remaining;
    }

    public void savePreset(int presetIndex) {
        savePreset(presetIndex, computeCurrentOutput());
    }

    public void savePreset(int presetIndex, ItemStack explicitResult) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return;
        }
        String[] slots = new String[GRID_SIZE];
        boolean any = false;
        for (int i = 0; i < GRID_SIZE; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = craftingGrid.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                slots[i] = BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
                any = true;
            } else {
                slots[i] = "";
            }
        }
        if (!any) {
            return;
        }
        ItemStack result = (explicitResult != null && !explicitResult.isEmpty())
                ? explicitResult
                : computeOutputForPattern(slots);
        String outId = result.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
        int outCount = result.isEmpty() ? 0 : result.getCount();
        logic.savePreset(presetIndex, slots, outId, outCount);
        markUpdated();
    }

    public void clearPreset(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return;
        }
        logic.clearPreset(presetIndex);
        markUpdated();
    }

    public RecipePreset getPresetRecord(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return RecipePreset.EMPTY;
        }
        return logic.getPreset(presetIndex);
    }

    public String[] getPreset(int presetIndex) {
        return getPresetRecord(presetIndex).inputGrid();
    }

    public boolean hasPreset(int presetIndex) {
        return !getPresetRecord(presetIndex).isEmpty();
    }

    public int getPresetMask() {
        int mask = 0;
        for (int i = 0; i < PRESET_COUNT; i++) {
            if (hasPreset(i)) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    public static ItemStack resolveItemStack(String itemId, int count) {
        if (itemId == null || itemId.isBlank() || count <= 0) {
            return ItemStack.EMPTY;
        }
        Identifier parsed = Identifier.tryParse(itemId);
        if (parsed == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(parsed);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public ItemStack getPresetInputStack(int presetIndex, int slotIndex) {
        RecipePreset preset = getPresetRecord(presetIndex);
        if (preset.isEmpty() || slotIndex < 0 || slotIndex >= GRID_SIZE) {
            return ItemStack.EMPTY;
        }
        return resolveItemStack(preset.slot(slotIndex), 1);
    }

    public ItemStack getPresetOutputStack(int presetIndex) {
        RecipePreset preset = getPresetRecord(presetIndex);
        if (preset.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!preset.outputItemId().isEmpty() && preset.outputCount() > 0) {
            return resolveItemStack(preset.outputItemId(), preset.outputCount());
        }
        return computeOutputForPattern(preset.inputGrid());
    }

    private ItemStack computeCurrentOutput() {
        String[] slots = new String[GRID_SIZE];
        for (int i = 0; i < GRID_SIZE; i++) {
            ItemStack st = getGridStack(i);
            slots[i] = st.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
        }
        return computeOutputForPattern(slots);
    }

    private ItemStack computeOutputForPattern(String[] pattern) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> stacks = new ArrayList<>(GRID_SIZE);
        boolean any = false;
        for (int i = 0; i < GRID_SIZE; i++) {
            String id = i < pattern.length ? pattern[i] : "";
            ItemStack st = resolveItemStack(id, 1);
            if (!st.isEmpty()) {
                any = true;
            }
            stacks.add(st);
        }
        if (!any) {
            return ItemStack.EMPTY;
        }
        CraftingInput input = CraftingInput.ofPositioned(3, 3, stacks).input();
        Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (match.isPresent()) {
            return match.get().value().assemble(input);
        }
        return de.mts.syscore.platform.crafting.ToolRackRecipeResolver.resolve(
                stacks,
                de.mts.syscore.platform.crafting.ToolRackRecipeResolver.snapshotRack(toolRack),
                serverLevel
        ).map(de.mts.syscore.platform.crafting.ToolRackRecipeResolver.VirtualToolMatch::assembledResult).orElse(ItemStack.EMPTY);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            for (int i = 0; i < GRID_SIZE; i++) {
                ItemStack stack = getGridStack(i);
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                    craftingGrid.set(i, ItemResource.EMPTY, 0);
                }
            }
            for (int i = 0; i < TOOL_RACK_SIZE; i++) {
                ItemStack toolStack = getToolRackStack(i);
                if (!toolStack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), toolStack);
                    toolRack.set(i, ItemResource.EMPTY, 0);
                }
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LOGGER)) {
            TagValueOutput out = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(out);
            return out.buildResult();
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore.extended_workbench");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new ExtendedWorkbenchMenu(menuTypeSupplier.get(), containerId, playerInventory, craftingGrid, toolRack, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        craftingGrid.serialize(output.child("CraftingGrid"));
        toolRack.serialize(output.child("ToolRack"));
        for (int p = 0; p < PRESET_COUNT; p++) {
            output.putString("Preset_" + p, logic.getPreset(p).serialize());
        }
        output.putInt("SelectedSide", selectedSideIndex);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("CraftingGrid").ifPresent(craftingGrid::deserialize);
        input.child("ToolRack").ifPresent(toolRack::deserialize);
        syncAllSlotsToLogic();
        for (int p = 0; p < PRESET_COUNT; p++) {
            String raw = input.getStringOr("Preset_" + p, "");
            logic.setPreset(p, RecipePreset.deserialize(raw));
        }
        this.selectedSideIndex = Math.clamp(input.getIntOr("SelectedSide", 0), 0, 3);
    }
}
