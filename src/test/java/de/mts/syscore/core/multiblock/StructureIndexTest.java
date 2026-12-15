package de.mts.syscore.core.multiblock;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.NodePos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StructureIndexTest {

    @Test
    void cabinet1x2AndRotationAndOutsideChangesIgnored() {
        List<PatternRequirement> reqs = List.of(
                new PatternRequirement(new NodePos(0, 0, 0), Set.of("syscore:cabinet_base"), "syscore:cabinet_base", true, false, Map.of()),
                new PatternRequirement(new NodePos(0, 1, 0), Set.of("syscore:cabinet_top"), "syscore:cabinet_top", false, false, Map.of()),
                new PatternRequirement(new NodePos(1, 0, 0), Set.of("syscore:cabinet_side"), "syscore:cabinet_side", false, true, Map.of())
        );
        MultiblockPattern pattern = new MultiblockPattern("syscore:cabinet_1x2", 2, 2, 1, reqs);

        NodePos origin = new NodePos(10, 64, 10);
        // EAST rotates (1,0,0) -> (0,0,1)
        Map<NodePos, PatternRequirement> eastResolved = pattern.resolveWorldPositions(origin, DirectionAxis.EAST);
        assertTrue(eastResolved.containsKey(new NodePos(10, 64, 11)));
        // SOUTH rotates (1,0,0) -> (-1,0,0)
        assertTrue(pattern.resolveWorldPositions(origin, DirectionAxis.SOUTH).containsKey(new NodePos(9, 64, 10)));
        // WEST rotates (1,0,0) -> (0,0,-1)
        assertTrue(pattern.resolveWorldPositions(origin, DirectionAxis.WEST).containsKey(new NodePos(10, 64, 9)));

        StructureIndex index = new StructureIndex();
        index.registerStructure(origin, pattern, DirectionAxis.NORTH);

        assertTrue(index.findAffectedControllers(new NodePos(50, 64, 50)).isEmpty());
        assertEquals(Set.of(origin), index.findAffectedControllers(new NodePos(10, 65, 10)));

        Map<NodePos, String> world = new HashMap<>();
        world.put(new NodePos(10, 64, 10), "syscore:cabinet_base");
        world.put(new NodePos(11, 64, 10), "minecraft:dirt"); // wrong block
        // (10,65,10) missing (air)

        MultiblockValidationResult res = index.validate(origin, p -> world.getOrDefault(p, "minecraft:air"));
        assertFalse(res.valid());
        assertEquals(Set.of(new NodePos(10, 64, 10)), res.matchedPositions());
        assertEquals("syscore:cabinet_top", res.missingPositions().get(new NodePos(10, 65, 10)));
        assertEquals("syscore:cabinet_side", res.wrongBlockPositions().get(new NodePos(11, 64, 10)));
    }

    @Test
    void large17x20x4MultiblockAndBottomToTopAutoBuildOrdering() {
        List<PatternRequirement> reqs = new ArrayList<>();
        reqs.add(new PatternRequirement(new NodePos(0, 0, 0), Set.of("syscore:controller"), "syscore:controller", true, false, Map.of()));
        reqs.add(new PatternRequirement(new NodePos(16, 19, 3), Set.of("syscore:casing"), "syscore:casing", false, false, Map.of()));
        reqs.add(new PatternRequirement(new NodePos(5, 2, 1), Set.of("syscore:casing"), "syscore:casing", false, false, Map.of()));
        reqs.add(new PatternRequirement(new NodePos(2, 0, 1), Set.of("syscore:casing"), "syscore:casing", false, false, Map.of()));

        MultiblockPattern huge = new MultiblockPattern("syscore:refinery_17x20", 17, 20, 4, reqs);
        NodePos origin = new NodePos(0, 10, 0);
        StructureIndex index = new StructureIndex();
        index.registerStructure(origin, huge, DirectionAxis.NORTH);

        Map<NodePos, String> world = new HashMap<>();
        world.put(origin, "syscore:controller");

        MultiblockValidationResult res = index.validate(origin, p -> world.getOrDefault(p, "minecraft:air"));
        assertFalse(res.valid());
        assertEquals(3, res.missingPositions().size());

        // Bottom-to-top ordering must pick Y=10 (2,10,1) before Y=12 (5,12,1) and Y=29 (16,29,3)
        Map.Entry<NodePos, String> first = index.nextAutoBuildTarget(res).orElseThrow();
        assertEquals(new NodePos(2, 10, 1), first.getKey());
    }
}
