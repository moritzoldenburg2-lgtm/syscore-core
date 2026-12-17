package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.WaterPumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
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
 * Automatic Survival Water Pump ({@code syscore:water_pump}):
 * Passively extracts {@code 250 mB/t} (or {@code 500 mB/t} with 230V AC boost) from an infinite water source
 * directly below the block and auto-pushes into adjacent pipes, tanks, and machines.
 */
public class WaterPumpBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<WaterPumpBlockEntity>> blockEntityType;

    public WaterPumpBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<WaterPumpBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterPumpBlockEntity(blockEntityType.get(), pos, state);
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
            if (be instanceof WaterPumpBlockEntity pump) {
                pump.serverTick();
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
        if (stack.is(Items.BUCKET) && level.getBlockEntity(pos) instanceof WaterPumpBlockEntity pump) {
            if (!level.isClientSide() && pump.tryDrainBucket()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
                return InteractionResult.SUCCESS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WaterPumpBlockEntity pump) {
            player.sendOverlayMessage(pump.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }
}
