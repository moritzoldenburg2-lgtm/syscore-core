package de.mts.syscore.core.crafting;

import de.mts.syscore.core.manual.ManualChapter;
import de.mts.syscore.core.manual.ManualRegistry;
import org.junit.jupiter.api.Test;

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
