package de.mts.syscore.platform.compat.emi;

import de.mts.syscore.core.recipe.RecipeCatalogService;
import de.mts.syscore.core.recipe.RecipeCatalogService.CatalogEntry;
import net.neoforged.fml.ModList;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-hard-dependency EMI integration bridge exposing all 11 SysCore Tier-1 & Process workstations,
 * workstation catalysts, and full multi-IO recipe trees (items, fluids, gases, FE, and duration ticks).
 */
public final class SysCoreEmiBridge {

    public record EmiWorkstationCategory(
            String categoryId,
            String workstationBlockId,
            List<CatalogEntry> recipes
    ) {
    }

    private SysCoreEmiBridge() {
    }

    public static boolean isEmiLoaded() {
        try {
            return ModList.get() != null && ModList.get().isLoaded("emi");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Map<String, EmiWorkstationCategory> collectAllWorkstationCategories(RecipeCatalogService catalog) {
        Map<String, EmiWorkstationCategory> categories = new LinkedHashMap<>();
        for (String workstationId : RecipeCatalogService.ALL_SYSCORE_WORKSTATIONS) {
            List<CatalogEntry> list = catalog.findForWorkstation(workstationId);
            categories.put(workstationId, new EmiWorkstationCategory(
                    workstationId,
                    workstationId,
                    list
            ));
        }
        return Collections.unmodifiableMap(categories);
    }
}
