package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.DirectionAxis;
import de.mts.syscore.api.NodePos;

import java.util.List;
import java.util.function.Function;

/** SPI producing the AR build aid (ghost blocks) of a blueprint. Rendering is done centrally by the core. */
@ApiStatus.Stable
@FunctionalInterface
public interface ArBuildProvider {

    List<ArGhostBlock> ghostBlocks(IMultiblockBlueprint blueprint, NodePos controller, DirectionAxis facing,
                                   Function<NodePos, String> worldBlockLookup);
}
