package de.mts.syscore.core.multiblock;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.api.PortMode;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Single block requirement inside a multiblock pattern relative to the controller origin.
 */
public record PatternRequirement(
        NodePos relativeOffset,
        Set<String> acceptedBlockIds,
        String displayBlockId,
        boolean isController,
        boolean isHatch,
        Map<DirectionAxis, PortMode> defaultPorts
) {
    public PatternRequirement {
        Objects.requireNonNull(relativeOffset, "relativeOffset");
        Objects.requireNonNull(displayBlockId, "displayBlockId");
        acceptedBlockIds = (acceptedBlockIds == null || acceptedBlockIds.isEmpty())
                ? Collections.singleton(displayBlockId)
                : Collections.unmodifiableSet(new LinkedHashSet<>(acceptedBlockIds));
        if (defaultPorts == null || defaultPorts.isEmpty()) {
            defaultPorts = Collections.emptyMap();
        } else {
            EnumMap<DirectionAxis, PortMode> copy = new EnumMap<>(DirectionAxis.class);
            copy.putAll(defaultPorts);
            defaultPorts = Collections.unmodifiableMap(copy);
        }
    }

    public boolean matchesBlock(String blockId) {
        return blockId != null && acceptedBlockIds.contains(blockId);
    }
}
