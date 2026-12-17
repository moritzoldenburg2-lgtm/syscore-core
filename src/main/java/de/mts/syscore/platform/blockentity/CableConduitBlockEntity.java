package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.api.ControlEndpoint;
import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.MediumType;
import de.mts.syscore.api.TelemetryNode;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.api.power.PowerSpec;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.api.platform.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * BlockEntity for SysCore conduits (`power_cable_230v`, `copper_data_cable`, `basic_fluid_pipe`).
 *
 * <p>For {@link MediumType#POWER} and {@link MediumType#DATA}, enforces strict point-to-point
 * end-to-end topology (`degree <= 2`, no automatic T-junctions, no self-closing loops).
 * Installing a {@code syscore:power_splice_muffe} on a {@link MediumType#POWER} cable sets
 * {@link #hasMuffe} = {@code true} and unlocks up to 6 branch connections.
 */
public class CableConduitBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.PowerNetworkListener, SysCoreCapabilities.DataNetworkListener {

    private static final PowerSpec CORE_CABLE_POWER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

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

    /** Explicit 6-bit active connection mask for POWER and DATA cables (strictly degree <= 2 unless hasMuffe). */
    private int connectionMask = 0;
    /** True only when a Power Splice Muffe is installed on a POWER cable (never true on DATA or FLUID). */
    private boolean hasMuffe = false;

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
        if (medium == MediumType.POWER) {
            return SysCoreConstants.CORE_CABLE_MAX_AMPS;
        }
        if (medium == MediumType.DATA) {
            return SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS;
        }
        if (medium == MediumType.FLUID) {
            return SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK;
        }
        return 64.0; // ITEM and add-on media
    }

    public boolean isStrictCable() {
        return mediumType == MediumType.POWER || mediumType == MediumType.DATA;
    }

    public MediumType getMediumType() {
        return mediumType;
    }

    public boolean hasMuffe() {
        return mediumType == MediumType.POWER && hasMuffe;
    }

    public int getConnectionMask() {
        return connectionMask & 0x3F;
    }

    public int degree() {
        return Integer.bitCount(connectionMask & 0x3F);
    }

    public int maxConnections() {
        if (!isStrictCable()) {
            return 6;
        }
        return hasMuffe() ? 6 : 2;
    }

    public boolean canAcceptNewConnection() {
        return degree() < maxConnections();
    }

    public boolean isConnected(Direction side) {
        if (!isStrictCable()) {
            BlockState st = getBlockState();
            var prop = CableConduitBlock.SIDE_PROPERTIES.get(side);
            return prop != null && st.hasProperty(prop) && st.getValue(prop);
        }
        return (connectionMask & (1 << side.get3DDataValue())) != 0;
    }

    public void setConnectionBitInternal(Direction side, boolean connected) {
        int bit = 1 << side.get3DDataValue();
        int next = connected ? ((connectionMask | bit) & 0x3F) : (connectionMask & ~bit & 0x3F);
        if (!hasMuffe() && isStrictCable() && Integer.bitCount(next) > 2) {
            return;
        }
        if (next != connectionMask) {
            connectionMask = next;
            setChanged();
            syncBlockStateAndClient();
        }
    }

    public boolean installPowerMuffe() {
        if (mediumType != MediumType.POWER || hasMuffe) {
            return false;
        }
        this.hasMuffe = true;
        setChanged();
        if (level != null && !level.isClientSide()) {
            bindCableConnections(null);
            syncToClients();
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
            }
        }
        return true;
    }

    /**
     * Evaluates and binds end-to-end connections for standalone POWER / DATA cables:
     * 1. Prunes stale bits whose neighbor was removed or disconnected.
     * 2. Connects up to {@link #maxConnections()} eligible open neighbors (prioritizing {@code preferredDir}),
     *    pairing 1:1 with a single strand when touching a {@link CableTrayBlockEntity} and refusing connections
     *    that would close a loop when {@code !hasMuffe}.
     */
    public void bindCableConnections(@Nullable Direction preferredDir) {
        if (level == null || level.isClientSide() || !isStrictCable()) {
            return;
        }
        CableMedia trayMedia = mediumType == MediumType.POWER ? CableMedia.POWER_230V : CableMedia.DATA_COPPER;
        boolean changed = false;

        // 1. Prune broken or disconnected links
        for (Direction dir : Direction.values()) {
            if (!isConnected(dir)) {
                continue;
            }
            if (isSideDisconnected(dir) || !isExistingLinkStillValid(level, dir, trayMedia)) {
                connectionMask &= ~(1 << dir.get3DDataValue());
                changed = true;
            }
        }

        // 2. Bind new links up to maxConnections() in deterministic priority order
        List<Direction> order = new ArrayList<>(6);
        if (preferredDir != null) {
            order.add(preferredDir);
        }
        for (Direction d : Direction.values()) {
            if (d != preferredDir) {
                order.add(d);
            }
        }

        for (Direction dir : order) {
            if (degree() >= maxConnections()) {
                break;
            }
            if (isConnected(dir) || isSideDisconnected(dir)) {
                continue;
            }
            BlockPos nbPos = worldPosition.relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            Direction opp = dir.getOpposite();
            BlockState nbState = level.getBlockState(nbPos);
            BlockEntity nbBe = level.getBlockEntity(nbPos);

            if (nbBe instanceof CableConduitBlockEntity nbCable) {
                if (nbCable.mediumType != this.mediumType || nbCable.isSideDisconnected(opp)) {
                    continue;
                }
                if (!nbCable.isConnected(opp) && !nbCable.canAcceptNewConnection()) {
                    continue;
                }
                // Loop guard: if this cable already has >= 1 link and no Muffe, refuse closing a cycle back to itself!
                if (!this.hasMuffe() && this.degree() >= 1 && level instanceof ServerLevel serverLevel
                        && WorldNetworkBridge.isCableNodeReachableFrom(serverLevel, worldPosition, nbPos, -1, this.mediumType)) {
                    continue;
                }
                connectionMask |= (1 << dir.get3DDataValue());
                nbCable.setConnectionBitInternal(opp, true);
                changed = true;
            } else if (nbBe instanceof CableTrayBlockEntity nbTray) {
                if (nbTray.isSideDisconnected(opp)) {
                    continue;
                }
                int existingExitSlot = nbTray.findExternalExitSlot(trayMedia, opp);
                if (existingExitSlot >= 0) {
                    // Already exiting toward us on this face -> verify loop guard and accept 1:1
                    if (!this.hasMuffe() && this.degree() >= 1 && level instanceof ServerLevel serverLevel
                            && WorldNetworkBridge.isCableNodeReachableFrom(serverLevel, worldPosition, nbPos, existingExitSlot, this.mediumType)) {
                        continue;
                    }
                    connectionMask |= (1 << dir.get3DDataValue());
                    changed = true;
                } else {
                    int candidateSlot = nbTray.findBindableStrandForExternalCable(trayMedia, opp);
                    if (candidateSlot >= 0) {
                        if (!this.hasMuffe() && this.degree() >= 1 && level instanceof ServerLevel serverLevel
                                && WorldNetworkBridge.isCableNodeReachableFrom(serverLevel, worldPosition, nbPos, candidateSlot, this.mediumType)) {
                            continue;
                        }
                        if (nbTray.bindStrandToExternalSide(candidateSlot, opp)) {
                            connectionMask |= (1 << dir.get3DDataValue());
                            changed = true;
                        }
                    }
                }
            } else if (!(nbState.getBlock() instanceof CableConduitBlock) && !(nbState.getBlock() instanceof CableTrayBlock)) {
                if (hasExternalEndpointCapability(level, nbPos, opp)) {
                    connectionMask |= (1 << dir.get3DDataValue());
                    changed = true;
                }
            }
        }

        if (changed) {
            setChanged();
        }
        syncBlockStateAndClient();
    }

    private boolean isExistingLinkStillValid(Level level, Direction dir, CableMedia trayMedia) {
        BlockPos nbPos = worldPosition.relative(dir);
        if (!level.isLoaded(nbPos)) {
            return true;
        }
        Direction opp = dir.getOpposite();
        BlockEntity nbBe = level.getBlockEntity(nbPos);
        if (nbBe instanceof CableConduitBlockEntity nbCable) {
            return nbCable.mediumType == this.mediumType && !nbCable.isSideDisconnected(opp) && nbCable.isConnected(opp);
        }
        if (nbBe instanceof CableTrayBlockEntity nbTray) {
            return !nbTray.isSideDisconnected(opp) && nbTray.findExternalExitSlot(trayMedia, opp) >= 0;
        }
        BlockState nbState = level.getBlockState(nbPos);
        if (nbState.getBlock() instanceof CableConduitBlock || nbState.getBlock() instanceof CableTrayBlock) {
            return false;
        }
        return hasExternalEndpointCapability(level, nbPos, opp);
    }

    private boolean hasExternalEndpointCapability(Level level, BlockPos nbPos, Direction opp) {
        if (mediumType == MediumType.POWER) {
            return level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, opp) != null
                    || level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, null) != null;
        }
        if (mediumType == MediumType.DATA) {
            return level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, opp) != null
                    || level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, null) != null;
        }
        return false;
    }

    public void syncBlockStateAndClient() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState st = getBlockState();
        if (st.getBlock() instanceof CableConduitBlock cb) {
            BlockState next = cb.computeConnections(st, level, worldPosition);
            if (next != st) {
                level.setBlock(worldPosition, next, Block.UPDATE_ALL);
            }
        }
        syncToClients();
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
     * Toggles wrench disconnection for {@code side}, updates paired neighbor links cleanly,
     * and triggers a Zero-Tick network recomputation.
     */
    public boolean toggleSideConnection(Direction side) {
        int bit = 1 << side.get3DDataValue();
        disconnectedSidesMask ^= bit;
        boolean nowConnected = (disconnectedSidesMask & bit) == 0;
        setChanged();

        if (level != null && !level.isClientSide()) {
            BlockPos neighborPos = worldPosition.relative(side);
            Direction opp = side.getOpposite();
            if (isStrictCable()) {
                if (!nowConnected) {
                    setConnectionBitInternal(side, false);
                    BlockEntity nbBe = level.getBlockEntity(neighborPos);
                    if (nbBe instanceof CableConduitBlockEntity ncb && ncb.mediumType == this.mediumType) {
                        ncb.setConnectionBitInternal(opp, false);
                    } else if (nbBe instanceof CableTrayBlockEntity nbTray) {
                        CableMedia tm = mediumType == MediumType.POWER ? CableMedia.POWER_230V : CableMedia.DATA_COPPER;
                        nbTray.unlinkExternalExitOnSide(tm, opp);
                    }
                } else {
                    bindCableConnections(side);
                }
            } else {
                BlockState st = getBlockState();
                if (st.getBlock() instanceof CableConduitBlock cb) {
                    level.setBlock(worldPosition, cb.computeConnections(st, level, worldPosition), Block.UPDATE_ALL);
                }
                BlockState neighborSt = level.getBlockState(neighborPos);
                if (neighborSt.getBlock() instanceof CableConduitBlock ncb) {
                    level.setBlock(neighborPos, ncb.computeConnections(neighborSt, level, neighborPos), Block.UPDATE_ALL);
                }
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
                WorldNetworkBridge.recomputeAround(serverLevel, neighborPos);
            }
        }
        return nowConnected;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            if (hasMuffe()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.POWER_SPLICE_MUFFE.get()));
                hasMuffe = false;
            }
            if (isStrictCable()) {
                CableMedia tm = mediumType == MediumType.POWER ? CableMedia.POWER_230V : CableMedia.DATA_COPPER;
                for (Direction dir : Direction.values()) {
                    if (isConnected(dir)) {
                        BlockPos nbPos = pos.relative(dir);
                        Direction opp = dir.getOpposite();
                        BlockEntity nbBe = level.getBlockEntity(nbPos);
                        if (nbBe instanceof CableConduitBlockEntity ncb && ncb.mediumType == this.mediumType) {
                            ncb.setConnectionBitInternal(opp, false);
                        } else if (nbBe instanceof CableTrayBlockEntity nbTray) {
                            nbTray.unlinkExternalExitOnSide(tm, opp);
                        }
                    }
                }
                connectionMask = 0;
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    public @Nullable PowerNode getPowerNode(@Nullable Direction side) {
        if (mediumType != MediumType.POWER || isSideDisconnected(side)) {
            return null;
        }
        if (side != null && !isConnected(side)) {
            return null;
        }
        return powerNodeView;
    }

    public @Nullable DataDeviceNode getDataNode(@Nullable Direction side) {
        if (mediumType != MediumType.DATA || isSideDisconnected(side)) {
            return null;
        }
        if (side != null && !isConnected(side)) {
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
        if (result.lockoutReason() == LockoutReason.NONE && result.busVoltageV() >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V) {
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
        output.putInt("ConnectionMask", connectionMask & 0x3F);
        output.putBoolean("HasMuffe", hasMuffe());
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
        this.hasMuffe = this.mediumType == MediumType.POWER && input.getBooleanOr("HasMuffe", false);
        int loadedMask = input.getIntOr("ConnectionMask", 0) & 0x3F;
        if (!this.hasMuffe && isStrictCable() && Integer.bitCount(loadedMask) > 2) {
            int trimmed = 0;
            int kept = 0;
            for (int d = 0; d < 6 && kept < 2; d++) {
                if ((loadedMask & (1 << d)) != 0) {
                    trimmed |= (1 << d);
                    kept++;
                }
            }
            loadedMask = trimmed;
        }
        this.connectionMask = loadedMask;
        if (this.mediumType == MediumType.FLUID) {
            input.child("FluidBuffer").ifPresent(fluidBuffer::deserialize);
        }
    }
}
