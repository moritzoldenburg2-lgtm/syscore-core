package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.api.TelemetryNode;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.DataCableType;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.core.power.VoltageTier;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * BlockEntity for {@link CableTrayBlock} ({@code Kabelkanal}) backed by {@link CableBundleNode}
 * (up to 8 parallel Electrical & IT strands in one block, with additive 230V ampacity & data bandwidth).
 */
public class CableTrayBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.PowerNetworkListener, SysCoreCapabilities.DataNetworkListener {

    private final CableBundleNode bundle = new CableBundleNode();
    private int disconnectedSidesMask = 0;

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double lastDataLoadMbps = 0.0;
    private double lastDataCapacityMbps = SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS;

    public CableTrayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public CableBundleNode getBundle() {
        return bundle;
    }

    public int countPowerStrands() {
        return bundle.countPowerStrands();
    }

    public int countDataStrands() {
        return bundle.countDataStrands();
    }

    public boolean tryInsertPowerStrand(VoltageTier tier) {
        int slot = bundle.addPower(tier);
        if (slot < 0) {
            return false;
        }
        onStrandsChanged();
        return true;
    }

    public boolean tryInsertDataStrand(DataCableType dataType) {
        int slot = bundle.addData(dataType, 0, 0);
        if (slot < 0) {
            return false;
        }
        onStrandsChanged();
        return true;
    }

    public ItemStack removeLastStrandAsItem() {
        int removedWord = bundle.removeLastStrand();
        int kind = CableBundleNode.strandKind(removedWord);
        if (kind == CableBundleNode.KIND_EMPTY) {
            return ItemStack.EMPTY;
        }
        onStrandsChanged();
        if (kind == CableBundleNode.KIND_POWER) {
            return new ItemStack(ModItems.POWER_CABLE_230V.get());
        }
        if (kind == CableBundleNode.KIND_DATA) {
            return new ItemStack(ModItems.COPPER_DATA_CABLE.get());
        }
        return ItemStack.EMPTY;
    }

    private void onStrandsChanged() {
        refreshStrandConnectionMasks();
        setChanged();
        syncToClients();
        if (level != null && !level.isClientSide()) {
            BlockState current = getBlockState();
            if (current.getBlock() instanceof CableTrayBlock trayBlock) {
                BlockState refreshed = trayBlock.computeConnections(current, level, worldPosition);
                if (refreshed != current) {
                    level.setBlock(worldPosition, refreshed, Block.UPDATE_ALL);
                } else {
                    level.updateNeighborsAt(worldPosition, trayBlock);
                }
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
            }
        }
    }

    /**
     * Computes per-strand 6-face connection bitmasks (bit index = {@link Direction#get3DDataValue()})
     * so {@code CableTrayBer} renders power strands connecting to power neighbors and data strands to data neighbors!
     */
    public void refreshStrandConnectionMasks() {
        if (level == null) {
            return;
        }
        int powerMask = 0;
        int dataMask = 0;
        for (Direction dir : Direction.values()) {
            if (isSideDisconnected(dir)) {
                continue;
            }
            BlockPos nbPos = worldPosition.relative(dir);
            Direction opp = dir.getOpposite();
            BlockState nbState = level.getBlockState(nbPos);
            int bit = 1 << dir.get3DDataValue();

            if (nbState.getBlock() instanceof CableTrayBlock) {
                if (level.getBlockEntity(nbPos) instanceof CableTrayBlockEntity nbTray && !nbTray.isSideDisconnected(opp)) {
                    if (nbTray.countPowerStrands() > 0 || nbTray.bundle.isEmpty()) {
                        powerMask |= bit;
                    }
                    if (nbTray.countDataStrands() > 0 || nbTray.bundle.isEmpty()) {
                        dataMask |= bit;
                    }
                }
            } else if (nbState.getBlock() instanceof CableConduitBlock conduit) {
                boolean nbOpen = !(level.getBlockEntity(nbPos) instanceof CableConduitBlockEntity cb) || !cb.isSideDisconnected(opp);
                if (nbOpen) {
                    if (conduit.getMediumType() == MediumType.POWER) {
                        powerMask |= bit;
                    } else if (conduit.getMediumType() == MediumType.DATA) {
                        dataMask |= bit;
                    }
                }
            } else {
                if (level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, opp) != null
                        || level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, null) != null) {
                    powerMask |= bit;
                }
                if (level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, opp) != null
                        || level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, null) != null) {
                    dataMask |= bit;
                }
            }
        }

        boolean changed = false;
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            int word = bundle.getSlotWord(slot);
            int kind = CableBundleNode.strandKind(word);
            if (kind == CableBundleNode.KIND_EMPTY) {
                continue;
            }
            int targetMask = kind == CableBundleNode.KIND_POWER ? powerMask : dataMask;
            if (CableBundleNode.strandConnMask(word) != targetMask) {
                bundle.setSlotWord(slot, CableBundleNode.withConnMask(word, targetMask));
                changed = true;
            }
        }
        if (changed) {
            setChanged();
            syncToClients();
        }
    }

    public boolean isSideDisconnected(@Nullable Direction side) {
        if (side == null) {
            return false;
        }
        return (disconnectedSidesMask & (1 << side.get3DDataValue())) != 0;
    }

    public boolean toggleSideConnection(Direction side) {
        int bit = 1 << side.get3DDataValue();
        boolean nowDisconnected = (disconnectedSidesMask & bit) == 0;
        if (nowDisconnected) {
            disconnectedSidesMask |= bit;
        } else {
            disconnectedSidesMask &= ~bit;
        }
        refreshStrandConnectionMasks();
        setChanged();
        syncToClients();
        if (level != null && !level.isClientSide()) {
            BlockState current = getBlockState();
            if (current.getBlock() instanceof CableTrayBlock trayBlock) {
                BlockState next = trayBlock.computeConnections(current, level, worldPosition);
                level.setBlock(worldPosition, next, Block.UPDATE_ALL);
            }
            BlockPos neighborPos = worldPosition.relative(side);
            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof CableTrayBlock nbTray) {
                level.setBlock(neighborPos, nbTray.computeConnections(neighborState, level, neighborPos), Block.UPDATE_ALL);
            } else if (neighborState.getBlock() instanceof CableConduitBlock nbConduit) {
                level.setBlock(neighborPos, nbConduit.computeConnections(neighborState, level, neighborPos), Block.UPDATE_ALL);
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
                WorldNetworkBridge.recomputeAround(serverLevel, neighborPos);
            }
        }
        return !nowDisconnected;
    }

    public @Nullable PowerNode getPowerNode(@Nullable Direction side) {
        int pCount = countPowerStrands();
        if (pCount <= 0 || isSideDisconnected(side)) {
            return null;
        }
        PowerSpec scaledSpec = new PowerSpec(
                SysCoreConstants.NOMINAL_VOLTAGE_V,
                SysCoreConstants.CORE_CABLE_MAX_AMPS * pCount,
                PhaseConfig.L1,
                SysCoreConstants.NOMINAL_FREQUENCY_HZ,
                (SysCoreConstants.CORE_VOLTAGE_TIER.milliohmsPerMeter() / 1000.0) / pCount
        );
        return new PowerNode() {
            @Override
            public String getNodeId() {
                return "cable_tray_power_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
            }

            @Override
            public PowerRole getRole() {
                return PowerRole.CONDUIT;
            }

            @Override
            public PowerSpec getPowerSpec() {
                return scaledSpec;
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
    }

    public @Nullable DataDeviceNode getDataNode(@Nullable Direction side) {
        int dCount = countDataStrands();
        if (dCount <= 0 || isSideDisconnected(side)) {
            return null;
        }
        return new DataDeviceNode() {
            @Override
            public String getNodeId() {
                return "cable_tray_data_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
            }

            @Override
            public DataRole getRole() {
                return DataRole.CABLE;
            }

            @Override
            public int getVlanId() {
                return 0;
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
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz();
        if (result.lockoutReason() != LockoutReason.NONE) {
            this.lockoutReason = result.lockoutReason();
            this.machineState = result.lockoutReason() == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
        } else if (this.lockoutReason == LockoutReason.NONE) {
            this.machineState = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V ? MachineState.RUNNING : MachineState.IDLE;
        }
        setChanged();
    }

    @Override
    public void applyDataSolveResult(DataSolveResult result, double localEdgeLoadMbps, double localEdgeCapacityMbps, double localLatencyMs) {
        this.lastDataLoadMbps = localEdgeLoadMbps;
        this.lastDataCapacityMbps = localEdgeCapacityMbps;
        setChanged();
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public double getLastDataLoadMbps() {
        return lastDataLoadMbps;
    }

    public double getLastDataCapacityMbps() {
        return lastDataCapacityMbps;
    }

    public Component buildStatusMessage() {
        int p = countPowerStrands();
        int d = countDataStrands();
        int total = p + d;
        if (total == 0) {
            return Component.translatable("diagnostic.syscore.cable_tray.empty");
        }
        return Component.translatable(
                "diagnostic.syscore.cable_tray.status",
                String.valueOf(p),
                String.valueOf(d),
                String.valueOf(total),
                String.valueOf(CableBundleNode.MAX_SLOTS)
        );
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            int p = countPowerStrands();
            int d = countDataStrands();
            if (p > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.POWER_CABLE_230V.get(), p));
            }
            if (d > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.COPPER_DATA_CABLE.get(), d));
            }
            for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
                bundle.setSlotWord(i, 0);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("DisconnectedSides", disconnectedSidesMask);
        for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
            output.putInt("Strand_" + i, bundle.getSlotWord(i));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.disconnectedSidesMask = input.getIntOr("DisconnectedSides", 0) & 0x3F;
        for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
            bundle.setSlotWord(i, input.getIntOr("Strand_" + i, 0));
        }
    }
}
