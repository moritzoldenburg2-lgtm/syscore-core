package de.mts.syscore.core.recipe;

import de.mts.syscore.SysCoreConstants;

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
        // Crusher
        register(new BlueprintRecipe(
                "syscore:crusher/iron_ore_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:iron_ore", 1), Map.of("syscore:iron_dust", 2), 100, 1200.0
        ));
        register(new BlueprintRecipe(
                "syscore:crusher/copper_ore_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_ore", 1), Map.of("syscore:copper_dust", 2), 100, 1200.0
        ));
        register(new BlueprintRecipe(
                "syscore:crusher/tin_ore_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:tin_ore", 1), Map.of("syscore:tin_dust", 2), 100, 1200.0
        ));

        // Plate Bender
        register(new BlueprintRecipe(
                "syscore:plate_bender/iron_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:iron_ingot", 1), Map.of("syscore:iron_plate", 1), 80, 1600.0
        ));
        register(new BlueprintRecipe(
                "syscore:plate_bender/copper_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_ingot", 1), Map.of("syscore:copper_plate", 1), 80, 1600.0
        ));
        register(new BlueprintRecipe(
                "syscore:plate_bender/steel_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:steel_ingot", 1), Map.of("syscore:steel_plate", 1), 120, 1600.0
        ));

        // Wiremill
        register(new BlueprintRecipe(
                "syscore:wiremill/copper_wire", "wiremill", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_ingot", 1), Map.of("syscore:copper_wire", 2), 80, 1400.0
        ));
        register(new BlueprintRecipe(
                "syscore:wiremill/aluminum_wire", "wiremill", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:aluminum_ingot", 1), Map.of("syscore:aluminum_wire", 2), 80, 1400.0
        ));
        register(new BlueprintRecipe(
                "syscore:wiremill/gold_wire", "wiremill", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:gold_ingot", 1), Map.of("syscore:gold_wire", 2), 80, 1400.0
        ));

        // Electric Furnace
        register(new BlueprintRecipe(
                "syscore:electric_furnace/iron_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:iron_dust", 1), Map.of("syscore:iron_ingot", 1), 100, 2400.0
        ));
        register(new BlueprintRecipe(
                "syscore:electric_furnace/copper_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_dust", 1), Map.of("syscore:copper_ingot", 1), 100, 2400.0
        ));
        register(new BlueprintRecipe(
                "syscore:electric_furnace/steel_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:iron_ingot", 1, "syscore:carbon_dust", 1), Map.of("syscore:steel_ingot", 1), 160, 2400.0
        ));

        // Assembler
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
    }
}
