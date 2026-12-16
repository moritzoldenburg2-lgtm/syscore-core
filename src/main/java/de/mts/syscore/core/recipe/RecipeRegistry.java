package de.mts.syscore.core.recipe;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of primary and add-on alternative blueprint recipes for all SysCore machine types.
 * Automatically resolves Iron, Copper, and Gold Ingots & Raw Ores to Vanilla Minecraft items
 * and generates default processing & melting chains across all active Periodic Table metals.
 */
public class RecipeRegistry {

    private static final RecipeRegistry INSTANCE = createWithCoreDefaults();

    private final Map<String, BlueprintRecipe> recipesById = new LinkedHashMap<>();
    private final Map<String, List<BlueprintRecipe>> recipesByMachine = new LinkedHashMap<>();

    public static RecipeRegistry getInstance() {
        return INSTANCE;
    }

    public static RecipeRegistry createWithCoreDefaults() {
        RecipeRegistry registry = new RecipeRegistry();
        registry.loadCoreTier1Defaults();
        return registry;
    }

    public void register(BlueprintRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        recipesById.put(recipe.recipeId(), recipe);
        List<BlueprintRecipe> list = recipesByMachine.computeIfAbsent(recipe.machineTypeId(), k -> new ArrayList<>());
        list.removeIf(r -> r.recipeId().equals(recipe.recipeId()));
        list.add(recipe);
        list.sort(Comparator.comparingInt(BlueprintRecipe::priority).reversed()
                .thenComparing(BlueprintRecipe::recipeId));
    }

    public Optional<BlueprintRecipe> getById(String recipeId) {
        return Optional.ofNullable(recipesById.get(recipeId));
    }

    public List<BlueprintRecipe> getRecipesForMachine(String machineTypeId) {
        List<BlueprintRecipe> list = recipesByMachine.get(machineTypeId);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    public List<BlueprintRecipe> getAllRecipes() {
        return Collections.unmodifiableList(new ArrayList<>(recipesById.values()));
    }

    public Optional<BlueprintRecipe> findBestMatch(
            String machineTypeId,
            Map<String, Integer> availableInputs,
            Optional<String> pinnedRecipeId
    ) {
        Objects.requireNonNull(machineTypeId, "machineTypeId");
        if (pinnedRecipeId != null && pinnedRecipeId.isPresent()) {
            BlueprintRecipe pinned = recipesById.get(pinnedRecipeId.get());
            if (pinned != null
                    && pinned.machineTypeId().equals(machineTypeId)
                    && pinned.matchesInputs(availableInputs)) {
                return Optional.of(pinned);
            }
            return Optional.empty();
        }
        List<BlueprintRecipe> candidates = recipesByMachine.get(machineTypeId);
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        for (BlueprintRecipe recipe : candidates) {
            if (recipe.matchesInputs(availableInputs)) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    public void loadCoreTier1Defaults() {
        // Core non-metal & Vanilla resource conversion recipes
        register(new BlueprintRecipe(
                "syscore:crusher/coal_to_carbon_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("minecraft:coal", 1), Map.of("syscore:carbon_dust", 1), 80, 1000.0
        ));
        register(new BlueprintRecipe(
                "syscore:crusher/quartz_to_silicon_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("minecraft:quartz", 1), Map.of("syscore:silicon_dust", 1), 80, 1200.0
        ));
        register(new BlueprintRecipe(
                "syscore:plate_bender/carbon_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:carbon_dust", 2), Map.of("syscore:carbon_plate", 1), 100, 1800.0
        ));

        // Multi-ingredient alloying & semiconductor recipes
        register(new BlueprintRecipe(
                "syscore:electric_furnace/steel_ingot_alloy", "electric_furnace", SysCoreConstants.MOD_ID, 1,
                Map.of("minecraft:iron_ingot", 1, "syscore:carbon_dust", 1), Map.of("syscore:steel_ingot", 1), 160, 2400.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/universal_cable_400v", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_wire", 3, "syscore:iron_plate", 1),
                Map.of("syscore:universal_cable_400v", 4), 100, 2000.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/copper_data_cable", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_wire", 4, "syscore:silicon_ingot", 1),
                Map.of("syscore:copper_data_cable", 4), 100, 2000.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/silicon_wafer", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:silicon_ingot", 1), Map.of("syscore:silicon_wafer", 2), 120, 2000.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/bronze_dust", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_dust", 3, "syscore:tin_dust", 1), Map.of("syscore:bronze_dust", 4), 100, 1800.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/brass_dust", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_dust", 3, "syscore:zinc_dust", 1), Map.of("syscore:brass_dust", 4), 100, 1800.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/cupronickel_dust", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_dust", 1, "syscore:nickel_dust", 1), Map.of("syscore:cupronickel_dust", 2), 100, 1800.0
        ));

        // Dynamically generate Crusher, Electric Furnace, Plate Bender, Wiremill, and Bucket-Melting chains
        // across all active materials (resolving Iron, Copper, and Gold ORE & INGOT to Vanilla items).
        for (MaterialDefinition mat : MaterialRegistry.getInstance().getActiveMaterials()) {
            String id = mat.id();
            var forms = mat.forms();

            if (forms.contains(MaterialForm.ORE) && forms.contains(MaterialForm.DUST)) {
                String oreItem = MaterialRegistry.resolveItemId(id, MaterialForm.ORE);
                String dustItem = MaterialRegistry.resolveItemId(id, MaterialForm.DUST);
                int ticks = "sulfur".equals(id) ? 80 : 100;
                double watts = "sulfur".equals(id) ? 1000.0 : 1200.0;
                register(new BlueprintRecipe(
                        "syscore:crusher/" + id + "_ore_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of(oreItem, 1), Map.of(dustItem, 2), ticks, watts
                ));
            }

            if (forms.contains(MaterialForm.DUST) && forms.contains(MaterialForm.INGOT)) {
                String dustItem = MaterialRegistry.resolveItemId(id, MaterialForm.DUST);
                String ingotItem = MaterialRegistry.resolveItemId(id, MaterialForm.INGOT);
                register(new BlueprintRecipe(
                        "syscore:electric_furnace/" + id + "_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                        Map.of(dustItem, 1), Map.of(ingotItem, 1), 100, 2400.0
                ));
            }

            if (forms.contains(MaterialForm.INGOT) && forms.contains(MaterialForm.PLATE)) {
                String ingotItem = MaterialRegistry.resolveItemId(id, MaterialForm.INGOT);
                String plateItem = MaterialRegistry.resolveItemId(id, MaterialForm.PLATE);
                int ticks = "steel".equals(id) ? 120 : (mat.atomicNumber() == 0 ? 90 : 80);
                register(new BlueprintRecipe(
                        "syscore:plate_bender/" + id + "_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                        Map.of(ingotItem, 1), Map.of(plateItem, 1), ticks, 1600.0
                ));
            }

            if (forms.contains(MaterialForm.INGOT) && forms.contains(MaterialForm.WIRE)) {
                String ingotItem = MaterialRegistry.resolveItemId(id, MaterialForm.INGOT);
                String wireItem = MaterialRegistry.resolveItemId(id, MaterialForm.WIRE);
                int ticks = "steel".equals(id) ? 90 : 80;
                double watts = "steel".equals(id) ? 1600.0 : 1400.0;
                register(new BlueprintRecipe(
                        "syscore:wiremill/" + id + "_wire", "wiremill", SysCoreConstants.MOD_ID, 0,
                        Map.of(ingotItem, 1), Map.of(wireItem, 2), ticks, watts
                ));
            }

            if (forms.contains(MaterialForm.INGOT) && forms.contains(MaterialForm.FLUID)) {
                String ingotItem = MaterialRegistry.resolveItemId(id, MaterialForm.INGOT);
                String bucketItem = MaterialRegistry.resolveItemId(id, MaterialForm.FLUID);
                register(new BlueprintRecipe(
                        "syscore:electric_furnace/melt_" + id + "_bucket", "electric_furnace", SysCoreConstants.MOD_ID, 1,
                        Map.of(ingotItem, 1, "minecraft:bucket", 1), Map.of(bucketItem, 1), 120, 2400.0
                ));
            }
        }
    }
}
