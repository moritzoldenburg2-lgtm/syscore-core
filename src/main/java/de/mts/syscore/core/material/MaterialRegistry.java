package de.mts.syscore.core.material;

import de.mts.syscore.SysCoreConstants;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Complete 118-element Periodic Table and industrial alloy registry.
 * - Aligns element colors to authentic Vanilla Minecraft palettes (Iron #D8D8D8, Gold #FAD64A, Copper #E77C56, Coal-Carbon #3D4047, etc.)
 * - Maps Iron, Gold, and Copper INGOT & ORE directly to Vanilla items instead of duplicating them
 * - Activates all 12 Periodic Table gases (stored in Gas Cylinders) and all Periodic Table metals + alloys
 *   including their solid processing forms and liquid/molten Bucket forms.
 */
public class MaterialRegistry {

    private static final EnumSet<MaterialForm> SOLID_METAL_FORMS = EnumSet.of(
            MaterialForm.ORE,
            MaterialForm.DUST,
            MaterialForm.INGOT,
            MaterialForm.PLATE,
            MaterialForm.WIRE,
            MaterialForm.FLUID
    );

    private static final EnumSet<MaterialForm> ALLOY_METAL_FORMS = EnumSet.of(
            MaterialForm.DUST,
            MaterialForm.INGOT,
            MaterialForm.PLATE,
            MaterialForm.WIRE,
            MaterialForm.FLUID
    );

    private static final EnumSet<MaterialForm> GAS_FORMS = EnumSet.of(MaterialForm.GAS);
    private static final EnumSet<MaterialForm> LIQUID_FORMS = EnumSet.of(MaterialForm.FLUID);

    private static final MaterialRegistry INSTANCE = new MaterialRegistry();

    private final Map<String, MaterialDefinition> materialsById = new LinkedHashMap<>();
    private final Map<Integer, MaterialDefinition> elementsByZ = new LinkedHashMap<>();
    private final Map<String, Boolean> activeFlags = new LinkedHashMap<>();
    private final Map<String, EnumSet<MaterialForm>> activeForms = new LinkedHashMap<>();

    public MaterialRegistry() {
        registerAllPeriodicElements();
        registerCoreAlloys();
    }

    public static MaterialRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Returns the canonical Vanilla Minecraft item ID when an element form already exists natively in Vanilla
     * (Iron, Copper, and Gold Ingots & Raw Ores), preventing duplicate SysCore items.
     */
    public static Optional<String> getVanillaItemOverride(String materialId, MaterialForm form) {
        if (materialId == null || form == null) {
            return Optional.empty();
        }
        return switch (materialId) {
            case "iron" -> switch (form) {
                case INGOT -> Optional.of("minecraft:iron_ingot");
                case ORE -> Optional.of("minecraft:raw_iron");
                default -> Optional.empty();
            };
            case "copper" -> switch (form) {
                case INGOT -> Optional.of("minecraft:copper_ingot");
                case ORE -> Optional.of("minecraft:raw_copper");
                default -> Optional.empty();
            };
            case "gold" -> switch (form) {
                case INGOT -> Optional.of("minecraft:gold_ingot");
                case ORE -> Optional.of("minecraft:raw_gold");
                default -> Optional.empty();
            };
            default -> Optional.empty();
        };
    }

    /**
     * Returns the unprefixed SysCore registry path for a non-Vanilla material form
     * ({@code <id>_gas_cylinder} for GAS, {@code <id>_bucket} for FLUID, {@code <id>_<form>} for solids).
     */
    public static String getSysCoreItemPath(String materialId, MaterialForm form) {
        Objects.requireNonNull(materialId, "materialId");
        Objects.requireNonNull(form, "form");
        return switch (form) {
            case GAS -> materialId + "_gas_cylinder";
            case FLUID -> materialId + "_bucket";
            default -> materialId + "_" + form.name().toLowerCase(Locale.ROOT);
        };
    }

    /**
     * Resolves the full namespaced item ID ({@code minecraft:*} when overridden by Vanilla, otherwise {@code syscore:*}).
     */
    public static String resolveItemId(String materialId, MaterialForm form) {
        return getVanillaItemOverride(materialId, form)
                .orElseGet(() -> SysCoreConstants.MOD_ID + ":" + getSysCoreItemPath(materialId, form));
    }

    private void registerAllPeriodicElements() {
        // Complete IUPAC Periodic Table: Z = 1..118 (Vanilla-harmonized palettes)
        // Period 1
        addElement(1, "hydrogen", "H", 0xCFEFFF, 14.01, MaterialState.GAS, GAS_FORMS, true);
        addElement(2, "helium", "He", 0xFFE8B8, 0.95, MaterialState.GAS, GAS_FORMS, true);

        // Period 2
        addElement(3, "lithium", "Li", 0xD2D8E0, 453.65, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(4, "beryllium", "Be", 0x9FC2A6, 1560.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(5, "boron", "B", 0x635852, 2349.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(6, "carbon", "C", 0x3D4047, 3823.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.PLATE), true);
        addElement(7, "nitrogen", "N", 0x8FD3FF, 63.15, MaterialState.GAS, GAS_FORMS, true);
        addElement(8, "oxygen", "O", 0x5CC8FF, 54.36, MaterialState.GAS, GAS_FORMS, true);
        addElement(9, "fluorine", "F", 0xDDF58A, 53.53, MaterialState.GAS, GAS_FORMS, true);
        addElement(10, "neon", "Ne", 0xFF6B4A, 24.56, MaterialState.GAS, GAS_FORMS, true);

        // Period 3
        addElement(11, "sodium", "Na", 0xDCE2E8, 370.87, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(12, "magnesium", "Mg", 0xD8DFE6, 923.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(13, "aluminum", "Al", 0xD0DCE5, 933.47, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(14, "silicon", "Si", 0x9AA6B4, 1687.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.WAFER), true);
        addElement(15, "phosphorus", "P", 0xE2C98A, 317.3, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(16, "sulfur", "S", 0xF0DA48, 388.36, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST), true);
        addElement(17, "chlorine", "Cl", 0xA8DF4E, 171.6, MaterialState.GAS, GAS_FORMS, true);
        addElement(18, "argon", "Ar", 0xB89EFF, 83.8, MaterialState.GAS, GAS_FORMS, true);

        // Period 4
        addElement(19, "potassium", "K", 0xD2C0DE, 336.53, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(20, "calcium", "Ca", 0xE2DDD2, 1115.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(21, "scandium", "Sc", 0xC6D0D8, 1814.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(22, "titanium", "Ti", 0x9AA8B8, 1941.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(23, "vanadium", "V", 0x84909E, 2183.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(24, "chromium", "Cr", 0xC8DCEB, 2180.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(25, "manganese", "Mn", 0xAC96A8, 1519.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(26, "iron", "Fe", 0xD8D8D8, 1811.0, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Iron (#D8D8D8)
        addElement(27, "cobalt", "Co", 0x3C68B8, 1768.0, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Lapis Blue (#3C68B8)
        addElement(28, "nickel", "Ni", 0xC8C6AE, 1728.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(29, "copper", "Cu", 0xE77C56, 1357.77, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Copper (#E77C56)
        addElement(30, "zinc", "Zn", 0xA6BCC8, 692.68, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(31, "gallium", "Ga", 0x96B8CA, 302.91, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(32, "germanium", "Ge", 0x868E98, 1211.4, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(33, "arsenic", "As", 0x767E88, 1090.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(34, "selenium", "Se", 0x9E6E72, 494.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(35, "bromine", "Br", 0x9E341E, 265.8, MaterialState.LIQUID, LIQUID_FORMS, false);
        addElement(36, "krypton", "Kr", 0x9BE0E8, 115.79, MaterialState.GAS, GAS_FORMS, true);

        // Period 5
        addElement(37, "rubidium", "Rb", 0xD0B8C2, 312.46, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(38, "strontium", "Sr", 0xDED4AE, 1050.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(39, "yttrium", "Y", 0xC2CCC4, 1799.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(40, "zirconium", "Zr", 0xB2BCC2, 2128.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(41, "niobium", "Nb", 0x8EA0B0, 2750.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(42, "molybdenum", "Mo", 0x8696A4, 2896.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(43, "technetium", "Tc", 0x9EACB6, 2430.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(44, "ruthenium", "Ru", 0x94A2AC, 2607.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(45, "rhodium", "Rh", 0xD4DCE4, 2237.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(46, "palladium", "Pd", 0xCED4DA, 1828.05, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(47, "silver", "Ag", 0xEEF4FA, 1234.93, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(48, "cadmium", "Cd", 0xB6BEC8, 594.22, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(49, "indium", "In", 0xA6B2C4, 429.75, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(50, "tin", "Sn", 0xC8D4DC, 505.08, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(51, "antimony", "Sb", 0x98A2AE, 903.78, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(52, "tellurium", "Te", 0x96929E, 722.66, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(53, "iodine", "I", 0x6A4280, 386.85, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(54, "xenon", "Xe", 0x7AA6FF, 161.4, MaterialState.GAS, GAS_FORMS, true);

        // Period 6 + Lanthanides (57..71)
        addElement(55, "cesium", "Cs", 0xE8C868, 301.59, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(56, "barium", "Ba", 0xC4C6BA, 1000.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(57, "lanthanum", "La", 0xBCC8CE, 1193.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(58, "cerium", "Ce", 0xC6CAAE, 1068.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(59, "praseodymium", "Pr", 0xB0CCA8, 1208.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(60, "neodymium", "Nd", 0xAA9EC6, 1297.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(61, "promethium", "Pm", 0x94C6AE, 1315.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(62, "samarium", "Sm", 0xC0BCA8, 1345.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(63, "europium", "Eu", 0xCEBAC8, 1099.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(64, "gadolinium", "Gd", 0xBCC6D0, 1585.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(65, "terbium", "Tb", 0xB2C6BE, 1629.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(66, "dysprosium", "Dy", 0xAEC0C8, 1680.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(67, "holmium", "Ho", 0xA6C2C8, 1734.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(68, "erbium", "Er", 0xCAAEC2, 1802.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(69, "thulium", "Tm", 0xB0C6C2, 1818.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(70, "ytterbium", "Yb", 0xBEC6B6, 1097.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(71, "lutetium", "Lu", 0xB4C4CE, 1925.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(72, "hafnium", "Hf", 0x94A2B0, 2506.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(73, "tantalum", "Ta", 0x8292A4, 3290.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(74, "tungsten", "W", 0x5C5659, 3695.0, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Netherite dark alloy (#5C5659)
        addElement(75, "rhenium", "Re", 0x949EA8, 3459.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(76, "osmium", "Os", 0x6E92B8, 3306.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(77, "iridium", "Ir", 0xCCE6F0, 2719.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(78, "platinum", "Pt", 0xDFEEF5, 2041.4, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(79, "gold", "Au", 0xFAD64A, 1337.33, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Gold (#FAD64A)
        addElement(80, "mercury", "Hg", 0xC8D2DC, 234.32, MaterialState.LIQUID, LIQUID_FORMS, true);
        addElement(81, "thallium", "Tl", 0xA2ACB8, 577.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(82, "lead", "Pb", 0x6B7385, 600.61, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(83, "bismuth", "Bi", 0xC49CD4, 544.7, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Amethyst-rose Bismuth
        addElement(84, "polonium", "Po", 0x96A49A, 527.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(85, "astatine", "At", 0x706680, 575.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(86, "radon", "Rn", 0x78E0A8, 202.0, MaterialState.GAS, GAS_FORMS, true);

        // Period 7 + Actinides (89..103)
        addElement(87, "francium", "Fr", 0xB8AA9E, 300.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(88, "radium", "Ra", 0x9CE0A8, 973.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(89, "actinium", "Ac", 0xA2C6DA, 1323.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(90, "thorium", "Th", 0x869290, 2023.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(91, "protactinium", "Pa", 0x9AA6A2, 1841.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(92, "uranium", "U", 0x4AC25A, 1405.3, MaterialState.SOLID, SOLID_METAL_FORMS, true); // Vanilla Emerald-uranium green (#4AC25A)
        addElement(93, "neptunium", "Np", 0x7E9AA0, 917.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(94, "plutonium", "Pu", 0xA67C82, 912.5, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(95, "americium", "Am", 0xAE9A96, 1449.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(96, "curium", "Cm", 0xAC9EB8, 1613.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(97, "berkelium", "Bk", 0xB09CA8, 1259.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(98, "californium", "Cf", 0xB698A0, 1173.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(99, "einsteinium", "Es", 0xBA9CB0, 1133.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(100, "fermium", "Fm", 0xA898BA, 1800.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(101, "mendelevium", "Md", 0x9E96BA, 1100.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(102, "nobelium", "No", 0x949CB8, 1100.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(103, "lawrencium", "Lr", 0x909EB6, 1900.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(104, "rutherfordium", "Rf", 0x8A96AE, 2400.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(105, "dubnium", "Db", 0x8692AA, 2500.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(106, "seaborgium", "Sg", 0x848EA8, 2600.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(107, "bohrium", "Bh", 0x828CA4, 2600.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(108, "hassium", "Hs", 0x808AA2, 2600.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(109, "meitnerium", "Mt", 0x7E869E, 2600.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(110, "darmstadtium", "Ds", 0x82889C, 2600.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(111, "roentgenium", "Rg", 0xB89E82, 2500.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(112, "copernicium", "Cn", 0x9CA4B0, 283.0, MaterialState.LIQUID, LIQUID_FORMS, true);
        addElement(113, "nihonium", "Nh", 0x969CAA, 700.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(114, "flerovium", "Fl", 0x8E96A6, 200.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(115, "moscovium", "Mc", 0x9294A4, 670.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(116, "livermorium", "Lv", 0x9692A2, 700.0, MaterialState.SOLID, SOLID_METAL_FORMS, true);
        addElement(117, "tennessine", "Ts", 0x847C96, 700.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(118, "oganesson", "Og", 0x9D7BFF, 325.0, MaterialState.GAS, GAS_FORMS, true);
    }

    private void registerCoreAlloys() {
        registerCompound(new MaterialDefinition(
                0, "steel", "FeC", 0x7E8896, 1780.0, MaterialState.SOLID,
                ALLOY_METAL_FORMS, true
        ));
        registerCompound(new MaterialDefinition(
                0, "bronze", "CuSn", 0xD48C46, 1223.0, MaterialState.SOLID,
                ALLOY_METAL_FORMS, true
        ));
        registerCompound(new MaterialDefinition(
                0, "brass", "CuZn", 0xE8C052, 1190.0, MaterialState.SOLID,
                ALLOY_METAL_FORMS, true
        ));
        registerCompound(new MaterialDefinition(
                0, "cupronickel", "CuNi", 0xCCA692, 1450.0, MaterialState.SOLID,
                ALLOY_METAL_FORMS, true
        ));
    }

    private void addElement(int z, String id, String symbol, int colorHex, double meltingPointK,
                            MaterialState state, EnumSet<MaterialForm> forms, boolean activeByDefault) {
        MaterialDefinition def = new MaterialDefinition(z, id, symbol, colorHex, meltingPointK, state, forms, activeByDefault);
        materialsById.put(id, def);
        elementsByZ.put(z, def);
        activeFlags.put(id, activeByDefault);
        activeForms.put(id, EnumSet.copyOf(forms));
    }

    public void registerCompound(MaterialDefinition def) {
        Objects.requireNonNull(def, "def");
        materialsById.put(def.id(), def);
        if (def.atomicNumber() > 0) {
            elementsByZ.put(def.atomicNumber(), def);
        }
        activeFlags.put(def.id(), def.activeByDefault());
        EnumSet<MaterialForm> formSet = def.forms().isEmpty()
                ? EnumSet.noneOf(MaterialForm.class)
                : EnumSet.copyOf(def.forms());
        activeForms.put(def.id(), formSet);
    }

    public boolean enableMaterial(String id, Set<MaterialForm> extraForms) {
        Objects.requireNonNull(id, "id");
        MaterialDefinition existing = materialsById.get(id);
        if (existing == null) {
            return false;
        }
        activeFlags.put(id, true);
        EnumSet<MaterialForm> merged = activeForms.computeIfAbsent(id, k -> EnumSet.noneOf(MaterialForm.class));
        if (extraForms != null) {
            merged.addAll(extraForms);
        }
        MaterialDefinition updated = new MaterialDefinition(
                existing.atomicNumber(),
                existing.id(),
                existing.symbol(),
                existing.colorHex(),
                existing.meltingPointK(),
                existing.standardState(),
                merged,
                true
        );
        materialsById.put(id, updated);
        if (updated.atomicNumber() > 0) {
            elementsByZ.put(updated.atomicNumber(), updated);
        }
        return true;
    }

    public boolean isMaterialActive(String id) {
        return Boolean.TRUE.equals(activeFlags.get(id));
    }

    public List<MaterialDefinition> getAllElements() {
        return Collections.unmodifiableList(elementsByZ.values().stream().toList());
    }

    public Collection<MaterialDefinition> getAllMaterials() {
        return Collections.unmodifiableCollection(materialsById.values());
    }

    public List<MaterialDefinition> getActiveMaterials() {
        return materialsById.values().stream()
                .filter(def -> Boolean.TRUE.equals(activeFlags.get(def.id())))
                .collect(Collectors.toUnmodifiableList());
    }

    public Optional<MaterialDefinition> getById(String id) {
        return Optional.ofNullable(materialsById.get(id));
    }

    public Optional<MaterialDefinition> getByAtomicNumber(int z) {
        return Optional.ofNullable(elementsByZ.get(z));
    }
}
