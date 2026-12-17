package de.mts.syscore.api.conduit;

import de.mts.syscore.api.ApiStatus;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Implemented by {@code Block}s next to a cable tray to tell the tray renderer and connection logic how the
 * cable docks. Blocks that do not implement it are treated as {@link CableTrayDockingProfile#FULL_BLOCK}.
 */
@ApiStatus.Stable
public interface ICableTrayDockable {

    CableTrayDockingProfile dockingProfile(BlockState state);

    /** World direction pointing from the block's front towards its back wall (the half-block is flush there). */
    Direction backDirection(BlockState state);
}
