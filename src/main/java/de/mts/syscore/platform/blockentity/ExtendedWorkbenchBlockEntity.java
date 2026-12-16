package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic;
import de.mts.syscore.platform.block.ExtendedWorkbenchBlock;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * BlockEntity for the Extended Workbench storing a persistent 3x3 crafting grid via ItemStacksResourceHandler
 * and scanning all 6 adjacent positions for NeoForge 26.1.2 Item ResourceHandler capabilities.
 */
public class ExtendedWorkbenchBlockEntity extends AbstractSysCoreBlockEntity implements MenuProvider {

    public static final int GRID_SIZE = 9;

    private final ItemStacksResourceHandler craftingGrid = new ItemStacksResourceHandler(GRID_SIZE);
    private final ExtendedWorkbenchLogic logic = new ExtendedWorkbenchLogic();
    private final @Nullable Supplier<? extends MenuType<ExtendedWorkbenchMenu>> menuTypeSupplier;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? countAdjacentInventories() : 0;
        }

        @Override
        public void set(int index, int value) {
            // Read-only status
        }

        @Override
        public int getCount() {
            return ExtendedWorkbenchMenu.DATA_COUNT;
        }
    };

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

    public ResourceHandler<ItemResource> getItemHandler() {
        return craftingGrid;
    }

    public ExtendedWorkbenchLogic getLogic() {
        return logic;
    }

    public List<ResourceHandler<ItemResource>> findAdjacentItemHandlers() {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        if (level == null) {
            return handlers;
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(dir);
            ResourceHandler<ItemResource> cap = level.getCapability(Capabilities.Item.BLOCK, neighborPos, dir.getOpposite());
            if (cap != null) {
                handlers.add(cap);
            }
        }
        return handlers;
    }

    public int countAdjacentInventories() {
        return findAdjacentItemHandlers().size();
    }

    /**
     * Pulls up to {@code amount} of {@code resource} from adjacent inventories inside a NeoForge Transaction.
     */
    public int pullFromAdjacent(ItemResource resource, int amount) {
        if (level == null || level.isClientSide() || resource == null || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        int remaining = amount;
        try (Transaction tx = Transaction.openRoot()) {
            for (ResourceHandler<ItemResource> handler : findAdjacentItemHandlers()) {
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

    public static final int PRESET_COUNT = 8;
    private final String[][] savedPresets = new String[PRESET_COUNT][GRID_SIZE];

    public void savePreset(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return;
        }
        for (int i = 0; i < GRID_SIZE; i++) {
            ItemResource res = craftingGrid.getResource(i);
            int amt = (int) craftingGrid.getAmountAsLong(i);
            if (!res.isEmpty() && amt > 0) {
                savedPresets[presetIndex][i] = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
            } else {
                savedPresets[presetIndex][i] = "";
            }
        }
        setChanged();
    }

    public String[] getPreset(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return new String[GRID_SIZE];
        }
        return savedPresets[presetIndex];
    }

    public boolean hasPreset(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
            return false;
        }
        for (String id : savedPresets[presetIndex]) {
            if (id != null && !id.isEmpty()) {
                return true;
            }
        }
        return false;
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

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore.extended_workbench");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new ExtendedWorkbenchMenu(menuTypeSupplier.get(), containerId, playerInventory, craftingGrid, containerData, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        craftingGrid.serialize(output.child("CraftingGrid"));
        for (int p = 0; p < PRESET_COUNT; p++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < GRID_SIZE; i++) {
                if (i > 0) sb.append(',');
                sb.append(savedPresets[p][i] == null ? "" : savedPresets[p][i]);
            }
            output.putString("Preset_" + p, sb.toString());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("CraftingGrid").ifPresent(craftingGrid::deserialize);
        for (int p = 0; p < PRESET_COUNT; p++) {
            String raw = input.getStringOr("Preset_" + p, "");
            String[] parts = raw.split(",", -1);
            for (int i = 0; i < GRID_SIZE; i++) {
                savedPresets[p][i] = i < parts.length ? parts[i] : "";
            }
        }
    }
}

