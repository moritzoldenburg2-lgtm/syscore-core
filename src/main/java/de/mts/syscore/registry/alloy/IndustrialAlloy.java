package de.mts.syscore.registry.alloy;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.SmeltingTier;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.mts.syscore.registry.element.ElementForm.*;

/**
 * Pure-Java definition of all 7 industrial alloys in SysCore Core (Phase 1.3 + Diabolical Addendum §1.2).
 */
public enum IndustrialAlloy {

    BRONZE("bronze", 0xC78B46, 1223, SmeltingTier.FURNACE, "Bronze", "Bronze",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, ROD, GEAR, BOLT, STORAGE_BLOCK, MOLTEN)),

    BRASS("brass", 0xD4B44C, 1203, SmeltingTier.FURNACE, "Messing", "Brass",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, ROD, GEAR, BOLT, WIRE, STORAGE_BLOCK, MOLTEN)),

    STEEL("steel", 0x65768F, 1780, SmeltingTier.BLAST_ONLY, "Stahl", "Steel",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, ROD, GEAR, BOLT, SPRING, STORAGE_BLOCK, MOLTEN)),

    SOLDERING_ALLOY("soldering_alloy", 0x9CAAB5, 460, SmeltingTier.FURNACE, "Lötlegierung", "Soldering Alloy",
            EnumSet.of(DUST, INGOT, NUGGET, WIRE, MOLTEN)),

    CUPRONICKEL("cupronickel", 0xC99D85, 1450, SmeltingTier.BLAST_ONLY, "Kupfernickel", "Cupronickel",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, WIRE, COIL, MOLTEN)),

    OSMIRIDIUM("osmiridium", 0x4E74BA, 3100, SmeltingTier.ARC_FURNACE, "Osmiridium", "Osmiridium",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, ROD, GEAR, BOLT, STORAGE_BLOCK, MOLTEN)),

    RED_ALLOY("red_alloy", 0xB82E2E, 1150, SmeltingTier.FURNACE, "Rotlegierung", "Red Alloy",
            EnumSet.of(DUST, INGOT, NUGGET, PLATE, FOIL, WIRE, MOLTEN));

    private final String id;
    private final int baseHex;
    private final int meltingPointK;
    private final SmeltingTier smeltingTier;
    private final String nameDe;
    private final String nameEn;
    private final Set<ElementForm> forms;

    IndustrialAlloy(
            String id,
            int baseHex,
            int meltingPointK,
            SmeltingTier smeltingTier,
            String nameDe,
            String nameEn,
            EnumSet<ElementForm> forms
    ) {
        this.id = Objects.requireNonNull(id);
        this.baseHex = baseHex & 0x00FFFFFF;
        this.meltingPointK = meltingPointK;
        this.smeltingTier = Objects.requireNonNull(smeltingTier);
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
        this.forms = Collections.unmodifiableSet(EnumSet.copyOf(forms));
    }

    public String id() { return id; }
    public int baseHex() { return baseHex; }
    public int meltingPointK() { return meltingPointK; }
    public SmeltingTier smeltingTier() { return smeltingTier; }
    public String nameDe() { return nameDe; }
    public String nameEn() { return nameEn; }
    public Set<ElementForm> forms() { return forms; }

    public boolean has(ElementForm form) {
        return forms.contains(form);
    }

    public Optional<ElementForm> wireForm() {
        if (has(WIRE)) return Optional.of(WIRE);
        if (has(SPECIAL_WIRE)) return Optional.of(SPECIAL_WIRE);
        return Optional.empty();
    }

    public String formatRegistryId(ElementForm form) {
        return form.formatRegistryId(id);
    }

    public String resolveItemId(ElementForm form) {
        if (form == MOLTEN) {
            return SysCoreConstants.MOD_ID + ":molten_" + id + "_bucket";
        }
        return SysCoreConstants.MOD_ID + ":" + formatRegistryId(form);
    }

    public String resolveFluidId() {
        return SysCoreConstants.MOD_ID + ":molten_" + id;
    }
}
