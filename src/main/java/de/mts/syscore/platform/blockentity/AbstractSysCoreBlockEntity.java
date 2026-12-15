package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.platform.block.AbstractSysCoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Base SysCore BlockEntity persisting state/lockout via NeoForge 26.1.2 ValueInput/ValueOutput
 * and updating BlockState ACTIVE/LOCKED flags strictly on change.
 */
public abstract class AbstractSysCoreBlockEntity extends BlockEntity {

    protected MachineState machineState = MachineState.IDLE;
    protected LockoutReason lockoutReason = LockoutReason.NONE;
    protected boolean enabled = true;

    protected AbstractSysCoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public MachineState getMachineState() {
        return machineState;
    }

    public LockoutReason getLockoutReason() {
        return lockoutReason;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            setChanged();
        }
    }

    public NodePos toNodePos() {
        return new NodePos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
    }

    protected void updateBlockStateFlags(boolean active, boolean locked) {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState current = getBlockState();
        if (!current.hasProperty(AbstractSysCoreBlock.ACTIVE) || !current.hasProperty(AbstractSysCoreBlock.LOCKED)) {
            return;
        }
        if (current.getValue(AbstractSysCoreBlock.ACTIVE) != active
                || current.getValue(AbstractSysCoreBlock.LOCKED) != locked) {
            BlockState updated = current
                    .setValue(AbstractSysCoreBlock.ACTIVE, active)
                    .setValue(AbstractSysCoreBlock.LOCKED, locked);
            level.setBlock(worldPosition, updated, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("MachineState", machineState.name());
        output.putString("LockoutReason", lockoutReason.name());
        output.putBoolean("Enabled", enabled);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String stateName = input.getStringOr("MachineState", MachineState.IDLE.name());
        try {
            this.machineState = MachineState.valueOf(stateName);
        } catch (IllegalArgumentException ignored) {
            this.machineState = MachineState.IDLE;
        }
        String lockoutName = input.getStringOr("LockoutReason", LockoutReason.NONE.name());
        try {
            this.lockoutReason = LockoutReason.valueOf(lockoutName);
        } catch (IllegalArgumentException ignored) {
            this.lockoutReason = LockoutReason.NONE;
        }
        this.enabled = input.getBooleanOr("Enabled", true);
    }
}
