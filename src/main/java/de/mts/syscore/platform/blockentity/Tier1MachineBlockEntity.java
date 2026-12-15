package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.machine.Tier1MachineLogic;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.platform.audio.MachineAudioHook;
import de.mts.syscore.platform.block.Tier1MachineBlock;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * BlockEntity adapter wrapping {@link Tier1MachineLogic}, exposing an {@link ItemStacksResourceHandler}
 * (2 input slots + 2 output slots), ContainerData telemetry sync, audio/VFX transition hooks,
 * and ValueInput/ValueOutput persistence.
 */
public class Tier1MachineBlockEntity extends AbstractSysCoreBlockEntity implements MenuProvider {

    public static final int SLOT_COUNT = 4; // 0-1 input, 2-3 output

    private final Tier1MachineType machineType;
    private final Tier1MachineLogic logic;
    private final @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier;
    private final ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(SLOT_COUNT);

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(logic.getProgressTicks());
                case 1 -> logic.getTargetTicks();
                case 2 -> logic.getMachineState().ordinal();
                case 3 -> logic.getLockoutReason().ordinal();
                case 4 -> (int) Math.round(lastVoltageV);
                case 5 -> (int) Math.round(lastCurrentA * 10.0);
                case 6 -> (int) Math.round(logic.getLastFrequencyHz() * 10.0);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative telemetry
        }

        @Override
        public int getCount() {
            return Tier1MachineMenu.DATA_COUNT;
        }
    };

    public Tier1MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb.getMachineType() : Tier1MachineType.CRUSHER,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb::getMenuType : null
        );
    }

    public Tier1MachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            Tier1MachineType machineType,
            @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.machineType = machineType;
        this.menuTypeSupplier = menuTypeSupplier;
        this.logic = new Tier1MachineLogic(
                machineType.getId() + "_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ(),
                machineType
        );
    }

    public Tier1MachineType getMachineType() {
        return machineType;
    }

    public Tier1MachineLogic getLogic() {
        return logic;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return inventory;
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public void applyPowerSolveResult(PowerSolveResult result) {
        MachineState previous = logic.getMachineState();
        logic.applyPowerState(result);
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.machineState = logic.getMachineState();
        this.lockoutReason = logic.getLockoutReason();

        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);

        if (level != null && !level.isClientSide() && previous != this.machineState) {
            MachineAudioHook.onStateTransition(level, worldPosition, previous, this.machineState, result.busFrequencyHz());
            if (level instanceof ServerLevel serverLevel
                    && (this.machineState == MachineState.LOCKOUT || this.machineState == MachineState.TRIPPED)) {
                VfxEventType vfx = (this.lockoutReason == LockoutReason.OVERCURRENT)
                        ? VfxEventType.ELECTRICAL_ARC
                        : VfxEventType.OVERLOAD_SMOKE;
                VfxDispatcher.dispatch(serverLevel, worldPosition, vfx, 1.0f);
            }
        }
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore." + machineType.getId());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new Tier1MachineMenu(menuTypeSupplier.get(), containerId, playerInventory, inventory, containerData);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.serialize(output.child("Inventory"));
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putDouble("LastCurrentA", lastCurrentA);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::deserialize);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.lastCurrentA = input.getDoubleOr("LastCurrentA", 0.0);
        this.logic.setEnabled(this.enabled);
    }
}
