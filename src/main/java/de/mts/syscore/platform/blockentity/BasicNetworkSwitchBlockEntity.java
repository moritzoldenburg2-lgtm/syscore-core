package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.SwitchNode;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Locale;

/**
 * BlockEntity wrapping pure-Java {@link SwitchNode} with 6 physical directional ports
 * and 4000 Mbit/s backplane capacity, participating in {@link SysCoreCapabilities#DATA_NODE}.
 */
public class BasicNetworkSwitchBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.DataNetworkListener {

    private final SwitchNode switchNode;
    private double measuredBackplaneLoadMbps = 0.0;

    public BasicNetworkSwitchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        this.switchNode = new SwitchNode(
                "switch_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ(),
                SysCoreConstants.CORE_SWITCH_BACKPLANE_MBPS,
                0.5,
                1
        );
    }

    public SwitchNode getSwitchNode() {
        return switchNode;
    }

    public DataDeviceNode getDataNode() {
        return switchNode;
    }

    public double getMeasuredBackplaneLoadMbps() {
        return measuredBackplaneLoadMbps;
    }

    public void setMeasuredBackplaneLoadMbps(double loadMbps) {
        this.measuredBackplaneLoadMbps = Math.max(0.0, loadMbps);
        boolean overloaded = this.measuredBackplaneLoadMbps > switchNode.getBackplaneCapacityMbps();
        this.lockoutReason = overloaded ? LockoutReason.SWITCH_OVERLOAD : LockoutReason.NONE;
        updateBlockStateFlags(!overloaded && this.measuredBackplaneLoadMbps > 0.0, overloaded);
        setChanged();
    }

    @Override
    public void applyDataSolveResult(DataSolveResult result, double localLoadMbps, double localCapacityMbps, double localLatencyMs) {
        if (result.globalError() == LockoutReason.CABLE_SPLIT_ERROR) {
            this.measuredBackplaneLoadMbps = localLoadMbps;
            this.lockoutReason = LockoutReason.CABLE_SPLIT_ERROR;
            updateBlockStateFlags(false, true);
            setChanged();
            return;
        }
        setMeasuredBackplaneLoadMbps(localLoadMbps);
    }

    public String getDiagnosticSummary() {
        return String.format(
                Locale.ROOT,
                "Switch [%s]: %.1f / %.1f Mbps | %d entries | VLAN %d",
                switchNode.getNodeId(),
                measuredBackplaneLoadMbps,
                switchNode.getBackplaneCapacityMbps(),
                switchNode.getPortTable().size(),
                switchNode.getVlanId()
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("BackplaneLoadMbps", measuredBackplaneLoadMbps);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.measuredBackplaneLoadMbps = input.getDoubleOr("BackplaneLoadMbps", 0.0);
    }
}
