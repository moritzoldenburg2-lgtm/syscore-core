package de.mts.syscore.registry.mineral;

import de.mts.syscore.SysCoreConstants;

/**
 * Minimal non-elemental mineral & nuclear intermediate items required by the Element Sourcing & Refining System.
 * (Note: {@code empty_ampoule} is already registered directly on {@code ModItems.EMPTY_AMPOULE}).
 */
public enum AuxiliaryItem {

    ROCK_SALT("rock_salt", 0xE3E8EE, false),
    BORAX_DUST("borax_dust", 0xDCE4EB, false),
    KELP_ASH("kelp_ash", 0x4B544F, false),
    DEPLETED_URANIUM_PELLET("depleted_uranium_pellet", 0x3C4F3B, true);

    private final String id;
    private final int baseHex;
    private final boolean radioactive;

    AuxiliaryItem(String id, int baseHex, boolean radioactive) {
        this.id = id;
        this.baseHex = baseHex & 0x00FFFFFF;
        this.radioactive = radioactive;
    }

    public String id() { return id; }
    public int baseHex() { return baseHex; }
    public boolean radioactive() { return radioactive; }
    public String fullItemId() { return SysCoreConstants.MOD_ID + ":" + id; }
}
