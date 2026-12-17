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
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.block.AutocrafterBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * BlockEntity for the 230V AC Autocrafter holding a 9-slot recipe pattern, 9-slot input storage buffer,
 * 4-slot output buffer, persistent 8,000 FE internal smoothing capacitor, live positioned 1x1/2x2/3x3
 * recipe preview sync, and combined automation ResourceHandler (insert -> inputBuffer, extract -> outputBuffer).
 */
public class AutocrafterBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int PATTERN_SLOTS = 9;
    public static final int INPUT_SLOTS = 9;
    public static final int OUTPUT_SLOTS = 4;
    public static final double BASE_POWER_WATTS = 800.0;
    public static final int CRAFT_TICKS = 20;
    public static final int CRAFT_ENERGY_FE = 400;
    public static final int MAX_INTERNAL_BUFFER_FE = 8_000;
    private static final int MAX_CHARGE_RATE_FE_PER_TICK = 200;

    public static final int PATTERN_EMPTY = 0;
    public static final int PATTERN_VALID = 1;
    public static final int PATTERN_INVALID = 2;

    private static final PowerSpec AUTOCRAFTER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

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
    private int storedEnergyFe = 0;
    private int previewItemRegistryId = 0;
    private int previewItemCount = 0;
    private int patternState = PATTERN_EMPTY;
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
                case 2 -> lockoutReason.ordinal();
                case 3 -> (int) Math.round(progressTicks);
                case 4 -> getEffectiveCraftTicks();
                case 5 -> storedEnergyFe;
                case 6 -> (int) Math.round(lastVoltageV);
                case 7 -> (int) Math.round(lastCurrentA * 10.0);
                case 8 -> (int) Math.round(lastFrequencyHz * 10.0);
                case 9 -> previewItemRegistryId;
                case 10 -> ((patternState & 0x3) << 8) | (previewItemCount & 0xFF);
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

    public int getEffectiveCraftTicks() {
        return Math.max(1, (int) Math.round(CRAFT_TICKS * de.mts.syscore.config.SysCoreCommonConfig.machineTimeMultiplier()));
    }

    public int getEffectiveCraftEnergyFe() {
        return Math.max(1, (int) Math.round(CRAFT_ENERGY_FE * de.mts.syscore.config.SysCoreCommonConfig.machineEnergyMultiplier()));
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

    public int getStoredEnergyFe() {
        return storedEnergyFe;
    }

    /**
     * Clears the 3x3 virtual recipe ghost pattern without returning or spawning real items (dupe-safe).
     */
    public void clearPatternToPlayer(@Nullable Player player) {
        clearPattern();
    }

    public void clearPattern() {
        boolean changed = false;
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            ItemResource res = patternSlots.getResource(i);
            int amt = patternSlots.getAmountAsInt(i);
            if (!res.isEmpty() || amt > 0) {
                patternSlots.set(i, ItemResource.EMPTY, 0);
                changed = true;
            }
        }
        if (changed) {
            progressTicks = 0.0;
            previewItemRegistryId = 0;
            previewItemCount = 0;
            patternState = PATTERN_EMPTY;
            setChanged();
        }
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
            if (!enabled || (lastVoltageV < SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V && storedEnergyFe <= 0)) {
                this.machineState = MachineState.IDLE;
            }
        }
        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);
        setChanged();
    }

    private record PreparedCraftCycle(
            int[] chosenInputSlots,
            CraftingInput actualInput,
            ItemStack assembledOutput
    ) {
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // 1. Always evaluate current 3x3 pattern so GUI live result preview updates immediately
        List<ItemStack> gridStacks = new ArrayList<>(PATTERN_SLOTS);
        boolean anyPattern = false;
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            ItemResource res = patternSlots.getResource(i);
            int amt = patternSlots.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                anyPattern = true;
                gridStacks.add(res.toStack(1));
            } else {
                gridStacks.add(ItemStack.EMPTY);
            }
        }

        Optional<RecipeHolder<CraftingRecipe>> match = Optional.empty();
        ItemStack previewResult = ItemStack.EMPTY;
        if (anyPattern) {
            CraftingInput previewInput = CraftingInput.ofPositioned(3, 3, gridStacks).input();
            if (!previewInput.isEmpty()) {
                match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, previewInput, serverLevel);
                if (match.isPresent()) {
                    previewResult = match.get().value().assemble(previewInput);
                }
            }
            if (!previewResult.isEmpty()) {
                patternState = PATTERN_VALID;
                previewItemRegistryId = BuiltInRegistries.ITEM.getId(previewResult.getItem());
                previewItemCount = Math.clamp(previewResult.getCount(), 1, 255);
            } else {
                patternState = PATTERN_INVALID;
                previewItemRegistryId = 0;
                previewItemCount = 0;
            }
        } else {
            patternState = PATTERN_EMPTY;
            previewItemRegistryId = 0;
            previewItemCount = 0;
        }

        // 2. Charge persistent internal 8,000 FE capacitor whenever 230V AC line is healthy
        boolean lineHealthy = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V;
        if (lockoutReason == LockoutReason.NONE && lineHealthy && storedEnergyFe < MAX_INTERNAL_BUFFER_FE) {
            int req = Math.min(MAX_INTERNAL_BUFFER_FE - storedEnergyFe, MAX_CHARGE_RATE_FE_PER_TICK);
            int gained = WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, req);
            if (gained > 0) {
                storedEnergyFe += gained;
                setChanged();
            }
        }

        // 3. Execute automated crafting when enabled, recipe valid, actual input stacks available, and output fits
        if (!enabled || lockoutReason != LockoutReason.NONE) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        double effSpeed = lineHealthy ? Math.max(0.2, speedMultiplier) : (storedEnergyFe > 0 ? 1.0 : 0.0);
        PreparedCraftCycle prepared = (effSpeed > 0.0 && match.isPresent())
                ? prepareActualCraftCycle(match.get().value(), serverLevel)
                : null;
        if (prepared == null || !canFitOutput(prepared.assembledOutput())) {
            progressTicks = 0.0;
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }

        int effTicks = getEffectiveCraftTicks();
        int effEnergyFe = getEffectiveCraftEnergyFe();
        double eff = lineHealthy ? Math.max(0.1, efficiencyFactor) : 1.0;
        int fePerTick = Math.max(1, (int) Math.round((effEnergyFe / (double) effTicks) * effSpeed / eff));
        if (storedEnergyFe < fePerTick && lineHealthy) {
            int deficit = Math.min(MAX_INTERNAL_BUFFER_FE - storedEnergyFe, Math.max(fePerTick - storedEnergyFe, MAX_CHARGE_RATE_FE_PER_TICK));
            storedEnergyFe += WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, deficit);
        }
        if (storedEnergyFe < fePerTick) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }
        storedEnergyFe -= fePerTick;

        if (machineState != MachineState.RUNNING) {
            machineState = MachineState.RUNNING;
            updateBlockStateFlags(true, false);
        }
        progressTicks += effSpeed;
        if (progressTicks >= effTicks) {
            progressTicks = 0.0;
            executePreparedCraftCycle(match.get().value(), prepared);
        }
        setChanged();
    }

    /**
     * Resolves concrete stacks from {@link #inputBuffer} (including partially damaged T0 {@code CraftingToolItem}s)
     * so {@code recipe.getRemainingItems(actualInput)} deducts 1 durability from the real tool stack!
     */
    private @Nullable PreparedCraftCycle prepareActualCraftCycle(CraftingRecipe recipe, ServerLevel serverLevel) {
        int[] simAmounts = new int[INPUT_SLOTS];
        for (int s = 0; s < INPUT_SLOTS; s++) {
            ItemResource res = inputBuffer.getResource(s);
            simAmounts[s] = res.isEmpty() ? 0 : inputBuffer.getAmountAsInt(s);
        }

        int[] chosenSlots = new int[PATTERN_SLOTS];
        List<ItemStack> actualStacks = new ArrayList<>(PATTERN_SLOTS);
        for (int p = 0; p < PATTERN_SLOTS; p++) {
            chosenSlots[p] = -1;
            ItemResource patRes = patternSlots.getResource(p);
            int patAmt = patternSlots.getAmountAsInt(p);
            if (patRes.isEmpty() || patAmt <= 0) {
                actualStacks.add(ItemStack.EMPTY);
                continue;
            }
            Item wantedItem = patRes.getItem();
            int foundSlot = -1;
            for (int s = 0; s < INPUT_SLOTS; s++) {
                if (simAmounts[s] > 0) {
                    ItemResource bufRes = inputBuffer.getResource(s);
                    if (!bufRes.isEmpty() && bufRes.getItem() == wantedItem) {
                        foundSlot = s;
                        break;
                    }
                }
            }
            if (foundSlot < 0) {
                return null;
            }
            simAmounts[foundSlot]--;
            chosenSlots[p] = foundSlot;
            actualStacks.add(inputBuffer.getResource(foundSlot).toStack(1));
        }

        CraftingInput actualInput = CraftingInput.ofPositioned(3, 3, actualStacks).input();
        if (actualInput.isEmpty() || !recipe.matches(actualInput, serverLevel)) {
            return null;
        }
        ItemStack assembled = recipe.assemble(actualInput);
        if (assembled.isEmpty()) {
            return null;
        }
        return new PreparedCraftCycle(chosenSlots, actualInput, assembled);
    }

    private void executePreparedCraftCycle(CraftingRecipe recipe, PreparedCraftCycle prepared) {
        net.minecraft.core.NonNullList<ItemStack> remainingItems = recipe.getRemainingItems(prepared.actualInput());

        for (int p = 0; p < PATTERN_SLOTS; p++) {
            int bufSlot = prepared.chosenInputSlots()[p];
            if (bufSlot >= 0) {
                ItemResource cur = inputBuffer.getResource(bufSlot);
                int amt = inputBuffer.getAmountAsInt(bufSlot);
                if (!cur.isEmpty() && amt > 0) {
                    int next = amt - 1;
                    inputBuffer.set(bufSlot, next > 0 ? cur : ItemResource.EMPTY, next);
                }
            }
        }

        // Phase 0.1: Return damaged tools / empty buckets back into inputBuffer rather than consuming or clogging outputBuffer!
        for (ItemStack rem : remainingItems) {
            if (!rem.isEmpty()) {
                ItemStack leftover = insertIntoBuffer(inputBuffer, INPUT_SLOTS, rem.copy());
                if (!leftover.isEmpty()) {
                    leftover = insertIntoBuffer(outputBuffer, OUTPUT_SLOTS, leftover);
                    if (!leftover.isEmpty() && level != null && !level.isClientSide()) {
                        net.minecraft.world.Containers.dropItemStack(
                                level,
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5,
                                worldPosition.getZ() + 0.5,
                                leftover
                        );
                    }
                }
            }
        }

        insertOutput(prepared.assembledOutput());
    }

    private static ItemStack insertIntoBuffer(ItemStacksResourceHandler buffer, int slotCount, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemResource res = ItemResource.of(stack);
        int remaining = stack.getCount();
        int maxStack = stack.getMaxStackSize();
        // First merge into matching stacks, then fill empty slots
        for (int i = 0; i < slotCount && remaining > 0; i++) {
            ItemResource cur = buffer.getResource(i);
            int amt = buffer.getAmountAsInt(i);
            if (!cur.isEmpty() && cur.equals(res) && amt < maxStack) {
                int add = Math.min(maxStack - amt, remaining);
                buffer.set(i, res, amt + add);
                remaining -= add;
            }
        }
        for (int i = 0; i < slotCount && remaining > 0; i++) {
            ItemResource cur = buffer.getResource(i);
            if (cur.isEmpty()) {
                int put = Math.min(maxStack, remaining);
                buffer.set(i, res, put);
                remaining -= put;
            }
        }
        if (remaining <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        copy.setCount(remaining);
        return copy;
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

    private void insertOutput(ItemStack stack) {
        insertIntoBuffer(outputBuffer, OUTPUT_SLOTS, stack);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Pattern slots are virtual ghost templates and must never drop real items on removal!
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
        return new AutocrafterMenu(menuTypeSupplier.get(), containerId, playerInventory, patternSlots, inputBuffer, outputBuffer, containerData, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        patternSlots.serialize(output.child("Pattern"));
        inputBuffer.serialize(output.child("InputBuffer"));
        outputBuffer.serialize(output.child("OutputBuffer"));
        output.putDouble("ProgressTicks", progressTicks);
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putInt("StoredEnergyFe", storedEnergyFe);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Pattern").ifPresent(patternSlots::deserialize);
        input.child("InputBuffer").ifPresent(inputBuffer::deserialize);
        input.child("OutputBuffer").ifPresent(outputBuffer::deserialize);
        this.progressTicks = input.getDoubleOr("ProgressTicks", 0.0);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.storedEnergyFe = Math.clamp(input.getIntOr("StoredEnergyFe", 0), 0, MAX_INTERNAL_BUFFER_FE);
    }
}
