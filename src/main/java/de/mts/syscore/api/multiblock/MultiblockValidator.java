package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.DirectionAxis;
import de.mts.syscore.api.NodePos;

import java.util.function.Function;

/**
 * SPI for add-on specific multiblock validation rules (e.g. transformer core tier, bushing voltage).
 * Pure Java: the world is accessed through a block-id lookup only.
 */
@ApiStatus.Stable
@FunctionalInterface
public interface MultiblockValidator {

    /** Default rule set: every pattern requirement must match its block id. */
    MultiblockValidator PATTERN_ONLY = (pattern, controller, facing, world) -> {
        StructureIndex index = new StructureIndex();
        index.registerStructure(controller, pattern, facing);
        return index.validate(controller, world);
    };

    MultiblockValidationResult validate(MultiblockPattern pattern, NodePos controller, DirectionAxis facing,
                                        Function<NodePos, String> worldBlockLookup);
}
