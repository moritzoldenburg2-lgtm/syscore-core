package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.crafting.AutocrafterLogic;
import de.mts.syscore.platform.block.AutocrafterBlock;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * BlockEntity for the Autocrafter holding a 9-slot locked pattern, 9-slot input buffer,
 * 4-slot output buffer, and a combined automation ResourceHandler (insert->input, extract->output).
 */
public class AutocrafterBlockEntity extends AbstractSysCoreBlockEntity implements MenuProvider {

    public static final int PATTERN_SLOTS = 9;
    public static final int INPUT_SLOTS = 9;
    public static final int OUTPUT_SLOTS = 4;

    private final ItemStacksResourceHandler patternSlots = new ItemStacksResourceHandler(PATTERN_SLOTS);
    private final ItemStacksResourceHandler inputBuffer = new ItemStacksResourceHandler(INPUT_SLOTS);
    private final ItemStacksResourceHandler outputBuffer = new ItemStacksResourceHandler(OUTPUT_SLOTS);
    private final AutocrafterLogic logic = new AutocrafterLogic();
    private final @Nullable Supplier<? extends MenuType<AutocrafterMenu>> menuTypeSupplier;

    private final ResourceHandler<ItemResource> automationHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return INPUT_SLOTS + OUTPUT_SLOTS;
        }

        @Override
        public ItemResource getResource(int index) {
            return index < INPUT_SLOTS
                    ? inputBuffer.getResource(index)
                    : outputBuffer.getResource(index - INPUT_SLOTS);
        }

        @Override
        public long getAmountAsLong(int index) {
            return index < INPUT_SLOTS
                    ? inputBuffer.getAmountAsLong(index)
                    : outputBuffer.getAmountAsLong(index - INPUT_SLOTS);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return index < INPUT_SLOTS
                    ? inputBuffer.getCapacityAsLong(index, resource)
                    : outputBuffer.getCapacityAsLong(index - INPUT_SLOTS, resource);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index < INPUT_SLOTS && inputBuffer.isValid(index, resource);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (index < INPUT_SLOTS) {
                return inputBuffer.insert(index, resource, amount, transaction);
            }
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (index >= INPUT_SLOTS) {
                return outputBuffer.extract(index - INPUT_SLOTS, resource, amount, transaction);
            }
            return 0;
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> enabled ? 1 : 0;
                case 1 -> machineState.ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                setEnabled(value != 0);
            }
        }

        @Override
        public int getCount() {
            return AutocrafterMenu.DATA_COUNT;
        }
    };

    public AutocrafterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof AutocrafterBlock b ? b::getMenuType : null
        );
    }

    public AutocrafterBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            @Nullable Supplier<? extends MenuType<AutocrafterMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.menuTypeSupplier = menuTypeSupplier;
    }

    public AutocrafterLogic getLogic() {
        return logic;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return automationHandler;
    }

    public ItemStacksResourceHandler getPatternSlots() {
        return patternSlots;
    }

    public ItemStacksResourceHandler getInputBuffer() {
        return inputBuffer;
    }

    public ItemStacksResourceHandler getOutputBuffer() {
        return outputBuffer;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore.autocrafter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new AutocrafterMenu(menuTypeSupplier.get(), containerId, playerInventory, patternSlots, inputBuffer, outputBuffer, containerData);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        patternSlots.serialize(output.child("Pattern"));
        inputBuffer.serialize(output.child("InputBuffer"));
        outputBuffer.serialize(output.child("OutputBuffer"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Pattern").ifPresent(patternSlots::deserialize);
        input.child("InputBuffer").ifPresent(inputBuffer::deserialize);
        input.child("OutputBuffer").ifPresent(outputBuffer::deserialize);
    }
}
