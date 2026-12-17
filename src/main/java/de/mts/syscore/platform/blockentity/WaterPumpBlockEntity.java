package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * BlockEntity for the Automatic Survival Water Pump ({@code syscore:water_pump}):
 * <ul>
 *     <li>Generates {@code 250 mB/t} {@code minecraft:water} passively whenever an infinite water source
 *         (source block with &ge; 2 adjacent water source blocks) sits directly below.</li>
 *     <li>Boosts output to {@code 500 mB/t} when supplied with healthy 230V AC power.</li>
 *     <li>Automatically pushes water into adjacent tanks/machines and acts as a {@link FluidNode.FluidRole#SOURCE}
 *         for connected {@code basic_fluid_pipe} segments.</li>
 * </ul>
 */
public class WaterPumpBlockEntity extends AbstractSysCoreBlockEntity
        implements PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int CAPACITY_MB = 4_000;
    public static final int PASSIVE_RATE_MB_PER_TICK = 250;
    public static final int BOOSTED_RATE_MB_PER_TICK = 500;
    public static final double BOOST_POWER_WATTS = 120.0;
    private static final int BOOST_ENERGY_FE_PER_TICK = 4;

    private static final PowerSpec PUMP_POWER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, CAPACITY_MB);
    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private int lastOutputRateMb = 0;

    private final ResourceHandler<FluidResource> extractOnlyHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            return index == 0 ? tank.getResource(0) : FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return index == 0 ? tank.getAmountAsLong(0) : 0L;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return false;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return index == 0 ? tank.extract(0, resource, amount, transaction) : 0;
        }
    };

    public WaterPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        return side == Direction.DOWN ? null : extractOnlyHandler;
    }

    public int getStoredWaterMb() {
        return tank.getAmountAsInt(0);
    }

    public int getLastOutputRateMb() {
        return lastOutputRateMb;
    }

    public boolean tryDrainBucket() {
        if (tank.getAmountAsInt(0) < 1_000) {
            return false;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int drained = tank.extract(0, FluidResource.of(Fluids.WATER), 1_000, tx);
            if (drained == 1_000) {
                tx.commit();
                if (level != null) {
                    level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.8f, 1.0f);
                }
                setChanged();
                return true;
            }
        }
        return false;
    }

    public static boolean hasInfiniteWaterBelow(Level level, BlockPos pumpPos) {
        BlockPos below = pumpPos.below();
        FluidState center = level.getFluidState(below);
        if (!center.isSourceOfType(Fluids.WATER)) {
            return false;
        }
        int adjacentSources = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            FluidState adj = level.getFluidState(below.relative(dir));
            if (adj.isSourceOfType(Fluids.WATER)) {
                adjacentSources++;
                if (adjacentSources >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!enabled || lockoutReason != LockoutReason.NONE) {
            lastOutputRateMb = 0;
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        boolean infiniteSource = hasInfiniteWaterBelow(serverLevel, worldPosition);
        if (infiniteSource) {
            boolean boosted = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V
                    && WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, BOOST_ENERGY_FE_PER_TICK) >= BOOST_ENERGY_FE_PER_TICK;
            int rate = boosted ? BOOSTED_RATE_MB_PER_TICK : PASSIVE_RATE_MB_PER_TICK;
            lastOutputRateMb = rate;

            int current = tank.getAmountAsInt(0);
            if (current < CAPACITY_MB) {
                try (Transaction tx = Transaction.openRoot()) {
                    tank.insert(0, FluidResource.of(Fluids.WATER), Math.min(rate, CAPACITY_MB - current), tx);
                    tx.commit();
                }
                setChanged();
            }
            if (machineState != MachineState.RUNNING) {
                machineState = MachineState.RUNNING;
                updateBlockStateFlags(true, false);
            }
        } else {
            lastOutputRateMb = 0;
            if (machineState == MachineState.RUNNING) {
                machineState = MachineState.IDLE;
                updateBlockStateFlags(false, false);
            }
        }

        // Auto-push stored water into directly adjacent tanks & machines (pipes also pull via FluidNetworkSolver)
        int available = tank.getAmountAsInt(0);
        if (available > 0) {
            FluidResource water = FluidResource.of(Fluids.WATER);
            for (Direction dir : Direction.values()) {
                if (dir == Direction.DOWN || available <= 0) {
                    continue;
                }
                BlockPos nbPos = worldPosition.relative(dir);
                if (!serverLevel.isLoaded(nbPos) || serverLevel.getBlockEntity(nbPos) instanceof WaterPumpBlockEntity) {
                    continue;
                }
                if (serverLevel.getBlockEntity(nbPos) instanceof CableConduitBlockEntity) {
                    continue; // Connected fluid pipes handle transport via WorldNetworkBridge.pumpFluidPipeSegment
                }
                ResourceHandler<FluidResource> target = serverLevel.getCapability(Capabilities.Fluid.BLOCK, nbPos, dir.getOpposite());
                if (target == null) {
                    target = serverLevel.getCapability(Capabilities.Fluid.BLOCK, nbPos, null);
                }
                if (target != null) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int pushed = target.insert(water, Math.min(available, BOOSTED_RATE_MB_PER_TICK), tx);
                        if (pushed > 0) {
                            int drained = tank.extract(0, water, pushed, tx);
                            if (drained == pushed) {
                                available -= pushed;
                                tx.commit();
                                setChanged();
                            }
                        }
                    }
                }
            }
        }
    }

    public @Nullable FluidNode getFluidNode(@Nullable Direction side) {
        if (side == Direction.DOWN) {
            return null;
        }
        return new FluidNode() {
            @Override
            public String getNodeId() {
                return WaterPumpBlockEntity.this.getNodeId() + "_fluid";
            }

            @Override
            public FluidRole getRole() {
                return FluidRole.SOURCE;
            }

            @Override
            public String getFluidId() {
                return tank.getAmountAsInt(0) > 0 ? "minecraft:water" : "";
            }

            @Override
            public int getAvailableOrDemandMbPerTick() {
                return tank.getAmountAsInt(0);
            }

            @Override
            public double getPressureBar() {
                return 2.5;
            }

            @Override
            public double getTemperatureK() {
                return 293.0;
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

    public Component buildStatusMessage() {
        if (level != null && !hasInfiniteWaterBelow(level, worldPosition)) {
            return Component.translatable("diagnostic.syscore.water_pump_no_source");
        }
        return Component.translatable(
                "diagnostic.syscore.water_pump_ok",
                String.valueOf(lastOutputRateMb),
                String.valueOf(tank.getAmountAsInt(0)),
                String.valueOf(CAPACITY_MB)
        );
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz();
        if (result.lockoutReason() != LockoutReason.NONE) {
            this.lockoutReason = result.lockoutReason();
            this.machineState = result.lockoutReason() == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
            updateBlockStateFlags(false, true);
        }
        setChanged();
    }

    @Override
    public String getNodeId() {
        return "water_pump_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.CONSUMER;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return PUMP_POWER_SPEC;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return FrequencyProfile.STANDARD_50HZ;
    }

    @Override
    public double getActivePowerWatts() {
        return (enabled && level != null && hasInfiniteWaterBelow(level, worldPosition)) ? BOOST_POWER_WATTS : 0.0;
    }

    @Override
    public double getActualFrequencyHz() {
        return lastFrequencyHz;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("WaterTank"));
        output.putDouble("LastVoltageV", lastVoltageV);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("WaterTank").ifPresent(tank::deserialize);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
    }
}
