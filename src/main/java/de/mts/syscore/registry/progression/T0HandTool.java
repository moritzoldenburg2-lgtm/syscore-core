package de.mts.syscore.registry.progression;

import de.mts.syscore.SysCoreConstants;

import java.util.Objects;

/**
 * Tier-0 GregTech-style durability hand-crafting tools (Iron = 128 uses, Steel = 512 uses).
 * Note: {@code syscore:wrench} (128 uses) is registered in {@code ModItems.WRENCH} and shares {@code c:tools/wrenches}
 * with {@link #STEEL_WRENCH}.
 */
public enum T0HandTool {

    IRON_FORGE_HAMMER("iron_forge_hammer", 128, "c:tools/hammers", false, true,
            "Eisen-Schmiedehammer", "Iron Forge Hammer"),
    STEEL_FORGE_HAMMER("steel_forge_hammer", 512, "c:tools/hammers", false, true,
            "Stahl-Schmiedehammer", "Steel Forge Hammer"),

    IRON_WIRE_CUTTER("iron_wire_cutter", 128, "c:tools/wire_cutters", false, false,
            "Eisen-Drahtschneider", "Iron Wire Cutter"),
    STEEL_WIRE_CUTTER("steel_wire_cutter", 512, "c:tools/wire_cutters", false, false,
            "Stahl-Drahtschneider", "Steel Wire Cutter"),

    IRON_METAL_FILE("iron_metal_file", 128, "c:tools/files", false, true,
            "Eisen-Metallfeile", "Iron Metal File"),
    STEEL_METAL_FILE("steel_metal_file", 512, "c:tools/files", false, true,
            "Stahl-Metallfeile", "Steel Metal File"),

    IRON_MORTAR("iron_mortar", 128, "c:tools/mortars", false, false,
            "Eisen-Mörser", "Iron Mortar"),
    STEEL_MORTAR("steel_mortar", 512, "c:tools/mortars", false, false,
            "Stahl-Mörser", "Steel Mortar"),

    STEEL_WRENCH("steel_wrench", 512, "c:tools/wrenches", true, true,
            "Stahl-Industrieschraubenschlüssel", "Steel Industrial Wrench"),

    IRON_SCREWDRIVER("iron_screwdriver", 128, "c:tools/screwdrivers", false, true,
            "Eisen-Schraubendreher", "Iron Screwdriver"),
    STEEL_SCREWDRIVER("steel_screwdriver", 512, "c:tools/screwdrivers", false, true,
            "Stahl-Schraubendreher", "Steel Screwdriver"),

    IRON_HAND_SAW("iron_hand_saw", 128, "c:tools/saws", false, true,
            "Eisen-Handsäge", "Iron Hand Saw"),
    STEEL_HAND_SAW("steel_hand_saw", 512, "c:tools/saws", false, true,
            "Stahl-Handsäge", "Steel Hand Saw");

    private final String id;
    private final int durability;
    private final String toolTag;
    private final boolean isWorldWrench;
    private final boolean handheldModel;
    private final String nameDe;
    private final String nameEn;

    T0HandTool(
            String id,
            int durability,
            String toolTag,
            boolean isWorldWrench,
            boolean handheldModel,
            String nameDe,
            String nameEn
    ) {
        this.id = Objects.requireNonNull(id);
        this.durability = durability;
        this.toolTag = Objects.requireNonNull(toolTag);
        this.isWorldWrench = isWorldWrench;
        this.handheldModel = handheldModel;
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
    }

    public String id() { return id; }
    public int durability() { return durability; }
    public String toolTag() { return toolTag; }
    public boolean isWorldWrench() { return isWorldWrench; }
    public boolean handheldModel() { return handheldModel; }
    public String nameDe() { return nameDe; }
    public String nameEn() { return nameEn; }
    public String fullItemId() { return SysCoreConstants.MOD_ID + ":" + id; }
}
