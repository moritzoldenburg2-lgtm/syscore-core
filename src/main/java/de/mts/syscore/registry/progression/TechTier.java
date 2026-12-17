package de.mts.syscore.registry.progression;

import java.util.Objects;

/**
 * The 4 industrial voltage &amp; engineering tiers (`LV` through `EV`) for sub-components and circuits.
 */
public enum TechTier {
    LV("lv", "LV", "LV", 0xC86D4B),
    MV("mv", "MV", "MV", 0xBCC7D4),
    HV("hv", "HV", "HV", 0x8E95A8),
    EV("ev", "EV", "EV", 0x4E74BA);

    private final String id;
    private final String labelDe;
    private final String labelEn;
    private final int accentHex;

    TechTier(String id, String labelDe, String labelEn, int accentHex) {
        this.id = Objects.requireNonNull(id);
        this.labelDe = Objects.requireNonNull(labelDe);
        this.labelEn = Objects.requireNonNull(labelEn);
        this.accentHex = accentHex & 0x00FFFFFF;
    }

    public String id() { return id; }
    public String labelDe() { return labelDe; }
    public String labelEn() { return labelEn; }
    public int accentHex() { return accentHex; }
}
