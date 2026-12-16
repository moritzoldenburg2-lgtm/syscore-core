package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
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
 * Deterministic 400V-powered Autocrafter block executing locked 3x3 patterns.
 */
public class AutocrafterBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<AutocrafterBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<AutocrafterMenu>> menuType;

    public AutocrafterBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<AutocrafterBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<AutocrafterMenu>> menuType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public MenuType<AutocrafterMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutocrafterBlockEntity(blockEntityType.get(), pos, state, menuType);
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
            if (be instanceof AutocrafterBlockEntity crafter) {
                crafter.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AutocrafterBlockEntity crafter) {
            player.openMenu(crafter);
        }
        return InteractionResult.SUCCESS;
    }
}
