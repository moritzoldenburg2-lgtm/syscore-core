package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.block.CableConduitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for SysCore conduits storing MediumType, diagnostic load/capacity snapshot,
 * and a transactional Fluid ResourceHandler when operating as a FLUID pipe.
 */
public class CableConduitBlockEntity extends AbstractSysCoreBlockEntity {

    private MediumType mediumType;
    private double lastLoad = 0.0;
    private double capacity;
    private double lastLatencyMs = 0.2;
    private int vlanId = 1;

    private final FluidStacksResourceHandler fluidBuffer =
            new FluidStacksResourceHandler(1, SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK);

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

    public int getVlanId() {
        return vlanId;
    }

    public void setVlanId(int vlanId) {
        this.vlanId = Math.clamp(vlanId, 1, 4094);
        setChanged();
    }

    public void updateDiagnostics(double load, double capacity, double latencyMs, LockoutReason reason) {
        this.lastLoad = load;
        this.capacity = capacity;
        this.lastLatencyMs = latencyMs;
        this.lockoutReason = reason;
        updateBlockStateFlags(load > 0.0 && reason == LockoutReason.NONE, reason != LockoutReason.NONE);
        setChanged();
    }

    public @Nullable ResourceHandler<FluidResource> getFluidHandler() {
        return mediumType == MediumType.FLUID ? fluidBuffer : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("MediumType", mediumType.name());
        output.putDouble("LastLoad", lastLoad);
        output.putDouble("Capacity", capacity);
        output.putDouble("LastLatencyMs", lastLatencyMs);
        output.putInt("VlanId", vlanId);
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
        this.vlanId = input.getIntOr("VlanId", 1);
        if (this.mediumType == MediumType.FLUID) {
            input.child("FluidBuffer").ifPresent(fluidBuffer::deserialize);
        }
    }
}
