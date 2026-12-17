package de.mts.syscore.core.material;

import java.util.LinkedHashSet;
import de.mts.syscore.api.MaterialForm;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementCategory;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.OreMaterial;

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
 * Complete 118-element IUPAC Periodic Table registry synchronized directly with the 51-element
 * {@link ChemicalElement} and 7-ore {@link OreMaterial} specifications.
 * Elements outside the 51 core industrial elements remain dormant by default and can be dynamically
 * activated by SysCore add-ons via {@link #enableMaterial(String, Set)}.
 */
public class MaterialRegistry {

    private static final MaterialRegistry INSTANCE = new MaterialRegistry();

    private final Map<String, MaterialDefinition> materialsById = new LinkedHashMap<>();
    private final Map<Integer, MaterialDefinition> elementsByZ = new LinkedHashMap<>();
    private final Map<String, Boolean> activeFlags = new LinkedHashMap<>();
    private final Map<String, Set<MaterialForm>> activeForms = new LinkedHashMap<>();

    public MaterialRegistry() {
        registerAll118BaseElements();
        overlay51ChemicalElements();
        registerCoreAlloys();
    }

    public static MaterialRegistry getInstance() {
        return INSTANCE;
    }

    public static Optional<String> getVanillaItemOverride(String materialId, MaterialForm form) {
        if (materialId == null || form == null) {
            return Optional.empty();
        }
        return switch (materialId) {
            case "iron" -> form == MaterialForm.INGOT ? Optional.of("minecraft:iron_ingot") : form == MaterialForm.ORE ? Optional.of("minecraft:raw_iron") : Optional.<String>empty();
            case "copper" -> form == MaterialForm.INGOT ? Optional.of("minecraft:copper_ingot") : form == MaterialForm.ORE ? Optional.of("minecraft:raw_copper") : Optional.<String>empty();
            case "gold" -> form == MaterialForm.INGOT ? Optional.of("minecraft:gold_ingot") : form == MaterialForm.ORE ? Optional.of("minecraft:raw_gold") : Optional.<String>empty();
            default -> Optional.empty();
        };
    }

    public static String resolveItemId(String materialId, MaterialForm form) {
        Optional<String> vo = getVanillaItemOverride(materialId, form);
        if (vo.isPresent()) {
            return vo.get();
        }
        Optional<ChemicalElement> chemOpt = ChemicalElement.byId(materialId);
        if (chemOpt.isPresent()) {
            ChemicalElement el = chemOpt.get();
                if (form == MaterialForm.ORE) {
                    Optional<OreMaterial> om = OreMaterial.byElement(el);
                    if (om.isPresent()) {
                        String bId = om.get().hasStoneOre() ? om.get().stoneBlockId() : om.get().deepslateBlockId();
                        return SysCoreConstants.MOD_ID + ":" + bId;
                    }
                    var cm = de.mts.syscore.registry.mineral.CompoundMineral.primaryMineralForElement(el.id());
                    if (cm.isPresent()) {
                        return SysCoreConstants.MOD_ID + ":" + cm.get().primaryBlockId();
                    }
                    if (el.has(ElementForm.RAW)) return el.resolveItemId(ElementForm.RAW);
                }
                if (form == MaterialForm.DUST) {
                    if (el.has(ElementForm.DUST)) return el.resolveItemId(ElementForm.DUST);
                }
                if (form == MaterialForm.INGOT) {
                    if (el.has(ElementForm.INGOT)) return el.resolveItemId(ElementForm.INGOT);
                    if (el.has(ElementForm.CRYSTAL)) return el.resolveItemId(ElementForm.CRYSTAL);
                    if (el.has(ElementForm.BOULE)) return el.resolveItemId(ElementForm.BOULE);
                    if (el.has(ElementForm.AMPOULE)) return el.resolveItemId(ElementForm.AMPOULE);
                    if (el.has(ElementForm.PELLET)) return el.resolveItemId(ElementForm.PELLET);
                }
                if (form == MaterialForm.PLATE) {
                    if (el.has(ElementForm.PLATE)) return el.resolveItemId(ElementForm.PLATE);
                }
                if (form == MaterialForm.WIRE) {
                    if (el.wireForm().isPresent()) return el.resolveItemId(el.wireForm().get());
                }
                if (form == MaterialForm.WAFER) {
                    if (el.has(ElementForm.WAFER)) return el.resolveItemId(ElementForm.WAFER);
                }
                if (form == MaterialForm.FLUID) {
                    if (el.has(ElementForm.MOLTEN)) return el.resolveItemId(ElementForm.MOLTEN);
                    if (el.has(ElementForm.LIQUID_RT)) return el.resolveItemId(ElementForm.LIQUID_RT);
                    if (el.has(ElementForm.CRYO_LIQUID)) return el.resolveItemId(ElementForm.CRYO_LIQUID);
                }
                if (form == MaterialForm.GAS) {
                    if (el.has(ElementForm.GAS)) return SysCoreConstants.MOD_ID + ":gas_canister";
                }
        }
        return SysCoreConstants.MOD_ID + ":" + materialId + "_" + form.name().toLowerCase(Locale.ROOT);
    }

    private void overlay51ChemicalElements() {
        for (ChemicalElement el : ChemicalElement.values()) {
            MaterialDefinition prev = elementsByZ.get(el.atomicNumber());
            MaterialState state = el.category() == ElementCategory.GAS
                    ? MaterialState.GAS
                    : ((el == ChemicalElement.MERCURY || el == ChemicalElement.BROMINE)
                    ? MaterialState.LIQUID
                    : MaterialState.SOLID);

            Set<MaterialForm> mapped = new LinkedHashSet<>();
            if (el.has(ElementForm.RAW)
                    || OreMaterial.byElement(el).isPresent()
                    || de.mts.syscore.registry.mineral.CompoundMineral.primaryMineralForElement(el.id()).isPresent()) {
                mapped.add(MaterialForm.ORE);
            }
            if (el.has(ElementForm.DUST)) mapped.add(MaterialForm.DUST);
            if (el.has(ElementForm.INGOT) || el.has(ElementForm.CRYSTAL) || el.has(ElementForm.BOULE)
                    || el.has(ElementForm.AMPOULE) || el.has(ElementForm.PELLET)) {
                mapped.add(MaterialForm.INGOT);
            }
            if (el.has(ElementForm.PLATE)) mapped.add(MaterialForm.PLATE);
            if (el.wireForm().isPresent()) mapped.add(MaterialForm.WIRE);
            if (el.has(ElementForm.WAFER)) mapped.add(MaterialForm.WAFER);
            if (el.has(ElementForm.MOLTEN) || el.has(ElementForm.LIQUID_RT) || el.has(ElementForm.CRYO_LIQUID)) {
                mapped.add(MaterialForm.FLUID);
            }
            if (el.has(ElementForm.GAS)) mapped.add(MaterialForm.GAS);

            double tempK = prev != null && el.category() == ElementCategory.GAS
                    ? prev.meltingPointK()
                    : el.phaseTransitionK();

            addElement(el.atomicNumber(), el.id(), el.symbol(), el.baseHex(), tempK, state, mapped, true);
        }
    }

    private void registerAll118BaseElements() {
        Set<MaterialForm> dormantSolid = new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST, MaterialForm.INGOT));
        Set<MaterialForm> dormantGas = new LinkedHashSet<>(java.util.List.of(MaterialForm.GAS));
        Set<MaterialForm> dormantLiquid = new LinkedHashSet<>(java.util.List.of(MaterialForm.FLUID));

        addElement(1, "hydrogen", "H", 0x79BAFF, 14.01, MaterialState.GAS, dormantGas, false);
        addElement(2, "helium", "He", 0xF0DF8A, 0.95, MaterialState.GAS, dormantGas, false);
        addElement(3, "lithium", "Li", 0xC9CED6, 453.65, MaterialState.SOLID, dormantSolid, false);
        addElement(4, "beryllium", "Be", 0x9FC2A6, 1560.0, MaterialState.SOLID, dormantSolid, false);
        addElement(5, "boron", "B", 0x423E47, 2349.0, MaterialState.SOLID, dormantSolid, false);
        addElement(6, "carbon", "C", 0x4B5668, 3915.0, MaterialState.SOLID, dormantSolid, false);
        addElement(7, "nitrogen", "N", 0x9AB8E0, 63.15, MaterialState.GAS, dormantGas, false);
        addElement(8, "oxygen", "O", 0x58C4F6, 54.36, MaterialState.GAS, dormantGas, false);
        addElement(9, "fluorine", "F", 0xD6E378, 53.53, MaterialState.GAS, dormantGas, false);
        addElement(10, "neon", "Ne", 0xFF6E4A, 24.56, MaterialState.GAS, dormantGas, false);

        addElement(11, "sodium", "Na", 0xCFD4DB, 370.87, MaterialState.SOLID, dormantSolid, false);
        addElement(12, "magnesium", "Mg", 0xC7C9D1, 923.0, MaterialState.SOLID, dormantSolid, false);
        addElement(13, "aluminum", "Al", 0xBCC7D4, 933.47, MaterialState.SOLID, dormantSolid, false);
        addElement(14, "silicon", "Si", 0x4A5264, 1687.0, MaterialState.SOLID, dormantSolid, false);
        addElement(15, "phosphorus", "P", 0xB84B3E, 317.3, MaterialState.SOLID, dormantSolid, false);
        addElement(16, "sulfur", "S", 0xD4CC33, 388.36, MaterialState.SOLID, dormantSolid, false);
        addElement(17, "chlorine", "Cl", 0xB8D94C, 171.6, MaterialState.GAS, dormantGas, false);
        addElement(18, "argon", "Ar", 0xA879E6, 83.8, MaterialState.GAS, dormantGas, false);
        addElement(19, "potassium", "K", 0xC7C2D1, 336.53, MaterialState.SOLID, dormantSolid, false);
        addElement(20, "calcium", "Ca", 0xE2DDD2, 1115.0, MaterialState.SOLID, dormantSolid, false);

        addElement(21, "scandium", "Sc", 0xC6D0D8, 1814.0, MaterialState.SOLID, dormantSolid, false);
        addElement(22, "titanium", "Ti", 0x8E95A8, 1941.0, MaterialState.SOLID, dormantSolid, false);
        addElement(23, "vanadium", "V", 0x84909E, 2183.0, MaterialState.SOLID, dormantSolid, false);
        addElement(24, "chromium", "Cr", 0xC9D4DE, 2180.0, MaterialState.SOLID, dormantSolid, false);
        addElement(25, "manganese", "Mn", 0x8F8088, 1519.0, MaterialState.SOLID, dormantSolid, false);
        addElement(26, "iron", "Fe", 0xB8BDC4, 1811.0, MaterialState.SOLID, dormantSolid, false);
        addElement(27, "cobalt", "Co", 0x3F62A8, 1768.0, MaterialState.SOLID, dormantSolid, false);
        addElement(28, "nickel", "Ni", 0xB0AE96, 1728.0, MaterialState.SOLID, dormantSolid, false);
        addElement(29, "copper", "Cu", 0xC86D4B, 1357.77, MaterialState.SOLID, dormantSolid, false);
        addElement(30, "zinc", "Zn", 0x9BB0B0, 692.68, MaterialState.SOLID, dormantSolid, false);

        addElement(31, "gallium", "Ga", 0x96B8CA, 302.91, MaterialState.SOLID, dormantSolid, false);
        addElement(32, "germanium", "Ge", 0x6E7382, 1211.4, MaterialState.SOLID, dormantSolid, false);
        addElement(33, "arsenic", "As", 0x767E88, 1090.0, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(34, "selenium", "Se", 0x9E6E72, 494.0, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(35, "bromine", "Br", 0x8C2D19, 265.8, MaterialState.LIQUID, dormantLiquid, false);
        addElement(36, "krypton", "Kr", 0x7BE0D6, 115.79, MaterialState.GAS, dormantGas, false);
        addElement(37, "rubidium", "Rb", 0xD0B8C2, 312.46, MaterialState.SOLID, dormantSolid, false);
        addElement(38, "strontium", "Sr", 0xDED4AE, 1050.0, MaterialState.SOLID, dormantSolid, false);
        addElement(39, "yttrium", "Y", 0xC2CCC4, 1799.0, MaterialState.SOLID, dormantSolid, false);
        addElement(40, "zirconium", "Zr", 0x9CA6A3, 2128.0, MaterialState.SOLID, dormantSolid, false);

        addElement(41, "niobium", "Nb", 0x6F7A99, 2750.0, MaterialState.SOLID, dormantSolid, false);
        addElement(42, "molybdenum", "Mo", 0x748494, 2896.0, MaterialState.SOLID, dormantSolid, false);
        addElement(43, "technetium", "Tc", 0x9EACB6, 2430.0, MaterialState.SOLID, dormantSolid, false);
        addElement(44, "ruthenium", "Ru", 0x94A2AC, 2607.0, MaterialState.SOLID, dormantSolid, false);
        addElement(45, "rhodium", "Rh", 0xD4DCE4, 2237.0, MaterialState.SOLID, dormantSolid, false);
        addElement(46, "palladium", "Pd", 0xB5B2A8, 1828.05, MaterialState.SOLID, dormantSolid, false);
        addElement(47, "silver", "Ag", 0xB0BED1, 1234.93, MaterialState.SOLID, dormantSolid, false);
        addElement(48, "cadmium", "Cd", 0xB6BEC8, 594.22, MaterialState.SOLID, dormantSolid, false);
        addElement(49, "indium", "In", 0xA6B2C4, 429.75, MaterialState.SOLID, dormantSolid, false);
        addElement(50, "tin", "Sn", 0xA7B5BF, 505.08, MaterialState.SOLID, dormantSolid, false);

        addElement(51, "antimony", "Sb", 0x7A83A3, 903.78, MaterialState.SOLID, dormantSolid, false);
        addElement(52, "tellurium", "Te", 0x96929E, 722.66, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(53, "iodine", "I", 0x4F2B63, 386.85, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(54, "xenon", "Xe", 0x5E8BFF, 161.4, MaterialState.GAS, dormantGas, false);
        addElement(55, "cesium", "Cs", 0xE8C868, 301.59, MaterialState.SOLID, dormantSolid, false);
        addElement(56, "barium", "Ba", 0xC4C6BA, 1000.0, MaterialState.SOLID, dormantSolid, false);
        addElement(57, "lanthanum", "La", 0xBCC8CE, 1193.0, MaterialState.SOLID, dormantSolid, false);
        addElement(58, "cerium", "Ce", 0xC6CAAE, 1068.0, MaterialState.SOLID, dormantSolid, false);
        addElement(59, "praseodymium", "Pr", 0xB0CCA8, 1208.0, MaterialState.SOLID, dormantSolid, false);
        addElement(60, "neodymium", "Nd", 0x666E80, 1297.0, MaterialState.SOLID, dormantSolid, false);

        addElement(61, "promethium", "Pm", 0x94C6AE, 1315.0, MaterialState.SOLID, dormantSolid, false);
        addElement(62, "samarium", "Sm", 0xC0BCA8, 1345.0, MaterialState.SOLID, dormantSolid, false);
        addElement(63, "europium", "Eu", 0xCEBAC8, 1099.0, MaterialState.SOLID, dormantSolid, false);
        addElement(64, "gadolinium", "Gd", 0xBCC6D0, 1585.0, MaterialState.SOLID, dormantSolid, false);
        addElement(65, "terbium", "Tb", 0xB2C6BE, 1629.0, MaterialState.SOLID, dormantSolid, false);
        addElement(66, "dysprosium", "Dy", 0xAEC0C8, 1680.0, MaterialState.SOLID, dormantSolid, false);
        addElement(67, "holmium", "Ho", 0xA6C2C8, 1734.0, MaterialState.SOLID, dormantSolid, false);
        addElement(68, "erbium", "Er", 0xCAAEC2, 1802.0, MaterialState.SOLID, dormantSolid, false);
        addElement(69, "thulium", "Tm", 0xB0C6C2, 1818.0, MaterialState.SOLID, dormantSolid, false);
        addElement(70, "ytterbium", "Yb", 0xBEC6B6, 1097.0, MaterialState.SOLID, dormantSolid, false);

        addElement(71, "lutetium", "Lu", 0xB4C4CE, 1925.0, MaterialState.SOLID, dormantSolid, false);
        addElement(72, "hafnium", "Hf", 0x94A2B0, 2506.0, MaterialState.SOLID, dormantSolid, false);
        addElement(73, "tantalum", "Ta", 0x5B6B7A, 3290.0, MaterialState.SOLID, dormantSolid, false);
        addElement(74, "tungsten", "W", 0x3D4552, 3695.0, MaterialState.SOLID, dormantSolid, false);
        addElement(75, "rhenium", "Re", 0x949EA8, 3459.0, MaterialState.SOLID, dormantSolid, false);
        addElement(76, "osmium", "Os", 0x3E5C99, 3306.0, MaterialState.SOLID, dormantSolid, false);
        addElement(77, "iridium", "Ir", 0x9FAEC4, 2719.0, MaterialState.SOLID, dormantSolid, false);
        addElement(78, "platinum", "Pt", 0x82A0BD, 2041.4, MaterialState.SOLID, dormantSolid, false);
        addElement(79, "gold", "Au", 0xE8C148, 1337.33, MaterialState.SOLID, dormantSolid, false);
        addElement(80, "mercury", "Hg", 0xB8C2CC, 234.32, MaterialState.LIQUID, dormantLiquid, false);

        addElement(81, "thallium", "Tl", 0xA2ACB8, 577.0, MaterialState.SOLID, dormantSolid, false);
        addElement(82, "lead", "Pb", 0x4E5569, 600.61, MaterialState.SOLID, dormantSolid, false);
        addElement(83, "bismuth", "Bi", 0x9E82A3, 544.7, MaterialState.SOLID, dormantSolid, false);
        addElement(84, "polonium", "Po", 0x96A49A, 527.0, MaterialState.SOLID, dormantSolid, false);
        addElement(85, "astatine", "At", 0x706680, 575.0, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(86, "radon", "Rn", 0x78E0A8, 202.0, MaterialState.GAS, dormantGas, false);
        addElement(87, "francium", "Fr", 0xB8AA9E, 300.0, MaterialState.SOLID, dormantSolid, false);
        addElement(88, "radium", "Ra", 0x9CE0A8, 973.0, MaterialState.SOLID, dormantSolid, false);
        addElement(89, "actinium", "Ac", 0xA2C6DA, 1323.0, MaterialState.SOLID, dormantSolid, false);
        addElement(90, "thorium", "Th", 0x525C54, 2023.0, MaterialState.SOLID, dormantSolid, false);

        addElement(91, "protactinium", "Pa", 0x9AA6A2, 1841.0, MaterialState.SOLID, dormantSolid, false);
        addElement(92, "uranium", "U", 0x4E7A4B, 1405.3, MaterialState.SOLID, dormantSolid, false);
        addElement(93, "neptunium", "Np", 0x7E9AA0, 917.0, MaterialState.SOLID, dormantSolid, false);
        addElement(94, "plutonium", "Pu", 0x8F4A57, 912.5, MaterialState.SOLID, dormantSolid, false);
        addElement(95, "americium", "Am", 0xAE9A96, 1449.0, MaterialState.SOLID, dormantSolid, false);
        addElement(96, "curium", "Cm", 0xAC9EB8, 1613.0, MaterialState.SOLID, dormantSolid, false);
        addElement(97, "berkelium", "Bk", 0xB09CA8, 1259.0, MaterialState.SOLID, dormantSolid, false);
        addElement(98, "californium", "Cf", 0xB698A0, 1173.0, MaterialState.SOLID, dormantSolid, false);
        addElement(99, "einsteinium", "Es", 0xBA9CB0, 1133.0, MaterialState.SOLID, dormantSolid, false);
        addElement(100, "fermium", "Fm", 0xA898BA, 1800.0, MaterialState.SOLID, dormantSolid, false);

        addElement(101, "mendelevium", "Md", 0x9E96BA, 1100.0, MaterialState.SOLID, dormantSolid, false);
        addElement(102, "nobelium", "No", 0x949CB8, 1100.0, MaterialState.SOLID, dormantSolid, false);
        addElement(103, "lawrencium", "Lr", 0x909EB6, 1900.0, MaterialState.SOLID, dormantSolid, false);
        addElement(104, "rutherfordium", "Rf", 0x8A96AE, 2400.0, MaterialState.SOLID, dormantSolid, false);
        addElement(105, "dubnium", "Db", 0x8692AA, 2500.0, MaterialState.SOLID, dormantSolid, false);
        addElement(106, "seaborgium", "Sg", 0x848EA8, 2600.0, MaterialState.SOLID, dormantSolid, false);
        addElement(107, "bohrium", "Bh", 0x828CA4, 2600.0, MaterialState.SOLID, dormantSolid, false);
        addElement(108, "hassium", "Hs", 0x808AA2, 2600.0, MaterialState.SOLID, dormantSolid, false);
        addElement(109, "meitnerium", "Mt", 0x7E869E, 2600.0, MaterialState.SOLID, dormantSolid, false);
        addElement(110, "darmstadtium", "Ds", 0x82889C, 2600.0, MaterialState.SOLID, dormantSolid, false);

        addElement(111, "roentgenium", "Rg", 0xB89E82, 2500.0, MaterialState.SOLID, dormantSolid, false);
        addElement(112, "copernicium", "Cn", 0x9CA4B0, 283.0, MaterialState.LIQUID, dormantLiquid, false);
        addElement(113, "nihonium", "Nh", 0x969CAA, 700.0, MaterialState.SOLID, dormantSolid, false);
        addElement(114, "flerovium", "Fl", 0x8E96A6, 200.0, MaterialState.SOLID, dormantSolid, false);
        addElement(115, "moscovium", "Mc", 0x9294A4, 670.0, MaterialState.SOLID, dormantSolid, false);
        addElement(116, "livermorium", "Lv", 0x9692A2, 700.0, MaterialState.SOLID, dormantSolid, false);
        addElement(117, "tennessine", "Ts", 0x847C96, 700.0, MaterialState.SOLID, new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST)), false);
        addElement(118, "oganesson", "Og", 0x9D7BFF, 325.0, MaterialState.GAS, dormantGas, false);
    }

    private void registerCoreAlloys() {
        Set<MaterialForm> alloyForms = new LinkedHashSet<>(java.util.List.of(MaterialForm.DUST, MaterialForm.INGOT, MaterialForm.PLATE, MaterialForm.WIRE, MaterialForm.FLUID));
        registerCompound(new MaterialDefinition(0, "steel", "FeC", 0x65768F, 1780.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "bronze", "CuSn", 0xC78B46, 1223.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "brass", "CuZn", 0xD4B44C, 1203.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "soldering_alloy", "SnPbSb", 0x9CAAB5, 460.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "cupronickel", "CuNi", 0xC99D85, 1450.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "osmiridium", "OsIr", 0x4E74BA, 3100.0, MaterialState.SOLID, alloyForms, false));
        registerCompound(new MaterialDefinition(0, "red_alloy", "CuRs4", 0xB82E2E, 1150.0, MaterialState.SOLID, alloyForms, false));
    }

    private void addElement(int z, String id, String symbol, int colorHex, double meltingPointK,
                            MaterialState state, Set<MaterialForm> forms, boolean activeByDefault) {
        MaterialDefinition def = new MaterialDefinition(z, id, symbol, colorHex, meltingPointK, state, forms, activeByDefault);
        materialsById.put(id, def);
        elementsByZ.put(z, def);
        activeFlags.put(id, activeByDefault);
        activeForms.put(id, new LinkedHashSet<>(forms));
    }

    public void registerCompound(MaterialDefinition def) {
        Objects.requireNonNull(def, "def");
        materialsById.put(def.id(), def);
        if (def.atomicNumber() > 0) {
            elementsByZ.put(def.atomicNumber(), def);
        }
        activeFlags.put(def.id(), def.activeByDefault());
        Set<MaterialForm> formSet = def.forms().isEmpty()
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(def.forms());
        activeForms.put(def.id(), formSet);
    }

    public boolean enableMaterial(String id, Set<MaterialForm> extraForms) {
        Objects.requireNonNull(id, "id");
        MaterialDefinition existing = materialsById.get(id);
        if (existing == null) {
            return false;
        }
        activeFlags.put(id, true);
        Set<MaterialForm> merged = activeForms.computeIfAbsent(id, k -> new LinkedHashSet<>());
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
