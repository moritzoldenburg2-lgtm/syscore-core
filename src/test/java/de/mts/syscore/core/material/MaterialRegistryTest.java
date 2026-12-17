package de.mts.syscore.core.material;

import de.mts.syscore.api.MaterialForm;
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
    void active51ElementsAreSynchronizedAndDormantElementsCanBeEnabledByAddOns() {
        MaterialRegistry registry = new MaterialRegistry();
        assertEquals(51, registry.getActiveMaterials().size(), "51 technical ChemicalElements active by default");

        assertEquals(Optional.of("minecraft:iron_ingot"), MaterialRegistry.getVanillaItemOverride("iron", MaterialForm.INGOT));
        assertEquals(Optional.of("minecraft:raw_iron"), MaterialRegistry.getVanillaItemOverride("iron", MaterialForm.ORE));
        assertEquals("syscore:molten_iron_bucket", MaterialRegistry.resolveItemId("iron", MaterialForm.FLUID));
        assertEquals("syscore:gas_canister", MaterialRegistry.resolveItemId("oxygen", MaterialForm.GAS));

        assertTrue(registry.isMaterialActive("silver"));
        assertTrue(registry.isMaterialActive("osmium"));
        assertTrue(registry.isMaterialActive("neon"));
        assertFalse(registry.isMaterialActive("gallium"));
        assertFalse(registry.isMaterialActive("radon"));

        assertTrue(registry.enableMaterial("gallium", Set.of(MaterialForm.WAFER)));
        assertTrue(registry.isMaterialActive("gallium"));
        assertTrue(registry.getById("gallium").orElseThrow().forms().contains(MaterialForm.WAFER));
    }
}
