package de.mts.syscore.core.crafting;

import de.mts.syscore.core.api.DirectionAxis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java logic for the persistent 3x3 Extended Workbench:
 * - Stores the 3x3 crafting grid
 * - Connects strictly to horizontal cardinal adjacent inventories (NORTH, EAST, SOUTH, WEST)
 * - Plans missing ingredient pulls across connected chests
 * - Stores up to 8 structured RecipePresets containing both the 3x3 input items AND the resulting output item & count.
 */
public class ExtendedWorkbenchLogic {

    public static final int GRID_SIZE = 9;
    public static final int MAX_PRESETS = 8;
    public static final int ADJ_MAX_COLS = 9;
    public static final int ADJ_MAX_ROWS = 6;
    public static final int ADJ_VISIBLE_SLOTS = ADJ_MAX_COLS * ADJ_MAX_ROWS; // 54 slots = full Double Chest without scrolling

    public record AdjacentGridShape(int cols, int rows, int startCol, int panelWidth, int panelHeight, boolean scrollable) {
    }

    /**
     * Computes the exact zero-scroll container shape for adjacent inventories (1x3 Furnace, 1x5 Hopper,
     * 3x3 Dispenser/Dropper, 9x3 Single/Ender Chest/Barrel, 9x6 Double Chest).
     */
    public static AdjacentGridShape computeAdjacentGridShape(int totalSlots) {
        if (totalSlots <= 0) {
            return new AdjacentGridShape(0, 0, 9, 116, 118, false);
        }
        int cols;
        int rows;
        if (totalSlots <= 3) {
            cols = totalSlots;
            rows = 1;
        } else if (totalSlots == 5) {
            cols = 5;
            rows = 1;
        } else if (totalSlots == 9) {
            cols = 3;
            rows = 3;
        } else {
            cols = Math.min(ADJ_MAX_COLS, totalSlots);
            rows = Math.min(ADJ_MAX_ROWS, (totalSlots + cols - 1) / cols);
        }
        int startCol = ADJ_MAX_COLS - cols;
        boolean scrollable = totalSlots > ADJ_VISIBLE_SLOTS;
        int panelWidth = 16 + cols * 18;
        int panelHeight = 35 + rows * 18 + (scrollable ? 20 : 0);
        return new AdjacentGridShape(cols, rows, startCol, panelWidth, panelHeight, scrollable);
    }

    public static final List<DirectionAxis> ALLOWED_CHEST_SIDES = List.of(
            DirectionAxis.NORTH,
            DirectionAxis.EAST,
            DirectionAxis.SOUTH,
            DirectionAxis.WEST
    );

    /**
     * Immutable recipe preset capturing the 3x3 input item IDs as well as the resulting output item ID and count.
     */
    public record RecipePreset(String[] inputGrid, String outputItemId, int outputCount) {

        public static final RecipePreset EMPTY = new RecipePreset(new String[GRID_SIZE], "", 0);

        public RecipePreset {
            String[] copy = new String[GRID_SIZE];
            if (inputGrid != null) {
                for (int i = 0; i < Math.min(GRID_SIZE, inputGrid.length); i++) {
                    String id = inputGrid[i];
                    copy[i] = (id == null || id.isBlank()) ? "" : id.trim();
                }
            } else {
                Arrays.fill(copy, "");
            }
            inputGrid = copy;
            outputItemId = (outputItemId == null || outputItemId.isBlank()) ? "" : outputItemId.trim();
            outputCount = outputItemId.isEmpty() ? 0 : Math.max(1, outputCount);
        }

        public boolean isEmpty() {
            for (String s : inputGrid) {
                if (s != null && !s.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        public String slot(int index) {
            validateIndex(index);
            return inputGrid[index];
        }

        /**
         * Returns an ordered map of input itemId -> required count across the 3x3 grid.
         */
        public Map<String, Integer> summarizeInputs() {
            Map<String, Integer> summary = new LinkedHashMap<>();
            for (String id : inputGrid) {
                if (id != null && !id.isEmpty()) {
                    summary.merge(id, 1, Integer::sum);
                }
            }
            return Collections.unmodifiableMap(summary);
        }

        public String serialize() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < GRID_SIZE; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(inputGrid[i] == null ? "" : inputGrid[i]);
            }
            sb.append('|').append(outputItemId).append('|').append(outputCount);
            return sb.toString();
        }

        public static RecipePreset deserialize(String raw) {
            if (raw == null || raw.isBlank()) {
                return EMPTY;
            }
            String[] sections = raw.split("\\|", -1);
            String[] slotParts = sections[0].split(",", -1);
            String[] slots = new String[GRID_SIZE];
            for (int i = 0; i < GRID_SIZE; i++) {
                slots[i] = i < slotParts.length ? slotParts[i] : "";
            }
            String outId = sections.length > 1 ? sections[1] : "";
            int outCnt = 0;
            if (sections.length > 2) {
                try {
                    outCnt = Integer.parseInt(sections[2].trim());
                } catch (NumberFormatException ignored) {
                    outCnt = 0;
                }
            }
            return new RecipePreset(slots, outId, outCnt);
        }
    }

    private final String[] grid = new String[GRID_SIZE];
    private final RecipePreset[] presets = new RecipePreset[MAX_PRESETS];

    public ExtendedWorkbenchLogic() {
        Arrays.fill(presets, RecipePreset.EMPTY);
    }

    public static boolean isAllowedChestSide(DirectionAxis side) {
        return side != null && ALLOWED_CHEST_SIDES.contains(side);
    }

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

    public void savePreset(int presetIndex, String[] inputSlots, String outputItemId, int outputCount) {
        validatePresetIndex(presetIndex);
        RecipePreset candidate = new RecipePreset(inputSlots, outputItemId, outputCount);
        presets[presetIndex] = candidate.isEmpty() ? RecipePreset.EMPTY : candidate;
    }

    public void setPreset(int presetIndex, RecipePreset preset) {
        validatePresetIndex(presetIndex);
        presets[presetIndex] = (preset == null || preset.isEmpty()) ? RecipePreset.EMPTY : preset;
    }

    public void clearPreset(int presetIndex) {
        validatePresetIndex(presetIndex);
        presets[presetIndex] = RecipePreset.EMPTY;
    }

    public RecipePreset getPreset(int presetIndex) {
        validatePresetIndex(presetIndex);
        return presets[presetIndex];
    }

    /**
     * Filters a directional inventory map to strictly horizontal sides (NORTH, EAST, SOUTH, WEST)
     * and computes the missing ingredient pull plan.
     */
    public Map<String, Integer> computeDirectionalPullPlan(
            Map<String, Integer> recipeRequirements,
            Map<String, Integer> gridCounts,
            Map<DirectionAxis, Map<String, Integer>> directionalInventories
    ) {
        List<Map<String, Integer>> horizontalOnly = new ArrayList<>(4);
        if (directionalInventories != null) {
            Map<DirectionAxis, Map<String, Integer>> ordered = new EnumMap<>(DirectionAxis.class);
            ordered.putAll(directionalInventories);
            for (DirectionAxis side : ALLOWED_CHEST_SIDES) {
                Map<String, Integer> inv = ordered.get(side);
                if (inv != null && !inv.isEmpty()) {
                    horizontalOnly.add(inv);
                }
            }
        }
        return computePullPlan(recipeRequirements, gridCounts, horizontalOnly);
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
        if (index < 0 || index >= GRID_SIZE) {
            throw new IndexOutOfBoundsException("Grid slot index must be 0..8, got: " + index);
        }
    }

    private static void validatePresetIndex(int index) {
        if (index < 0 || index >= MAX_PRESETS) {
            throw new IndexOutOfBoundsException("Preset index must be 0..7, got: " + index);
        }
    }
}
