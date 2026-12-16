package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;

/**
 * BlockEntity for SysCore conduits storing MediumType, per-side wrench disconnect mask,
 * diagnostic load/capacity/frequency snapshot, and exposing {@link PowerNode}, {@link DataDeviceNode},
 * and {@link FluidNode} capabilities for Star-Topology Add-ons.
 */
public class CableConduitBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.PowerNetworkListener, SysCoreCapabilities.DataNetworkListener {

    private static final PowerSpec CORE_CABLE_POWER_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            SysCoreConstants.CORE_CABLE_MAX_AMPS,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.01
    );

    public static final FluidPipeSpec CORE_FLUID_PIPE_SPEC = new FluidPipeSpec(
            SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK,
            40.0,
            4000.0,
            Set.of("corrosive", "cryogenic", "molten", "gas", "radioactive", "water_reactive")
    );

    private MediumType mediumType;
    private double lastLoad = 0.0;
    private double capacity;
    private double lastLatencyMs = 0.2;
    private double lastVoltageV = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private int vlanId = 1;
    private int disconnectedSidesMask = 0;

    private final FluidStacksResourceHandler fluidBuffer =
            new FluidStacksResourceHandler(1, SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK * 4);

    private final PowerNode powerNodeView = new PowerNode() {
        @Override
        public String getNodeId() {
            return "power_cable_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
        }

        @Override
        public PowerRole getRole() {
            return PowerRole.CONDUIT;
        }

        @Override
        public PowerSpec getPowerSpec() {
            return CORE_CABLE_POWER_SPEC;
        }

        @Override
        public FrequencyProfile getFrequencyProfile() {
            return FrequencyProfile.STANDARD_50HZ;
        }

        @Override
        public double getActivePowerWatts() {
            return 0.0;
        }

        @Override
        public double getActualFrequencyHz() {
            return lastFrequencyHz;
        }

        @Override
        public boolean isEnabled() {
            return enabled;
        }
    };

    private final DataDeviceNode dataNodeView = new DataDeviceNode() {
        @Override
        public String getNodeId() {
            return "data_cable_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
        }

        @Override
        public DataRole getRole() {
            return DataRole.CABLE;
        }

        @Override
        public int getVlanId() {
            return vlanId;
        }

        @Override
        public double getRequiredBandwidthMbps() {
            return 0.0;
        }

        @Override
        public TrafficClass getTrafficClass() {
            return TrafficClass.TELEMETRY;
        }

        @Override
        public double getMaxAllowedLatencyMs() {
            return 100.0;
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

    private final FluidNode fluidNodeView = new FluidNode() {
        @Override
        public String getNodeId() {
            return "fluid_pipe_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
        }

        @Override
        public FluidRole getRole() {
            return FluidRole.PIPE;
        }

        @Override
        public String getFluidId() {
            FluidResource res = fluidBuffer.getResource(0);
            if (res.isEmpty()) {
                return "";
            }
            return net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(res.getFluid()).toString();
        }

        @Override
        public int getAvailableOrDemandMbPerTick() {
            return 0;
        }

        @Override
        public double getPressureBar() {
            return 1.0;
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
            return CORE_FLUID_PIPE_SPEC;
        }
    };

    public CableConduitBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(type, pos, blockState,
                blockState.getBlock() instanceof CableConduitBlock cb ? cb.getMediumType() : MediumType.POWER);
    }

    public CableConduitBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState, MediumType mediumType) {
        super(type, pos, blockState);
        this.mediumType = mediumType;
        this.capacity = defaultCapacityFor(mediumType);
    }

    private static double defaultCapacityFor(MediumType medium) {
        return switch (medium) {
            case POWER -> SysCoreConstants.CORE_CABLE_MAX_AMPS;
            case DATA -> SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS;
            case FLUID -> SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK;
            case ITEM -> 64.0;
        };
    }

    public MediumType getMediumType() {
        return mediumType;
    }

    public double getLastLoad() {
        return lastLoad;
    }

    public double getCapacity() {
        return capacity;
    }

    public double getLastLatencyMs() {
        return lastLatencyMs;
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastFrequencyHz() {
        return lastFrequencyHz;
    }

    public int getVlanId() {
        return vlanId;
    }

    public void setVlanId(int vlanId) {
        this.vlanId = Math.clamp(vlanId, 1, 4094);
        setChanged();
    }

    public boolean isSideDisconnected(@Nullable Direction side) {
        if (side == null) {
            return false;
        }
        return (disconnectedSidesMask & (1 << side.get3DDataValue())) != 0;
    }

    /**
     * Toggles wrench disconnection for {@code side}, refreshes 6-way blockstates on self and neighbor,
     * and triggers a Zero-Tick network recomputation.
     *
     * @return true if the side is now CONNECTED, false if DISCONNECTED
     */
    public boolean toggleSideConnection(Direction side) {
        int bit = 1 << side.get3DDataValue();
        disconnectedSidesMask ^= bit;
        boolean nowConnected = (disconnectedSidesMask & bit) == 0;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState st = getBlockState();
            if (st.getBlock() instanceof CableConduitBlock cb) {
                level.setBlock(worldPosition, cb.computeConnections(st, level, worldPosition), Block.UPDATE_ALL);
            }
            BlockPos neighborPos = worldPosition.relative(side);
            BlockState neighborSt = level.getBlockState(neighborPos);
            if (neighborSt.getBlock() instanceof CableConduitBlock ncb) {
                level.setBlock(neighborPos, ncb.computeConnections(neighborSt, level, neighborPos), Block.UPDATE_ALL);
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
                WorldNetworkBridge.recomputeAround(serverLevel, neighborPos);
            }
        }
        return nowConnected;
    }

    public @Nullable PowerNode getPowerNode(@Nullable Direction side) {
        if (mediumType != MediumType.POWER || isSideDisconnected(side)) {
            return null;
        }
        return powerNodeView;
    }

    public @Nullable DataDeviceNode getDataNode(@Nullable Direction side) {
        if (mediumType != MediumType.DATA || isSideDisconnected(side)) {
            return null;
        }
        return dataNodeView;
    }

    public @Nullable FluidNode getFluidNode(@Nullable Direction side) {
        if (mediumType != MediumType.FLUID || isSideDisconnected(side)) {
            return null;
        }
        return fluidNodeView;
    }

    public @Nullable ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        if (mediumType != MediumType.FLUID || isSideDisconnected(side)) {
            return null;
        }
        return fluidBuffer;
    }

    public @Nullable ResourceHandler<FluidResource> getFluidHandler() {
        return getFluidHandler(null);
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        double maxAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastVoltageV = result.busVoltageV();
        this.lastFrequencyHz = result.busFrequencyHz();
        updateDiagnostics(maxAmps, SysCoreConstants.CORE_CABLE_MAX_AMPS, this.lastLatencyMs, result.lockoutReason());
        if (result.lockoutReason() == LockoutReason.NONE && result.busVoltageV() >= 360.0) {
            updateBlockStateFlags(true, false);
        }
    }

    @Override
    public void applyDataSolveResult(DataSolveResult result, double localLoadMbps, double localCapacityMbps, double localLatencyMs) {
        LockoutReason fault = result.globalError();
        if (fault == LockoutReason.NONE && localLoadMbps > localCapacityMbps) {
            fault = LockoutReason.BANDWIDTH_OVERLOAD;
        }
        updateDiagnostics(localLoadMbps, localCapacityMbps, localLatencyMs, fault);
    }

    public void updateDiagnostics(double load, double capacity, double latencyMs, LockoutReason reason) {
        this.lastLoad = load;
        this.capacity = capacity;
        this.lastLatencyMs = latencyMs;
        this.lockoutReason = reason;
        updateBlockStateFlags(load > 0.0 && reason == LockoutReason.NONE, reason != LockoutReason.NONE);
        setChanged();
    }

    public void serverFluidTick(ServerLevel serverLevel) {
        if (mediumType != MediumType.FLUID || !enabled) {
            return;
        }
        if ((serverLevel.getGameTime() + worldPosition.asLong()) % 5L != 0L) {
            return;
        }
        WorldNetworkBridge.pumpFluidPipeSegment(serverLevel, worldPosition);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("MediumType", mediumType.name());
        output.putDouble("LastLoad", lastLoad);
        output.putDouble("Capacity", capacity);
        output.putDouble("LastLatencyMs", lastLatencyMs);
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putDouble("LastFrequencyHz", lastFrequencyHz);
        output.putInt("VlanId", vlanId);
        output.putInt("DisconnectedSidesMask", disconnectedSidesMask);
        if (mediumType == MediumType.FLUID) {
            fluidBuffer.serialize(output.child("FluidBuffer"));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String mediumName = input.getStringOr("MediumType", mediumType.name());
        try {
            this.mediumType = MediumType.valueOf(mediumName);
        } catch (IllegalArgumentException ignored) {
            // keep block default
        }
        this.lastLoad = input.getDoubleOr("LastLoad", 0.0);
        this.capacity = input.getDoubleOr("Capacity", defaultCapacityFor(this.mediumType));
        this.lastLatencyMs = input.getDoubleOr("LastLatencyMs", 0.2);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.lastFrequencyHz = input.getDoubleOr("LastFrequencyHz", SysCoreConstants.NOMINAL_FREQUENCY_HZ);
        this.vlanId = input.getIntOr("VlanId", 1);
        this.disconnectedSidesMask = input.getIntOr("DisconnectedSidesMask", 0);
        if (this.mediumType == MediumType.FLUID) {
            input.child("FluidBuffer").ifPresent(fluidBuffer::deserialize);
        }
    }
}
