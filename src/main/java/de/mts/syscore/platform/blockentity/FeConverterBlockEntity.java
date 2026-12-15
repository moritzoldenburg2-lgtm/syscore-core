package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * BlockEntity exposing a NeoForge 26.1.2 EnergyHandler buffer and acting as a 400V / 50Hz
 * THREE_PHASE_N {@link PowerNode} SOURCE with configurable target frequency.
 */
public class FeConverterBlockEntity extends AbstractSysCoreBlockEntity implements PowerNode {

    public static final int DEFAULT_FE_CAPACITY = 100_000;
    public static final int DEFAULT_FE_MAX_INSERT = 8_192;

    private final SimpleEnergyHandler energyBuffer = new SimpleEnergyHandler(DEFAULT_FE_CAPACITY, DEFAULT_FE_MAX_INSERT, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
            updateBlockStateFlags(getAmountAsInt() > 0 && enabled, lockoutReason != de.mts.syscore.core.api.LockoutReason.NONE);
        }
    };

    private double targetFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;

    private static final PowerSpec CONVERTER_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            SysCoreConstants.CORE_CABLE_MAX_AMPS,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.005
    );

    public FeConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public EnergyHandler getEnergyHandler() {
        return energyBuffer;
    }

    public int getStoredFe() {
        return energyBuffer.getAmountAsInt();
    }

    public double getTargetFrequencyHz() {
        return targetFrequencyHz;
    }

    public void setTargetFrequencyHz(double frequencyHz) {
        this.targetFrequencyHz = Math.clamp(frequencyHz, 20.0, 100.0);
        setChanged();
    }

    @Override
    public String getNodeId() {
        return "fe_converter_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.SOURCE;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return CONVERTER_SPEC;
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
        return targetFrequencyHz;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energyBuffer.serialize(output.child("EnergyBuffer"));
        output.putDouble("TargetFrequencyHz", targetFrequencyHz);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("EnergyBuffer").ifPresent(energyBuffer::deserialize);
        this.targetFrequencyHz = input.getDoubleOr("TargetFrequencyHz", SysCoreConstants.NOMINAL_FREQUENCY_HZ);
    }
}
