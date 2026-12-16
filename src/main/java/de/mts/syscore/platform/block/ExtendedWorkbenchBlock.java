package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Persistent 3x3 Extended Workbench block connecting to adjacent chests on North/South/East/West sides,
 * visually rendering items lying flat on top of the workbench, and opening the Tinkers-style 3-panel UI.
 */
public class ExtendedWorkbenchBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<ExtendedWorkbenchBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<ExtendedWorkbenchMenu>> menuType;

    public ExtendedWorkbenchBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<ExtendedWorkbenchBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<ExtendedWorkbenchMenu>> menuType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public MenuType<ExtendedWorkbenchMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ExtendedWorkbenchBlockEntity(blockEntityType.get(), pos, state, menuType);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ExtendedWorkbenchBlockEntity wb) {
            wb.refreshStatusFlags();
            player.openMenu(wb, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block neighborBlock,
            @Nullable Orientation orientation,
            boolean movedByPiston
    ) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ExtendedWorkbenchBlockEntity wb) {
            wb.refreshStatusFlags();
        }
    }
}
