package de.mts.syscore.registry.rubber;

import de.mts.syscore.SysCoreConstants;

import java.util.Objects;

/**
 * Pure-Java specification of the 4 industrial latex &amp; polymer process fluids in SysCore Core.
 */
public enum PolymerFluid {

    RAW_LATEX("raw_latex", 0xEDEBE4, 300, 1100, 2500, false,
            "Rohlatex", "Raw Latex",
            "Eimer mit Rohlatex", "Raw Latex Bucket"),

    MOLTEN_VULCANIZED_RUBBER("molten_vulcanized_rubber", 0x23262B, 450, 1300, 4000, true,
            "Geschmolzener Vulkanisationsgummi", "Molten Vulcanized Rubber",
            "Eimer mit Vulkanisationsgummi", "Molten Vulcanized Rubber Bucket"),

    MOLTEN_SILICONE_RUBBER("molten_silicone_rubber", 0xCFD6DE, 500, 1250, 3500, true,
            "Geschmolzener Silikonkautschuk", "Molten Silicone Rubber",
            "Eimer mit Silikonkautschuk", "Molten Silicone Rubber Bucket"),

    MOLTEN_PTFE("molten_ptfe", 0xE6EDF2, 600, 2150, 3500, true,
            "Geschmolzenes PTFE (Teflon)", "Molten PTFE",
            "Eimer mit geschmolzenem PTFE", "Molten PTFE Bucket");

    private final String id;
    private final int baseHex;
    private final int temperatureK;
    private final int density;
    private final int viscosity;
    private final boolean molten;
    private final String nameDe;
    private final String nameEn;
    private final String bucketDe;
    private final String bucketEn;

    PolymerFluid(
            String id,
            int baseHex,
            int temperatureK,
            int density,
            int viscosity,
            boolean molten,
            String nameDe,
            String nameEn,
            String bucketDe,
            String bucketEn
    ) {
        this.id = Objects.requireNonNull(id);
        this.baseHex = baseHex & 0x00FFFFFF;
        this.temperatureK = temperatureK;
        this.density = density;
        this.viscosity = viscosity;
        this.molten = molten;
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
        this.bucketDe = Objects.requireNonNull(bucketDe);
        this.bucketEn = Objects.requireNonNull(bucketEn);
    }

    public String id() { return id; }
    public int baseHex() { return baseHex; }
    public int temperatureK() { return temperatureK; }
    public int density() { return density; }
    public int viscosity() { return viscosity; }
    public boolean molten() { return molten; }
    public String nameDe() { return nameDe; }
    public String nameEn() { return nameEn; }
    public String bucketDe() { return bucketDe; }
    public String bucketEn() { return bucketEn; }

    public String flowingId() { return "flowing_" + id; }
    public String blockId() { return id + "_block"; }
    public String bucketId() { return id + "_bucket"; }
    public String fullFluidId() { return SysCoreConstants.MOD_ID + ":" + id; }
    public String fullBucketId() { return SysCoreConstants.MOD_ID + ":" + bucketId(); }
}
