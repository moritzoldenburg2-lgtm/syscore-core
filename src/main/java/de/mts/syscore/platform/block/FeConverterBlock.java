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

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(
            BlockState state,
            net.minecraft.world.level.Level level,
            BlockPos pos,
            net.minecraft.world.entity.player.Player player,
            net.minecraft.world.phys.BlockHitResult hitResult
    ) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FeConverterBlockEntity conv) {
            if (!conv.isEnabled()) {
                conv.setEnabled(true);
                conv.setTargetFrequencyHz(50.0);
            } else if (Math.abs(conv.getTargetFrequencyHz() - 50.0) < 0.5) {
                conv.setTargetFrequencyHz(60.0);
            } else if (Math.abs(conv.getTargetFrequencyHz() - 60.0) < 0.5) {
                conv.setTargetFrequencyHz(45.0);
            } else {
                conv.setEnabled(false);
            }
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                de.mts.syscore.platform.network.WorldNetworkBridge.recomputeAround(serverLevel, pos);
            }
            String status = conv.isEnabled()
                    ? String.format(java.util.Locale.ROOT, "FE-400V Converter: ON (400V | %.1f Hz)", conv.getTargetFrequencyHz())
                    : "FE-400V Converter: OFF";
            player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(status));
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }
}

