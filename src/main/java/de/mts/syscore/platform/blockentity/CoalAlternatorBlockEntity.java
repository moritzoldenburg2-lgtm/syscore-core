package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.config.SysCoreCommonConfig;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.block.CoalAlternatorBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.CoalAlternatorMenu;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * BlockEntity for the 230V AC / 50.0 Hz / 16.0 A Survival Coal Alternator ({@code syscore:coal_alternator_230v}):
 * <ul>
 *     <li>Nominal rating: {@code 230.0 V AC}, {@code 50.0 Hz}, {@code 16.0 A} ({@code 3,680 W} continuous;
 *         parallel alternators sum their rated ampacity in {@code PowerNetworkSolver}).</li>
 *     <li>Accepts all Vanilla &amp; modded furnace fuels via {@code level.fuelValues()} (including {@code rubber_log}
 *         and {@code lava_bucket} container remainder return).</li>
 *     <li>Minimizes idle fuel waste by only igniting new fuel when {@code storedEnergyFe < MAX_BUFFER_FE} ({@code 32,000 FE}).</li>
 * </ul>
 */
public class CoalAlternatorBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public static final double NOMINAL_VOLTAGE_V = SysCoreConstants.NOMINAL_VOLTAGE_V; // 230.0 V
    public static final double NOMINAL_FREQUENCY_HZ = SysCoreConstants.NOMINAL_FREQUENCY_HZ; // 50.0 Hz
    public static final double BASE_RATED_CURRENT_A = 16.0; // 3,680 W
    public static final int MAX_BUFFER_FE = 32_000;
    public static final int BASE_FE_GENERATION_PER_TICK = 64;

    private final @Nullable Supplier<? extends MenuType<CoalAlternatorMenu>> menuTypeSupplier;
    private final ItemStacksResourceHandler fuelInventory = new ItemStacksResourceHandler(1) {
        @Override
        public boolean isValid(int index, ItemResource resource) {
            if (index != 0 || resource.isEmpty()) {
                return false;
            }
            return getFuelBurnTicks(level, resource.toStack(1)) > 0;
        }
    };

    private int burnTimeRemaining = 0;
    private int burnTimeTotal = 0;
    private int storedEnergyFe = 0;
    private double lastBusVoltageV = 0.0;
    private double lastBusAmps = 0.0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnTimeRemaining;
                case 1 -> burnTimeTotal;
                case 2 -> storedEnergyFe;
                case 3 -> machineState.ordinal();
                case 4 -> lockoutReason.ordinal();
                case 5 -> (int) Math.round(getDisplayVoltageV());
                case 6 -> (int) Math.round(lastBusAmps * 10.0);
                case 7 -> (int) Math.round(getRatedCurrentA() * 10.0);
                case 8 -> (int) Math.round(NOMINAL_FREQUENCY_HZ * 10.0);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return CoalAlternatorMenu.DATA_COUNT;
        }
    };

    public CoalAlternatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof CoalAlternatorBlock b ? b::getMenuType : null
        );
    }

    public CoalAlternatorBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            @Nullable Supplier<? extends MenuType<CoalAlternatorMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.menuTypeSupplier = menuTypeSupplier;
    }

    public ItemStacksResourceHandler getFuelInventory() {
        return fuelInventory;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return fuelInventory;
    }

    public int getBurnTimeRemaining() {
        return burnTimeRemaining;
    }

    public int getBurnTimeTotal() {
        return burnTimeTotal;
    }

    public int getStoredEnergyFe() {
        return storedEnergyFe;
    }

    public double getLastBusAmps() {
        return lastBusAmps;
    }

    public double getRatedCurrentA() {
        return BASE_RATED_CURRENT_A * SysCoreCommonConfig.generatorPowerMultiplier();
    }

    public double getDisplayVoltageV() {
        return hasAvailableSourceEnergy() ? NOMINAL_VOLTAGE_V : lastBusVoltageV;
    }

    public static int getFuelBurnTicks(@Nullable Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (level != null) {
            int burn = stack.getBurnTime(RecipeType.SMELTING, level.fuelValues());
            if (burn > 0) {
                return burn;
            }
        }
        // Deterministic fallback for headless tests before FuelValues data map reload
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            return 1600;
        }
        if (stack.is(Items.COAL_BLOCK)) {
            return 16000;
        }
        if (stack.is(Items.BLAZE_ROD)) {
            return 2400;
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            return 20000;
        }
        return 0;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean wasAvailable = hasAvailableSourceEnergy();

        if (!enabled || lockoutReason != LockoutReason.NONE) {
            MachineState targetState = lockoutReason == LockoutReason.OVERCURRENT
                    ? MachineState.TRIPPED
                    : (lockoutReason != LockoutReason.NONE ? MachineState.LOCKOUT : MachineState.IDLE);
            if (machineState != targetState) {
                machineState = targetState;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        // 1. Advance active combustion and charge internal 32,000 FE buffer
        if (burnTimeRemaining > 0) {
            // Pause combustion only when internal buffer is 100% full AND grid current draw is zero (idle fuel saver!)
            if (storedEnergyFe < MAX_BUFFER_FE || lastBusAmps > 0.01) {
                burnTimeRemaining--;
                int genFe = Math.max(1, (int) Math.round(BASE_FE_GENERATION_PER_TICK * SysCoreCommonConfig.generatorPowerMultiplier()));
                storedEnergyFe = Math.min(MAX_BUFFER_FE, storedEnergyFe + genFe);
                setChanged();
            }
        }

        // 2. Ignite next fuel item ONLY when buffer has headroom (< MAX_BUFFER_FE)
        if (burnTimeRemaining <= 0 && storedEnergyFe < MAX_BUFFER_FE) {
            ItemResource res = fuelInventory.getResource(0);
            int amt = fuelInventory.getAmountAsInt(0);
            if (!res.isEmpty() && amt > 0) {
                ItemStack single = res.toStack(1);
                int burn = getFuelBurnTicks(serverLevel, single);
                if (burn > 0) {
                    burnTimeTotal = burn;
                    burnTimeRemaining = burn;
                    ItemStackTemplate remTpl = single.getCraftingRemainder();
                    ItemStack remainder = remTpl != null ? remTpl.create() : ItemStack.EMPTY;
                    if (amt > 1) {
                        fuelInventory.set(0, res, amt - 1);
                        if (!remainder.isEmpty()) {
                            net.minecraft.world.Containers.dropItemStack(
                                    serverLevel, worldPosition.getX(), worldPosition.getY() + 1.0, worldPosition.getZ(), remainder);
                        }
                    } else if (!remainder.isEmpty()) {
                        fuelInventory.set(0, ItemResource.of(remainder), remainder.getCount());
                    } else {
                        fuelInventory.set(0, ItemResource.EMPTY, 0);
                    }
                    int genFe = Math.max(1, (int) Math.round(BASE_FE_GENERATION_PER_TICK * SysCoreCommonConfig.generatorPowerMultiplier()));
                    storedEnergyFe = Math.min(MAX_BUFFER_FE, storedEnergyFe + genFe);
                    setChanged();
                }
            }
        }

        boolean nowAvailable = hasAvailableSourceEnergy();
        MachineState nextState = nowAvailable ? MachineState.RUNNING : MachineState.IDLE;
        if (machineState != nextState) {
            machineState = nextState;
            updateBlockStateFlags(nowAvailable, false);
            setChanged();
        }
        if (wasAvailable != nowAvailable) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return enabled && lockoutReason == LockoutReason.NONE && (storedEnergyFe > 0 || burnTimeRemaining > 0);
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        if (!hasAvailableSourceEnergy() || feEquivalentRequested <= 0) {
            return 0;
        }
        int supplied = Math.min(storedEnergyFe, feEquivalentRequested);
        if (supplied > 0) {
            storedEnergyFe -= supplied;
            setChanged();
        }
        return supplied;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastBusVoltageV = result.busVoltageV();
        this.lastBusAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        LockoutReason nodeFault = result.nodeLockouts().getOrDefault(getNodeId(), LockoutReason.NONE);
        LockoutReason fault = nodeFault != LockoutReason.NONE ? nodeFault : result.lockoutReason();
        if (fault != LockoutReason.NONE) {
            boolean newlyTripped = this.lockoutReason == LockoutReason.NONE;
            this.lockoutReason = fault;
            this.machineState = fault == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
            updateBlockStateFlags(false, true);
            if (newlyTripped && level instanceof ServerLevel serverLevel) {
                VfxDispatcher.dispatch(serverLevel, worldPosition,
                        fault == LockoutReason.OVERCURRENT ? VfxEventType.ELECTRICAL_ARC : VfxEventType.OVERLOAD_SMOKE, 1.0f);
            }
        } else if (this.lockoutReason == LockoutReason.NONE) {
            boolean active = hasAvailableSourceEnergy();
            this.machineState = active ? MachineState.RUNNING : MachineState.IDLE;
            updateBlockStateFlags(active, false);
        }
        setChanged();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        dropResourceHandlerContents(pos, fuelInventory);
        super.preRemoveSideEffects(pos, state);
    }

    public Component buildStatusMessage() {
        if (lockoutReason != LockoutReason.NONE) {
            return Component.translatable("lockout.syscore." + lockoutReason.name().toLowerCase(Locale.ROOT));
        }
        return Component.translatable(
                "diagnostic.syscore.power_ok",
                String.format(Locale.ROOT, "%.1f", getDisplayVoltageV()),
                String.format(Locale.ROOT, "%.1f", lastBusAmps),
                String.format(Locale.ROOT, "%.1f", NOMINAL_FREQUENCY_HZ)
        );
    }

    @Override
    public String getNodeId() {
        return "coal_alternator_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.SOURCE;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return new PowerSpec(NOMINAL_VOLTAGE_V, getRatedCurrentA(), PhaseConfig.L1, NOMINAL_FREQUENCY_HZ, 0.005);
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
        return NOMINAL_FREQUENCY_HZ;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore.coal_alternator_230v");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new CoalAlternatorMenu(menuTypeSupplier.get(), containerId, playerInventory, fuelInventory, containerData, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        fuelInventory.serialize(output.child("FuelInventory"));
        output.putInt("BurnTimeRemaining", burnTimeRemaining);
        output.putInt("BurnTimeTotal", burnTimeTotal);
        output.putInt("StoredEnergyFe", storedEnergyFe);
        output.putDouble("LastBusAmps", lastBusAmps);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("FuelInventory").ifPresent(fuelInventory::deserialize);
        this.burnTimeRemaining = Math.max(0, input.getIntOr("BurnTimeRemaining", 0));
        this.burnTimeTotal = Math.max(0, input.getIntOr("BurnTimeTotal", 0));
        this.storedEnergyFe = Math.clamp(input.getIntOr("StoredEnergyFe", 0), 0, MAX_BUFFER_FE);
        this.lastBusAmps = Math.max(0.0, input.getDoubleOr("LastBusAmps", 0.0));
    }
}
