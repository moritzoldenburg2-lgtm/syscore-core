package de.mts.syscore.core.material;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MaterialRegistryTest {

    @Test
    void all118PeriodicElementsExistWithUniqueAtomicNumbersAndSymbols() {
        MaterialRegistry registry = new MaterialRegistry();
        List<MaterialDefinition> elements = registry.getAllElements();
        assertEquals(118, elements.size());

        Set<Integer> zSet = new HashSet<>();
        Set<String> symbolSet = new HashSet<>();
        for (MaterialDefinition el : elements) {
            assertTrue(el.atomicNumber() >= 1 && el.atomicNumber() <= 118);
            assertTrue(zSet.add(el.atomicNumber()), "Duplicate atomic number: " + el.atomicNumber());
            assertTrue(symbolSet.add(el.symbol()), "Duplicate symbol: " + el.symbol());
        }
        assertEquals("H", registry.getByAtomicNumber(1).orElseThrow().symbol());
        assertEquals("Og", registry.getByAtomicNumber(118).orElseThrow().symbol());
    }

    @Test
    void vanillaOverridesGasesAndMetalsAreActiveAndDormantElementsCanBeEnabled() {
        MaterialRegistry registry = new MaterialRegistry();

        // Vanilla overrides for Iron, Copper, and Gold Ingots & Raw Ores
        assertEquals(Optional.of("minecraft:iron_ingot"), MaterialRegistry.getVanillaItemOverride("iron", MaterialForm.INGOT));
        assertEquals(Optional.of("minecraft:raw_iron"), MaterialRegistry.getVanillaItemOverride("iron", MaterialForm.ORE));
        assertEquals(Optional.of("minecraft:copper_ingot"), MaterialRegistry.getVanillaItemOverride("copper", MaterialForm.INGOT));
        assertEquals(Optional.of("minecraft:raw_copper"), MaterialRegistry.getVanillaItemOverride("copper", MaterialForm.ORE));
        assertEquals(Optional.of("minecraft:gold_ingot"), MaterialRegistry.getVanillaItemOverride("gold", MaterialForm.INGOT));
        assertEquals(Optional.of("minecraft:raw_gold"), MaterialRegistry.getVanillaItemOverride("gold", MaterialForm.ORE));
        assertEquals(Optional.empty(), MaterialRegistry.getVanillaItemOverride("iron", MaterialForm.PLATE));
        assertEquals("syscore:oxygen_gas_cylinder", MaterialRegistry.resolveItemId("oxygen", MaterialForm.GAS));
        assertEquals("syscore:iron_bucket", MaterialRegistry.resolveItemId("iron", MaterialForm.FLUID));

        // Authentic Vanilla color alignments
        assertEquals(0xD8D8D8, registry.getById("iron").orElseThrow().colorHex());
        assertEquals(0xFAD64A, registry.getById("gold").orElseThrow().colorHex());
        assertEquals(0xE77C56, registry.getById("copper").orElseThrow().colorHex());

        // All 12 Periodic Table gases are active with GAS form
        for (String gas : List.of("hydrogen", "helium", "nitrogen", "oxygen", "fluorine", "neon",
                "chlorine", "argon", "krypton", "xenon", "radon", "oganesson")) {
            assertTrue(registry.isMaterialActive(gas), "Expected gas active: " + gas);
            assertTrue(registry.getById(gas).orElseThrow().forms().contains(MaterialForm.GAS));
        }

        // All Periodic Table metals & core alloys are active with liquid FLUID bucket forms
        for (String metal : List.of("lithium", "titanium", "tungsten", "silver", "platinum",
                "uranium", "neodymium", "gallium", "mercury", "copernicium", "steel", "cupronickel")) {
            assertTrue(registry.isMaterialActive(metal), "Expected metal active: " + metal);
            assertTrue(registry.getById(metal).orElseThrow().forms().contains(MaterialForm.FLUID),
                    "Expected liquid bucket form for metal: " + metal);
        }

        // Dormant metalloids/non-metals remain extensible for add-ons
        assertFalse(registry.isMaterialActive("germanium"));
        assertFalse(registry.isMaterialActive("boron"));

        assertTrue(registry.enableMaterial("germanium", Set.of(MaterialForm.WAFER)));
        assertTrue(registry.isMaterialActive("germanium"));
        assertTrue(registry.getById("germanium").orElseThrow().forms().contains(MaterialForm.WAFER));
    }
}
