package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 4-Port Basic Network Switch ({@code syscore:basic_network_switch}, Tier 2):
 * Connects up to 4 point-to-point {@code copper_data_cable} lines without {@code CABLE_SPLIT_ERROR}
 * ({@code 4 Gbit/s} backplane limit, {@code 1.0 ms} hop latency).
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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BasicNetworkSwitchBlockEntity sw) {
            player.sendOverlayMessage(sw.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }
}
