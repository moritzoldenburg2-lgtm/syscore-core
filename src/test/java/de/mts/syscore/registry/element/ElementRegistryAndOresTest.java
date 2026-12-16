package de.mts.syscore.registry.element;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ElementRegistryAndOresTest {

    private static final Gson GSON = new Gson();
    private static final Path GEN_ROOT = Path.of("src/generated/resources");

    @Test
    void chemicalElementContainsExact51ElementsAndHonorsVanillaOverrides() {
        assertEquals(51, ChemicalElement.values().length, "Must define exact 51 technical elements");

        Map<ElementCategory, Long> byCategory = Arrays.stream(ChemicalElement.values())
                .collect(Collectors.groupingBy(ChemicalElement::category, Collectors.counting()));
        assertEquals(12L, byCategory.get(ElementCategory.BASE_METAL));
        assertEquals(11L, byCategory.get(ElementCategory.NOBLE_REFRACTORY));
        assertEquals(5L, byCategory.get(ElementCategory.SEMIMETAL));
        assertEquals(7L, byCategory.get(ElementCategory.REACTIVE_NUCLEAR));
        assertEquals(6L, byCategory.get(ElementCategory.NONMETAL));
        assertEquals(10L, byCategory.get(ElementCategory.GAS));

        // Vanilla overrides must be excluded from registeredForms() to prevent duplicate items
        assertFalse(ChemicalElement.IRON.registeredForms().contains(ElementForm.INGOT));
        assertFalse(ChemicalElement.IRON.registeredForms().contains(ElementForm.RAW));
        assertFalse(ChemicalElement.IRON.registeredForms().contains(ElementForm.NUGGET));
        assertTrue(ChemicalElement.IRON.has(ElementForm.INGOT));
        assertEquals("minecraft:iron_ingot", ChemicalElement.IRON.resolveItemId(ElementForm.INGOT));

        assertFalse(ChemicalElement.COPPER.registeredForms().contains(ElementForm.INGOT));
        assertTrue(ChemicalElement.COPPER.registeredForms().contains(ElementForm.NUGGET));
        assertEquals("syscore:copper_nugget", ChemicalElement.COPPER.resolveItemId(ElementForm.NUGGET));

        assertFalse(ChemicalElement.GOLD.registeredForms().contains(ElementForm.INGOT));
        assertFalse(ChemicalElement.GOLD.registeredForms().contains(ElementForm.NUGGET));

        // Fluid unit constants
        assertEquals(144, FluidUnits.INGOT_MB);
        assertEquals(16, FluidUnits.NUGGET_MB);
        assertEquals(1296, FluidUnits.STORAGE_BLOCK_MB);
        assertEquals(250, FluidUnits.AMPOULE_MB);
        assertEquals(10, FluidUnits.GAS_TO_CRYO_RATIO);
    }

    @Test
    void nativeOresWorldgenBoundsPlatinumAndOsmiumBelowYMinus16AndAssignsCommonTags() throws IOException {
        assertEquals(7, OreMaterial.values().length);
        int stoneCount = 0;
        int deepCount = 0;
        for (OreMaterial ore : OreMaterial.values()) {
            if (ore.hasStoneOre()) stoneCount++;
            if (ore.hasDeepslateOre()) deepCount++;
        }
        assertEquals(5, stoneCount, "Expected 5 Stone ore variants");
        assertEquals(7, deepCount, "Expected 7 Deepslate ore variants");

        // Verify Platinum & Osmium never spawn above Y = -16 (Osmium <= -32)
        for (String pfName : new String[]{"ore_platinum", "ore_platinum_deep", "ore_osmium"}) {
            Path pfPath = GEN_ROOT.resolve("data/syscore/worldgen/placed_feature/" + pfName + ".json");
            assertTrue(Files.exists(pfPath), "Missing PlacedFeature: " + pfPath);
            JsonObject pf = parseJson(pfPath);
            JsonArray placement = pf.getAsJsonArray("placement");
            int maxY = Integer.MAX_VALUE;
            for (var el : placement) {
                JsonObject mod = el.getAsJsonObject();
                if ("minecraft:height_range".equals(mod.get("type").getAsString())) {
                    maxY = mod.getAsJsonObject("height").getAsJsonObject("max_inclusive").get("absolute").getAsInt();
                }
            }
            assertTrue(maxY <= -16, pfName + " must never spawn above Y = -16, got max_inclusive=" + maxY);
            if ("ore_osmium".equals(pfName)) {
                assertTrue(maxY <= -32, "ore_osmium must never spawn above Y = -32, got max_inclusive=" + maxY);
            }
        }

        // Verify Platinum & Osmium ConfiguredFeatures target ONLY deepslate_ore_replaceables
        for (String cfName : new String[]{"ore_platinum", "ore_osmium"}) {
            JsonObject cf = parseJson(GEN_ROOT.resolve("data/syscore/worldgen/configured_feature/" + cfName + ".json"));
            JsonArray targets = cf.getAsJsonObject("config").getAsJsonArray("targets");
            assertEquals(1, targets.size(), cfName + " must only replace deepslate");
            assertEquals("minecraft:deepslate_ore_replaceables",
                    targets.get(0).getAsJsonObject().getAsJsonObject("target").get("tag").getAsString());
        }

        // Verify c:ores/*, c:ores_in_ground/*, c:ore_rates/*, UK aluminium aliases, and hazard tags
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ores.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ores_in_ground/stone.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ores_in_ground/deepslate.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ore_rates/singular.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/block/ore_rates/dense.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/item/ingots/aluminium.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/item/plates/aluminium.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/c/tags/fluid/fluids/molten_aluminium.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/syscore/tags/item/radioactive.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/syscore/tags/item/water_reactive.json")));
        assertTrue(Files.exists(GEN_ROOT.resolve("data/syscore/tags/fluid/cryogenic.json")));
    }

    @Test
    void gasFluidsHaveNoOpenWorldBlocksOrBucketsAndStarterProcessingChainsExist() {
        for (ChemicalElement el : ChemicalElement.values()) {
            if (el.has(ElementForm.GAS)) {
                String gasId = ElementForm.GAS.formatRegistryId(el.id());
                assertFalse(Files.exists(GEN_ROOT.resolve("assets/syscore/blockstates/" + gasId + "_block.json")),
                        "GAS fluid must not generate an open-world LiquidBlock: " + gasId);
                assertFalse(Files.exists(GEN_ROOT.resolve("assets/syscore/items/" + gasId + "_bucket.json")),
                        "GAS fluid must not generate a standard BucketItem: " + gasId);
            }
        }

        // Verify all 5 End-to-End Starter Reference Chains exist in generated machine recipes
        Path machineDir = GEN_ROOT.resolve("data/syscore/recipe/machine");
        assertTrue(Files.exists(machineDir.resolve("pulverizer/silver_ore_to_dust.json")));
        assertTrue(Files.exists(machineDir.resolve("wiremill/silver_wire.json")));
        assertTrue(Files.exists(machineDir.resolve("coiler/silver_coil.json")));
        assertTrue(Files.exists(machineDir.resolve("pulverizer/graphite_ore_to_dust.json")));
        assertTrue(Files.exists(machineDir.resolve("compactor/carbon_electrode.json")));
        assertTrue(Files.exists(machineDir.resolve("extruder/carbon_fiber.json")));
        assertTrue(Files.exists(machineDir.resolve("arc_furnace/quartz_carbothermic_silicon.json")));
        assertTrue(Files.exists(machineDir.resolve("crystal_grower/silicon_boule.json")));
        assertTrue(Files.exists(machineDir.resolve("precision_saw/silicon_wafer.json")));
        assertTrue(Files.exists(machineDir.resolve("pulverizer/deepslate_osmium_ore_to_dust.json")));
        assertTrue(Files.exists(machineDir.resolve("compactor/osmium_pellet.json")));
        assertTrue(Files.exists(machineDir.resolve("arc_furnace/sinter_osmium_ingot.json")));
        assertTrue(Files.exists(machineDir.resolve("air_separator/atmospheric_air_separation.json")));
    }

    private static JsonObject parseJson(Path path) throws IOException {
        return GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonObject.class);
    }
}
