package de.mts.syscore.registry.rubber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Latex-bearing Rubber Tree trunk segment ({@code syscore:rubber_resin_log}) with {@link #HAS_RESIN}
 * and horizontal {@link #FACING}. Regenerates resin over time via {@link #randomTick}.
 */
public class RubberResinLogBlock extends Block {

    public static final BooleanProperty HAS_RESIN = BooleanProperty.create("has_resin");
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private final @Nullable Supplier<? extends Block> strippedTarget;

    public RubberResinLogBlock(Properties properties, @Nullable Supplier<? extends Block> strippedTarget) {
        super(properties.randomTicks());
        this.strippedTarget = strippedTarget;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HAS_RESIN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_RESIN);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(HAS_RESIN, true);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(HAS_RESIN) && random.nextInt(5) == 0) {
            level.setBlock(pos, state.setValue(HAS_RESIN, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.AXE_STRIP && strippedTarget != null) {
            Block target = strippedTarget.get();
            BlockState base = target.defaultBlockState();
            if (base.hasProperty(RotatedPillarBlock.AXIS)) {
                return base.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            }
            return base;
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
