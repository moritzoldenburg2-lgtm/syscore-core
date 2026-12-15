package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.FeConverterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * FE-to-400V/50Hz 3-phase converter block bridging external Forge/NeoForge Energy into SysCore.
 */
public class FeConverterBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<FeConverterBlockEntity>> blockEntityType;

    public FeConverterBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<FeConverterBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FeConverterBlockEntity(blockEntityType.get(), pos, state);
    }
}
