package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 6-port managed L2 network switch block (4000 Mbit/s backplane).
 */
public class BasicNetworkSwitchBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<BasicNetworkSwitchBlockEntity>> blockEntityType;

    public BasicNetworkSwitchBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<BasicNetworkSwitchBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasicNetworkSwitchBlockEntity(blockEntityType.get(), pos, state);
    }
}
