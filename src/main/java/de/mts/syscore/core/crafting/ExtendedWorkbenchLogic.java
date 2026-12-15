package de.mts.syscore.core.crafting;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java logic for the persistent 3x3 Extended Workbench that plans missing ingredient pulls
 * from adjacent inventories.
 */
public class ExtendedWorkbenchLogic {

    private final String[] grid = new String[9];

    public String getSlot(int index) {
        validateIndex(index);
        return grid[index];
    }

    public void setSlot(int index, String itemId) {
        validateIndex(index);
        grid[index] = (itemId == null || itemId.isBlank()) ? null : itemId;
    }

    public String[] getGridSnapshot() {
        return Arrays.copyOf(grid, grid.length);
    }

    public Map<String, Integer> getGridCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String itemId : grid) {
            if (itemId != null && !itemId.isBlank()) {
                counts.merge(itemId, 1, Integer::sum);
            }
        }
        return Collections.unmodifiableMap(counts);
    }

    /**
     * Computes how many of each missing ingredient should be pulled from adjacent inventories
     * to satisfy {@code recipeRequirements} given what is already in {@code gridCounts}.
     * Returns an empty map if adjacent inventories cannot cover the missing items.
     */
    public Map<String, Integer> computePullPlan(
            Map<String, Integer> recipeRequirements,
            Map<String, Integer> gridCounts,
            List<Map<String, Integer>> adjacentInventories
    ) {
        Objects.requireNonNull(recipeRequirements, "recipeRequirements");
        Map<String, Integer> safeGrid = gridCounts == null ? Collections.emptyMap() : gridCounts;
        List<Map<String, Integer>> safeAdj = adjacentInventories == null ? Collections.emptyList() : adjacentInventories;

        Map<String, Integer> totalAdjacent = new LinkedHashMap<>();
        for (Map<String, Integer> inv : safeAdj) {
            if (inv == null) {
                continue;
            }
            for (Map.Entry<String, Integer> entry : inv.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    totalAdjacent.merge(entry.getKey(), entry.getValue(), Integer::sum);
                }
            }
        }

        Map<String, Integer> pullPlan = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> req : recipeRequirements.entrySet()) {
            String itemId = req.getKey();
            int needed = req.getValue();
            int inGrid = safeGrid.getOrDefault(itemId, 0);
            int missing = Math.max(0, needed - inGrid);
            if (missing == 0) {
                continue;
            }
            int availableAdjacent = totalAdjacent.getOrDefault(itemId, 0);
            if (availableAdjacent < missing) {
                return Collections.emptyMap();
            }
            pullPlan.put(itemId, missing);
        }
        return Collections.unmodifiableMap(pullPlan);
    }

    private static void validateIndex(int index) {
        if (index < 0 || index >= 9) {
            throw new IndexOutOfBoundsException("Grid slot index must be 0..8, got: " + index);
        }
    }
}
