package de.mts.syscore.platform.block;

import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity;
import de.mts.syscore.platform.item.WrenchItem;
import de.mts.syscore.platform.menu.ProcessMachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Single-block Tier-1 (400V / 50Hz) chemical, thermal, cryogenic, and nuclear Process Machine block
 * parameterized by {@link ProcessMachineType}.
 */
public class ProcessMachineBlock extends AbstractSysCoreBlock {

    private final ProcessMachineType machineType;
    private final Supplier<? extends BlockEntityType<ProcessMachineBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<ProcessMachineMenu>> menuType;

    public ProcessMachineBlock(
            Properties properties,
            ProcessMachineType machineType,
            Supplier<? extends BlockEntityType<ProcessMachineBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<ProcessMachineMenu>> menuType
    ) {
        super(properties);
        this.machineType = Objects.requireNonNull(machineType, "machineType");
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public ProcessMachineType getMachineType() {
        return machineType;
    }

    public MenuType<ProcessMachineMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProcessMachineBlockEntity(blockEntityType.get(), pos, state, machineType, menuType);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type
    ) {
        if (level.isClientSide() || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof ProcessMachineBlockEntity processBe) {
                processBe.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (stack.getItem() instanceof WrenchItem) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof ProcessMachineBlockEntity processBe) {
            if (!stack.isEmpty() && processBe.tryInteractWithFluidContainer(player, hand, stack, hitResult.getDirection())) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ProcessMachineBlockEntity processBe) {
            if (player.isShiftKeyDown()) {
                net.minecraft.core.Direction face = hitResult.getDirection();
                ProcessMachineBlockEntity.FluidSideMode mode = processBe.cycleFluidSideMode(face);
                level.playSound(null, pos, de.mts.syscore.platform.registry.ModSounds.RELAY_CLICK.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.2f);
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        "diagnostic.syscore.fluid_port_mode",
                        face.getName().toUpperCase(java.util.Locale.ROOT),
                        net.minecraft.network.chat.Component.translatable("ui.syscore.fluid_side." + mode.id())
                ));
                return InteractionResult.SUCCESS;
            }
            player.openMenu(processBe, buf -> buf.writeVarInt(machineType.ordinal()));
        }
        return InteractionResult.SUCCESS;
    }
}
