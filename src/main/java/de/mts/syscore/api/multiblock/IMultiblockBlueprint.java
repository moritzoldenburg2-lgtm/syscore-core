package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.key.Key;

/** A multiblock structure that can be validated, projected by the AR goggles and auto-built. */
@ApiStatus.Stable
public interface IMultiblockBlueprint {

    Key id();

    MultiblockPattern pattern();

    /** Validation rules; defaults to a plain pattern match. */
    default MultiblockValidator validator() {
        return MultiblockValidator.PATTERN_ONLY;
    }

    /** Projection strategy for the AR goggles; defaults to {@link DefaultArBuildProvider}. */
    default ArBuildProvider arBuildProvider() {
        return DefaultArBuildProvider.INSTANCE;
    }

    default boolean isControllerBlock(String blockId) {
        return pattern().getRequirements().stream().anyMatch(r -> r.isController() && r.matchesBlock(blockId));
    }
}
