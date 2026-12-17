package de.mts.syscore.registry.rubber;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Strippable Rubber Tree log block ({@code rubber_log} / {@code rubber_wood}).
 */
public class RubberLogBlock extends RotatedPillarBlock {

    private final @Nullable Supplier<? extends Block> strippedTarget;

    public RubberLogBlock(Properties properties, @Nullable Supplier<? extends Block> strippedTarget) {
        super(properties);
        this.strippedTarget = strippedTarget;
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.AXE_STRIP && strippedTarget != null) {
            Block target = strippedTarget.get();
            BlockState base = target.defaultBlockState();
            if (base.hasProperty(AXIS)) {
                return base.setValue(AXIS, state.getValue(AXIS));
            }
            return base;
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }
}
