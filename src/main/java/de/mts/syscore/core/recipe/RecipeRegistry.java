package de.mts.syscore.core.recipe;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.element.SmeltingTier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure-Java registry of primary and add-on alternative blueprint recipes for SysCore Tier-1 machines,
 * dynamically populated from {@link ChemicalElement} and {@link OreMaterial}.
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
        register(new BlueprintRecipe(
                "syscore:crusher/iron_ore_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("minecraft:raw_iron", 1), Map.of("syscore:iron_dust", 2), 100, 1200.0
        ));
        register(new BlueprintRecipe(
                "syscore:crusher/coal_to_graphite_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("minecraft:coal", 1), Map.of("syscore:graphite_dust", 1), 80, 1000.0
        ));
        register(new BlueprintRecipe(
                "syscore:electric_furnace/quartz_carbothermic_silicon", "electric_furnace", SysCoreConstants.MOD_ID, 2,
                Map.of("minecraft:quartz", 2, "syscore:graphite_dust", 1),
                Map.of("syscore:silicon_dust", 2), 120, 2400.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/universal_cable_400v", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_wire", 3, "syscore:iron_plate", 1),
                Map.of("syscore:universal_cable_400v", 4), 100, 2000.0
        ));
        register(new BlueprintRecipe(
                "syscore:assembler/copper_data_cable", "assembler", SysCoreConstants.MOD_ID, 0,
                Map.of("syscore:copper_wire", 4, "syscore:silicon_dust", 1),
                Map.of("syscore:copper_data_cable", 4), 100, 2000.0
        ));

        for (OreMaterial ore : OreMaterial.values()) {
            if (!ore.element().has(ElementForm.DUST)) {
                continue;
            }
            String dustId = ore.element().resolveItemId(ElementForm.DUST);
            if (ore.hasStoneOre()) {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + ore.stoneBlockId() + "_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of("syscore:" + ore.stoneBlockId(), 1), Map.of(dustId, 2), 100, 1200.0
                ));
            }
            if (ore.hasDeepslateOre()) {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + ore.deepslateBlockId() + "_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of("syscore:" + ore.deepslateBlockId(), 1), Map.of(dustId, 2), 100, 1200.0
                ));
            }
        }

        // Pillar 1 & 4: Compound Mineral crushing + Dried Kelp ash + Early-game Sn/Pb/Zn Electric Furnace fallbacks
        register(new BlueprintRecipe(
                "syscore:crusher/dried_kelp_to_kelp_ash", "crusher", SysCoreConstants.MOD_ID, 0,
                Map.of("minecraft:dried_kelp", 4), Map.of("syscore:kelp_ash", 1), 40, 800.0
        ));
        for (de.mts.syscore.registry.mineral.CompoundMineral min : de.mts.syscore.registry.mineral.CompoundMineral.values()) {
            if (min.isEvaporite()) {
                continue;
            }
            String dustId = min.fullDustId();
            if (min.hasStoneBlock()) {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + min.stoneBlockId() + "_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of("syscore:" + min.stoneBlockId(), 1), Map.of(dustId, 2), 100, 2000.0
                ));
            }
            if (min.hasDeepslateBlock()) {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + min.deepslateBlockId() + "_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of("syscore:" + min.deepslateBlockId(), 1), Map.of(dustId, 2), 100, 2000.0
                ));
            }
            if (min.depositKind() == de.mts.syscore.registry.mineral.CompoundMineral.DepositKind.CRYSTAL_ORE) {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + min.rawOrCrystalItemId() + "_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                        Map.of(min.fullRawOrCrystalId(), 1), Map.of(dustId, 1), 60, 1200.0
                ));
            } else {
                register(new BlueprintRecipe(
                        "syscore:crusher/" + min.rawOrCrystalItemId() + "_3to4_dust", "crusher", SysCoreConstants.MOD_ID, -1,
                        Map.of(min.fullRawOrCrystalId(), 3), Map.of(dustId, 4), 80, 1800.0
                ));
            }
        }
        Map<de.mts.syscore.registry.mineral.CompoundMineral, String> earlyFallbackIngots = Map.of(
                de.mts.syscore.registry.mineral.CompoundMineral.CASSITERITE, "syscore:tin_ingot",
                de.mts.syscore.registry.mineral.CompoundMineral.GALENA, "syscore:lead_ingot",
                de.mts.syscore.registry.mineral.CompoundMineral.SPHALERITE, "syscore:zinc_ingot"
        );
        earlyFallbackIngots.forEach((min, ingotId) -> {
            register(new BlueprintRecipe(
                    "syscore:electric_furnace/" + min.rawOrCrystalItemId() + "_fallback", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                    Map.of(min.fullRawOrCrystalId(), 1), Map.of(ingotId, 1), 100, 2000.0
            ));
            register(new BlueprintRecipe(
                    "syscore:electric_furnace/" + min.dustItemId() + "_fallback", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                    Map.of(min.fullDustId(), 1), Map.of(ingotId, 1), 100, 2000.0
            ));
        });

        for (ChemicalElement el : ChemicalElement.values()) {
            String eid = el.id();

            if (el.has(ElementForm.DUST)) {
                String dustId = el.resolveItemId(ElementForm.DUST);
                if (el.has(ElementForm.RAW)) {
                    String rawId = el.resolveItemId(ElementForm.RAW);
                    register(new BlueprintRecipe(
                            "syscore:crusher/raw_" + eid + "_3to4_dust", "crusher", SysCoreConstants.MOD_ID, -1,
                            Map.of(rawId, 3), Map.of(dustId, 4), 100, 1200.0
                    ));
                }
                if (el.has(ElementForm.CRYSTAL)) {
                    String crystalId = el.resolveItemId(ElementForm.CRYSTAL);
                    register(new BlueprintRecipe(
                            "syscore:crusher/" + eid + "_crystal_to_dust", "crusher", SysCoreConstants.MOD_ID, 0,
                            Map.of(crystalId, 1), Map.of(dustId, 1), 60, 1200.0
                    ));
                }
            }

            if (el.has(ElementForm.DUST) && el.has(ElementForm.INGOT)) {
                boolean canSmelt = el.smeltingTier() == SmeltingTier.FURNACE
                        || el.smeltingTier() == SmeltingTier.BLAST_ONLY
                        || (el.smeltingTier() == SmeltingTier.ARC_FURNACE && !ChemicalElement.requireArcFurnaceForRefractories);
                if (canSmelt) {
                    register(new BlueprintRecipe(
                            "syscore:electric_furnace/" + eid + "_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 0,
                            Map.of(el.resolveItemId(ElementForm.DUST), 1),
                            Map.of(el.resolveItemId(ElementForm.INGOT), 1), 100, 2400.0
                    ));
                }
            }

            if (el.smeltingTier() == SmeltingTier.ARC_FURNACE && el.has(ElementForm.PELLET) && el.has(ElementForm.INGOT)) {
                register(new BlueprintRecipe(
                        "syscore:electric_furnace/sinter_" + eid + "_ingot", "electric_furnace", SysCoreConstants.MOD_ID, 2,
                        Map.of(el.resolveItemId(ElementForm.PELLET), 2, "syscore:carbon_electrode", 1),
                        Map.of(el.resolveItemId(ElementForm.INGOT), 1), 160, 2400.0
                ));
            }

            if (el.has(ElementForm.INGOT) && el.has(ElementForm.MOLTEN)) {
                register(new BlueprintRecipe(
                        "syscore:electric_furnace/melt_" + eid + "_bucket", "electric_furnace", SysCoreConstants.MOD_ID, 1,
                        Map.of(el.resolveItemId(ElementForm.INGOT), 1, "minecraft:bucket", 1),
                        Map.of(el.resolveItemId(ElementForm.MOLTEN), 1), 120, 2400.0
                ));
            }

            if (el.has(ElementForm.INGOT) && el.has(ElementForm.PLATE)) {
                register(new BlueprintRecipe(
                        "syscore:plate_bender/" + eid + "_plate", "plate_bender", SysCoreConstants.MOD_ID, 0,
                        Map.of(el.resolveItemId(ElementForm.INGOT), 1),
                        Map.of(el.resolveItemId(ElementForm.PLATE), 1), 80, 1600.0
                ));
            }
            if (el.has(ElementForm.PLATE) && el.has(ElementForm.FOIL)) {
                register(new BlueprintRecipe(
                        "syscore:plate_bender/" + eid + "_foil", "plate_bender", SysCoreConstants.MOD_ID, 0,
                        Map.of(el.resolveItemId(ElementForm.PLATE), 1),
                        Map.of(el.resolveItemId(ElementForm.FOIL), 4), 60, 1200.0
                ));
            }

            var wf = el.wireForm();
            if (el.has(ElementForm.INGOT) && wf.isPresent()) {
                register(new BlueprintRecipe(
                        "syscore:wiremill/" + eid + "_wire", "wiremill", SysCoreConstants.MOD_ID, 0,
                        Map.of(el.resolveItemId(ElementForm.INGOT), 1),
                        Map.of(el.resolveItemId(wf.get()), 2), 80, 1600.0
                ));
            }

            if (el.has(ElementForm.PLATE) && el.has(ElementForm.ROD) && el.has(ElementForm.GEAR)) {
                register(new BlueprintRecipe(
                        "syscore:assembler/" + eid + "_gear", "assembler", SysCoreConstants.MOD_ID, 1,
                        Map.of(
                                el.resolveItemId(ElementForm.PLATE), 4,
                                el.resolveItemId(ElementForm.ROD), 1
                        ),
                        Map.of(el.resolveItemId(ElementForm.GEAR), 1), 100, 2400.0
                ));
            }
            if (wf.isPresent() && el.has(ElementForm.COIL)) {
                register(new BlueprintRecipe(
                        "syscore:assembler/" + eid + "_coil", "assembler", SysCoreConstants.MOD_ID, 1,
                        Map.of(el.resolveItemId(wf.get()), 8, "syscore:iron_rod", 1),
                        Map.of(el.resolveItemId(ElementForm.COIL), 1), 100, 2000.0
                ));
            }
            if (el.has(ElementForm.BOULE) && el.has(ElementForm.WAFER)) {
                register(new BlueprintRecipe(
                        "syscore:assembler/" + eid + "_wafer", "assembler", SysCoreConstants.MOD_ID, 0,
                        Map.of(el.resolveItemId(ElementForm.BOULE), 1),
                        Map.of(el.resolveItemId(ElementForm.WAFER), 8), 160, 2000.0
                ));
            }
            if (el.has(ElementForm.DUST) && el.has(ElementForm.ELECTRODE)) {
                register(new BlueprintRecipe(
                        "syscore:assembler/" + eid + "_electrode", "assembler", SysCoreConstants.MOD_ID, 0,
                        Map.of(el.resolveItemId(ElementForm.DUST), 4),
                        Map.of(el.resolveItemId(ElementForm.ELECTRODE), 1), 120, 2000.0
                ));
            }
        }
    }
}
