package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.MediumType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Entry point to flag a topology change; the {@link GridTopologyService} then recomputes cached routes lazily. */
@ApiStatus.Stable
public final class DirtyIndex {

    private DirtyIndex() {
    }

    /** Marks the topology of every medium in the level's dimension as changed. */
    public static void markDirty(Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        for (MediumType medium : MediumType.values()) {
            GridTopologyService.instance().markDirty(dimension, medium);
        }
    }

    public static void markDirty(Level level, BlockPos pos, MediumType medium) {
        if (level == null || level.isClientSide()) {
            return;
        }
        GridTopologyService.instance().markDirty(level.dimension().identifier().toString(), medium);
    }
}
