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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * BlockEntity exposing a NeoForge 26.1.2 EnergyHandler buffer and acting as a 400V / 50Hz
 * THREE_PHASE_N {@link PowerNode} SOURCE with configurable target frequency and real FE depletion.
 */
public class FeConverterBlockEntity extends AbstractSysCoreBlockEntity
        implements PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int DEFAULT_FE_CAPACITY = 100_000;
    public static final int DEFAULT_FE_MAX_INSERT = 8_192;

    private final SimpleEnergyHandler energyBuffer = new SimpleEnergyHandler(DEFAULT_FE_CAPACITY, DEFAULT_FE_MAX_INSERT, DEFAULT_FE_MAX_INSERT) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
            int cur = getAmountAsInt();
            updateBlockStateFlags(cur > 0 && enabled, lockoutReason != LockoutReason.NONE);
            if ((previousAmount == 0 && cur > 0) || (previousAmount > 0 && cur == 0)) {
                if (level instanceof ServerLevel serverLevel) {
                    WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
                }
            }
        }
    };

    private final EnergyHandler externalInsertOnlyHandler = new SimpleEnergyHandler(0, 0, 0) {
        @Override
        public long getAmountAsLong() {
            return energyBuffer.getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return energyBuffer.getCapacityAsLong();
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return energyBuffer.insert(amount, transaction);
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return 0; // External FE cables insert FE; 400V grid draws internally via drainSourceEnergyFe
        }
    };

    private double targetFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double lastBusAmps = 0.0;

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
        return externalInsertOnlyHandler;
    }

    public int getStoredFe() {
        return energyBuffer.getAmountAsInt();
    }

    public double getLastBusAmps() {
        return lastBusAmps;
    }

    public double getTargetFrequencyHz() {
        return targetFrequencyHz;
    }

    public void setTargetFrequencyHz(double frequencyHz) {
        this.targetFrequencyHz = Math.clamp(frequencyHz, 20.0, 100.0);
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return enabled && energyBuffer.getAmountAsInt() > 0;
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        if (!enabled || feEquivalentRequested <= 0) {
            return 0;
        }
        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int extracted = energyBuffer.extract(feEquivalentRequested, tx);
            if (extracted > 0) {
                tx.commit();
            }
            return extracted;
        }
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lockoutReason = result.lockoutReason();
        this.lastBusAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        updateBlockStateFlags(hasAvailableSourceEnergy() && lockoutReason == LockoutReason.NONE, lockoutReason != LockoutReason.NONE);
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
