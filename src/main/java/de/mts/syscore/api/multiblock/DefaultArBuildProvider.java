package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.DirectionAxis;
import de.mts.syscore.api.NodePos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Compares the pattern against the world and classifies every position as correct, missing or wrong. */
@ApiStatus.Stable
public final class DefaultArBuildProvider implements ArBuildProvider {

    public static final DefaultArBuildProvider INSTANCE = new DefaultArBuildProvider();

    private DefaultArBuildProvider() {
    }

    @Override
    public List<ArGhostBlock> ghostBlocks(IMultiblockBlueprint blueprint, NodePos controller, DirectionAxis facing,
                                          Function<NodePos, String> worldBlockLookup) {
        Map<NodePos, PatternRequirement> resolved = blueprint.pattern().resolveWorldPositions(controller, facing);
        int minY = resolved.keySet().stream().mapToInt(NodePos::y).min().orElse(controller.y());
        int layerCount = blueprint.pattern().getHeightY();
        List<ArGhostBlock> out = new ArrayList<>(resolved.size());
        for (Map.Entry<NodePos, PatternRequirement> e : resolved.entrySet()) {
            String actual = worldBlockLookup.apply(e.getKey());
            ArGhostState state;
            if (e.getValue().matchesBlock(actual)) {
                state = ArGhostState.CORRECT;
            } else if (actual == null || actual.isEmpty() || "minecraft:air".equals(actual)) {
                state = ArGhostState.MISSING;
            } else {
                state = ArGhostState.WRONG;
            }
            out.add(new ArGhostBlock(e.getKey(), e.getValue().displayBlockId(), actual, state,
                    e.getKey().y() - minY, layerCount));
        }
        out.sort(Comparator.comparingInt((ArGhostBlock g) -> g.pos().y())
                .thenComparingInt(g -> g.pos().x()).thenComparingInt(g -> g.pos().z()));
        return out;
    }
}
