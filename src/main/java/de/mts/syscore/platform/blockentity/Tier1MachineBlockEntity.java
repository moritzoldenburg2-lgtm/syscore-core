package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.machine.Tier1MachineLogic;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeRegistry;
import de.mts.syscore.platform.audio.MachineAudioHook;
import de.mts.syscore.platform.block.Tier1MachineBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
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
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * BlockEntity adapter wrapping {@link Tier1MachineLogic}, exposing an {@link ItemStacksResourceHandler}
 * (up to 6 input slots + 2 output slots), dual 8,000 mB fluid input tanks for {@link Tier1MachineType#ASSEMBLER},
 * {@link PowerNode}, {@link DataDeviceNode}, and {@link FluidNode} capabilities, full execution of both
 * {@link SysCoreMachineRecipe} mechanical chains and {@link BlueprintRecipe}s, and safe inventory drops on break.
 */
public class Tier1MachineBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int MAX_INPUT_SLOTS = 6;
    public static final int OUTPUT_SLOT_START = MAX_INPUT_SLOTS;
    public static final int OUTPUT_SLOT_COUNT = 2;
    public static final int SLOT_COUNT = MAX_INPUT_SLOTS + OUTPUT_SLOT_COUNT; // 0..5 input, 6..7 output
    public static final int INPUT_FLUID_TANKS = 2;
    public static final int TANK_CAPACITY_MB = 8_000;
    public static final int MAX_INTERNAL_BUFFER_FE = 16_000;
    private static final int MAX_CHARGE_RATE_FE_PER_TICK = 320;

    private static final PowerSpec TIER1_POWER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

    private final Tier1MachineType machineType;
    private final Tier1MachineLogic logic;
    private final @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier;
    private final ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(SLOT_COUNT);
    private final FluidStacksResourceHandler inputFluids = new FluidStacksResourceHandler(INPUT_FLUID_TANKS, TANK_CAPACITY_MB);

    private final ResourceHandler<ItemResource> automationHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return SLOT_COUNT;
        }

        @Override
        public ItemResource getResource(int index) {
            return inventory.getResource(index);
        }

        @Override
        public long getAmountAsLong(int index) {
            return inventory.getAmountAsLong(index);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return index < machineType.getInputSlotCount() || index >= OUTPUT_SLOT_START
                    ? inventory.getCapacityAsLong(index, resource)
                    : 0L;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index < machineType.getInputSlotCount() && inventory.isValid(index, resource);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index < machineType.getInputSlotCount() ? inventory.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index >= OUTPUT_SLOT_START ? inventory.extract(index, resource, amount, transaction) : 0;
        }
    };

    private final ResourceHandler<FluidResource> automationFluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return INPUT_FLUID_TANKS;
        }

        @Override
        public FluidResource getResource(int index) {
            return inputFluids.getResource(index);
        }

        @Override
        public long getAmountAsLong(int index) {
            return inputFluids.getAmountAsLong(index);
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return TANK_CAPACITY_MB;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return supportsFluidInputs() && index < INPUT_FLUID_TANKS && isFluidAcceptedAsInput(resource);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!supportsFluidInputs() || index >= INPUT_FLUID_TANKS || resource.isEmpty() || amount <= 0 || !isFluidAcceptedAsInput(resource)) {
                return 0;
            }
            for (int i = 0; i < INPUT_FLUID_TANKS; i++) {
                if (i != index && inputFluids.getResource(i).equals(resource) && inputFluids.getAmountAsInt(i) > 0) {
                    return 0;
                }
            }
            return inputFluids.insert(index, resource, amount, transaction);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private int storedEnergyFe = 0;
    private double datagenProgressTicks = 0.0;
    private int datagenTargetTicks = 0;
    private @Nullable String activeDatagenRecipeKey = null;
    private int vlanId = 1;

    private final DataDeviceNode dataEndpointView = new DataDeviceNode() {
        @Override
        public String getNodeId() {
            return logic.getNodeId();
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
            return 20.0;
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
            return Optional.of(logic);
        }

        @Override
        public Optional<ControlEndpoint> asControl() {
            return Optional.of(logic);
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            int prog = datagenTargetTicks > 0 ? (int) Math.round(datagenProgressTicks) : (int) Math.round(logic.getProgressTicks());
            int targ = datagenTargetTicks > 0 ? datagenTargetTicks : logic.getTargetTicks();
            return switch (index) {
                case 0 -> prog;
                case 1 -> targ;
                case 2 -> machineState.ordinal();
                case 3 -> lockoutReason.ordinal();
                case 4 -> (int) Math.round(lastVoltageV);
                case 5 -> (int) Math.round(lastCurrentA * 10.0);
                case 6 -> (int) Math.round(logic.getLastFrequencyHz() * 10.0);
                case 7 -> machineType.ordinal();
                case 8 -> storedEnergyFe;
                case 9 -> tankRawFluidId(0);
                case 10 -> inputFluids.getAmountAsInt(0);
                case 11 -> tankRawFluidId(1);
                case 12 -> inputFluids.getAmountAsInt(1);
                default -> 0;
            };
        }

        private int tankRawFluidId(int tank) {
            FluidResource r = inputFluids.getResource(tank);
            return (r.isEmpty() || inputFluids.getAmountAsInt(tank) <= 0)
                    ? 0
                    : BuiltInRegistries.FLUID.getId(r.getFluid());
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative telemetry
        }

        @Override
        public int getCount() {
            return Tier1MachineMenu.DATA_COUNT;
        }
    };

    public Tier1MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb.getMachineType() : Tier1MachineType.CRUSHER,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb::getMenuType : null
        );
    }

    public Tier1MachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            Tier1MachineType machineType,
            @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.machineType = machineType;
        this.menuTypeSupplier = menuTypeSupplier;
        this.logic = new Tier1MachineLogic(
                machineType.getId() + "_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ(),
                machineType
        );
    }

    public Tier1MachineType getMachineType() {
        return machineType;
    }

    public boolean supportsFluidInputs() {
        return machineType == Tier1MachineType.ASSEMBLER;
    }

    public Tier1MachineLogic getLogic() {
        return logic;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return automationHandler;
    }

    public ItemStacksResourceHandler getInternalInventory() {
        return inventory;
    }

    public @Nullable ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        return supportsFluidInputs() ? automationFluidHandler : null;
    }

    public FluidStacksResourceHandler getInputFluids() {
        return inputFluids;
    }

    public @Nullable FluidNode getFluidNode(@Nullable Direction side) {
        if (!supportsFluidInputs()) {
            return null;
        }
        return new FluidNode() {
            @Override
            public String getNodeId() {
                return Tier1MachineBlockEntity.this.getNodeId() + "_fluid_" + (side != null ? side.getName() : "core");
            }

            @Override
            public FluidRole getRole() {
                return FluidRole.SINK;
            }

            @Override
            public String getFluidId() {
                return "";
            }

            @Override
            public int getAvailableOrDemandMbPerTick() {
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

    public boolean isFluidAcceptedAsInput(FluidResource resource) {
        if (resource.isEmpty() || !supportsFluidInputs()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        String fluidId = BuiltInRegistries.FLUID.getKey(resource.getFluid()).toString();
        Collection<RecipeHolder<SysCoreMachineRecipe>> all =
                serverLevel.recipeAccess().recipeMap().byType(ModRecipes.MACHINE_PROCESSING_TYPE.get());
        for (RecipeHolder<SysCoreMachineRecipe> holder : all) {
            SysCoreMachineRecipe r = holder.value();
            if (!machineType.acceptsRecipeMachine(r.machine())) {
                continue;
            }
            for (SysCoreMachineRecipe.CountedEntry fi : r.fluidInputs()) {
                if (fluidId.equals(fi.id())) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean tryInteractWithFluidContainer(Player player, InteractionHand hand, ItemStack stack) {
        if (!supportsFluidInputs()) {
            return false;
        }
        if (BasicFluidTankBlockEntity.transferWithFluidHandler(automationFluidHandler, player, hand, stack)
                || BasicFluidTankBlockEntity.transferWithFluidHandler(inputFluids, player, hand, stack)) {
            setChanged();
            return true;
        }
        return false;
    }

    public boolean tryInteractWithSpecificTankCarried(Player player, int tankIndex, AbstractContainerMenu menu) {
        if (!supportsFluidInputs() || tankIndex < 0 || tankIndex >= INPUT_FLUID_TANKS) {
            return false;
        }
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            return false;
        }
        Optional<ItemStack> updated = BasicFluidTankBlockEntity.transferCarriedWithSlot(
                inputFluids, tankIndex, player, true, true, carried
        );
        if (updated.isPresent()) {
            menu.setCarried(updated.get());
            setChanged();
            menu.broadcastChanges();
            return true;
        }
        return false;
    }

    public DataDeviceNode getDataNode() {
        return dataEndpointView;
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public int getStoredEnergyFe() {
        return storedEnergyFe;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.logic.setEnabled(enabled);
        super.setEnabled(enabled);
    }

    @Override
    public boolean resetBlockLockout() {
        logic.resetLockout();
        return super.resetBlockLockout();
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        MachineState previous = this.machineState;
        logic.applyPowerState(result);
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.machineState = logic.getMachineState();
        this.lockoutReason = logic.getLockoutReason();

        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);

        if (level != null && !level.isClientSide() && previous != this.machineState) {
            MachineAudioHook.onStateTransition(level, worldPosition, previous, this.machineState, result.busFrequencyHz());
            if (level instanceof ServerLevel serverLevel
                    && (this.machineState == MachineState.LOCKOUT || this.machineState == MachineState.TRIPPED)) {
                VfxEventType vfx = (this.lockoutReason == LockoutReason.OVERCURRENT)
                        ? VfxEventType.ELECTRICAL_ARC
                        : VfxEventType.OVERLOAD_SMOKE;
                VfxDispatcher.dispatch(serverLevel, worldPosition, vfx, 1.0f);
            }
        }
        setChanged();
    }

    /**
     * Advances active Tier-1 processing on the server across datagen {@link SysCoreMachineRecipe}s,
     * Electric Furnace blasting/smelting recipes, and programmatic {@link BlueprintRecipe}s,
     * backed by a persistent {@code 16,000 FE} internal 230V capacitor buffer.
     */
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (lockoutReason != LockoutReason.NONE || !logic.isEnabled()) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        // Top up persistent internal capacitor when 230V AC bus is live
        boolean lineHealthy = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V;
        if (lineHealthy && storedEnergyFe < MAX_INTERNAL_BUFFER_FE) {
            int request = Math.min(MAX_INTERNAL_BUFFER_FE - storedEnergyFe, MAX_CHARGE_RATE_FE_PER_TICK);
            int gained = WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, request);
            if (gained > 0) {
                storedEnergyFe += gained;
                setChanged();
            }
        }

        double cycleRate = lineHealthy
                ? Math.max(0.1, logic.getEffectiveCycleRate())
                : (storedEnergyFe > 0 ? 1.0 : 0.0);
        if (cycleRate <= 0.0) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }
        double efficiency = lineHealthy ? Math.max(0.1, logic.getLastEfficiencyFactor()) : 1.0;
        Map<String, Integer> inputs = collectInputCounts();
        if (inputs.isEmpty()) {
            resetIdleProgress();
            return;
        }
        Map<String, Integer> fluidInputs = supportsFluidInputs() ? collectFluidInputCounts() : Map.of();

        // 1. Try data-driven SysCoreMachineRecipe matching any mechanical category mapped to this Tier1MachineType
        Optional<MatchedWork> datagenMatch = findMatchingDatagenOrFurnaceWork(serverLevel, inputs, fluidInputs);
        if (datagenMatch.isPresent()) {
            MatchedWork work = datagenMatch.get();
            if (!canFitCountedOutputs(work.outputs())) {
                resetIdleProgress();
                return;
            }
            int fePerTick = Math.max(1, (int) Math.round((work.energyFe() / (double) Math.max(1, work.ticks())) * cycleRate / efficiency));
            if (!consumeBufferedEnergyFe(serverLevel, lineHealthy, fePerTick)) {
                if (machineState == MachineState.RUNNING) {
                    machineState = MachineState.IDLE;
                    updateBlockStateFlags(false, false);
                }
                return;
            }
            if (!work.key().equals(activeDatagenRecipeKey)) {
                activeDatagenRecipeKey = work.key();
                datagenProgressTicks = 0.0;
                datagenTargetTicks = Math.max(1, work.ticks());
            }
            if (machineState != MachineState.RUNNING) {
                machineState = MachineState.RUNNING;
                updateBlockStateFlags(true, false);
            }
            datagenProgressTicks += cycleRate;
            if (datagenProgressTicks >= datagenTargetTicks) {
                consumeCountedInputs(work.inputs());
                consumeCountedFluids(work.fluidInputs());
                insertCountedOutputs(work.outputs());
                datagenProgressTicks = 0.0;
                setChanged();
            }
            return;
        }

        // 2. Fallback to pure-Java BlueprintRecipe registry
        activeDatagenRecipeKey = null;
        datagenTargetTicks = 0;
        datagenProgressTicks = 0.0;

        Optional<BlueprintRecipe> bpOpt = RecipeRegistry.getInstance().findBestMatch(
                machineType.getId(),
                inputs,
                logic.getAssignedRecipeId()
        );
        if (bpOpt.isEmpty() || !canFitBlueprintOutputs(bpOpt.get())) {
            resetIdleProgress();
            return;
        }
        int fePerTick = Math.max(1, (int) Math.round((machineType.getBasePowerWatts() / 40.0) * cycleRate / efficiency));
        if (!consumeBufferedEnergyFe(serverLevel, lineHealthy, fePerTick)) {
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
            return;
        }

        Map<String, Integer> outputs = new LinkedHashMap<>();
        MachineState prev = this.machineState;
        boolean completed;
        if (lineHealthy) {
            completed = logic.advanceWork(1.0, new HashMap<>(inputs), outputs, RecipeRegistry.getInstance());
            this.machineState = logic.getMachineState();
        } else {
            // Running off internal capacitor while unplugged from 230V AC line
            BlueprintRecipe bp = bpOpt.get();
            this.machineState = MachineState.RUNNING;
            datagenTargetTicks = Math.max(1, bp.baseDurationTicks());
            datagenProgressTicks += 1.0;
            completed = datagenProgressTicks >= datagenTargetTicks;
            if (completed) {
                datagenProgressTicks = 0.0;
                outputs.putAll(bp.itemOutputs());
            }
        }

        if (completed && !outputs.isEmpty()) {
            consumeBlueprintInputs(bpOpt.get());
            insertBlueprintOutputs(bpOpt.get());
            setChanged();
        }
        if (prev != this.machineState) {
            updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);
            setChanged();
        }
    }

    private boolean consumeBufferedEnergyFe(ServerLevel serverLevel, boolean lineHealthy, int feNeeded) {
        if (storedEnergyFe < feNeeded && lineHealthy) {
            int deficit = Math.min(MAX_INTERNAL_BUFFER_FE - storedEnergyFe, Math.max(feNeeded - storedEnergyFe, MAX_CHARGE_RATE_FE_PER_TICK));
            int gained = WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, deficit);
            if (gained > 0) {
                storedEnergyFe += gained;
            }
        }
        if (storedEnergyFe < feNeeded) {
            return false;
        }
        storedEnergyFe -= feNeeded;
        setChanged();
        return true;
    }

    private void resetIdleProgress() {
        datagenProgressTicks = 0.0;
        datagenTargetTicks = 0;
        activeDatagenRecipeKey = null;
        if (machineState == MachineState.RUNNING) {
            machineState = MachineState.IDLE;
            updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            setChanged();
        }
    }

    private record MatchedWork(
            String key,
            List<SysCoreMachineRecipe.CountedEntry> inputs,
            List<SysCoreMachineRecipe.CountedEntry> fluidInputs,
            List<SysCoreMachineRecipe.CountedEntry> outputs,
            int energyFe,
            int ticks
    ) {
    }

    private Optional<MatchedWork> findMatchingDatagenWork(
            ServerLevel serverLevel,
            Map<String, Integer> inputs,
            Map<String, Integer> fluidInputs
    ) {
        Collection<RecipeHolder<SysCoreMachineRecipe>> all =
                serverLevel.recipeAccess().recipeMap().byType(ModRecipes.MACHINE_PROCESSING_TYPE.get());
        RecipeHolder<SysCoreMachineRecipe> best = null;
        int bestInputWeight = -1;
        for (RecipeHolder<SysCoreMachineRecipe> holder : all) {
            SysCoreMachineRecipe r = holder.value();
            if (!machineType.acceptsRecipeMachine(r.machine())) {
                continue;
            }
            if (!r.fluidOutputs().isEmpty() || r.itemInputs().isEmpty()) {
                continue;
            }
            if (!r.fluidInputs().isEmpty() && !supportsFluidInputs()) {
                continue;
            }
            boolean satisfied = true;
            int weight = 0;
            for (SysCoreMachineRecipe.CountedEntry req : r.itemInputs()) {
                if (inputs.getOrDefault(req.id(), 0) < req.amount()) {
                    satisfied = false;
                    break;
                }
                weight += req.amount() * 10;
            }
            if (satisfied && !r.fluidInputs().isEmpty()) {
                for (SysCoreMachineRecipe.CountedEntry freq : r.fluidInputs()) {
                    if (fluidInputs.getOrDefault(freq.id(), 0) < freq.amount()) {
                        satisfied = false;
                        break;
                    }
                    weight += freq.amount();
                }
            }
            if (satisfied && weight > bestInputWeight) {
                best = holder;
                bestInputWeight = weight;
            }
        }
        if (best != null) {
            SysCoreMachineRecipe r = best.value();
            return Optional.of(new MatchedWork(
                    best.id().identifier().toString(),
                    r.itemInputs(),
                    r.fluidInputs(),
                    r.itemOutputs(),
                    r.energyFe(),
                    r.ticks()
            ));
        }
        return Optional.empty();
    }

    private Optional<MatchedWork> findMatchingDatagenOrFurnaceWork(
            ServerLevel serverLevel,
            Map<String, Integer> inputs,
            Map<String, Integer> fluidInputs
    ) {
        Optional<MatchedWork> datagen = findMatchingDatagenWork(serverLevel, inputs, fluidInputs);
        if (datagen.isPresent() || machineType != Tier1MachineType.ELECTRIC_FURNACE) {
            return datagen;
        }
        // Electric Furnace natively supports Blasting & Smelting recipes (covering both FURNACE and BLAST_ONLY tiers!)
        int inputLimit = machineType.getInputSlotCount();
        for (int slot = 0; slot < inputLimit; slot++) {
            ItemResource res = inventory.getResource(slot);
            int amt = inventory.getAmountAsInt(slot);
            if (res.isEmpty() || amt <= 0) {
                continue;
            }
            ItemStack single = res.toStack(1);
            SingleRecipeInput singleIn = new SingleRecipeInput(single);
            String inId = BuiltInRegistries.ITEM.getKey(res.getItem()).toString();

            Optional<RecipeHolder<BlastingRecipe>> blast = serverLevel.recipeAccess().getRecipeFor(RecipeType.BLASTING, singleIn, serverLevel);
            if (blast.isPresent()) {
                ItemStack out = blast.get().value().assemble(singleIn);
                if (!out.isEmpty()) {
                    String outId = BuiltInRegistries.ITEM.getKey(out.getItem()).toString();
                    return Optional.of(new MatchedWork(
                            "blast:" + blast.get().id().identifier(),
                            List.of(new SysCoreMachineRecipe.CountedEntry(inId, 1)),
                            List.of(),
                            List.of(new SysCoreMachineRecipe.CountedEntry(outId, out.getCount())),
                            1600,
                            Math.max(40, blast.get().value().cookingTime())
                    ));
                }
            }
            Optional<RecipeHolder<SmeltingRecipe>> smelt = serverLevel.recipeAccess().getRecipeFor(RecipeType.SMELTING, singleIn, serverLevel);
            if (smelt.isPresent()) {
                ItemStack out = smelt.get().value().assemble(singleIn);
                if (!out.isEmpty()) {
                    String outId = BuiltInRegistries.ITEM.getKey(out.getItem()).toString();
                    return Optional.of(new MatchedWork(
                            "smelt:" + smelt.get().id().identifier(),
                            List.of(new SysCoreMachineRecipe.CountedEntry(inId, 1)),
                            List.of(),
                            List.of(new SysCoreMachineRecipe.CountedEntry(outId, out.getCount())),
                            1200,
                            Math.max(40, smelt.get().value().cookingTime() / 2)
                    ));
                }
            }
        }
        return Optional.empty();
    }

    private Map<String, Integer> collectInputCounts() {
        Map<String, Integer> map = new HashMap<>();
        int inputLimit = machineType.getInputSlotCount();
        for (int i = 0; i < inputLimit; i++) {
            ItemResource res = inventory.getResource(i);
            int amt = (int) inventory.getAmountAsLong(i);
            if (!res.isEmpty() && amt > 0) {
                String id = BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
                map.merge(id, amt, Integer::sum);
            }
        }
        return map;
    }

    private Map<String, Integer> collectFluidInputCounts() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < INPUT_FLUID_TANKS; i++) {
            FluidResource res = inputFluids.getResource(i);
            int amt = inputFluids.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                String id = BuiltInRegistries.FLUID.getKey(res.getFluid()).toString();
                map.merge(id, amt, Integer::sum);
            }
        }
        return map;
    }

    private boolean canFitCountedOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        Item[] simItem = new Item[OUTPUT_SLOT_COUNT];
        int[] simCount = new int[OUTPUT_SLOT_COUNT];
        for (int s = 0; s < OUTPUT_SLOT_COUNT; s++) {
            ItemResource r = inventory.getResource(OUTPUT_SLOT_START + s);
            simItem[s] = r.isEmpty() ? Items.AIR : r.getItem();
            simCount[s] = r.isEmpty() ? 0 : inventory.getAmountAsInt(OUTPUT_SLOT_START + s);
        }
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) return false;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) return false;
            int maxStack = new ItemStack(item).getMaxStackSize();
            int rem = entry.amount();
            for (int s = 0; s < OUTPUT_SLOT_COUNT && rem > 0; s++) {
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
            if (rem > 0) {
                return false;
            }
        }
        return true;
    }

    private void consumeCountedInputs(List<SysCoreMachineRecipe.CountedEntry> inputs) {
        int inputLimit = machineType.getInputSlotCount();
        for (SysCoreMachineRecipe.CountedEntry entry : inputs) {
            int remaining = entry.amount();
            for (int i = 0; i < inputLimit && remaining > 0; i++) {
                ItemResource res = inventory.getResource(i);
                int amt = inventory.getAmountAsInt(i);
                if (!res.isEmpty() && amt > 0 && BuiltInRegistries.ITEM.getKey(res.getItem()).toString().equals(entry.id())) {
                    int take = Math.min(amt, remaining);
                    int next = amt - take;
                    inventory.set(i, next > 0 ? res : ItemResource.EMPTY, next);
                    remaining -= take;
                }
            }
        }
    }

    private void consumeCountedFluids(List<SysCoreMachineRecipe.CountedEntry> fluids) {
        if (fluids.isEmpty()) {
            return;
        }
        for (SysCoreMachineRecipe.CountedEntry entry : fluids) {
            int remaining = entry.amount();
            for (int i = 0; i < INPUT_FLUID_TANKS && remaining > 0; i++) {
                FluidResource res = inputFluids.getResource(i);
                int amt = inputFluids.getAmountAsInt(i);
                if (!res.isEmpty() && amt > 0 && BuiltInRegistries.FLUID.getKey(res.getFluid()).toString().equals(entry.id())) {
                    int take = Math.min(amt, remaining);
                    int next = amt - take;
                    inputFluids.set(i, next > 0 ? res : FluidResource.EMPTY, next);
                    remaining -= take;
                }
            }
        }
    }

    private void insertCountedOutputs(List<SysCoreMachineRecipe.CountedEntry> outputs) {
        for (SysCoreMachineRecipe.CountedEntry entry : outputs) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) continue;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) continue;
            ItemResource outRes = ItemResource.of(item);
            int maxStack = new ItemStack(item).getMaxStackSize();
            int remaining = entry.amount();
            for (int slot = OUTPUT_SLOT_START; slot < SLOT_COUNT && remaining > 0; slot++) {
                ItemResource existing = inventory.getResource(slot);
                int count = inventory.getAmountAsInt(slot);
                if (existing.isEmpty()) {
                    int put = Math.min(maxStack, remaining);
                    inventory.set(slot, outRes, put);
                    remaining -= put;
                } else if (existing.getItem() == item && count < maxStack) {
                    int add = Math.min(maxStack - count, remaining);
                    inventory.set(slot, outRes, count + add);
                    remaining -= add;
                }
            }
        }
    }

    private boolean canFitBlueprintOutputs(BlueprintRecipe recipe) {
        List<SysCoreMachineRecipe.CountedEntry> list = recipe.itemOutputs().entrySet().stream()
                .map(e -> new SysCoreMachineRecipe.CountedEntry(e.getKey(), e.getValue()))
                .toList();
        return canFitCountedOutputs(list);
    }

    private void consumeBlueprintInputs(BlueprintRecipe recipe) {
        List<SysCoreMachineRecipe.CountedEntry> list = recipe.itemInputs().entrySet().stream()
                .map(e -> new SysCoreMachineRecipe.CountedEntry(e.getKey(), e.getValue()))
                .toList();
        consumeCountedInputs(list);
    }

    private void insertBlueprintOutputs(BlueprintRecipe recipe) {
        List<SysCoreMachineRecipe.CountedEntry> list = recipe.itemOutputs().entrySet().stream()
                .map(e -> new SysCoreMachineRecipe.CountedEntry(e.getKey(), e.getValue()))
                .toList();
        insertCountedOutputs(list);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        dropResourceHandlerContents(pos, inventory);
        super.preRemoveSideEffects(pos, state);
    }

    // PowerNode contract

    @Override
    public String getNodeId() {
        return logic.getNodeId();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.CONSUMER;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return TIER1_POWER_SPEC;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return FrequencyProfile.STANDARD_50HZ;
    }

    @Override
    public double getActivePowerWatts() {
        return logic.isEnabled() ? machineType.getBasePowerWatts() : 0.0;
    }

    @Override
    public double getActualFrequencyHz() {
        return logic.getLastFrequencyHz();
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
        return new Tier1MachineMenu(menuTypeSupplier.get(), containerId, playerInventory, machineType, inventory, containerData, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.serialize(output.child("Inventory"));
        if (supportsFluidInputs()) {
            inputFluids.serialize(output.child("InputFluids"));
        }
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putDouble("LastCurrentA", lastCurrentA);
        output.putInt("StoredEnergyFe", storedEnergyFe);
        output.putDouble("DatagenProgress", datagenProgressTicks);
        output.putInt("DatagenTarget", datagenTargetTicks);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::deserialize);
        input.child("InputFluids").ifPresent(inputFluids::deserialize);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.lastCurrentA = input.getDoubleOr("LastCurrentA", 0.0);
        this.storedEnergyFe = Math.clamp(input.getIntOr("StoredEnergyFe", 0), 0, MAX_INTERNAL_BUFFER_FE);
        this.datagenProgressTicks = input.getDoubleOr("DatagenProgress", 0.0);
        this.datagenTargetTicks = input.getIntOr("DatagenTarget", 0);
        this.logic.setEnabled(this.enabled);
    }
}
