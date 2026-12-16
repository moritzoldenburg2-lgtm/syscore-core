package de.mts.syscore.platform.block;

import de.mts.syscore.platform.blockentity.CreativePowerSourceBlockEntity;
import de.mts.syscore.platform.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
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
 * Creative/Test 400V 3-phase calibration power source with selectable frequency presets (45 / 50 / 60 / 70 Hz).
 */
public class CreativePowerSourceBlock extends AbstractSysCoreBlock {

    private final Supplier<? extends BlockEntityType<CreativePowerSourceBlockEntity>> blockEntityType;

    public CreativePowerSourceBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<CreativePowerSourceBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativePowerSourceBlockEntity(blockEntityType.get(), pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CreativePowerSourceBlockEntity src) {
            double hz = src.cycleFrequencyPreset();
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.6f, (float) (hz / 50.0));
            player.sendOverlayMessage(src.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }
}
