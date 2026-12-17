package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.SwitchNode;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Locale;

/**
 * BlockEntity for the 4-Port Basic Network Switch ({@code syscore:basic_network_switch}):
 * <ul>
 *     <li>Exposes a {@link SwitchNode} with {@code 4,000 Mbps} (4 Gbit/s) backplane capacity and {@code 1.0 ms} hop latency.</li>
 *     <li>Enforces a strict hardware limit of at most {@code 4} active data ports out of 6 block faces.</li>
 * </ul>
 */
public class BasicNetworkSwitchBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.DataNetworkListener {

    public static final int MAX_PORTS = 4;
    public static final double BACKPLANE_MBPS = SysCoreConstants.CORE_SWITCH_BACKPLANE_MBPS; // 4000.0 Mbps (4 Gbit/s)
    public static final double HOP_LATENCY_MS = 1.0;

    private final SwitchNode switchNode;
    private double lastLoadMbps = 0.0;
    private double lastCapacityMbps = BACKPLANE_MBPS;
    private double lastLatencyMs = HOP_LATENCY_MS;

    public BasicNetworkSwitchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        this.switchNode = new SwitchNode(
                "basic_switch_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ(),
                BACKPLANE_MBPS,
                HOP_LATENCY_MS,
                1
        );
    }

    public SwitchNode getSwitchNode() {
        return switchNode;
    }

    public double getLastLoadMbps() {
        return lastLoadMbps;
    }

    public double getLastCapacityMbps() {
        return lastCapacityMbps;
    }

    public double getLastLatencyMs() {
        return lastLatencyMs;
    }

    /**
     * Returns the {@link DataDeviceNode} for {@code side} if {@code side == null} or if {@code side}
     * is among the first {@link #MAX_PORTS} data-connected faces around this switch.
     */
    public @Nullable DataDeviceNode getDataNode(@Nullable Direction side) {
        if (!enabled) {
            return null;
        }
        if (side == null || level == null) {
            return switchNode;
        }
        EnumSet<Direction> activeSides = computeActivePortSides();
        if (activeSides.contains(side) || activeSides.size() < MAX_PORTS) {
            return switchNode;
        }
        return null;
    }

    public int countConnectedPorts() {
        return computeActivePortSides().size();
    }

    private EnumSet<Direction> computeActivePortSides() {
        EnumSet<Direction> active = EnumSet.noneOf(Direction.class);
        if (level == null) {
            return active;
        }
        for (Direction dir : Direction.values()) {
            if (active.size() >= MAX_PORTS) {
                break;
            }
            BlockPos nbPos = worldPosition.relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            BlockEntity nbBe = level.getBlockEntity(nbPos);
            if (nbBe instanceof CableConduitBlockEntity cb) {
                if (cb.getMediumType() == MediumType.DATA && !cb.isSideDisconnected(dir.getOpposite())) {
                    active.add(dir);
                }
            } else if (nbBe instanceof CableTrayBlockEntity tray) {
                if (!tray.isSideDisconnected(dir.getOpposite())
                        && tray.findExternalExitSlot(CableMedia.DATA_COPPER, dir.getOpposite()) >= 0) {
                    active.add(dir);
                }
            } else if (nbBe instanceof BasicNetworkSwitchBlockEntity) {
                active.add(dir);
            } else if (nbBe != null && level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, dir.getOpposite()) != null) {
                active.add(dir);
            }
        }
        return active;
    }

    @Override
    public void applyDataSolveResult(DataSolveResult result, double localLoadMbps, double localCapacityMbps, double localLatencyMs) {
        this.lastLoadMbps = localLoadMbps;
        this.lastCapacityMbps = localCapacityMbps > 0.0 ? localCapacityMbps : BACKPLANE_MBPS;
        this.lastLatencyMs = localLatencyMs > 0.0 ? localLatencyMs : HOP_LATENCY_MS;
        this.lockoutReason = result.globalError();
        int ports = countConnectedPorts();
        this.machineState = lockoutReason != LockoutReason.NONE
                ? MachineState.LOCKOUT
                : (ports > 0 ? MachineState.RUNNING : MachineState.IDLE);
        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);
        setChanged();
    }

    public Component buildStatusMessage() {
        if (lockoutReason != LockoutReason.NONE) {
            return Component.translatable("lockout.syscore." + lockoutReason.name().toLowerCase(Locale.ROOT));
        }
        return Component.translatable(
                "diagnostic.syscore.switch_ok",
                String.valueOf(countConnectedPorts()),
                String.valueOf(MAX_PORTS),
                String.format(Locale.ROOT, "%.1f", lastLoadMbps),
                String.format(Locale.ROOT, "%.0f", lastCapacityMbps),
                String.format(Locale.ROOT, "%.1f", lastLatencyMs)
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("LastLoadMbps", lastLoadMbps);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.lastLoadMbps = input.getDoubleOr("LastLoadMbps", 0.0);
    }
}
