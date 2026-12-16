package de.mts.syscore.core.crafting;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.crafting.ExtendedWorkbenchLogic.RecipePreset;
import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualRegistry;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CraftingLogicTest {

    @Test
    void extendedWorkbenchPlansPullFromAdjacentInventories() {
        ExtendedWorkbenchLogic wb = new ExtendedWorkbenchLogic();
        wb.setSlot(0, "syscore:iron_plate");
        wb.setSlot(1, "syscore:copper_wire");

        Map<String, Integer> recipeReq = Map.of("syscore:iron_plate", 3, "syscore:copper_wire", 2);
        List<Map<String, Integer>> adjacent = List.of(
                Map.of("syscore:iron_plate", 5),
                Map.of("syscore:copper_wire", 4)
        );

        Map<String, Integer> pullPlan = wb.computePullPlan(recipeReq, wb.getGridCounts(), adjacent);
        assertEquals(2, pullPlan.get("syscore:iron_plate"));
        assertEquals(1, pullPlan.get("syscore:copper_wire"));
    }

    @Test
    void extendedWorkbenchConnectsOnlyNorthEastSouthWestAndIgnoresUpDown() {
        assertTrue(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.NORTH));
        assertTrue(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.EAST));
        assertTrue(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.SOUTH));
        assertTrue(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.WEST));
        assertFalse(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.UP));
        assertFalse(ExtendedWorkbenchLogic.isAllowedChestSide(DirectionAxis.DOWN));

        ExtendedWorkbenchLogic wb = new ExtendedWorkbenchLogic();
        Map<DirectionAxis, Map<String, Integer>> onlyVertical = new EnumMap<>(DirectionAxis.class);
        onlyVertical.put(DirectionAxis.UP, Map.of("syscore:steel_plate", 10));
        onlyVertical.put(DirectionAxis.DOWN, Map.of("syscore:copper_wire", 10));

        // Vertical chests (UP/DOWN) must NOT satisfy workbench pulls
        Map<String, Integer> verticalPlan = wb.computeDirectionalPullPlan(
                Map.of("syscore:steel_plate", 2, "syscore:copper_wire", 1),
                wb.getGridCounts(),
                onlyVertical
        );
        assertTrue(verticalPlan.isEmpty());

        // Horizontal chests (NORTH + WEST) satisfy workbench pulls
        Map<DirectionAxis, Map<String, Integer>> horizontal = new EnumMap<>(onlyVertical);
        horizontal.put(DirectionAxis.NORTH, Map.of("syscore:steel_plate", 4));
        horizontal.put(DirectionAxis.WEST, Map.of("syscore:copper_wire", 3));

        Map<String, Integer> horizontalPlan = wb.computeDirectionalPullPlan(
                Map.of("syscore:steel_plate", 2, "syscore:copper_wire", 1),
                wb.getGridCounts(),
                horizontal
        );
        assertEquals(2, horizontalPlan.get("syscore:steel_plate"));
        assertEquals(1, horizontalPlan.get("syscore:copper_wire"));
    }

    @Test
    void recipePresetsPersistInputsSummarizeIngredientsAndStoreOutput() {
        ExtendedWorkbenchLogic wb = new ExtendedWorkbenchLogic();
        String[] pattern = {
                "syscore:steel_plate", "syscore:copper_wire", "syscore:steel_plate",
                "syscore:copper_wire", "minecraft:crafting_table", "syscore:copper_wire",
                "syscore:steel_plate", "syscore:steel_plate", "syscore:steel_plate"
        };
        wb.savePreset(0, pattern, "syscore:extended_workbench", 1);

        RecipePreset saved = wb.getPreset(0);
        assertFalse(saved.isEmpty());
        assertEquals("syscore:extended_workbench", saved.outputItemId());
        assertEquals(1, saved.outputCount());

        Map<String, Integer> inputSummary = saved.summarizeInputs();
        assertEquals(5, inputSummary.get("syscore:steel_plate"));
        assertEquals(3, inputSummary.get("syscore:copper_wire"));
        assertEquals(1, inputSummary.get("minecraft:crafting_table"));

        // Round-trip serialization preserves all 9 input slots plus output item & count
        String serialized = saved.serialize();
        RecipePreset restored = RecipePreset.deserialize(serialized);
        assertEquals("syscore:extended_workbench", restored.outputItemId());
        assertEquals(1, restored.outputCount());
        assertEquals(5, restored.summarizeInputs().get("syscore:steel_plate"));

        // Backward-compatible deserialization of legacy 9-slot CSV format
        RecipePreset legacy = RecipePreset.deserialize("minecraft:iron_ingot,,minecraft:iron_ingot,,,,,,");
        assertFalse(legacy.isEmpty());
        assertEquals(2, legacy.summarizeInputs().get("minecraft:iron_ingot"));
        assertEquals("", legacy.outputItemId());

        wb.clearPreset(0);
        assertTrue(wb.getPreset(0).isEmpty());
    }

    @Test
    void autocrafterCraftsDeterministicallyAndHaltsWhenOutputFull() {
        AutocrafterLogic crafter = new AutocrafterLogic();
        crafter.setPattern(Map.of("syscore:copper_wire", 2, "syscore:iron_plate", 1), "syscore:cable", 4);

        Map<String, Integer> in = new HashMap<>(Map.of("syscore:copper_wire", 4, "syscore:iron_plate", 2));
        Map<String, Integer> out = new HashMap<>();

        assertTrue(crafter.tryCraft(in, out, 6));
        assertEquals(4, out.get("syscore:cable"));
        // Next craft would reach 8 > maxOutputStack (6) -> must halt
        assertFalse(crafter.tryCraft(in, out, 6));
        assertEquals(2, in.get("syscore:copper_wire"));
    }

    @Test
    void manualRegistryLoadsBilingualJsonWithFallback() {
        ManualRegistry manual = new ManualRegistry();
        String enJson = """
                {
                  "chapterId": "01_intro",
                  "namespace": "syscore",
                  "sortOrder": 1,
                  "title": "Getting Started",
                  "category": "basics",
                  "pages": [
                    { "title": "Welcome", "body": "Hello SysCore", "iconItemId": "syscore:syscore_manual" }
                  ]
                }
                """;
        String deJson = """
                {
                  "chapterId": "01_intro",
                  "namespace": "syscore",
                  "sortOrder": 1,
                  "title": "Einstieg",
                  "category": "basics",
                  "pages": [
                    { "title": "Willkommen", "body": "Hallo SysCore" }
                  ]
                }
                """;
        manual.loadFromJson("en_us", enJson);
        manual.loadFromJson("de_de", deJson);

        List<ManualChapter> deChapters = manual.getChapters("de_de");
        assertEquals(1, deChapters.size());
        assertEquals("Einstieg", deChapters.get(0).title());

        // Missing language falls back to en_us
        List<ManualChapter> frFallback = manual.getChapters("fr_fr");
        assertEquals(1, frFallback.size());
        assertEquals("Getting Started", frFallback.get(0).title());
    }
}
