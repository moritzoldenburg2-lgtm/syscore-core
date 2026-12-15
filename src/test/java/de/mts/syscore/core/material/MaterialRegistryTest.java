package de.mts.syscore.core.material;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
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
    void tier1SubsetActiveAndAddOnCanActivateDormantElements() {
        MaterialRegistry registry = new MaterialRegistry();
        assertTrue(registry.isMaterialActive("iron"));
        assertTrue(registry.isMaterialActive("copper"));
        assertTrue(registry.isMaterialActive("steel"));
        assertFalse(registry.isMaterialActive("gallium"));
        assertFalse(registry.isMaterialActive("neon"));

        assertTrue(registry.enableMaterial("gallium", Set.of(MaterialForm.WAFER)));
        assertTrue(registry.enableMaterial("neon", Set.of(MaterialForm.GAS)));

        assertTrue(registry.isMaterialActive("gallium"));
        assertTrue(registry.getById("gallium").orElseThrow().forms().contains(MaterialForm.WAFER));
        assertTrue(registry.isMaterialActive("neon"));
        assertTrue(registry.getById("neon").orElseThrow().forms().contains(MaterialForm.GAS));
    }
}
