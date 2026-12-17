package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.NodePos;

/**
 * One projected position of a blueprint.
 *
 * @param layer      zero-based vertical layer relative to the lowest pattern layer
 * @param layerCount total number of layers of the pattern
 */
@ApiStatus.Stable
public record ArGhostBlock(NodePos pos, String expectedBlockId, String actualBlockId, ArGhostState state,
                           int layer, int layerCount) {
}
