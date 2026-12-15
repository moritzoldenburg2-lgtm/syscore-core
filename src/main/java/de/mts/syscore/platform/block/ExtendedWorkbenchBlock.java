package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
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
 * Persistent 3x3 Extended Workbench block capable of pulling missing ingredients from adjacent inventories.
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
            player.openMenu(wb);
        }
        return InteractionResult.SUCCESS;
    }
}
