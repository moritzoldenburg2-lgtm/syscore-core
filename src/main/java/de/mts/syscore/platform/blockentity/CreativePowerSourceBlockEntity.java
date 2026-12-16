package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Locale;

/**
 * BlockEntity for the Creative 400V Reference Power Source supplying unlimited 3-phase power
 * at selectable calibration frequencies (45.0, 50.0, 60.0, 70.0 Hz).
 */
public class CreativePowerSourceBlockEntity extends AbstractSysCoreBlockEntity
        implements PowerNode, SysCoreCapabilities.PowerNetworkListener {

    private static final double[] PRESET_FREQUENCIES_HZ = {45.0, 50.0, 60.0, 70.0};

    private static final PowerSpec CREATIVE_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            1000.0,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.0001
    );

    private double frequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double lastBusAmps = 0.0;

    public CreativePowerSourceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public double cycleFrequencyPreset() {
        int nextIdx = 0;
        for (int i = 0; i < PRESET_FREQUENCIES_HZ.length; i++) {
            if (Math.abs(PRESET_FREQUENCIES_HZ[i] - frequencyHz) < 0.1) {
                nextIdx = (i + 1) % PRESET_FREQUENCIES_HZ.length;
                break;
            }
        }
        this.frequencyHz = PRESET_FREQUENCIES_HZ[nextIdx];
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
        return this.frequencyHz;
    }

    public void setFrequencyHz(double hz) {
        this.frequencyHz = Math.clamp(hz, 20.0, 100.0);
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
    }

    public double getLastBusAmps() {
        return lastBusAmps;
    }

    public Component buildStatusMessage() {
        return Component.translatable(
                "diagnostic.syscore.power_ok",
                "400.0",
                String.format(Locale.ROOT, "%.1f", lastBusAmps),
                String.format(Locale.ROOT, "%.1f", frequencyHz)
        );
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return enabled;
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        return enabled ? feEquivalentRequested : 0;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lockoutReason = result.lockoutReason();
        this.lastBusAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        updateBlockStateFlags(enabled && lockoutReason == LockoutReason.NONE, lockoutReason != LockoutReason.NONE);
        setChanged();
    }

    @Override
    public String getNodeId() {
        return "creative_power_source_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.SOURCE;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return CREATIVE_SPEC;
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
        return frequencyHz;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("FrequencyHz", frequencyHz);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.frequencyHz = input.getDoubleOr("FrequencyHz", SysCoreConstants.NOMINAL_FREQUENCY_HZ);
    }
}
