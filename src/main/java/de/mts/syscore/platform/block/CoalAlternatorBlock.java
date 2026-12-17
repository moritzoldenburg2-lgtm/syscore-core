package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.CoalAlternatorBlockEntity;
import de.mts.syscore.platform.menu.CoalAlternatorMenu;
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
 * Survival Base Power Source: 230V AC / 50Hz / 16A Coal Alternator ({@code syscore:coal_alternator_230v}).
 */
public class CoalAlternatorBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<CoalAlternatorBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<CoalAlternatorMenu>> menuType;

    public CoalAlternatorBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<CoalAlternatorBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<CoalAlternatorMenu>> menuType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public MenuType<CoalAlternatorMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoalAlternatorBlockEntity(blockEntityType.get(), pos, state, menuType);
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
            if (be instanceof CoalAlternatorBlockEntity alt) {
                alt.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CoalAlternatorBlockEntity alt) {
            player.openMenu(alt, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
