package de.mts.syscore.core.recipe;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Priority-aware industrial blueprint recipe supporting add-on overrides.
 */
public record BlueprintRecipe(
        String recipeId,
        String machineTypeId,
        String sourceModId,
        int priority,
        Map<String, Integer> itemInputs,
        Map<String, Integer> itemOutputs,
        int baseDurationTicks,
        double basePowerWatts
) {
    public BlueprintRecipe {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(machineTypeId, "machineTypeId");
        Objects.requireNonNull(sourceModId, "sourceModId");
        if (baseDurationTicks <= 0) {
            throw new IllegalArgumentException("baseDurationTicks must be > 0");
        }
        if (basePowerWatts < 0.0) {
            throw new IllegalArgumentException("basePowerWatts must be >= 0");
        }
        itemInputs = itemInputs == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(itemInputs));
        itemOutputs = itemOutputs == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(itemOutputs));
    }

    public boolean matchesInputs(Map<String, Integer> availableInputs) {
        if (availableInputs == null) {
            return itemInputs.isEmpty();
        }
        for (Map.Entry<String, Integer> req : itemInputs.entrySet()) {
            if (availableInputs.getOrDefault(req.getKey(), 0) < req.getValue()) {
                return false;
            }
        }
        return true;
    }
}
