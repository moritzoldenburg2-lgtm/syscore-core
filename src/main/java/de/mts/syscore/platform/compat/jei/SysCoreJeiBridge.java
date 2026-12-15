package de.mts.syscore.platform.compat.jei;

import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeRegistry;
import net.neoforged.fml.ModList;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-hard-dependency JEI integration bridge exposing structured recipe descriptors
 * for all 5 Tier-1 machine types without failing compilation when JEI is absent.
 */
public final class SysCoreJeiBridge {

    public record JeiCategoryDescriptor(
            String categoryId,
            Tier1MachineType machineType,
            List<BlueprintRecipe> recipes
    ) {
    }

    private SysCoreJeiBridge() {
    }

    public static boolean isJeiLoaded() {
        return ModList.get() != null && ModList.get().isLoaded("jei");
    }

    public static Map<Tier1MachineType, JeiCategoryDescriptor> collectTier1RecipeCategories(RecipeRegistry registry) {
        Map<Tier1MachineType, JeiCategoryDescriptor> categories = new LinkedHashMap<>();
        for (Tier1MachineType type : Tier1MachineType.values()) {
            List<BlueprintRecipe> recipes = registry.getRecipesForMachine(type.getId());
            categories.put(type, new JeiCategoryDescriptor(
                    "syscore:" + type.getId(),
                    type,
                    recipes
            ));
        }
        return Collections.unmodifiableMap(categories);
    }
}
