package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.crafting.AutocrafterLogic;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.block.AutocrafterBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * BlockEntity for the 400V Autocrafter holding a 9-slot locked pattern, 9-slot input buffer,
 * 4-slot output buffer, combined automation ResourceHandler (insert->input, extract->output),
 * active 3x3 server crafting ticker, and safe inventory drops on removal.
 */
public class AutocrafterBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int PATTERN_SLOTS = 9;
    public static final int INPUT_SLOTS = 9;
    public static final int OUTPUT_SLOTS = 4;
    public static final double BASE_POWER_WATTS = 800.0;
    public static final int CRAFT_TICKS = 20;
    public static final int CRAFT_ENERGY_FE = 400;

    private static final PowerSpec AUTOCRAFTER_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            SysCoreConstants.CORE_CABLE_MAX_AMPS,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.01
    );

    private final ItemStacksResourceHandler patternSlots = new ItemStacksResourceHandler(PATTERN_SLOTS);
    private final ItemStacksResourceHandler inputBuffer = new ItemStacksResourceHandler(INPUT_SLOTS);
    private final ItemStacksResourceHandler outputBuffer = new ItemStacksResourceHandler(OUTPUT_SLOTS);
    private final AutocrafterLogic logic = new AutocrafterLogic();
    private final @Nullable Supplier<? extends MenuType<AutocrafterMenu>> menuTypeSupplier;

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double speedMultiplier = 1.0;
    private double efficiencyFactor = 1.0;
    private double progressTicks = 0.0;
    private int vlanId = 1;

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

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public double getLastFrequencyHz() {
        return lastFrequencyHz;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz();
        this.speedMultiplier = result.speedMultiplier();
        this.efficiencyFactor = result.efficiencyFactor() > 0.0 ? result.efficiencyFactor() : 1.0;

        if (result.lockoutReason() != LockoutReason.NONE) {
            this.lockoutReason = result.lockoutReason();
            this.machineState = result.lockoutReason() == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
        } else if (this.lockoutReason == LockoutReason.NONE) {
            if (!enabled || lastVoltageV < 360.0) {
                this.machineState = MachineState.IDLE;
            }
        }
        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);
        setChanged();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!enabled || lockoutReason != LockoutReason.NONE || lastVoltageV < 360.0 || speedMultiplier <= 0.0) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        // Check whether pattern is non-empty and inputBuffer satisfies pattern requirements
        Map<Item, Integer> needed = new LinkedHashMap<>();
        List<ItemStack> gridStacks = new ArrayList<>(PATTERN_SLOTS);
        boolean anyPattern = false;
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            ItemResource res = patternSlots.getResource(i);
            int amt = patternSlots.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                anyPattern = true;
                needed.merge(res.getItem(), 1, Integer::sum);
                gridStacks.add(res.toStack(1));
            } else {
                gridStacks.add(ItemStack.EMPTY);
            }
        }
        if (!anyPattern || !hasRequiredInputs(needed)) {
            progressTicks = 0.0;
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }

        CraftingInput craftingInput = CraftingInput.of(3, 3, gridStacks);
        Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, craftingInput, serverLevel);
        if (match.isEmpty()) {
            progressTicks = 0.0;
            return;
        }
        ItemStack result = match.get().value().assemble(craftingInput);
        if (result.isEmpty() || !canFitOutput(result)) {
            progressTicks = 0.0;
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }

        int fePerTick = Math.max(1, (int) Math.round((CRAFT_ENERGY_FE / (double) CRAFT_TICKS) * speedMultiplier / Math.max(0.1, efficiencyFactor)));
        if (!WorldNetworkBridge.consumeNetworkEnergyFe(serverLevel, worldPosition, fePerTick)) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }

        if (machineState != MachineState.RUNNING) {
            machineState = MachineState.RUNNING;
            updateBlockStateFlags(true, false);
        }
        progressTicks += speedMultiplier;
        if (progressTicks >= CRAFT_TICKS) {
            progressTicks = 0.0;
            consumeInputs(needed, match.get().value().getRemainingItems(craftingInput));
            insertOutput(result);
            setChanged();
        }
    }

    private boolean hasRequiredInputs(Map<Item, Integer> needed) {
        for (Map.Entry<Item, Integer> req : needed.entrySet()) {
            int available = 0;
            for (int i = 0; i < INPUT_SLOTS; i++) {
                ItemResource res = inputBuffer.getResource(i);
                if (!res.isEmpty() && res.getItem() == req.getKey()) {
                    available += inputBuffer.getAmountAsInt(i);
                }
            }
            if (available < req.getValue()) {
                return false;
            }
        }
        return true;
    }

    private boolean canFitOutput(ItemStack stack) {
        ItemResource outRes = ItemResource.of(stack);
        int remaining = stack.getCount();
        int maxStack = stack.getMaxStackSize();
        for (int i = 0; i < OUTPUT_SLOTS && remaining > 0; i++) {
            ItemResource cur = outputBuffer.getResource(i);
            int amt = outputBuffer.getAmountAsInt(i);
            if (cur.isEmpty()) {
                remaining -= Math.min(maxStack, remaining);
            } else if (cur.equals(outRes) && amt < maxStack) {
                remaining -= Math.min(maxStack - amt, remaining);
            }
        }
        return remaining <= 0;
    }

    private void consumeInputs(Map<Item, Integer> needed, net.minecraft.core.NonNullList<ItemStack> remainingItems) {
        for (Map.Entry<Item, Integer> req : needed.entrySet()) {
            int toTake = req.getValue();
            for (int i = 0; i < INPUT_SLOTS && toTake > 0; i++) {
                ItemResource res = inputBuffer.getResource(i);
                int amt = inputBuffer.getAmountAsInt(i);
                if (!res.isEmpty() && res.getItem() == req.getKey() && amt > 0) {
                    int take = Math.min(amt, toTake);
                    int next = amt - take;
                    inputBuffer.set(i, next > 0 ? res : ItemResource.EMPTY, next);
                    toTake -= take;
                }
            }
        }
        for (ItemStack rem : remainingItems) {
            if (!rem.isEmpty()) {
                insertOutput(rem.copy());
            }
        }
    }

    private void insertOutput(ItemStack stack) {
        ItemResource outRes = ItemResource.of(stack);
        int remaining = stack.getCount();
        int maxStack = stack.getMaxStackSize();
        for (int i = 0; i < OUTPUT_SLOTS && remaining > 0; i++) {
            ItemResource cur = outputBuffer.getResource(i);
            int amt = outputBuffer.getAmountAsInt(i);
            if (cur.isEmpty()) {
                int put = Math.min(maxStack, remaining);
                outputBuffer.set(i, outRes, put);
                remaining -= put;
            } else if (cur.equals(outRes) && amt < maxStack) {
                int add = Math.min(maxStack - amt, remaining);
                outputBuffer.set(i, outRes, amt + add);
                remaining -= add;
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        dropResourceHandlerContents(pos, patternSlots);
        dropResourceHandlerContents(pos, inputBuffer);
        dropResourceHandlerContents(pos, outputBuffer);
        super.preRemoveSideEffects(pos, state);
    }

    // PowerNode & DataDeviceNode contracts

    @Override
    public String getNodeId() {
        return "autocrafter_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.CONSUMER;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return AUTOCRAFTER_SPEC;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return FrequencyProfile.STANDARD_50HZ;
    }

    @Override
    public double getActivePowerWatts() {
        return enabled ? BASE_POWER_WATTS : 0.0;
    }

    @Override
    public double getActualFrequencyHz() {
        return lastFrequencyHz;
    }

    // Because both PowerNode and DataDeviceNode declare getRole() with different return types,
    // expose DataDeviceNode via a dedicated view method for capability registration!
    private final DataDeviceNode dataEndpointView = new DataDeviceNode() {
        @Override
        public String getNodeId() {
            return AutocrafterBlockEntity.this.getNodeId();
        }

        @Override
        public DataRole getRole() {
            return DataRole.ENDPOINT;
        }

        @Override
        public int getVlanId() {
            return vlanId;
        }

        @Override
        public double getRequiredBandwidthMbps() {
            return 25.0;
        }

        @Override
        public TrafficClass getTrafficClass() {
            return TrafficClass.CONTROL;
        }

        @Override
        public double getMaxAllowedLatencyMs() {
            return 50.0;
        }

        @Override
        public Optional<TelemetryNode> asTelemetry() {
            return Optional.empty();
        }

        @Override
        public Optional<ControlEndpoint> asControl() {
            return Optional.empty();
        }
    };

    public DataDeviceNode getDataNode() {
        return dataEndpointView;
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
        output.putDouble("ProgressTicks", progressTicks);
        output.putDouble("LastVoltageV", lastVoltageV);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Pattern").ifPresent(patternSlots::deserialize);
        input.child("InputBuffer").ifPresent(inputBuffer::deserialize);
        input.child("OutputBuffer").ifPresent(outputBuffer::deserialize);
        this.progressTicks = input.getDoubleOr("ProgressTicks", 0.0);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
    }
}
