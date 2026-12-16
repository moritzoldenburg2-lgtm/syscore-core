package de.mts.syscore.registry.element;

import java.util.Objects;

/**
 * Defines all registrable physical, mechanical, specialty, fluid, and gaseous forms of an element,
 * together with their registration kind, {@code c:} common tag group, and registry ID naming pattern.
 */
public enum ElementForm {
    // Base solids (Vanilla silhouettes)
    RAW(FormKind.ITEM, "raw_materials", "raw_%s"),
    INGOT(FormKind.ITEM, "ingots", "%s_ingot"),
    NUGGET(FormKind.ITEM, "nuggets", "%s_nugget"),
    DUST(FormKind.ITEM, "dusts", "%s_dust"),
    CRYSTAL(FormKind.ITEM, "gems", "%s"),                    // graphite, sulfur, iodine
    STORAGE_BLOCK(FormKind.BLOCK, "storage_blocks", "%s_block"),
    RAW_BLOCK(FormKind.BLOCK, "storage_blocks", "raw_%s_block"),

    // Mechanical & electrical intermediates
    PLATE(FormKind.ITEM, "plates", "%s_plate"),
    FOIL(FormKind.ITEM, "foils", "%s_foil"),
    ROD(FormKind.ITEM, "rods", "%s_rod"),
    GEAR(FormKind.ITEM, "gears", "%s_gear"),
    BOLT(FormKind.ITEM, "bolts", "%s_bolt"),
    SPRING(FormKind.ITEM, "springs", "%s_spring"),
    WIRE(FormKind.ITEM, "wires", "%s_wire"),                 // True power conductors (Cu, Ag, Au, Al, Nb)
    SPECIAL_WIRE(FormKind.ITEM, "wires", "%s_wire"),         // Heating/solder/sensor wire (W, Ni, Sn, Pt, ...)
    COIL(FormKind.ITEM, "coils", "%s_coil"),
    MESH(FormKind.ITEM, "meshes", "%s_mesh"),

    // Specialty forms (Free 16x16 silhouettes per Design System Class 2)
    BOULE(FormKind.ITEM, "boules", "%s_boule"),
    WAFER(FormKind.ITEM, "wafers", "%s_wafer"),
    ELECTRODE(FormKind.ITEM, "electrodes", "%s_electrode"),
    CATALYST(FormKind.ITEM, "catalysts", "%s_catalyst_mesh"),
    PELLET(FormKind.ITEM, "pellets", "%s_pellet"),
    FIBER(FormKind.ITEM, "fibers", "%s_fiber"),
    AMPOULE(FormKind.ITEM, "ampoules", "%s_ampoule"),        // Sealed glass ampoule (Hg, Br, Li, Na, K, P)

    // Fluids & gases (NeoForge FluidType + BaseFlowingFluid)
    MOLTEN(FormKind.FLUID, "molten", "molten_%s"),           // Hot, high viscosity, luminous
    LIQUID_RT(FormKind.FLUID, "fluids", "liquid_%s"),        // Room-temperature liquid (Hg, Br)
    CRYO_LIQUID(FormKind.FLUID, "cryo_fluids", "liquid_%s"), // Cryogenic liquefied gas (< 250 K)
    GAS(FormKind.GAS, "gases", "%s_gas");                    // Negative density, no open-world block or bucket

    public enum FormKind {
        ITEM,
        BLOCK,
        FLUID,
        GAS
    }

    private final FormKind kind;
    private final String tagGroup;
    private final String idPattern;

    ElementForm(FormKind kind, String tagGroup, String idPattern) {
        this.kind = Objects.requireNonNull(kind);
        this.tagGroup = Objects.requireNonNull(tagGroup);
        this.idPattern = Objects.requireNonNull(idPattern);
    }

    public FormKind kind() {
        return kind;
    }

    public String tagGroup() {
        return tagGroup;
    }

    public String idPattern() {
        return idPattern;
    }

    /**
     * Formats the unprefixed registry ID for a given element ID, mapping Carbon's native mineral forms
     * ({@code CRYSTAL -> graphite}, {@code STORAGE_BLOCK -> graphite_block}, {@code DUST -> graphite_dust})
     * cleanly to the Native Elemental Ores specification.
     */
    public String formatRegistryId(String elementId) {
        if ("carbon".equals(elementId)) {
            if (this == CRYSTAL) return "graphite";
            if (this == STORAGE_BLOCK) return "graphite_block";
            if (this == DUST) return "graphite_dust";
        }
        return String.format(idPattern, elementId);
    }

    /**
     * Returns the {@code c:} sub-tag material path (e.g. {@code raw_silver} for {@code RAW_BLOCK} -> {@code c:storage_blocks/raw_silver},
     * {@code graphite} for Carbon's {@code CRYSTAL}/{@code STORAGE_BLOCK}/{@code DUST}).
     */
    public String formatTagMaterialName(String elementId) {
        if (this == RAW_BLOCK) {
            return "raw_" + elementId;
        }
        if ("carbon".equals(elementId) && (this == CRYSTAL || this == STORAGE_BLOCK || this == DUST)) {
            return "graphite";
        }
        return elementId;
    }

    public boolean isWireLike() {
        return this == WIRE || this == SPECIAL_WIRE;
    }
}
