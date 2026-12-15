package de.mts.syscore.core.multiblock;

import de.mts.syscore.core.api.NodePos;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Immutable validation diff powering AR Vision (green/blue/red overlays) and server Auto-Build.
 */
public record MultiblockValidationResult(
        boolean valid,
        Set<NodePos> matchedPositions,
        Map<NodePos, String> missingPositions,
        Map<NodePos, String> wrongBlockPositions
) {
    public MultiblockValidationResult {
        matchedPositions = matchedPositions == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(matchedPositions));
        missingPositions = missingPositions == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(missingPositions));
        wrongBlockPositions = wrongBlockPositions == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(wrongBlockPositions));
    }
}
