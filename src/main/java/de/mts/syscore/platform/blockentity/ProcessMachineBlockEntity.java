package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineControlEndpoint;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.ProcessModifier;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.audio.MachineAudioHook;
import de.mts.syscore.platform.block.ProcessMachineBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.ProcessMachineMenu;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.recipe.SysCoreMachineRecipe;
import de.mts.syscore.platform.registry.ModRecipes;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Data-driven multi-IO BlockEntity powering all 6 Tier-1 {@link ProcessMachineType}s:
 * <ul>
 *     <li>2 Item Input slots + 4 Item Output slots (supporting 4-product mineral refining trees without overflow)</li>
 *     <li>2 Fluid/Gas Input tanks (8,000 mB each) + 4 Fluid/Gas Output tanks (8,000 mB each)</li>
 *     <li>Full {@link PowerNode}, {@link DataDeviceNode}, {@link MachineControlEndpoint}, and {@link FluidNode} capabilities</li>
 *     <li>Special {@code breeder_reactor} mode on {@link ProcessMachineType#NUCLEAR_CELL} generating 400V 3-phase power</li>
 * </ul>
 */
public class ProcessMachineBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, MachineControlEndpoint, SysCoreCapabilities.PowerNetworkListener {

    public static final int INPUT_ITEM_SLOTS = 2;
    public static final int OUTPUT_ITEM_SLOTS = 4;
    public static final int TOTAL_ITEM_SLOTS = INPUT_ITEM_SLOTS + OUTPUT_ITEM_SLOTS; // 0..1 in, 2..5 out

    public static final int INPUT_FLUID_TANKS = 2;
    public static final int OUTPUT_FLUID_TANKS = 4;
    public static final int TOTAL_FLUID_TANKS = INPUT_FLUID_TANKS + OUTPUT_FLUID_TANKS;
    public static final int TANK_CAPACITY_MB = 8_000;

    public static final int NUCLEAR_MAX_BUFFER_FE = 80_000;
    public static final int NUCLEAR_FE_PER_TICK = 96;
    public static final int MAX_INTERNAL_BUFFER_FE = 32_000;
    public static final int MAX_CAPACITOR_CHARGE_PER_TICK_FE = 400;

    private static final PowerSpec PROCESS_POWER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

    private final ProcessMachineType machineType;
    private final @Nullable Supplier<? extends MenuType<ProcessMachineMenu>> menuTypeSupplier;

    private final ItemStacksResourceHandler itemInventory = new ItemStacksResourceHandler(TOTAL_ITEM_SLOTS);
    private final FluidStacksResourceHandler inputFluids = new FluidStacksResourceHandler(INPUT_FLUID_TANKS, TANK_CAPACITY_MB);
    private final FluidStacksResourceHandler outputFluids = new FluidStacksResourceHandler(OUTPUT_FLUID_TANKS, TANK_CAPACITY_MB);

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double speedMultiplier = 1.0;
    private double efficiencyFactor = 1.0;
    private ProcessModifier processModifier = ProcessModifier.IDENTITY;
    private @Nullable String assignedRecipeId = null;

    private double progressTicks = 0.0;
    private int targetTicks = 0;
    private @Nullable String activeRecipeKey = null;
    private boolean breederGeneratingMode = false;
    private int nuclearStoredFe = 0;
    private int storedEnergyFe = 0;
    private int vlanId = 1;

    private final ResourceHandler<ItemResource> automationItemHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return TOTAL_ITEM_SLOTS;
        }

        @Override
        public ItemResource getResource(int index) {
            return itemInventory.getResource(index);
        }

        @Override
        public long getAmountAsLong(int index) {
            return itemInventory.getAmountAsLong(index);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return itemInventory.getCapacityAsLong(index, resource);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index < INPUT_ITEM_SLOTS && itemInventory.isValid(index, resource);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index < INPUT_ITEM_SLOTS ? itemInventory.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index >= INPUT_ITEM_SLOTS ? itemInventory.extract(index, resource, amount, transaction) : 0;
        }
    };

    private final ResourceHandler<FluidResource> automationFluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return TOTAL_FLUID_TANKS;
        }

        @Override
        public FluidResource getResource(int index) {
            return index < INPUT_FLUID_TANKS
                    ? inputFluids.getResource(index)
                    : outputFluids.getResource(index - INPUT_FLUID_TANKS);
        }

        @Override
        public long getAmountAsLong(int index) {
            return index < INPUT_FLUID_TANKS
                    ? inputFluids.getAmountAsLong(index)
                    : outputFluids.getAmountAsLong(index - INPUT_FLUID_TANKS);
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return TANK_CAPACITY_MB;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return index < INPUT_FLUID_TANKS;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index >= INPUT_FLUID_TANKS || resource.isEmpty() || amount <= 0) {
                return 0;
            }
            // Prevent mixing two identical fluid stacks across input tank 0 and 1 if the other tank already holds that fluid
            for (int i = 0; i < INPUT_FLUID_TANKS; i++) {
                if (i != index && inputFluids.getResource(i).equals(resource) && inputFluids.getAmountAsInt(i) > 0) {
                    return 0;
                }
            }
            return inputFluids.insert(index, resource, amount, transaction);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index < INPUT_FLUID_TANKS) {
                return 0;
            }
            return outputFluids.extract(index - INPUT_FLUID_TANKS, resource, amount, transaction);
        }
    };

    private final DataDeviceNode dataEndpointView = new DataDeviceNode() {
        @Override
        public String getNodeId() {
            return ProcessMachineBlockEntity.this.getNodeId();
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
            return 30.0;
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
            return Optional.of(ProcessMachineBlockEntity.this);
        }

        @Override
        public Optional<ControlEndpoint> asControl() {
            return Optional.of(ProcessMachineBlockEntity.this);
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(progressTicks);
                case 1 -> targetTicks;
                case 2 -> machineState.ordinal();
                case 3 -> lockoutReason.ordinal();
                case 4 -> (int) Math.round(breederGeneratingMode && nuclearStoredFe > 0
                        ? SysCoreConstants.NOMINAL_VOLTAGE_V
                        : lastVoltageV);
                case 5 -> (int) Math.round(lastCurrentA * 10.0);
                case 6 -> (int) Math.round(lastFrequencyHz * 10.0);
                case 19 -> breederGeneratingMode ? nuclearStoredFe : storedEnergyFe;
                case 20 -> breederGeneratingMode ? NUCLEAR_MAX_BUFFER_FE : MAX_INTERNAL_BUFFER_FE;
                default -> {
                    int rel = index - 7;
                    int tankIdx = rel / 2;
                    boolean isAmt = (rel % 2) == 1;
                    if (tankIdx >= 0 && tankIdx < TOTAL_FLUID_TANKS) {
                        FluidResource res = tankIdx < INPUT_FLUID_TANKS
                                ? inputFluids.getResource(tankIdx)
                                : outputFluids.getResource(tankIdx - INPUT_FLUID_TANKS);
                        int amt = tankIdx < INPUT_FLUID_TANKS
                                ? inputFluids.getAmountAsInt(tankIdx)
                                : outputFluids.getAmountAsInt(tankIdx - INPUT_FLUID_TANKS);
                        if (isAmt) {
                            yield res.isEmpty() ? 0 : amt;
                        } else {
                            yield res.isEmpty() ? BuiltInRegistries.FLUID.getId(Fluids.EMPTY) : BuiltInRegistries.FLUID.getId(res.getFluid());
                        }
                    }
                    yield 0;
                }
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return ProcessMachineMenu.DATA_COUNT;
        }
    };

    public ProcessMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof ProcessMachineBlock b ? b.getMachineType() : ProcessMachineType.ARC_SMELTER,
                blockState.getBlock() instanceof ProcessMachineBlock b ? b::getMenuType : null
        );
    }

    public ProcessMachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            ProcessMachineType machineType,
            @Nullable Supplier<? extends MenuType<ProcessMachineMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.machineType = Objects.requireNonNull(machineType, "machineType");
        this.menuTypeSupplier = menuTypeSupplier;
    }

    public ProcessMachineType getMachineType() {
        return machineType;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return automationItemHandler;
    }

    public ItemStacksResourceHandler getInternalItemInventory() {
        return itemInventory;
    }

    public ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        return automationFluidHandler;
    }

    public FluidStacksResourceHandler getInputFluids() {
        return inputFluids;
    }

    public FluidStacksResourceHandler getOutputFluids() {
        return outputFluids;
    }

    public DataDeviceNode getDataNode() {
        return dataEndpointView;
    }

    public FluidNode getFluidNode(@Nullable Direction side) {
        // DOWN, SOUTH, and EAST act as fluid/gas output ports when output tanks hold product; UP, NORTH, WEST act as input ports
        boolean preferOutput = (side == Direction.DOWN || side == Direction.SOUTH || side == Direction.EAST) && hasAnyOutputFluid();
        FluidNode.FluidRole role = preferOutput ? FluidNode.FluidRole.SOURCE : FluidNode.FluidRole.SINK;
        return new FluidNode() {
            @Override
            public String getNodeId() {
                return ProcessMachineBlockEntity.this.getNodeId() + "_fluid_" + (side != null ? side.getName() : "core");
            }

            @Override
            public FluidRole getRole() {
                return role;
            }

            @Override
            public String getFluidId() {
                if (role == FluidRole.SOURCE) {
                    for (int i = 0; i < OUTPUT_FLUID_TANKS; i++) {
                        FluidResource r = outputFluids.getResource(i);
                        if (!r.isEmpty() && outputFluids.getAmountAsInt(i) > 0) {
                            return BuiltInRegistries.FLUID.getKey(r.getFluid()).toString();
                        }
                    }
                }
                return "";
            }

            @Override
            public int getAvailableOrDemandMbPerTick() {
                if (role == FluidRole.SOURCE) {
                    for (int i = 0; i < OUTPUT_FLUID_TANKS; i++) {
                        if (!outputFluids.getResource(i).isEmpty() && outputFluids.getAmountAsInt(i) > 0) {
                            return outputFluids.getAmountAsInt(i);
                        }
                    }
                    return 0;
                }
                return TANK_CAPACITY_MB;
            }

            @Override
            public double getPressureBar() {
                return 2.0;
            }

            @Override
            public double getTemperatureK() {
                return 300.0;
            }

            @Override
            public Set<String> getChemicalFlags() {
                return Set.of();
            }

            @Override
            public FluidPipeSpec getPipeSpec() {
                return CableConduitBlockEntity.CORE_FLUID_PIPE_SPEC;
            }
        };
    }

    private boolean hasAnyOutputFluid() {
        for (int i = 0; i < OUTPUT_FLUID_TANKS; i++) {
            if (!outputFluids.getResource(i).isEmpty() && outputFluids.getAmountAsInt(i) > 0) {
                return true;
            }
        }
        return false;
    }

    public boolean tryInteractWithFluidContainer(Player player, InteractionHand hand, ItemStack stack) {
        // First try draining outputFluids into an empty container (Bucket, Gas Canister, Empty Ampoule),
        // then try filling inputFluids from a filled container (or draining inputFluids if outputs had nothing matching)
        if (BasicFluidTankBlockEntity.transferWithFluidHandler(automationFluidHandler, player, hand, stack)) {
            setChanged();
            return true;
        }
        if (BasicFluidTankBlockEntity.transferWithFluidHandler(outputFluids, player, hand, stack)) {
            setChanged();
            return true;
        }
        if (BasicFluidTankBlockEntity.transferWithFluidHandler(inputFluids, player, hand, stack)) {
            setChanged();
            return true;
        }
        return false;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        MachineState prev = this.machineState;
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz();
        this.speedMultiplier = result.speedMultiplier() > 0.0 ? result.speedMultiplier() : 1.0;
        this.efficiencyFactor = result.efficiencyFactor() > 0.0 ? result.efficiencyFactor() : 1.0;

        LockoutReason nodeLock = result.nodeLockouts().getOrDefault(getNodeId(), LockoutReason.NONE);
        LockoutReason fault = nodeLock != LockoutReason.NONE ? nodeLock : result.lockoutReason();
        if (fault != LockoutReason.NONE) {
            this.lockoutReason = fault;
            this.machineState = fault == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
        } else if (this.lockoutReason == LockoutReason.NONE && !breederGeneratingMode && lastVoltageV < 360.0) {
            this.machineState = MachineState.IDLE;
        }

        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);

        if (level != null && !level.isClientSide() && prev != this.machineState) {
            MachineAudioHook.onStateTransition(level, worldPosition, prev, this.machineState, result.busFrequencyHz());
            if (level instanceof ServerLevel serverLevel
                    && (this.machineState == MachineState.LOCKOUT || this.machineState == MachineState.TRIPPED)) {
                VfxDispatcher.dispatch(serverLevel, worldPosition,
                        this.lockoutReason == LockoutReason.OVERCURRENT ? VfxEventType.ELECTRICAL_ARC : VfxEventType.OVERLOAD_SMOKE,
                        1.0f);
            }
        }
        setChanged();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!enabled || lockoutReason != LockoutReason.NONE) {
            setRunningState(false, serverLevel);
            return;
        }

        // Charge internal smoothing capacitor whenever connected to a valid 230V AC line
        boolean linePowered = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V;
        if (linePowered && !breederGeneratingMode && storedEnergyFe < MAX_INTERNAL_BUFFER_FE) {
            int want = Math.min(MAX_CAPACITOR_CHARGE_PER_TICK_FE, MAX_INTERNAL_BUFFER_FE - storedEnergyFe);
            int charged = WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, want);
            if (charged > 0) {
                storedEnergyFe += charged;
                setChanged();
            }
        }

        Map<String, Integer> itemIn = collectItemInputs();
        Map<String, Integer> fluidIn = collectFluidInputs();
        Optional<RecipeHolder<SysCoreMachineRecipe>> matchOpt = findBestMatchingRecipe(serverLevel, itemIn, fluidIn);

        if (matchOpt.isEmpty()) {
            progressTicks = 0.0;
            targetTicks = 0;
            activeRecipeKey = null;
            boolean wasGen = breederGeneratingMode;
            if (nuclearStoredFe <= 0) {
                breederGeneratingMode = false;
            }
            setRunningState(false, serverLevel);
            if (wasGen != breederGeneratingMode) {
                WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
            }
            return;
        }

        RecipeHolder<SysCoreMachineRecipe> holder = matchOpt.get();
        SysCoreMachineRecipe recipe = holder.value();
        boolean isBreeder = machineType == ProcessMachineType.NUCLEAR_CELL && "breeder_reactor".equals(recipe.machine());

        if (!canFitItemOutputs(recipe.itemOutputs()) || !canFitFluidOutputs(recipe.fluidOutputs())) {
            setRunningState(false, serverLevel);
            return;
        }

        double effectiveCycleRate = 1.0;
        if (isBreeder) {
            boolean wasSourceReady = hasAvailableSourceEnergy();
            breederGeneratingMode = true;
            nuclearStoredFe = Math.min(NUCLEAR_MAX_BUFFER_FE, nuclearStoredFe + NUCLEAR_FE_PER_TICK);
            if (!wasSourceReady && hasAvailableSourceEnergy()) {
                WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
            }
        } else {
            if (breederGeneratingMode && nuclearStoredFe <= 0) {
                breederGeneratingMode = false;
                WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
            }
            double gridSpeed = linePowered && speedMultiplier > 0.0 ? speedMultiplier : 1.0;
            double gridEff = linePowered && efficiencyFactor > 0.0 ? efficiencyFactor : 1.0;
            effectiveCycleRate = Math.max(0.1, gridSpeed * processModifier.speedMultiplier());
            int fePerTick = Math.max(1, (int) Math.round((Math.max(100, recipe.energyFe()) / (double) Math.max(1, recipe.ticks()))
                    * processModifier.energyMultiplier() * effectiveCycleRate / Math.max(0.1, gridEff)));

            if (storedEnergyFe < fePerTick && linePowered) {
                int topUp = WorldNetworkBridge.drainNetworkEnergyUpToFe(
                        serverLevel,
                        worldPosition,
                        Math.min(MAX_INTERNAL_BUFFER_FE - storedEnergyFe, Math.max(fePerTick, MAX_CAPACITOR_CHARGE_PER_TICK_FE))
                );
                storedEnergyFe += topUp;
            }
            if (storedEnergyFe < fePerTick) {
                setRunningState(false, serverLevel);
                return;
            }
            storedEnergyFe -= fePerTick;
            setChanged();
        }

        String key = holder.id().identifier().toString();
        if (!key.equals(activeRecipeKey)) {
            activeRecipeKey = key;
            progressTicks = 0.0;
            targetTicks = Math.max(1, recipe.ticks());
        }
        setRunningState(true, serverLevel);

        progressTicks += effectiveCycleRate;
        if (progressTicks >= targetTicks) {
            consumeItemInputs(recipe.itemInputs());
            consumeFluidInputs(recipe.fluidInputs());
            insertItemOutputs(recipe.itemOutputs());
            insertFluidOutputs(recipe.fluidOutputs());
            progressTicks = 0.0;
            setChanged();
        }
    }

    private void setRunningState(boolean running, ServerLevel serverLevel) {
        MachineState next = lockoutReason != LockoutReason.NONE
                ? MachineState.LOCKOUT
                : (running ? MachineState.RUNNING : MachineState.IDLE);
        if (this.machineState != next) {
            this.machineState = next;
            updateBlockStateFlags(next == MachineState.RUNNING, lockoutReason != LockoutReason.NONE);
            setChanged();
        }
    }

    private Optional<RecipeHolder<SysCoreMachineRecipe>> findBestMatchingRecipe(
            ServerLevel serverLevel,
            Map<String, Integer> itemIn,
            Map<String, Integer> fluidIn
    ) {
        Collection<RecipeHolder<SysCoreMachineRecipe>> all =
                serverLevel.recipeAccess().recipeMap().byType(ModRecipes.MACHINE_PROCESSING_TYPE.get());

        RecipeHolder<SysCoreMachineRecipe> best = null;
        int bestSpecificity = -1;

        for (RecipeHolder<SysCoreMachineRecipe> holder : all) {
            SysCoreMachineRecipe r = holder.value();
            if (!machineType.acceptsRecipeMachine(r.machine())) {
                continue;
            }
            if (assignedRecipeId != null && !assignedRecipeId.isBlank()
                    && !holder.id().identifier().toString().equals(assignedRecipeId)) {
                continue;
            }
            if (!satisfiesEntries(r.itemInputs(), itemIn) || !satisfiesEntries(r.fluidInputs(), fluidIn)) {
                continue;
            }
            int specificity = (r.itemInputs().size() + r.fluidInputs().size()) * 1000
                    + r.itemInputs().stream().mapToInt(SysCoreMachineRecipe.CountedEntry::amount).sum();
            if (specificity > bestSpecificity) {
                bestSpecificity = specificity;
                best = holder;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean satisfiesEntries(List<SysCoreMachineRecipe.CountedEntry> reqs, Map<String, Integer> available) {
        for (SysCoreMachineRecipe.CountedEntry req : reqs) {
            if (available.getOrDefault(req.id(), 0) < req.amount()) {
                return false;
            }
        }
        return true;
    }

    private Map<String, Integer> collectItemInputs() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < INPUT_ITEM_SLOTS; i++) {
            ItemResource res = itemInventory.getResource(i);
            int amt = itemInventory.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                map.merge(BuiltInRegistries.ITEM.getKey(res.getItem()).toString(), amt, Integer::sum);
            }
        }
        return map;
    }

    private Map<String, Integer> collectFluidInputs() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < INPUT_FLUID_TANKS; i++) {
            FluidResource res = inputFluids.getResource(i);
            int amt = inputFluids.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                map.merge(BuiltInRegistries.FLUID.getKey(res.getFluid()).toString(), amt, Integer::sum);
            }
        }
        return map;
    }

    private boolean canFitItemOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        Item[] simItem = new Item[OUTPUT_ITEM_SLOTS];
        int[] simCount = new int[OUTPUT_ITEM_SLOTS];
        for (int s = 0; s < OUTPUT_ITEM_SLOTS; s++) {
            ItemResource r = itemInventory.getResource(INPUT_ITEM_SLOTS + s);
            simItem[s] = r.isEmpty() ? Items.AIR : r.getItem();
            simCount[s] = r.isEmpty() ? 0 : itemInventory.getAmountAsInt(INPUT_ITEM_SLOTS + s);
        }
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) return false;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) return false;
            int maxStack = new ItemStack(item).getMaxStackSize();
            int rem = entry.amount();
            for (int s = 0; s < OUTPUT_ITEM_SLOTS && rem > 0; s++) {
                if (simItem[s] == Items.AIR) {
                    int put = Math.min(maxStack, rem);
                    simItem[s] = item;
                    simCount[s] = put;
                    rem -= put;
                } else if (simItem[s] == item && simCount[s] < maxStack) {
                    int add = Math.min(maxStack - simCount[s], rem);
                    simCount[s] += add;
                    rem -= add;
                }
            }
            if (rem > 0) return false;
        }
        return true;
    }

    private boolean canFitFluidOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        Fluid[] simFluid = new Fluid[OUTPUT_FLUID_TANKS];
        int[] simAmt = new int[OUTPUT_FLUID_TANKS];
        for (int t = 0; t < OUTPUT_FLUID_TANKS; t++) {
            FluidResource r = outputFluids.getResource(t);
            simFluid[t] = r.isEmpty() ? Fluids.EMPTY : r.getFluid();
            simAmt[t] = r.isEmpty() ? 0 : outputFluids.getAmountAsInt(t);
        }
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) return false;
            Fluid fluid = BuiltInRegistries.FLUID.getValue(id);
            if (fluid == Fluids.EMPTY) return false;
            int rem = entry.amount();
            // First stack into matching existing tank, then empty tank
            for (int t = 0; t < OUTPUT_FLUID_TANKS && rem > 0; t++) {
                if (simFluid[t] == fluid && simAmt[t] < TANK_CAPACITY_MB) {
                    int add = Math.min(TANK_CAPACITY_MB - simAmt[t], rem);
                    simAmt[t] += add;
                    rem -= add;
                }
            }
            for (int t = 0; t < OUTPUT_FLUID_TANKS && rem > 0; t++) {
                if (simFluid[t] == Fluids.EMPTY) {
                    int put = Math.min(TANK_CAPACITY_MB, rem);
                    simFluid[t] = fluid;
                    simAmt[t] = put;
                    rem -= put;
                }
            }
            if (rem > 0) return false;
        }
        return true;
    }

    private void consumeItemInputs(List<SysCoreMachineRecipe.CountedEntry> inputs) {
        for (SysCoreMachineRecipe.CountedEntry req : inputs) {
            int rem = req.amount();
            for (int i = 0; i < INPUT_ITEM_SLOTS && rem > 0; i++) {
                ItemResource res = itemInventory.getResource(i);
                int amt = itemInventory.getAmountAsInt(i);
                if (!res.isEmpty() && amt > 0 && BuiltInRegistries.ITEM.getKey(res.getItem()).toString().equals(req.id())) {
                    int take = Math.min(amt, rem);
                    int next = amt - take;
                    itemInventory.set(i, next > 0 ? res : ItemResource.EMPTY, next);
                    rem -= take;
                }
            }
        }
    }

    private void consumeFluidInputs(List<SysCoreMachineRecipe.CountedEntry> inputs) {
        for (SysCoreMachineRecipe.CountedEntry req : inputs) {
            int rem = req.amount();
            for (int i = 0; i < INPUT_FLUID_TANKS && rem > 0; i++) {
                FluidResource res = inputFluids.getResource(i);
                int amt = inputFluids.getAmountAsInt(i);
                if (!res.isEmpty() && amt > 0 && BuiltInRegistries.FLUID.getKey(res.getFluid()).toString().equals(req.id())) {
                    int take = Math.min(amt, rem);
                    int next = amt - take;
                    inputFluids.set(i, next > 0 ? res : FluidResource.EMPTY, next);
                    rem -= take;
                }
            }
        }
    }

    private void insertItemOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) continue;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) continue;
            ItemResource outRes = ItemResource.of(item);
            int maxStack = new ItemStack(item).getMaxStackSize();
            int rem = entry.amount();
            for (int s = 0; s < OUTPUT_ITEM_SLOTS && rem > 0; s++) {
                int slot = INPUT_ITEM_SLOTS + s;
                ItemResource cur = itemInventory.getResource(slot);
                int cnt = itemInventory.getAmountAsInt(slot);
                if (!cur.isEmpty() && cur.getItem() == item && cnt < maxStack) {
                    int add = Math.min(maxStack - cnt, rem);
                    itemInventory.set(slot, outRes, cnt + add);
                    rem -= add;
                }
            }
            for (int s = 0; s < OUTPUT_ITEM_SLOTS && rem > 0; s++) {
                int slot = INPUT_ITEM_SLOTS + s;
                if (itemInventory.getResource(slot).isEmpty()) {
                    int put = Math.min(maxStack, rem);
                    itemInventory.set(slot, outRes, put);
                    rem -= put;
                }
            }
        }
    }

    private void insertFluidOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) continue;
            Fluid fluid = BuiltInRegistries.FLUID.getValue(id);
            if (fluid == Fluids.EMPTY) continue;
            FluidResource outRes = FluidResource.of(fluid);
            int rem = entry.amount();
            for (int t = 0; t < OUTPUT_FLUID_TANKS && rem > 0; t++) {
                FluidResource cur = outputFluids.getResource(t);
                int amt = outputFluids.getAmountAsInt(t);
                if (!cur.isEmpty() && cur.getFluid() == fluid && amt < TANK_CAPACITY_MB) {
                    int add = Math.min(TANK_CAPACITY_MB - amt, rem);
                    outputFluids.set(t, outRes, amt + add);
                    rem -= add;
                }
            }
            for (int t = 0; t < OUTPUT_FLUID_TANKS && rem > 0; t++) {
                if (outputFluids.getResource(t).isEmpty()) {
                    int put = Math.min(TANK_CAPACITY_MB, rem);
                    outputFluids.set(t, outRes, put);
                    rem -= put;
                }
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        dropResourceHandlerContents(pos, itemInventory);
        super.preRemoveSideEffects(pos, state);
    }

    // PowerNode & PowerNetworkListener (Consumer normally; 400V Source when Nuclear Cell runs breeder_reactor)

    @Override
    public String getNodeId() {
        return machineType.getId() + "_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return (machineType == ProcessMachineType.NUCLEAR_CELL && breederGeneratingMode)
                ? PowerRole.SOURCE
                : PowerRole.CONSUMER;
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return machineType == ProcessMachineType.NUCLEAR_CELL && breederGeneratingMode && nuclearStoredFe > 0 && enabled;
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        if (!hasAvailableSourceEnergy() || feEquivalentRequested <= 0) {
            return 0;
        }
        int taken = Math.min(nuclearStoredFe, feEquivalentRequested);
        nuclearStoredFe -= taken;
        setChanged();
        return taken;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return PROCESS_POWER_SPEC;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return FrequencyProfile.STANDARD_50HZ;
    }

    @Override
    public double getActivePowerWatts() {
        if (!enabled || getRole() == PowerRole.SOURCE) {
            return 0.0;
        }
        return machineType.getBasePowerWatts();
    }

    @Override
    public double getActualFrequencyHz() {
        return getRole() == PowerRole.SOURCE ? SysCoreConstants.NOMINAL_FREQUENCY_HZ : lastFrequencyHz;
    }

    // MachineControlEndpoint contract

    @Override
    public Map<String, Double> getMetrics() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("progressRatio", targetTicks > 0 ? Math.min(1.0, progressTicks / targetTicks) : 0.0);
        m.put("powerWatts", getActivePowerWatts());
        m.put("frequencyHz", lastFrequencyHz);
        m.put("voltageV", lastVoltageV);
        return Collections.unmodifiableMap(m);
    }

    @Override
    public boolean resetLockout() {
        return resetBlockLockout();
    }

    @Override
    public Optional<String> getAssignedRecipeId() {
        return Optional.ofNullable(assignedRecipeId);
    }

    @Override
    public boolean assignRecipe(String recipeId) {
        this.assignedRecipeId = recipeId;
        this.progressTicks = 0.0;
        this.activeRecipeKey = null;
        setChanged();
        return true;
    }

    @Override
    public void setProcessModifier(ProcessModifier modifier) {
        this.processModifier = Objects.requireNonNull(modifier, "modifier");
    }

    @Override
    public ProcessModifier getProcessModifier() {
        return processModifier;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore." + machineType.getId());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new ProcessMachineMenu(menuTypeSupplier.get(), containerId, playerInventory, itemInventory, containerData, machineType);
    }

    public int getStoredEnergyFe() {
        return storedEnergyFe;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        itemInventory.serialize(output.child("ItemInventory"));
        inputFluids.serialize(output.child("InputFluids"));
        outputFluids.serialize(output.child("OutputFluids"));
        output.putDouble("ProgressTicks", progressTicks);
        output.putInt("TargetTicks", targetTicks);
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putDouble("LastCurrentA", lastCurrentA);
        output.putBoolean("BreederMode", breederGeneratingMode);
        output.putInt("NuclearStoredFe", nuclearStoredFe);
        output.putInt("StoredEnergyFe", storedEnergyFe);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("ItemInventory").ifPresent(itemInventory::deserialize);
        input.child("InputFluids").ifPresent(inputFluids::deserialize);
        input.child("OutputFluids").ifPresent(outputFluids::deserialize);
        this.progressTicks = input.getDoubleOr("ProgressTicks", 0.0);
        this.targetTicks = input.getIntOr("TargetTicks", 0);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.lastCurrentA = input.getDoubleOr("LastCurrentA", 0.0);
        this.breederGeneratingMode = input.getBooleanOr("BreederMode", false);
        this.nuclearStoredFe = input.getIntOr("NuclearStoredFe", 0);
        this.storedEnergyFe = Math.clamp(input.getIntOr("StoredEnergyFe", 0), 0, MAX_INTERNAL_BUFFER_FE);
    }
}
