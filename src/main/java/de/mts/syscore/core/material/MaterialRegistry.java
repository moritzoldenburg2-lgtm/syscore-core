package de.mts.syscore.core.material;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Complete 118-element Periodic Table and industrial alloy registry.
 * Only Tier-1 base materials are active by default in core; add-ons can dynamically activate
 * dormant elements or register new compounds/forms.
 */
public class MaterialRegistry {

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

    private void registerAllPeriodicElements() {
        // Complete IUPAC Periodic Table: Z = 1..118
        addElement(1, "hydrogen", "H", 0xD8F0FF, 14.01, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(2, "helium", "He", 0xFFF2D6, 0.95, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(3, "lithium", "Li", 0xC8CDD6, 453.65, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(4, "beryllium", "Be", 0x99B29B, 1560.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(5, "boron", "B", 0x5C534E, 2349.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(6, "carbon", "C", 0x2F3136, 3823.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.PLATE), true);
        addElement(7, "nitrogen", "N", 0xB8D8F8, 63.15, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(8, "oxygen", "O", 0xA8E0FF, 54.36, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(9, "fluorine", "F", 0xDDF59C, 53.53, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(10, "neon", "Ne", 0xFF7B54, 24.56, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);

        addElement(11, "sodium", "Na", 0xD7DCE2, 370.87, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(12, "magnesium", "Mg", 0xCED4DA, 923.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), false);
        addElement(13, "aluminum", "Al", 0xC5D1DB, 933.47, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true);
        addElement(14, "silicon", "Si", 0x626C7A, 1687.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.WAFER), true);
        addElement(15, "phosphorus", "P", 0xD9C89E, 317.3, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(16, "sulfur", "S", 0xE5D34B, 388.36, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST), true);
        addElement(17, "chlorine", "Cl", 0xB6E05E, 171.6, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(18, "argon", "Ar", 0xC6B8FF, 83.8, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(19, "potassium", "K", 0xC9B9D4, 336.53, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(20, "calcium", "Ca", 0xD8D4CC, 1115.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);

        addElement(21, "scandium", "Sc", 0xBCC5CE, 1814.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(22, "titanium", "Ti", 0x8F9BA8, 1941.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), false);
        addElement(23, "vanadium", "V", 0x7A8490, 2183.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(24, "chromium", "Cr", 0xB5C4D4, 2180.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), false);
        addElement(25, "manganese", "Mn", 0x9E8E9B, 1519.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(26, "iron", "Fe", 0xB8B8BC, 1811.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true);
        addElement(27, "cobalt", "Co", 0x4E72A8, 1768.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(28, "nickel", "Ni", 0xB4B9A6, 1728.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), false);
        addElement(29, "copper", "Cu", 0xD27644, 1357.77, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true);
        addElement(30, "zinc", "Zn", 0x9FB1BD, 692.68, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), true);

        addElement(31, "gallium", "Ga", 0x89A8B8, 302.91, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(32, "germanium", "Ge", 0x7C838C, 1211.4, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(33, "arsenic", "As", 0x6E767E, 1090.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(34, "selenium", "Se", 0x8C6B6E, 494.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(35, "bromine", "Br", 0x8C2D19, 265.8, MaterialState.LIQUID, EnumSet.of(MaterialForm.FLUID), false);
        addElement(36, "krypton", "Kr", 0xA8C8E8, 115.79, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(37, "rubidium", "Rb", 0xC6B2BA, 312.46, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(38, "strontium", "Sr", 0xD4CCA4, 1050.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(39, "yttrium", "Y", 0xB8C2BA, 1799.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(40, "zirconium", "Zr", 0xA4AEB4, 2128.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);

        addElement(41, "niobium", "Nb", 0x82909E, 2750.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(42, "molybdenum", "Mo", 0x7E8C98, 2896.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(43, "technetium", "Tc", 0x94A0A8, 2430.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(44, "ruthenium", "Ru", 0x8A96A0, 2607.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(45, "rhodium", "Rh", 0xC6CDD4, 2237.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(46, "palladium", "Pd", 0xC2C8CC, 1828.05, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(47, "silver", "Ag", 0xDCE3EA, 1234.93, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), false);
        addElement(48, "cadmium", "Cd", 0xA8B0BA, 594.22, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(49, "indium", "In", 0x9BA6B6, 429.75, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(50, "tin", "Sn", 0xC7D0D8, 505.08, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true);

        addElement(51, "antimony", "Sb", 0x9099A4, 903.78, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(52, "tellurium", "Te", 0x8E8B94, 722.66, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(53, "iodine", "I", 0x5E3A6E, 386.85, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(54, "xenon", "Xe", 0x98B8F0, 161.4, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(55, "cesium", "Cs", 0xD6C282, 301.59, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(56, "barium", "Ba", 0xB8B8AE, 1000.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(57, "lanthanum", "La", 0xB2BCC2, 1193.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(58, "cerium", "Ce", 0xB8BCA8, 1068.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(59, "praseodymium", "Pr", 0xA8C0A8, 1208.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(60, "neodymium", "Nd", 0x9E9AB4, 1297.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);

        addElement(61, "promethium", "Pm", 0x8EB8A4, 1315.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(62, "samarium", "Sm", 0xB4B0A4, 1345.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(63, "europium", "Eu", 0xC2B4BE, 1099.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(64, "gadolinium", "Gd", 0xB0BAC4, 1585.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(65, "terbium", "Tb", 0xA8B8B2, 1629.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(66, "dysprosium", "Dy", 0xA4B2B8, 1680.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(67, "holmium", "Ho", 0x9EB4B8, 1734.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(68, "erbium", "Er", 0xB8A8B6, 1802.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(69, "thulium", "Tm", 0xA6B8B6, 1818.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(70, "ytterbium", "Yb", 0xB2B8AC, 1097.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);

        addElement(71, "lutetium", "Lu", 0xA8B6BE, 1925.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(72, "hafnium", "Hf", 0x8894A0, 2506.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(73, "tantalum", "Ta", 0x7A8896, 3290.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(74, "tungsten", "W", 0x5A626A, 3695.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), false);
        addElement(75, "rhenium", "Re", 0x8A929C, 3459.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(76, "osmium", "Os", 0x6A829E, 3306.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(77, "iridium", "Ir", 0xC0C8D2, 2719.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(78, "platinum", "Pt", 0xD2DAE2, 2041.4, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), false);
        addElement(79, "gold", "Au", 0xF2C94C, 1337.33, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true);
        addElement(80, "mercury", "Hg", 0xBCC4CC, 234.32, MaterialState.LIQUID, EnumSet.of(MaterialForm.FLUID), false);

        addElement(81, "thallium", "Tl", 0x98A2AC, 577.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(82, "lead", "Pb", 0x626A78, 600.61, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), false);
        addElement(83, "bismuth", "Bi", 0xB29EB6, 544.7, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(84, "polonium", "Po", 0x8A948E, 527.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(85, "astatine", "At", 0x686074, 575.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(86, "radon", "Rn", 0xB4D0C4, 202.0, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
        addElement(87, "francium", "Fr", 0xA89C92, 300.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(88, "radium", "Ra", 0xB8C6B0, 973.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(89, "actinium", "Ac", 0x9CB8C8, 1323.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(90, "thorium", "Th", 0x7A8482, 2023.0, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT), false);

        addElement(91, "protactinium", "Pa", 0x8E9896, 1841.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(92, "uranium", "U", 0x6E8E64, 1405.3, MaterialState.SOLID, EnumSet.of(MaterialForm.ORE, MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(93, "neptunium", "Np", 0x768A8E, 917.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(94, "plutonium", "Pu", 0x8C7478, 912.5, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT), false);
        addElement(95, "americium", "Am", 0x9A8C8A, 1449.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(96, "curium", "Cm", 0x9C92A4, 1613.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(97, "berkelium", "Bk", 0x9E9098, 1259.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(98, "californium", "Cf", 0xA48C92, 1173.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(99, "einsteinium", "Es", 0xA890A0, 1133.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(100, "fermium", "Fm", 0x9A8CA8, 1800.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);

        addElement(101, "mendelevium", "Md", 0x908AA8, 1100.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(102, "nobelium", "No", 0x888EA6, 1100.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(103, "lawrencium", "Lr", 0x8490A4, 1900.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(104, "rutherfordium", "Rf", 0x7C889C, 2400.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(105, "dubnium", "Db", 0x7A8498, 2500.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(106, "seaborgium", "Sg", 0x788096, 2600.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(107, "bohrium", "Bh", 0x767E92, 2600.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(108, "hassium", "Hs", 0x747C90, 2600.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(109, "meitnerium", "Mt", 0x72788C, 2600.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(110, "darmstadtium", "Ds", 0x747A8A, 2600.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);

        addElement(111, "roentgenium", "Rg", 0x8C8278, 2500.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(112, "copernicium", "Cn", 0x888C94, 283.0, MaterialState.LIQUID, EnumSet.of(MaterialForm.FLUID), false);
        addElement(113, "nihonium", "Nh", 0x868A96, 700.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(114, "flerovium", "Fl", 0x808694, 200.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(115, "moscovium", "Mc", 0x828492, 670.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(116, "livermorium", "Lv", 0x848290, 700.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(117, "tennessine", "Ts", 0x7A748A, 700.0, MaterialState.SOLID, EnumSet.of(MaterialForm.DUST), false);
        addElement(118, "oganesson", "Og", 0x9888B8, 325.0, MaterialState.GAS, EnumSet.of(MaterialForm.GAS), false);
    }

    private void registerCoreAlloys() {
        registerCompound(new MaterialDefinition(
                0, "steel", "FeC", 0x7A828A, 1780.0, MaterialState.SOLID,
                EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE), true
        ));
        registerCompound(new MaterialDefinition(
                0, "bronze", "CuSn", 0xC68B49, 1223.0, MaterialState.SOLID,
                EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), true
        ));
        registerCompound(new MaterialDefinition(
                0, "brass", "CuZn", 0xD9B95B, 1190.0, MaterialState.SOLID,
                EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE), true
        ));
        registerCompound(new MaterialDefinition(
                0, "cupronickel", "CuNi", 0xC29F8A, 1450.0, MaterialState.SOLID,
                EnumSet.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.WIRE), false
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
