package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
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
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.Locale;

/**
 * BlockEntity for the Tier-1 400V / 50Hz Solid Fuel Generator.
 * Burns standard solid furnace fuels into a 60,000 FE alternator buffer and feeds connected 400V 3-phase lines.
 */
public class SolidFuelGeneratorBlockEntity extends AbstractSysCoreBlockEntity
        implements PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final int MAX_BUFFER_FE = 60_000;
    public static final int FE_PER_BURN_TICK = 24;

    private static final PowerSpec GENERATOR_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            SysCoreConstants.CORE_CABLE_MAX_AMPS,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.008
    );

    private final ItemStacksResourceHandler fuelSlot = new ItemStacksResourceHandler(1);
    private int burnTimeRemaining = 0;
    private int burnTimeTotal = 0;
    private int storedFe = 0;
    private double lastBusAmps = 0.0;

    public SolidFuelGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return fuelSlot;
    }

    public int getStoredFe() {
        return storedFe;
    }

    public int getBurnTimeRemaining() {
        return burnTimeRemaining;
    }

    public double getLastBusAmps() {
        return lastBusAmps;
    }

    public boolean isFuel(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        return stack.getBurnTime(RecipeType.SMELTING, level.fuelValues()) > 0;
    }

    public int insertFuelFromHand(ItemStack stack) {
        if (!isFuel(stack)) {
            return 0;
        }
        ItemResource inRes = ItemResource.of(stack);
        ItemResource cur = fuelSlot.getResource(0);
        int curAmt = fuelSlot.getAmountAsInt(0);
        int max = stack.getMaxStackSize();
        if (cur.isEmpty()) {
            int put = Math.min(max, stack.getCount());
            fuelSlot.set(0, inRes, put);
            setChanged();
            return put;
        } else if (cur.equals(inRes) && curAmt < max) {
            int add = Math.min(max - curAmt, stack.getCount());
            fuelSlot.set(0, cur, curAmt + add);
            setChanged();
            return add;
        }
        return 0;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean wasAvailable = hasAvailableSourceEnergy();
        boolean dirty = false;

        if (burnTimeRemaining > 0) {
            burnTimeRemaining--;
            if (storedFe < MAX_BUFFER_FE) {
                storedFe = Math.min(MAX_BUFFER_FE, storedFe + FE_PER_BURN_TICK);
            }
            dirty = true;
        }

        if (enabled && lockoutReason == LockoutReason.NONE && burnTimeRemaining <= 0 && storedFe < MAX_BUFFER_FE) {
            ItemResource res = fuelSlot.getResource(0);
            int amt = fuelSlot.getAmountAsInt(0);
            if (!res.isEmpty() && amt > 0) {
                ItemStack single = res.toStack(1);
                int burn = single.getBurnTime(RecipeType.SMELTING, serverLevel.fuelValues());
                if (burn > 0) {
                    var remTpl = single.getCraftingRemainder();
                    ItemStack remainder = remTpl != null ? remTpl.create() : ItemStack.EMPTY;
                    int nextAmt = amt - 1;
                    fuelSlot.set(0, nextAmt > 0 ? res : ItemResource.EMPTY, nextAmt);
                    if (!remainder.isEmpty()) {
                        if (fuelSlot.getResource(0).isEmpty()) {
                            fuelSlot.set(0, ItemResource.of(remainder), remainder.getCount());
                        } else {
                            Containers.dropItemStack(serverLevel, worldPosition.getX(), worldPosition.getY() + 1.0, worldPosition.getZ(), remainder);
                        }
                    }
                    burnTimeRemaining = burn;
                    burnTimeTotal = burn;
                    storedFe = Math.min(MAX_BUFFER_FE, storedFe + FE_PER_BURN_TICK);
                    dirty = true;
                }
            }
        }

        boolean nowAvailable = hasAvailableSourceEnergy();
        MachineState nextState = lockoutReason != LockoutReason.NONE
                ? MachineState.LOCKOUT
                : ((burnTimeRemaining > 0 || nowAvailable) ? MachineState.RUNNING : MachineState.IDLE);
        if (nextState != machineState) {
            machineState = nextState;
            updateBlockStateFlags(machineState == MachineState.RUNNING, lockoutReason != LockoutReason.NONE);
            dirty = true;
        }

        if (wasAvailable != nowAvailable) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
        if (dirty) {
            setChanged();
        }
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return enabled && lockoutReason == LockoutReason.NONE && (storedFe > 0 || burnTimeRemaining > 0);
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        if (!enabled || lockoutReason != LockoutReason.NONE || feEquivalentRequested <= 0) {
            return 0;
        }
        int taken = Math.min(storedFe, feEquivalentRequested);
        if (taken > 0) {
            storedFe -= taken;
            setChanged();
        }
        return taken;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lockoutReason = result.lockoutReason();
        this.lastBusAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        updateBlockStateFlags(hasAvailableSourceEnergy() && lockoutReason == LockoutReason.NONE, lockoutReason != LockoutReason.NONE);
        setChanged();
    }

    public Component buildStatusMessage() {
        int fuelCount = fuelSlot.getResource(0).isEmpty() ? 0 : fuelSlot.getAmountAsInt(0);
        return Component.translatable(
                "diagnostic.syscore.generator_status",
                hasAvailableSourceEnergy() ? "400.0" : "0.0",
                String.format(Locale.ROOT, "%.1f", lastBusAmps),
                String.valueOf(storedFe),
                String.valueOf(MAX_BUFFER_FE),
                String.valueOf(fuelCount)
        );
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        dropResourceHandlerContents(pos, fuelSlot);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public String getNodeId() {
        return "solid_fuel_generator_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.SOURCE;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return GENERATOR_SPEC;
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
        return SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        fuelSlot.serialize(output.child("FuelSlot"));
        output.putInt("BurnTimeRemaining", burnTimeRemaining);
        output.putInt("BurnTimeTotal", burnTimeTotal);
        output.putInt("StoredFe", storedFe);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("FuelSlot").ifPresent(fuelSlot::deserialize);
        this.burnTimeRemaining = input.getIntOr("BurnTimeRemaining", 0);
        this.burnTimeTotal = input.getIntOr("BurnTimeTotal", 0);
        this.storedFe = input.getIntOr("StoredFe", 0);
    }
}
