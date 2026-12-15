package de.mts.syscore.core.multiblock;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.NodePos;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Event-driven spatial bounding-box index for formed and watched multiblock controllers.
 * Eliminates tick-based structure polling by filtering block-change events to affected bounding boxes.
 */
public class StructureIndex {

    private record IndexedStructure(
            NodePos controllerPos,
            MultiblockPattern pattern,
            DirectionAxis facing,
            Map<NodePos, PatternRequirement> worldPositions,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        boolean contains(NodePos pos) {
            return pos.x() >= minX && pos.x() <= maxX
                    && pos.y() >= minY && pos.y() <= maxY
                    && pos.z() >= minZ && pos.z() <= maxZ;
        }
    }

    private static final Comparator<NodePos> BOTTOM_TO_TOP_ORDER = Comparator
            .comparingInt(NodePos::y)
            .thenComparingInt(NodePos::z)
            .thenComparingInt(NodePos::x);

    private final Map<NodePos, IndexedStructure> structures = new LinkedHashMap<>();

    public void registerStructure(NodePos controllerPos, MultiblockPattern pattern, DirectionAxis facing) {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(facing, "facing");

        Map<NodePos, PatternRequirement> worldPositions = pattern.resolveWorldPositions(controllerPos, facing);
        int minX = controllerPos.x(), maxX = controllerPos.x();
        int minY = controllerPos.y(), maxY = controllerPos.y();
        int minZ = controllerPos.z(), maxZ = controllerPos.z();

        for (NodePos pos : worldPositions.keySet()) {
            minX = Math.min(minX, pos.x());
            maxX = Math.max(maxX, pos.x());
            minY = Math.min(minY, pos.y());
            maxY = Math.max(maxY, pos.y());
            minZ = Math.min(minZ, pos.z());
            maxZ = Math.max(maxZ, pos.z());
        }

        structures.put(controllerPos, new IndexedStructure(
                controllerPos, pattern, facing, worldPositions, minX, minY, minZ, maxX, maxY, maxZ
        ));
    }

    public void unregisterStructure(NodePos controllerPos) {
        Objects.requireNonNull(controllerPos, "controllerPos");
        structures.remove(controllerPos);
    }

    public Set<NodePos> findAffectedControllers(NodePos changedBlockPos) {
        Objects.requireNonNull(changedBlockPos, "changedBlockPos");
        if (structures.isEmpty()) {
            return Collections.emptySet();
        }
        Set<NodePos> affected = new LinkedHashSet<>();
        for (IndexedStructure entry : structures.values()) {
            if (entry.contains(changedBlockPos)) {
                affected.add(entry.controllerPos());
            }
        }
        return Collections.unmodifiableSet(affected);
    }

    public MultiblockValidationResult validate(NodePos controllerPos, Function<NodePos, String> worldBlockLookup) {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(worldBlockLookup, "worldBlockLookup");

        IndexedStructure entry = structures.get(controllerPos);
        if (entry == null) {
            return new MultiblockValidationResult(false, Collections.emptySet(), Collections.emptyMap(), Collections.emptyMap());
        }

        Set<NodePos> matched = new LinkedHashSet<>();
        Map<NodePos, String> missing = new LinkedHashMap<>();
        Map<NodePos, String> wrong = new LinkedHashMap<>();

        for (Map.Entry<NodePos, PatternRequirement> reqEntry : entry.worldPositions().entrySet()) {
            NodePos pos = reqEntry.getKey();
            PatternRequirement req = reqEntry.getValue();
            String actualBlockId = worldBlockLookup.apply(pos);

            if (req.matchesBlock(actualBlockId)) {
                matched.add(pos);
            } else if (actualBlockId == null || actualBlockId.isEmpty() || "minecraft:air".equals(actualBlockId)) {
                missing.put(pos, req.displayBlockId());
            } else {
                wrong.put(pos, req.displayBlockId());
            }
        }

        boolean valid = missing.isEmpty() && wrong.isEmpty() && !matched.isEmpty();
        return new MultiblockValidationResult(valid, matched, missing, wrong);
    }

    public Optional<Map.Entry<NodePos, String>> nextAutoBuildTarget(MultiblockValidationResult result) {
        Objects.requireNonNull(result, "result");
        if (result.missingPositions().isEmpty()) {
            return Optional.empty();
        }
        return result.missingPositions().entrySet().stream()
                .min(Map.Entry.comparingByKey(BOTTOM_TO_TOP_ORDER));
    }
}
