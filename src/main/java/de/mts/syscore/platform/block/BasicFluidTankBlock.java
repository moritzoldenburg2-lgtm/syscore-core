package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.BasicFluidTankBlockEntity;
import de.mts.syscore.platform.item.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Tier-1 16,000 mB universal Fluid & Gas Tank supporting direct hand transfers with Buckets,
 * Cryo Buckets, reusable Gas Canisters, and Elemental Ampoules, as well as pipe automation.
 */
public class BasicFluidTankBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<BasicFluidTankBlockEntity>> blockEntityType;

    public BasicFluidTankBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<BasicFluidTankBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasicFluidTankBlockEntity(blockEntityType.get(), pos, state);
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
        if (level.getBlockEntity(pos) instanceof BasicFluidTankBlockEntity tank) {
            if (!stack.isEmpty() && tank.tryInteractWithContainer(player, hand, stack)) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(tank.buildStatusMessage());
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BasicFluidTankBlockEntity tank) {
            player.sendOverlayMessage(tank.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }
}
