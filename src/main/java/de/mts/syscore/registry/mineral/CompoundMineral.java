package de.mts.syscore.registry.mineral;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.registry.element.OreMaterial.BiomeBoostRule;
import de.mts.syscore.registry.element.OreMaterial.WorldgenRule;

import java.util.List;
import java.util.Objects;

/**
 * Data-driven definition of Pillar 1: all 13 Compound Mineral Ores + 1 Evaporite Deposit
 * (10 Stone + 13 Deepslate + 1 Sediment Deposit = 24 worldgen blocks), purely in Java.
 */
public enum CompoundMineral {

    BAUXITE(
            "bauxite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_stone_tool", 1, 1, 0, 0,
            0xA8583B,
            List.of("aluminum", "aluminium", "bauxite"),
            new WorldgenRule("ore_bauxite", 10, 8, 0.0f, "trapezoid", 0, 112),
            List.of(new BiomeBoostRule("ore_bauxite_tropical", List.of("#minecraft:is_jungle", "#minecraft:is_savanna"), 10, 5, 0.0f, "trapezoid", 32, 128))
    ),

    CASSITERITE(
            "cassiterite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_stone_tool", 1, 1, 0, 0,
            0x6E6359,
            List.of("tin", "cassiterite"),
            new WorldgenRule("ore_cassiterite", 9, 8, 0.0f, "trapezoid", -16, 80),
            List.of(new BiomeBoostRule("ore_cassiterite_hills", List.of("#minecraft:is_hill"), 9, 4, 0.0f, "trapezoid", 24, 96))
    ),

    GALENA(
            "galena", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 1, 0, 0,
            0x525B6E,
            List.of("lead", "galena"),
            new WorldgenRule("ore_galena", 8, 6, 0.1f, "trapezoid", -48, 32),
            List.of()
    ),

    SPHALERITE(
            "sphalerite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 1, 0, 0,
            0x8F8254,
            List.of("zinc", "sphalerite"),
            new WorldgenRule("ore_sphalerite", 8, 6, 0.1f, "trapezoid", -40, 40),
            List.of(new BiomeBoostRule("ore_sphalerite_caves", List.of("minecraft:dripstone_caves"), 8, 4, 0.1f, "trapezoid", -40, 32))
    ),

    PENTLANDITE(
            "pentlandite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 1, 0, 0,
            0x9E8C62,
            List.of("nickel", "cobalt", "pentlandite"),
            new WorldgenRule("ore_pentlandite", 7, 5, 0.2f, "trapezoid", -56, 24),
            List.of()
    ),

    ILMENITE(
            "ilmenite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 1, 0, 0,
            0x464C5C,
            List.of("titanium", "ilmenite"),
            new WorldgenRule("ore_ilmenite", 7, 5, 0.2f, "trapezoid", -56, 16),
            List.of(new BiomeBoostRule("ore_ilmenite_coastal", List.of("#minecraft:is_beach", "#minecraft:is_ocean"), 7, 3, 0.2f, "trapezoid", -32, 48))
    ),

    CHROMITE(
            "chromite", DepositKind.RAW_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 1, 0, 0,
            0x3C474A,
            List.of("chromium", "chromite"),
            new WorldgenRule("ore_chromite", 6, 4, 0.3f, "trapezoid", -64, 8),
            List.of()
    ),

    CINNABAR(
            "cinnabar", DepositKind.CRYSTAL_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_iron_tool", 1, 2, 1, 3,
            0xB8322A,
            List.of("cinnabar", "mercury"),
            new WorldgenRule("ore_cinnabar", 6, 5, 0.1f, "trapezoid", -56, 16),
            List.of(new BiomeBoostRule("ore_cinnabar_hydrothermal", List.of("#minecraft:is_badlands", "minecraft:dripstone_caves"), 6, 4, 0.1f, "trapezoid", -56, 16))
    ),

    FLUORITE(
            "fluorite", DepositKind.CRYSTAL_ORE, true, true,
            3.0f, 3.0f, 4.5f, 3.0f,
            "minecraft:needs_stone_tool", 2, 4, 1, 3,
            0x5BB8A6,
            List.of("fluorite"),
            new WorldgenRule("ore_fluorite", 7, 6, 0.0f, "trapezoid", -48, 32),
            List.of(new BiomeBoostRule("ore_fluorite_lush", List.of("minecraft:lush_caves"), 7, 4, 0.0f, "trapezoid", -48, 24))
    ),

    MONAZITE(
            "monazite", DepositKind.RAW_ORE, true, true,
            3.5f, 3.5f, 5.0f, 4.0f,
            "minecraft:needs_diamond_tool", 1, 1, 0, 0,
            0x8C583A,
            List.of("monazite", "thorium"),
            new WorldgenRule("ore_monazite", 5, 3, 0.3f, "trapezoid", -64, 8),
            List.of(new BiomeBoostRule("ore_monazite_placer", List.of("#minecraft:is_badlands", "#minecraft:is_ocean"), 5, 2, 0.3f, "trapezoid", -64, 8))
    ),

    WOLFRAMITE(
            "wolframite", DepositKind.RAW_ORE, false, true,
            0.0f, 0.0f, 5.5f, 6.0f,
            "minecraft:needs_diamond_tool", 1, 1, 0, 0,
            0x363945,
            List.of("tungsten", "wolframite"),
            new WorldgenRule("ore_wolframite", 4, 3, 0.5f, "trapezoid", -64, -24),
            List.of()
    ),

    COLTAN(
            "coltan", DepositKind.RAW_ORE, false, true,
            0.0f, 0.0f, 5.5f, 6.0f,
            "minecraft:needs_diamond_tool", 1, 1, 0, 0,
            0x3A4352,
            List.of("coltan", "niobium", "tantalum"),
            new WorldgenRule("ore_coltan", 4, 2, 0.5f, "trapezoid", -64, -24),
            List.of(new BiomeBoostRule("ore_coltan_jungle", List.of("#minecraft:is_jungle"), 4, 2, 0.5f, "trapezoid", -64, -24))
    ),

    URANINITE(
            "uraninite", DepositKind.RAW_ORE, false, true,
            0.0f, 0.0f, 5.5f, 6.0f,
            "minecraft:needs_diamond_tool", 1, 1, 0, 0,
            0x466E43,
            List.of("uranium", "uraninite"),
            new WorldgenRule("ore_uraninite", 4, 3, 0.6f, "trapezoid", -64, -20),
            List.of()
    ),

    EVAPORITE(
            "evaporite", DepositKind.EVAPORITE_DEPOSIT, true, false,
            2.0f, 2.5f, 0.0f, 0.0f,
            "minecraft:needs_stone_tool", 2, 4, 1, 3,
            0xD1D8DF,
            List.of("salt", "borax", "evaporite"),
            new WorldgenRule("deposit_evaporite", 14, 4, 0.0f, "trapezoid", 32, 80),
            List.of(new BiomeBoostRule("deposit_evaporite_arid", List.of("minecraft:desert", "#minecraft:is_badlands", "#minecraft:is_ocean"), 14, 6, 0.0f, "trapezoid", 40, 84))
    );

    public enum DepositKind {
        RAW_ORE,
        CRYSTAL_ORE,
        EVAPORITE_DEPOSIT
    }

    private final String mineralId;
    private final DepositKind depositKind;
    private final boolean hasStoneBlock;
    private final boolean hasDeepslateBlock;
    private final float stoneHardness;
    private final float stoneResistance;
    private final float deepslateHardness;
    private final float deepslateResistance;
    private final String toolTierTag;
    private final int minDropCount;
    private final int maxDropCount;
    private final int minXp;
    private final int maxXp;
    private final int baseHex;
    private final List<String> oreTagAliases;
    private final WorldgenRule baseWorldgen;
    private final List<BiomeBoostRule> biomeBoosts;

    CompoundMineral(
            String mineralId,
            DepositKind depositKind,
            boolean hasStoneBlock,
            boolean hasDeepslateBlock,
            float stoneHardness,
            float stoneResistance,
            float deepslateHardness,
            float deepslateResistance,
            String toolTierTag,
            int minDropCount,
            int maxDropCount,
            int minXp,
            int maxXp,
            int baseHex,
            List<String> oreTagAliases,
            WorldgenRule baseWorldgen,
            List<BiomeBoostRule> biomeBoosts
    ) {
        this.mineralId = Objects.requireNonNull(mineralId);
        this.depositKind = Objects.requireNonNull(depositKind);
        this.hasStoneBlock = hasStoneBlock;
        this.hasDeepslateBlock = hasDeepslateBlock;
        this.stoneHardness = stoneHardness;
        this.stoneResistance = stoneResistance;
        this.deepslateHardness = deepslateHardness;
        this.deepslateResistance = deepslateResistance;
        this.toolTierTag = Objects.requireNonNull(toolTierTag);
        this.minDropCount = minDropCount;
        this.maxDropCount = maxDropCount;
        this.minXp = minXp;
        this.maxXp = maxXp;
        this.baseHex = baseHex & 0x00FFFFFF;
        this.oreTagAliases = List.copyOf(oreTagAliases);
        this.baseWorldgen = Objects.requireNonNull(baseWorldgen);
        this.biomeBoosts = List.copyOf(biomeBoosts);
    }

    public String mineralId() { return mineralId; }
    public DepositKind depositKind() { return depositKind; }
    public boolean hasStoneBlock() { return hasStoneBlock; }
    public boolean hasDeepslateBlock() { return hasDeepslateBlock; }
    public float stoneHardness() { return stoneHardness; }
    public float stoneResistance() { return stoneResistance; }
    public float deepslateHardness() { return deepslateHardness; }
    public float deepslateResistance() { return deepslateResistance; }
    public String toolTierTag() { return toolTierTag; }
    public int minDropCount() { return minDropCount; }
    public int maxDropCount() { return maxDropCount; }
    public int minXp() { return minXp; }
    public int maxXp() { return maxXp; }
    public int baseHex() { return baseHex; }
    public List<String> oreTagAliases() { return oreTagAliases; }
    public WorldgenRule baseWorldgen() { return baseWorldgen; }
    public List<BiomeBoostRule> biomeBoosts() { return biomeBoosts; }

    public boolean isEvaporite() {
        return depositKind == DepositKind.EVAPORITE_DEPOSIT;
    }

    public boolean isRadioactive() {
        return this == URANINITE || this == MONAZITE;
    }

    public String stoneBlockId() {
        return isEvaporite() ? "evaporite_deposit" : mineralId + "_ore";
    }

    public String deepslateBlockId() {
        return "deepslate_" + mineralId + "_ore";
    }

    public boolean hasDedicatedRawOrCrystalItem() {
        return !isEvaporite();
    }

    public boolean hasDedicatedDustItem() {
        return !isEvaporite();
    }

    public String rawOrCrystalItemId() {
        return switch (depositKind) {
            case RAW_ORE -> "raw_" + mineralId;
            case CRYSTAL_ORE -> mineralId + "_crystal";
            case EVAPORITE_DEPOSIT -> "rock_salt";
        };
    }

    public String dustItemId() {
        return mineralId + "_dust";
    }

    public String fullRawOrCrystalId() {
        return SysCoreConstants.MOD_ID + ":" + rawOrCrystalItemId();
    }

    public String fullDustId() {
        return SysCoreConstants.MOD_ID + ":" + dustItemId();
    }

    public String primaryBlockId() {
        return hasStoneBlock ? stoneBlockId() : deepslateBlockId();
    }

    /**
     * Returns the primary {@link CompoundMineral} deposit from which an element is mined or co-extracted,
     * allowing the Periodic Table Element Inspector to display the corresponding ore/deposit block.
     */
    public static java.util.Optional<CompoundMineral> primaryMineralForElement(String elementId) {
        if (elementId == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.ofNullable(switch (elementId) {
            case "aluminum" -> BAUXITE;
            case "tin" -> CASSITERITE;
            case "lead" -> GALENA;
            case "zinc", "germanium" -> SPHALERITE;
            case "nickel", "cobalt" -> PENTLANDITE;
            case "titanium", "manganese", "zirconium" -> ILMENITE;
            case "chromium" -> CHROMITE;
            case "mercury" -> CINNABAR;
            case "fluorine" -> FLUORITE;
            case "neodymium", "thorium", "phosphorus" -> MONAZITE;
            case "tungsten", "molybdenum" -> WOLFRAMITE;
            case "niobium", "tantalum" -> COLTAN;
            case "uranium" -> URANINITE;
            case "sodium", "potassium", "boron" -> EVAPORITE;
            default -> null;
        });
    }
}
