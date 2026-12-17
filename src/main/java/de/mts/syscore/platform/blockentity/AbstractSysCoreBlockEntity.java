package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.platform.block.AbstractSysCoreBlock;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * Base SysCore BlockEntity persisting state/lockout via NeoForge 26.1.2 ValueInput/ValueOutput,
 * updating BlockState ACTIVE/LOCKED flags strictly on change, and providing shared lockout-reset
 * and inventory-drop helpers.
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
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
            }
        }
    }

    /**
     * Clears any latched lockout on this block entity (e.g. via {@code syscore:wrench}) and triggers a Zero-Tick re-solve.
     */
    public boolean resetBlockLockout() {
        if (this.lockoutReason == LockoutReason.NONE && this.machineState != MachineState.LOCKOUT && this.machineState != MachineState.TRIPPED) {
            return false;
        }
        this.lockoutReason = LockoutReason.NONE;
        this.machineState = MachineState.IDLE;
        updateBlockStateFlags(false, false);
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
        }
        return true;
    }

    public NodePos toNodePos() {
        return new NodePos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.trackLoadedBlockEntity(serverLevel, worldPosition);
            serverLevel.getServer().execute(() -> {
                if (!isRemoved() && serverLevel.isLoaded(worldPosition)) {
                    WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
                }
            });
        }
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.untrackLoadedBlockEntity(serverLevel, worldPosition);
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.untrackLoadedBlockEntity(serverLevel, worldPosition);
        }
        super.setRemoved();
    }

    protected void dropResourceHandlerContents(BlockPos pos, ItemStacksResourceHandler handler) {
        if (level == null || level.isClientSide() || handler == null) {
            return;
        }
        for (int i = 0; i < handler.size(); i++) {
            ItemResource res = handler.getResource(i);
            int amt = handler.getAmountAsInt(i);
            if (!res.isEmpty() && amt > 0) {
                ItemStack stack = res.toStack(amt);
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                handler.set(i, ItemResource.EMPTY, 0);
            }
        }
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

    protected void syncToClients() {
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @org.jetbrains.annotations.Nullable net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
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
