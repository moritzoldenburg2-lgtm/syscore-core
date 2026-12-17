package de.mts.syscore.platform.block;

import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Single-block Tier-1 machine block parameterized by {@link Tier1MachineType}.
 */
public class Tier1MachineBlock extends AbstractSysCoreBlock {

    private final Tier1MachineType machineType;
    private final Supplier<? extends BlockEntityType<Tier1MachineBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<Tier1MachineMenu>> menuType;

    public Tier1MachineBlock(
            Properties properties,
            Tier1MachineType machineType,
            Supplier<? extends BlockEntityType<Tier1MachineBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<Tier1MachineMenu>> menuType
    ) {
        super(properties);
        this.machineType = Objects.requireNonNull(machineType, "machineType");
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public Tier1MachineType getMachineType() {
        return machineType;
    }

    public MenuType<Tier1MachineMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Tier1MachineBlockEntity(blockEntityType.get(), pos, state, machineType, menuType);
    }

    @Override
    public @Nullable <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type
    ) {
        if (level.isClientSide() || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof Tier1MachineBlockEntity machineBe) {
                machineBe.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(
            net.minecraft.world.item.ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            net.minecraft.world.InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (stack.getItem() instanceof de.mts.syscore.platform.item.WrenchItem) {
            return InteractionResult.PASS;
        }
        if (!stack.isEmpty() && level.getBlockEntity(pos) instanceof Tier1MachineBlockEntity machineBe) {
            if (machineBe.tryInteractWithFluidContainer(player, hand, stack)) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Tier1MachineBlockEntity machineBe) {
            player.openMenu(machineBe, buf -> buf.writeVarInt(machineBe.getMachineType().ordinal()));
        }
        return InteractionResult.SUCCESS;
    }
}

