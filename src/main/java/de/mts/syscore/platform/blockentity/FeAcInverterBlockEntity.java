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
import de.mts.syscore.platform.block.FeAcInverterBlock;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.menu.FeAcInverterMenu;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * BlockEntity for the Bidirectional Forge Energy (FE) &lt;-&gt; 230V AC Inverter ({@code syscore:fe_ac_inverter}):
 * <ul>
 *     <li>Exposes NeoForge {@link Capabilities.Energy#BLOCK} ({@link EnergyHandler}) and {@link SysCoreCapabilities#POWER_NODE}.</li>
 *     <li>Supports {@link Mode#FE_TO_AC} (Wechselrichter: {@code PowerRole.SOURCE}, 230V / 50Hz / max 32A) and
 *         {@link Mode#AC_TO_FE} (Gleichrichter: {@code PowerRole.CONSUMER}, max 7,360W = 32A).</li>
 *     <li>Enforces {@link SysCoreCommonConfig#enableFeInverter()}, {@link SysCoreCommonConfig#fePerWattTick()},
 *         and {@link SysCoreCommonConfig#inverterConversionLossPercent()} (default {@code 15%}).</li>
 * </ul>
 */
public class FeAcInverterBlockEntity extends AbstractSysCoreBlockEntity
        implements MenuProvider, PowerNode, SysCoreCapabilities.PowerNetworkListener {

    public enum Mode {
        FE_TO_AC, // Wechselrichter: Forge Energy -> 230V AC
        AC_TO_FE  // Gleichrichter: 230V AC -> Forge Energy
    }

    public static final double NOMINAL_VOLTAGE_V = SysCoreConstants.NOMINAL_VOLTAGE_V; // 230.0 V
    public static final double NOMINAL_FREQUENCY_HZ = SysCoreConstants.NOMINAL_FREQUENCY_HZ; // 50.0 Hz
    public static final double HARD_MAX_AMPS = 32.0;
    public static final double HARD_MAX_WATTS = NOMINAL_VOLTAGE_V * HARD_MAX_AMPS; // 7,360 W
    public static final int MAX_FE_BUFFER = 64_000;
    private static final PowerSpec INVERTER_POWER_SPEC = new PowerSpec(
            NOMINAL_VOLTAGE_V, HARD_MAX_AMPS, PhaseConfig.L1, NOMINAL_FREQUENCY_HZ, 0.005
    );

    private final @Nullable Supplier<? extends MenuType<FeAcInverterMenu>> menuTypeSupplier;
    private Mode mode = Mode.FE_TO_AC;
    private int storedFe = 0;
    private double lastBusVoltageV = 0.0;
    private double lastBusAmps = 0.0;
    private double lastFrequencyHz = NOMINAL_FREQUENCY_HZ;

    private final SnapshotJournal<Integer> energyJournal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return storedFe;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            storedFe = snapshot;
        }

        @Override
        protected void onRootCommit(Integer originalState) {
            if (originalState == null || originalState != storedFe) {
                setChanged();
                if (level instanceof ServerLevel serverLevel
                        && mode == Mode.FE_TO_AC
                        && ((originalState != null && originalState == 0) != (storedFe == 0))) {
                    WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
                }
            }
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedFe;
        }

        @Override
        public long getCapacityAsLong() {
            return MAX_FE_BUFFER;
        }

        @Override
        public int insert(int maxInsert, TransactionContext transaction) {
            if (!isConfigEnabled() || !enabled || lockoutReason != LockoutReason.NONE || mode != Mode.FE_TO_AC || maxInsert <= 0) {
                return 0;
            }
            int cap = Math.min(maxInsert, Math.min(MAX_FE_BUFFER - storedFe, maxExternalFePerTick()));
            if (cap <= 0) {
                return 0;
            }
            energyJournal.updateSnapshots(transaction);
            storedFe += cap;
            return cap;
        }

        @Override
        public int extract(int maxExtract, TransactionContext transaction) {
            if (!isConfigEnabled() || !enabled || lockoutReason != LockoutReason.NONE || mode != Mode.AC_TO_FE || maxExtract <= 0) {
                return 0;
            }
            int avail = Math.min(maxExtract, Math.min(storedFe, maxExternalFePerTick()));
            if (avail <= 0) {
                return 0;
            }
            energyJournal.updateSnapshots(transaction);
            storedFe -= avail;
            return avail;
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> mode.ordinal();
                case 1 -> storedFe;
                case 2 -> machineState.ordinal();
                case 3 -> lockoutReason.ordinal();
                case 4 -> (int) Math.round(getDisplayVoltageV());
                case 5 -> (int) Math.round(lastBusAmps * 10.0);
                case 6 -> (int) Math.round(lastFrequencyHz * 10.0);
                case 7 -> isConfigEnabled() ? 1 : 0;
                case 8 -> SysCoreCommonConfig.fePerWattTick();
                case 9 -> SysCoreCommonConfig.inverterConversionLossPercent();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return FeAcInverterMenu.DATA_COUNT;
        }
    };

    public FeAcInverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof FeAcInverterBlock b ? b::getMenuType : null
        );
    }

    public FeAcInverterBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            @Nullable Supplier<? extends MenuType<FeAcInverterMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.menuTypeSupplier = menuTypeSupplier;
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return energyHandler;
    }

    public Mode getMode() {
        return mode;
    }

    public int getStoredFe() {
        return storedFe;
    }

    public double getLastBusAmps() {
        return lastBusAmps;
    }

    public double getLastFrequencyHz() {
        return lastFrequencyHz;
    }

    public static boolean isConfigEnabled() {
        return SysCoreCommonConfig.enableFeInverter();
    }

    public static int maxExternalFePerTick() {
        // 7,360 W / 20 ticks/s * fePerWattTick (at default 4 -> 1,472 FE/t; hard 32A ceiling)
        int ratio = Math.max(1, SysCoreCommonConfig.fePerWattTick());
        return Math.max(40, (int) Math.round((HARD_MAX_WATTS / 20.0) * ratio));
    }

    public Mode toggleMode() {
        this.mode = (this.mode == Mode.FE_TO_AC) ? Mode.AC_TO_FE : Mode.FE_TO_AC;
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            WorldNetworkBridge.recomputePowerAround(serverLevel, worldPosition);
        }
        return this.mode;
    }

    public double getDisplayVoltageV() {
        if (!isConfigEnabled()) {
            return 0.0;
        }
        if (mode == Mode.FE_TO_AC) {
            return hasAvailableSourceEnergy() ? NOMINAL_VOLTAGE_V : lastBusVoltageV;
        }
        return lastBusVoltageV;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!isConfigEnabled() || !enabled || lockoutReason != LockoutReason.NONE) {
            MachineState target = lockoutReason == LockoutReason.OVERCURRENT
                    ? MachineState.TRIPPED
                    : (lockoutReason != LockoutReason.NONE ? MachineState.LOCKOUT : MachineState.IDLE);
            if (machineState != target) {
                machineState = target;
                updateBlockStateFlags(false, lockoutReason != LockoutReason.NONE);
            }
            return;
        }

        if (mode == Mode.AC_TO_FE) {
            // 1. Convert 230V AC network energy -> Forge Energy buffer (applying inverterConversionLossPercent)
            boolean lineHealthy = lastBusVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V;
            if (lineHealthy && storedFe < MAX_FE_BUFFER) {
                int ratio = Math.max(1, SysCoreCommonConfig.fePerWattTick());
                double eff = 1.0 - (SysCoreCommonConfig.inverterConversionLossPercent() / 100.0);
                int maxInternalDraw = Math.max(1, (int) Math.round(HARD_MAX_WATTS / 20.0));
                int headroomExternal = MAX_FE_BUFFER - storedFe;
                int neededInternal = Math.min(maxInternalDraw, Math.max(1, (int) Math.ceil(headroomExternal / Math.max(0.1, ratio * eff))));
                int drainedInternal = WorldNetworkBridge.drainNetworkEnergyUpToFe(serverLevel, worldPosition, neededInternal);
                if (drainedInternal > 0) {
                    int producedExternalFe = Math.max(1, (int) Math.floor(drainedInternal * ratio * eff));
                    storedFe = Math.min(MAX_FE_BUFFER, storedFe + producedExternalFe);
                    setChanged();
                }
            }

            // 2. Push Forge Energy out to adjacent FE blocks
            if (storedFe > 0) {
                int budget = Math.min(storedFe, maxExternalFePerTick());
                for (Direction dir : Direction.values()) {
                    if (budget <= 0) {
                        break;
                    }
                    BlockPos nbPos = worldPosition.relative(dir);
                    if (!serverLevel.isLoaded(nbPos) || serverLevel.getBlockEntity(nbPos) instanceof FeAcInverterBlockEntity) {
                        continue;
                    }
                    EnergyHandler target = serverLevel.getCapability(Capabilities.Energy.BLOCK, nbPos, dir.getOpposite());
                    if (target != null) {
                        try (Transaction tx = Transaction.openRoot()) {
                            int accepted = target.insert(budget, tx);
                            if (accepted > 0) {
                                storedFe -= accepted;
                                budget -= accepted;
                                tx.commit();
                                setChanged();
                            }
                        }
                    }
                }
            }
        }

        boolean active = (mode == Mode.FE_TO_AC) ? hasAvailableSourceEnergy()
                : (lastBusVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V || storedFe > 0);
        MachineState nextState = active ? MachineState.RUNNING : MachineState.IDLE;
        if (machineState != nextState) {
            machineState = nextState;
            updateBlockStateFlags(active, false);
            setChanged();
        }
    }

    @Override
    public boolean hasAvailableSourceEnergy() {
        return isConfigEnabled() && enabled && lockoutReason == LockoutReason.NONE && mode == Mode.FE_TO_AC && storedFe > 0;
    }

    @Override
    public int drainSourceEnergyFe(int feEquivalentRequested) {
        if (!hasAvailableSourceEnergy() || feEquivalentRequested <= 0) {
            return 0;
        }
        int ratio = Math.max(1, SysCoreCommonConfig.fePerWattTick());
        double eff = Math.max(0.1, 1.0 - (SysCoreCommonConfig.inverterConversionLossPercent() / 100.0));
        int maxAcSupply = Math.max(1, (int) Math.round(HARD_MAX_WATTS / 20.0));
        int cappedReq = Math.min(feEquivalentRequested, maxAcSupply);

        // Delivering 1 internal SysCore FE requires ceil(ratio / eff) external FE from buffer
        double extCostPerUnit = ratio / eff;
        int maxAffordableUnits = (int) Math.floor(storedFe / extCostPerUnit);
        if (maxAffordableUnits <= 0) {
            // Allow draining remaining sliver for 1 unit if storedFe > 0
            if (storedFe >= ratio) {
                storedFe = 0;
                setChanged();
                return 1;
            }
            return 0;
        }
        int supplied = Math.min(cappedReq, maxAffordableUnits);
        int extCost = Math.min(storedFe, (int) Math.ceil(supplied * extCostPerUnit));
        storedFe -= extCost;
        setChanged();
        return supplied;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastBusVoltageV = result.busVoltageV();
        this.lastBusAmps = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz() > 0.0 ? result.busFrequencyHz() : NOMINAL_FREQUENCY_HZ;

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
        }
        setChanged();
    }

    public Component buildStatusMessage() {
        if (!isConfigEnabled()) {
            return Component.translatable("tooltip.syscore.fe_inverter.disabled");
        }
        if (lockoutReason != LockoutReason.NONE) {
            return Component.translatable("lockout.syscore." + lockoutReason.name().toLowerCase(Locale.ROOT));
        }
        String modeKey = mode == Mode.FE_TO_AC ? "ui.syscore.inverter.mode_fe_to_ac" : "ui.syscore.inverter.mode_ac_to_fe";
        return Component.translatable(modeKey)
                .append(Component.literal(String.format(Locale.ROOT, " | %.0f V | %.1f / 32.0 A | %d FE",
                        getDisplayVoltageV(), lastBusAmps, storedFe)));
    }

    @Override
    public String getNodeId() {
        return "fe_ac_inverter_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
    }

    @Override
    public PowerRole getRole() {
        return mode == Mode.FE_TO_AC ? PowerRole.SOURCE : PowerRole.CONSUMER;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return INVERTER_POWER_SPEC;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return FrequencyProfile.STANDARD_50HZ;
    }

    @Override
    public double getActivePowerWatts() {
        if (!isConfigEnabled() || !enabled || mode != Mode.AC_TO_FE || storedFe >= MAX_FE_BUFFER) {
            return 0.0;
        }
        double missingRatio = (double) (MAX_FE_BUFFER - storedFe) / (double) MAX_FE_BUFFER;
        return Math.min(HARD_MAX_WATTS, Math.max(230.0, HARD_MAX_WATTS * missingRatio));
    }

    @Override
    public double getActualFrequencyHz() {
        return NOMINAL_FREQUENCY_HZ;
    }

    @Override
    public boolean isEnabled() {
        return super.isEnabled() && isConfigEnabled();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore.fe_ac_inverter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new FeAcInverterMenu(menuTypeSupplier.get(), containerId, playerInventory, containerData, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("InverterMode", mode.name());
        output.putInt("StoredFe", storedFe);
        output.putDouble("LastBusVoltageV", lastBusVoltageV);
        output.putDouble("LastBusAmps", lastBusAmps);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String rawMode = input.getStringOr("InverterMode", Mode.FE_TO_AC.name());
        try {
            this.mode = Mode.valueOf(rawMode);
        } catch (IllegalArgumentException ignored) {
            this.mode = Mode.FE_TO_AC;
        }
        this.storedFe = Math.clamp(input.getIntOr("StoredFe", 0), 0, MAX_FE_BUFFER);
        this.lastBusVoltageV = Math.max(0.0, input.getDoubleOr("LastBusVoltageV", 0.0));
        this.lastBusAmps = Math.max(0.0, input.getDoubleOr("LastBusAmps", 0.0));
    }
}
