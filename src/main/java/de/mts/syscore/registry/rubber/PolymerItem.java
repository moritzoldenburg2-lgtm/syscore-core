package de.mts.syscore.registry.rubber;

import de.mts.syscore.SysCoreConstants;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java specification of all Polymer Chain items, Insulated Cables, Crushed Vanilla Dusts,
 * and Process Compounds introduced in the Hardcore Progression &amp; Diabolical Tier-1 Overhaul.
 */
public enum PolymerItem {

    // 1. Rubber, Latex & Polymer Chain (12 items)
    RUBBER_DROPLET("rubber_droplet", "Kautschuktropfen", "Rubber Droplet", List.of("c:slimeballs")),
    WOOD_PULP("wood_pulp", "Holzzellstoff", "Wood Pulp", List.of("c:dusts", "c:dusts/wood")),
    RAW_RUBBER_DUST("raw_rubber_dust", "Rohkautschukpulver", "Raw Rubber Dust", List.of("c:dusts", "c:dusts/raw_rubber")),
    UNVULCANIZED_RUBBER_MIX("unvulcanized_rubber_mix", "Unvulkanisierte Gummimischung", "Unvulcanized Rubber Mix", List.of("c:dusts")),
    RUBBER_BAR("rubber_bar", "Gummibarren", "Rubber Bar", List.of("c:ingots", "c:ingots/rubber")),
    RUBBER_SHEET("rubber_sheet", "Gummiplatte", "Rubber Sheet", List.of("c:plates", "c:plates/rubber")),
    RUBBER_RING("rubber_ring", "Gummidichtring", "Rubber Ring", List.of("c:rings", "c:rings/rubber")),
    RUBBER_HOSE("rubber_hose", "Hochdruck-Gummischlauch", "High-Pressure Rubber Hose", List.of()),
    SILICONE_SHEET("silicone_sheet", "Silikonkautschukplatte", "Silicone Rubber Sheet", List.of("c:plates", "c:plates/silicone")),
    SILICONE_RING("silicone_ring", "Silikondichtring", "Silicone O-Ring", List.of("c:rings", "c:rings/silicone")),
    PTFE_SHEET("ptfe_sheet", "PTFE-Platte", "PTFE Sheet", List.of("c:plates", "c:plates/ptfe")),
    PTFE_RING("ptfe_ring", "PTFE-Dichtring", "PTFE Seal Ring", List.of("c:rings", "c:rings/ptfe")),

    // 2. Insulated Intermediate Cables (6 items)
    INSULATED_COPPER_CABLE("insulated_copper_cable", "Isoliertes Kupferkabel", "Insulated Copper Cable", List.of("c:wires/insulated")),
    INSULATED_TIN_CABLE("insulated_tin_cable", "Isoliertes Zinnkabel", "Insulated Tin Cable", List.of("c:wires/insulated")),
    INSULATED_SILVER_CABLE("insulated_silver_cable", "Isoliertes Silberkabel", "Insulated Silver Cable", List.of("c:wires/insulated")),
    INSULATED_GOLD_CABLE("insulated_gold_cable", "Isoliertes Goldkabel", "Insulated Gold Cable", List.of("c:wires/insulated")),
    INSULATED_ALUMINUM_CABLE("insulated_aluminum_cable", "Isoliertes Aluminiumkabel", "Insulated Aluminum Cable", List.of("c:wires/insulated")),
    INSULATED_NIOBIUM_CABLE("insulated_niobium_cable", "Isoliertes Niob-Supraleiterkabel", "Insulated Niobium Cable", List.of("c:wires/insulated")),

    // 3. Crushed Vanilla Dusts & Diabolical Tier-1/2 Process Compounds (10 items)
    LAPIS_DUST("lapis_dust", "Lapislazulistaub", "Lapis Lazuli Dust", List.of("c:dusts", "c:dusts/lapis")),
    QUARTZ_DUST("quartz_dust", "Quarzstaub", "Nether Quartz Dust", List.of("c:dusts", "c:dusts/quartz")),
    ENDER_DUST("ender_dust", "Enderperlenstaub", "Ender Pearl Dust", List.of("c:dusts", "c:dusts/ender_pearl")),
    OBSIDIAN_DUST("obsidian_dust", "Obsidianstaub", "Obsidian Dust", List.of("c:dusts", "c:dusts/obsidian")),
    INDUSTRIAL_GREASE("industrial_grease", "Industrie-Schmierfett", "Industrial Grease", List.of()),
    DIELECTRIC_COMPOUND("dielectric_compound", "Dielektrische Isoliermasse", "Dielectric Compound", List.of()),
    GLOWSTONE_SOLDER_PASTE("glowstone_solder_paste", "Glowstone-Lötpaste", "Glowstone Solder Paste", List.of()),
    RAW_REFRACTORY_MIX("raw_refractory_mix", "Rohe Schamottemischung", "Raw Refractory Mix", List.of()),
    REFRACTORY_BRICK("refractory_brick", "Feuerfester Schamotteziegel", "Refractory Firebrick", List.of("c:ingots/brick")),
    ENDER_SYNC_CORE("ender_sync_core", "Ender-Synchronisationskern", "Ender Sync Core", List.of());

    private final String id;
    private final String nameDe;
    private final String nameEn;
    private final List<String> itemTags;

    PolymerItem(String id, String nameDe, String nameEn, List<String> itemTags) {
        this.id = Objects.requireNonNull(id);
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
        this.itemTags = List.copyOf(itemTags);
    }

    public String id() { return id; }
    public String nameDe() { return nameDe; }
    public String nameEn() { return nameEn; }
    public List<String> itemTags() { return itemTags; }
    public String fullItemId() { return SysCoreConstants.MOD_ID + ":" + id; }
}
