package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.SolidFuelGeneratorBlockEntity;
import de.mts.syscore.platform.item.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
 * Tier-1 standalone 400V / 50Hz 3-phase Solid Fuel Generator enabling self-contained Survival power generation
 * in {@code syscore-core} without requiring external FE generator mods.
 */
public class SolidFuelGeneratorBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<SolidFuelGeneratorBlockEntity>> blockEntityType;

    public SolidFuelGeneratorBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<SolidFuelGeneratorBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolidFuelGeneratorBlockEntity(blockEntityType.get(), pos, state);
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
            if (be instanceof SolidFuelGeneratorBlockEntity gen) {
                gen.serverTick();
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
        if (level.getBlockEntity(pos) instanceof SolidFuelGeneratorBlockEntity gen) {
            if (!stack.isEmpty() && gen.isFuel(stack)) {
                if (!level.isClientSide()) {
                    int inserted = gen.insertFuelFromHand(stack);
                    if (inserted > 0 && !player.getAbilities().instabuild) {
                        stack.shrink(inserted);
                    }
                    player.sendOverlayMessage(gen.buildStatusMessage());
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SolidFuelGeneratorBlockEntity gen) {
            player.sendOverlayMessage(gen.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }
}
