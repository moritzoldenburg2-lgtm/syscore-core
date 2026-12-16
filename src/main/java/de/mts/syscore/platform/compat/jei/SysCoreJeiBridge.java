package de.mts.syscore.platform.compat.jei;

import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeCatalogService;
import de.mts.syscore.core.recipe.RecipeCatalogService.CatalogEntry;
import de.mts.syscore.core.recipe.RecipeRegistry;
import net.neoforged.fml.ModList;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-hard-dependency JEI integration bridge exposing structured recipe descriptors
 * for all 11 SysCore Tier-1 & Process workstations (items, fluids, gases, FE, and ticks)
 * without failing compilation when JEI is absent on NeoForge 26.1.2.
 */
public final class SysCoreJeiBridge {

    public record JeiCategoryDescriptor(
            String categoryId,
            Tier1MachineType machineType,
            List<BlueprintRecipe> recipes
    ) {
    }

    public record JeiUnifiedCategoryDescriptor(
            String categoryId,
            String catalystBlockId,
            List<CatalogEntry> recipes
    ) {
    }

    private SysCoreJeiBridge() {
    }

    public static boolean isJeiLoaded() {
        try {
            return ModList.get() != null && ModList.get().isLoaded("jei");
        } catch (Throwable ignored) {
            return false;
        }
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

    /**
     * Collects full multi-IO (Item + Fluid + Gas + Energy + Duration) JEI category descriptors
     * across all 11 SysCore Tier-1 mechanical and chemical/cryo/nuclear workstations.
     */
    public static Map<String, JeiUnifiedCategoryDescriptor> collectAllWorkstationCategories(RecipeCatalogService catalog) {
        Map<String, JeiUnifiedCategoryDescriptor> categories = new LinkedHashMap<>();
        for (String workstationId : RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS) {
            List<CatalogEntry> list = catalog.findForWorkstation(workstationId);
            categories.put(workstationId, new JeiUnifiedCategoryDescriptor(
                    workstationId,
                    workstationId,
                    list
            ));
        }
        return Collections.unmodifiableMap(categories);
    }
}
