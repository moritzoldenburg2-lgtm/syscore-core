package de.mts.syscore.registry.element;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Data-driven definition of the 7 geologically authentic Native Elemental Ores
 * (5 Stone + 7 Deepslate = 12 ore blocks), linked directly to {@link ChemicalElement}.
 */
public enum OreMaterial {

    SILVER(
            "silver",
            ChemicalElement.SILVER,
            true,
            true,
            3.0f, 3.0f,
            4.5f, 3.0f,
            5.0f, 6.0f,
            "minecraft:needs_iron_tool",
            ElementForm.RAW,
            ElementForm.INGOT,
            1, 1,
            0, 0,
            0.7f,
            new int[]{0x4A5568, 0x7A889E, 0xB0BED1, 0xDCE6F2, 0xF7FAFF},
            new WorldgenRule("ore_silver", 7, 6, 0.2f, "trapezoid", -40, 48),
            List.of(new BiomeBoostRule("ore_silver_mountain", List.of("#minecraft:is_mountain", "minecraft:meadow"), 8, 4, 0.2f, "trapezoid", 16, 112))
    ),

    BISMUTH(
            "bismuth",
            ChemicalElement.BISMUTH,
            true,
            true,
            3.0f, 3.0f,
            4.5f, 3.0f,
            5.0f, 6.0f,
            "minecraft:needs_iron_tool",
            ElementForm.RAW,
            ElementForm.INGOT,
            1, 1,
            0, 0,
            0.7f,
            new int[]{0x3D2E42, 0x684F6E, 0x9E82A3, 0xC9B5CC, 0xF0E6F2},
            new WorldgenRule("ore_bismuth", 6, 4, 0.3f, "trapezoid", -48, 24),
            List.of(new BiomeBoostRule("ore_bismuth_caves", List.of("minecraft:lush_caves", "minecraft:dripstone_caves"), 6, 3, 0.3f, "trapezoid", -48, 16))
    ),

    ANTIMONY(
            "antimony",
            ChemicalElement.ANTIMONY,
            true,
            true,
            3.0f, 3.0f,
            4.5f, 3.0f,
            5.0f, 6.0f,
            "minecraft:needs_iron_tool",
            ElementForm.RAW,
            ElementForm.INGOT,
            1, 1,
            0, 0,
            0.7f,
            new int[]{0x2E3245, 0x4E5570, 0x7A83A3, 0xABB4D1, 0xD9E0F5},
            new WorldgenRule("ore_antimony", 5, 4, 0.3f, "uniform", -56, 8),
            List.of()
    ),

    PLATINUM(
            "platinum",
            ChemicalElement.PLATINUM,
            false,
            true,
            0.0f, 0.0f,
            5.5f, 6.0f,
            5.0f, 6.0f,
            "minecraft:needs_diamond_tool",
            ElementForm.RAW,
            ElementForm.INGOT,
            1, 1,
            0, 0,
            1.0f,
            new int[]{0x2B3A4A, 0x4C647D, 0x82A0BD, 0xBDD4E8, 0xF0F8FF},
            new WorldgenRule("ore_platinum", 4, 2, 0.5f, "trapezoid", -64, -16),
            List.of(new BiomeBoostRule("ore_platinum_deep", List.of("#minecraft:is_deep_ocean", "minecraft:stony_peaks"), 4, 2, 0.5f, "trapezoid", -64, -24))
    ),

    OSMIUM(
            "osmium",
            ChemicalElement.OSMIUM,
            false,
            true,
            0.0f, 0.0f,
            6.0f, 9.0f,
            9.0f, 12.0f,
            "minecraft:needs_diamond_tool",
            ElementForm.RAW,
            ElementForm.INGOT,
            1, 1,
            0, 0,
            1.2f,
            new int[]{0x1A2540, 0x293C66, 0x3E5C99, 0x668AD1, 0xA8C4F5},
            new WorldgenRule("ore_osmium", 3, 2, 0.7f, "trapezoid", -64, -32),
            List.of()
    ),

    GRAPHITE(
            "graphite",
            ChemicalElement.CARBON,
            true,
            true,
            3.0f, 3.0f,
            4.5f, 3.0f,
            5.0f, 6.0f,
            "minecraft:needs_stone_tool",
            ElementForm.CRYSTAL,
            ElementForm.CRYSTAL,
            1, 2,
            0, 2,
            0.3f,
            new int[]{0x1F242C, 0x323A46, 0x4B5668, 0x6D7B91, 0x9AA9BF},
            new WorldgenRule("ore_graphite", 10, 12, 0.0f, "trapezoid", -16, 96),
            List.of(new BiomeBoostRule("ore_graphite_mountain", List.of("#minecraft:is_mountain"), 12, 6, 0.0f, "trapezoid", 32, 160))
    ),

    SULFUR(
            "sulfur",
            ChemicalElement.SULFUR,
            true,
            true,
            3.0f, 3.0f,
            4.5f, 3.0f,
            5.0f, 6.0f,
            "minecraft:needs_stone_tool",
            ElementForm.CRYSTAL,
            ElementForm.CRYSTAL,
            2, 4,
            1, 3,
            0.5f,
            new int[]{0x665E18, 0x9C9424, 0xD4CC33, 0xEFEA5B, 0xFFFDA8},
            new WorldgenRule("ore_sulfur", 8, 7, 0.0f, "trapezoid", -64, 16),
            List.of(new BiomeBoostRule("ore_sulfur_geothermal", List.of("#minecraft:is_badlands", "minecraft:dripstone_caves"), 10, 5, 0.0f, "trapezoid", -64, 32))
    );

    public record WorldgenRule(
            String featureId,
            int veinSize,
            int countPerChunk,
            float airDiscardChance,
            String distribution,
            int minY,
            int maxY
    ) {
    }

    public record BiomeBoostRule(
            String featureId,
            List<String> biomeSelectors,
            int veinSize,
            int countPerChunk,
            float airDiscardChance,
            String distribution,
            int minY,
            int maxY
    ) {
    }

    private final String oreId;
    private final ChemicalElement element;
    private final boolean hasStoneOre;
    private final boolean hasDeepslateOre;
    private final float stoneHardness;
    private final float stoneResistance;
    private final float deepslateHardness;
    private final float deepslateResistance;
    private final float storageHardness;
    private final float storageResistance;
    private final String toolTierTag;
    private final ElementForm dropForm;
    private final ElementForm smeltedForm;
    private final int minDropCount;
    private final int maxDropCount;
    private final int minXp;
    private final int maxXp;
    private final float smeltXp;
    private final int[] jappaRamp5;
    private final WorldgenRule baseWorldgen;
    private final List<BiomeBoostRule> biomeBoosts;

    OreMaterial(
            String oreId,
            ChemicalElement element,
            boolean hasStoneOre,
            boolean hasDeepslateOre,
            float stoneHardness,
            float stoneResistance,
            float deepslateHardness,
            float deepslateResistance,
            float storageHardness,
            float storageResistance,
            String toolTierTag,
            ElementForm dropForm,
            ElementForm smeltedForm,
            int minDropCount,
            int maxDropCount,
            int minXp,
            int maxXp,
            float smeltXp,
            int[] jappaRamp5,
            WorldgenRule baseWorldgen,
            List<BiomeBoostRule> biomeBoosts
    ) {
        this.oreId = Objects.requireNonNull(oreId);
        this.element = Objects.requireNonNull(element);
        this.hasStoneOre = hasStoneOre;
        this.hasDeepslateOre = hasDeepslateOre;
        this.stoneHardness = stoneHardness;
        this.stoneResistance = stoneResistance;
        this.deepslateHardness = deepslateHardness;
        this.deepslateResistance = deepslateResistance;
        this.storageHardness = storageHardness;
        this.storageResistance = storageResistance;
        this.toolTierTag = Objects.requireNonNull(toolTierTag);
        this.dropForm = Objects.requireNonNull(dropForm);
        this.smeltedForm = Objects.requireNonNull(smeltedForm);
        this.minDropCount = minDropCount;
        this.maxDropCount = maxDropCount;
        this.minXp = minXp;
        this.maxXp = maxXp;
        this.smeltXp = smeltXp;
        this.jappaRamp5 = jappaRamp5.clone();
        this.baseWorldgen = Objects.requireNonNull(baseWorldgen);
        this.biomeBoosts = List.copyOf(biomeBoosts);
    }

    public String oreId() { return oreId; }
    public ChemicalElement element() { return element; }
    public boolean hasStoneOre() { return hasStoneOre; }
    public boolean hasDeepslateOre() { return hasDeepslateOre; }
    public float stoneHardness() { return stoneHardness; }
    public float stoneResistance() { return stoneResistance; }
    public float deepslateHardness() { return deepslateHardness; }
    public float deepslateResistance() { return deepslateResistance; }
    public float storageHardness() { return storageHardness; }
    public float storageResistance() { return storageResistance; }
    public String toolTierTag() { return toolTierTag; }
    public ElementForm dropForm() { return dropForm; }
    public ElementForm smeltedForm() { return smeltedForm; }
    public int minDropCount() { return minDropCount; }
    public int maxDropCount() { return maxDropCount; }
    public int minXp() { return minXp; }
    public int maxXp() { return maxXp; }
    public float smeltXp() { return smeltXp; }
    public int[] jappaRamp5() { return jappaRamp5.clone(); }
    public WorldgenRule baseWorldgen() { return baseWorldgen; }
    public List<BiomeBoostRule> biomeBoosts() { return biomeBoosts; }

    public boolean isMetallic() {
        return dropForm == ElementForm.RAW;
    }

    public String stoneBlockId() {
        return oreId + "_ore";
    }

    public String deepslateBlockId() {
        return "deepslate_" + oreId + "_ore";
    }

    public static Optional<OreMaterial> byElement(ChemicalElement element) {
        for (OreMaterial om : values()) {
            if (om.element == element) {
                return Optional.of(om);
            }
        }
        return Optional.empty();
    }
}
