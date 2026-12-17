package de.mts.syscore.registry.element;

import de.mts.syscore.SysCoreConstants;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.mts.syscore.registry.element.ElementCategory.*;
import static de.mts.syscore.registry.element.ElementForm.*;
import static de.mts.syscore.registry.element.HazardFlag.*;
import static de.mts.syscore.registry.element.SmeltingTier.*;

/**
 * Pure-Java master data-driven definition of all 51 technically relevant elements of the Periodic Table.
 * Usable both in headless JUnit tests and in NeoForge runtime/datagen via {@link ElementRegistry}.
 */
public enum ChemicalElement {

    // =========================================================================
    // A. Base & Structural Metals (12)
    // =========================================================================
    IRON("iron", 26, "Fe", BASE_METAL, 1811, FURNACE, 0xB8BDC4, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, PLATE, ROD, GEAR, BOLT, SPRING, MESH),
            vanillaIronOverrides()),
    COPPER("copper", 29, "Cu", BASE_METAL, 1358, FURNACE, 0xC86D4B, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, NUGGET, PLATE, WIRE, FOIL, ROD, COIL, MESH),
            vanillaCopperOverrides()),
    ALUMINUM("aluminum", 13, "Al", BASE_METAL, 933, BLAST_ONLY, 0xBCC7D4, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, WIRE, FOIL, ROD, GEAR, BOLT)),
    TITANIUM("titanium", 22, "Ti", BASE_METAL, 1941, ARC_FURNACE, 0x8E95A8, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, ROD, GEAR, BOLT, SPRING)),
    TIN("tin", 50, "Sn", BASE_METAL, 505, FURNACE, 0xA7B5BF, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, FOIL)),
    LEAD("lead", 82, "Pb", BASE_METAL, 601, FURNACE, 0x4E5569, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, ELECTRODE)),
    ZINC("zinc", 30, "Zn", BASE_METAL, 693, FURNACE, 0x9BB0B0, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, ElementForm.GAS, INGOT, NUGGET, STORAGE_BLOCK, PLATE, ELECTRODE)),
    NICKEL("nickel", 28, "Ni", BASE_METAL, 1728, BLAST_ONLY, 0xB0AE96, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, COIL, CATALYST, ELECTRODE)),
    CHROMIUM("chromium", 24, "Cr", BASE_METAL, 2180, ARC_FURNACE, 0xC9D4DE, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, ELECTRODE)),
    COBALT("cobalt", 27, "Co", BASE_METAL, 1768, BLAST_ONLY, 0x3F62A8, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, ROD, GEAR)),
    MAGNESIUM("magnesium", 12, "Mg", BASE_METAL, 923, BLAST_ONLY, 0xC7C9D1, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, FOIL)),
    MANGANESE("manganese", 25, "Mn", BASE_METAL, 1519, BLAST_ONLY, 0x8F8088, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK)),

    // =========================================================================
    // B. Noble, Platinum-Group & Refractory Metals (11)
    // =========================================================================
    SILVER("silver", 47, "Ag", NOBLE_REFRACTORY, 1235, FURNACE, 0xB0BED1, HazardFlag.NONE,
            EnumSet.of(RAW, RAW_BLOCK, INGOT, NUGGET, STORAGE_BLOCK, DUST, MOLTEN, PLATE, WIRE, FOIL, COIL)),
    GOLD("gold", 79, "Au", NOBLE_REFRACTORY, 1337, FURNACE, 0xE8C148, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, PLATE, WIRE, FOIL, COIL),
            vanillaGoldOverrides()),
    PLATINUM("platinum", 78, "Pt", NOBLE_REFRACTORY, 2041, BLAST_ONLY, 0x82A0BD, HazardFlag.NONE,
            EnumSet.of(RAW, RAW_BLOCK, INGOT, NUGGET, STORAGE_BLOCK, DUST, MOLTEN, PLATE, SPECIAL_WIRE, FOIL, CATALYST, ELECTRODE)),
    PALLADIUM("palladium", 46, "Pd", NOBLE_REFRACTORY, 1828, BLAST_ONLY, 0xB5B2A8, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, FOIL, CATALYST)),
    TUNGSTEN("tungsten", 74, "W", NOBLE_REFRACTORY, 3695, ARC_FURNACE, 0x3D4552, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, ROD, BOLT, COIL, ELECTRODE, PELLET)),
    OSMIUM("osmium", 76, "Os", NOBLE_REFRACTORY, 3306, ARC_FURNACE, 0x3E5C99, HazardFlag.NONE,
            EnumSet.of(RAW, RAW_BLOCK, INGOT, NUGGET, STORAGE_BLOCK, DUST, MOLTEN, PELLET)),
    IRIDIUM("iridium", 77, "Ir", NOBLE_REFRACTORY, 2719, ARC_FURNACE, 0x9FAEC4, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PELLET)),
    NIOBIUM("niobium", 41, "Nb", NOBLE_REFRACTORY, 2750, ARC_FURNACE, 0x6F7A99, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, WIRE, COIL)),
    TANTALUM("tantalum", 73, "Ta", NOBLE_REFRACTORY, 3290, ARC_FURNACE, 0x5B6B7A, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, FOIL)),
    MOLYBDENUM("molybdenum", 42, "Mo", NOBLE_REFRACTORY, 2896, ARC_FURNACE, 0x748494, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, SPECIAL_WIRE, ROD)),
    ZIRCONIUM("zirconium", 40, "Zr", NOBLE_REFRACTORY, 2128, ARC_FURNACE, 0x9CA6A3, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, ROD)),

    // =========================================================================
    // C. Brittle & Semimetals (5)
    // =========================================================================
    BISMUTH("bismuth", 83, "Bi", SEMIMETAL, 544, FURNACE, 0x9E82A3, HazardFlag.NONE,
            EnumSet.of(RAW, RAW_BLOCK, INGOT, NUGGET, STORAGE_BLOCK, DUST, MOLTEN, SPECIAL_WIRE)),
    ANTIMONY("antimony", 51, "Sb", SEMIMETAL, 904, FURNACE, 0x7A83A3, HazardFlag.NONE,
            EnumSet.of(RAW, RAW_BLOCK, INGOT, NUGGET, STORAGE_BLOCK, DUST, MOLTEN, PELLET)),
    SILICON("silicon", 14, "Si", SEMIMETAL, 1687, BLAST_ONLY, 0x4A5264, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, BOULE, WAFER)),
    GERMANIUM("germanium", 32, "Ge", SEMIMETAL, 1211, BLAST_ONLY, 0x6E7382, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, BOULE, WAFER)),
    BORON("boron", 5, "B", SEMIMETAL, 2349, ARC_FURNACE, 0x423E47, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, FIBER, PELLET)),

    // =========================================================================
    // D. Reactive Metals & Nuclear Fuels (7)
    // =========================================================================
    LITHIUM("lithium", 3, "Li", REACTIVE_NUCLEAR, 454, BLAST_ONLY, 0xC9CED6, WATER_REACTIVE,
            EnumSet.of(MOLTEN, AMPOULE, ELECTRODE, PELLET)),
    SODIUM("sodium", 11, "Na", REACTIVE_NUCLEAR, 371, BLAST_ONLY, 0xCFD4DB, WATER_REACTIVE,
            EnumSet.of(MOLTEN, ElementForm.GAS, AMPOULE)),
    POTASSIUM("potassium", 19, "K", REACTIVE_NUCLEAR, 337, BLAST_ONLY, 0xC7C2D1, WATER_REACTIVE,
            EnumSet.of(MOLTEN, AMPOULE)),
    NEODYMIUM("neodymium", 60, "Nd", REACTIVE_NUCLEAR, 1297, BLAST_ONLY, 0x666E80, MAGNETIC,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, ROD, PELLET)),
    URANIUM("uranium", 92, "U", REACTIVE_NUCLEAR, 1405, BLAST_ONLY, 0x4E7A4B, RADIOACTIVE,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PLATE, ROD, PELLET)),
    THORIUM("thorium", 90, "Th", REACTIVE_NUCLEAR, 2023, ARC_FURNACE, 0x525C54, RADIOACTIVE_LOW,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PELLET)),
    PLUTONIUM("plutonium", 94, "Pu", REACTIVE_NUCLEAR, 913, ARC_FURNACE, 0x8F4A57, RADIOACTIVE_HIGH,
            EnumSet.of(DUST, MOLTEN, INGOT, NUGGET, STORAGE_BLOCK, PELLET)),

    // =========================================================================
    // E. Solid & Liquid Nonmetals (6)
    // =========================================================================
    CARBON("carbon", 6, "C", NONMETAL, 3915, SmeltingTier.NONE, 0x4B5668, HazardFlag.NONE,
            EnumSet.of(CRYSTAL, STORAGE_BLOCK, DUST, PLATE, ROD, ELECTRODE, FIBER)),
    SULFUR("sulfur", 16, "S", NONMETAL, 388, FURNACE, 0xD4CC33, HazardFlag.NONE,
            EnumSet.of(CRYSTAL, STORAGE_BLOCK, DUST, MOLTEN, ElementForm.GAS)),
    PHOSPHORUS("phosphorus", 15, "P", NONMETAL, 317, SmeltingTier.NONE, 0xB84B3E, HazardFlag.NONE,
            EnumSet.of(DUST, MOLTEN, PELLET, AMPOULE)),
    IODINE("iodine", 53, "I", NONMETAL, 387, SmeltingTier.NONE, 0x4F2B63, HazardFlag.NONE,
            EnumSet.of(CRYSTAL, DUST, ElementForm.GAS)),
    MERCURY("mercury", 80, "Hg", NONMETAL, 234, SmeltingTier.NONE, 0xB8C2CC, HazardFlag.NONE,
            EnumSet.of(LIQUID_RT, ElementForm.GAS, AMPOULE)),
    BROMINE("bromine", 35, "Br", NONMETAL, 266, SmeltingTier.NONE, 0x8C2D19, HazardFlag.NONE,
            EnumSet.of(LIQUID_RT, ElementForm.GAS, AMPOULE)),

    // =========================================================================
    // F. Pure Gases at Room Temperature (10)
    // =========================================================================
    HYDROGEN("hydrogen", 1, "H", ElementCategory.GAS, 20, SmeltingTier.NONE, 0x79BAFF, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    NITROGEN("nitrogen", 7, "N", ElementCategory.GAS, 77, SmeltingTier.NONE, 0x9AB8E0, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    OXYGEN("oxygen", 8, "O", ElementCategory.GAS, 90, SmeltingTier.NONE, 0x58C4F6, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    CHLORINE("chlorine", 17, "Cl", ElementCategory.GAS, 239, SmeltingTier.NONE, 0xB8D94C, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    FLUORINE("fluorine", 9, "F", ElementCategory.GAS, 85, SmeltingTier.NONE, 0xD6E378, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    HELIUM("helium", 2, "He", ElementCategory.GAS, 4, SmeltingTier.NONE, 0xF0DF8A, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    ARGON("argon", 18, "Ar", ElementCategory.GAS, 87, SmeltingTier.NONE, 0xA879E6, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    NEON("neon", 10, "Ne", ElementCategory.GAS, 27, SmeltingTier.NONE, 0xFF6E4A, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    KRYPTON("krypton", 36, "Kr", ElementCategory.GAS, 120, SmeltingTier.NONE, 0x7BE0D6, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID)),
    XENON("xenon", 54, "Xe", ElementCategory.GAS, 165, SmeltingTier.NONE, 0x5E8BFF, CRYOGENIC,
            EnumSet.of(ElementForm.GAS, CRYO_LIQUID));

    /**
     * Configuration switch per Section 2.B: while a dedicated multiblock Arc Furnace block is not yet required in-world,
     * refractory native ores (such as {@code raw_osmium -> osmium_ingot}) also allow {@code BLAST_ONLY} smelting fallback.
     */
    public static boolean requireArcFurnaceForRefractories = true;

    private static final Map<String, ChemicalElement> BY_ID = new LinkedHashMap<>();

    static {
        for (ChemicalElement el : values()) {
            BY_ID.put(el.id, el);
        }
    }

    private final String id;
    private final int atomicNumber;
    private final String symbol;
    private final ElementCategory category;
    private final int phaseTransitionK;
    private final SmeltingTier smeltingTier;
    private final int baseHex;
    private final HazardFlag hazardFlag;
    private final Set<ElementForm> registeredForms;
    private final Set<ElementForm> allForms;
    private final Map<ElementForm, String> vanillaOverrideIds;

    ChemicalElement(
            String id,
            int atomicNumber,
            String symbol,
            ElementCategory category,
            int phaseTransitionK,
            SmeltingTier smeltingTier,
            int baseHex,
            HazardFlag hazardFlag,
            EnumSet<ElementForm> registeredForms
    ) {
        this(id, atomicNumber, symbol, category, phaseTransitionK, smeltingTier, baseHex, hazardFlag, registeredForms, Map.of());
    }

    ChemicalElement(
            String id,
            int atomicNumber,
            String symbol,
            ElementCategory category,
            int phaseTransitionK,
            SmeltingTier smeltingTier,
            int baseHex,
            HazardFlag hazardFlag,
            EnumSet<ElementForm> registeredForms,
            Map<ElementForm, String> vanillaOverrideIds
    ) {
        this.id = Objects.requireNonNull(id);
        this.atomicNumber = atomicNumber;
        this.symbol = Objects.requireNonNull(symbol);
        this.category = Objects.requireNonNull(category);
        this.phaseTransitionK = phaseTransitionK;
        this.smeltingTier = Objects.requireNonNull(smeltingTier);
        this.baseHex = baseHex & 0x00FFFFFF;
        this.hazardFlag = Objects.requireNonNull(hazardFlag);

        Map<ElementForm, String> voCopy = vanillaOverrideIds.isEmpty()
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new EnumMap<>(vanillaOverrideIds));
        this.vanillaOverrideIds = voCopy;

        EnumSet<ElementForm> modForms = EnumSet.copyOf(registeredForms);
        modForms.removeAll(voCopy.keySet());
        this.registeredForms = Collections.unmodifiableSet(modForms);

        EnumSet<ElementForm> combined = EnumSet.copyOf(modForms);
        combined.addAll(voCopy.keySet());
        this.allForms = Collections.unmodifiableSet(combined);
    }

    public String id() { return id; }
    public int atomicNumber() { return atomicNumber; }
    public String symbol() { return symbol; }
    public ElementCategory category() { return category; }
    public int phaseTransitionK() { return phaseTransitionK; }
    public SmeltingTier smeltingTier() { return smeltingTier; }
    public int baseHex() { return baseHex; }
    public HazardFlag hazardFlag() { return hazardFlag; }
    public Set<ElementForm> registeredForms() { return registeredForms; }
    public Set<ElementForm> allForms() { return allForms; }
    public Map<ElementForm, String> vanillaOverrideIds() { return vanillaOverrideIds; }

    public boolean has(ElementForm form) {
        return allForms.contains(form);
    }

    public boolean isVanillaOverride(ElementForm form) {
        return vanillaOverrideIds.containsKey(form);
    }

    public Optional<ElementForm> wireForm() {
        if (has(WIRE)) return Optional.of(WIRE);
        if (has(SPECIAL_WIRE)) return Optional.of(SPECIAL_WIRE);
        return Optional.empty();
    }

    public String resolveItemId(ElementForm form) {
        String vo = vanillaOverrideIds.get(form);
        if (vo != null) {
            return vo;
        }
        if (form.kind() == ElementForm.FormKind.FLUID) {
            return SysCoreConstants.MOD_ID + ":" + form.formatRegistryId(id) + "_bucket";
        }
        return SysCoreConstants.MOD_ID + ":" + form.formatRegistryId(id);
    }

    public String resolveFluidId(ElementForm form) {
        return SysCoreConstants.MOD_ID + ":" + form.formatRegistryId(id);
    }

    public static Optional<ChemicalElement> byId(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    private static Map<ElementForm, String> vanillaIronOverrides() {
        Map<ElementForm, String> map = new EnumMap<>(ElementForm.class);
        map.put(RAW, "minecraft:raw_iron");
        map.put(INGOT, "minecraft:iron_ingot");
        map.put(NUGGET, "minecraft:iron_nugget");
        map.put(STORAGE_BLOCK, "minecraft:iron_block");
        map.put(RAW_BLOCK, "minecraft:raw_iron_block");
        return map;
    }

    private static Map<ElementForm, String> vanillaCopperOverrides() {
        Map<ElementForm, String> map = new EnumMap<>(ElementForm.class);
        map.put(RAW, "minecraft:raw_copper");
        map.put(INGOT, "minecraft:copper_ingot");
        map.put(STORAGE_BLOCK, "minecraft:copper_block");
        map.put(RAW_BLOCK, "minecraft:raw_copper_block");
        return map;
    }

    private static Map<ElementForm, String> vanillaGoldOverrides() {
        Map<ElementForm, String> map = new EnumMap<>(ElementForm.class);
        map.put(RAW, "minecraft:raw_gold");
        map.put(INGOT, "minecraft:gold_ingot");
        map.put(NUGGET, "minecraft:gold_nugget");
        map.put(STORAGE_BLOCK, "minecraft:gold_block");
        map.put(RAW_BLOCK, "minecraft:raw_gold_block");
        return map;
    }
}
