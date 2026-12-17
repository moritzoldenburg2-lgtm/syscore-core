package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity;
import de.mts.syscore.platform.menu.FeAcInverterMenu;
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
 * Bidirectional Forge Energy (FE) &lt;-&gt; 230V AC Inverter / Rectifier ({@code syscore:fe_ac_inverter}).
 */
public class FeAcInverterBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<FeAcInverterBlockEntity>> blockEntityType;
    private final Supplier<? extends MenuType<FeAcInverterMenu>> menuType;

    public FeAcInverterBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<FeAcInverterBlockEntity>> blockEntityType,
            Supplier<? extends MenuType<FeAcInverterMenu>> menuType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        this.menuType = Objects.requireNonNull(menuType, "menuType");
    }

    public MenuType<FeAcInverterMenu> getMenuType() {
        return menuType.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FeAcInverterBlockEntity(blockEntityType.get(), pos, state, menuType);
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
            if (be instanceof FeAcInverterBlockEntity inv) {
                inv.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FeAcInverterBlockEntity inv) {
            player.openMenu(inv, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
