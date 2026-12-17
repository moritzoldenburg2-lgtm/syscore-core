package de.mts.syscore.registry.progression;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.item.CraftingToolItem;
import de.mts.syscore.platform.item.WrenchItem;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Central NeoForge platform &amp; pure-Java registry for:
 * <ul>
 *     <li>13 {@link T0HandTool} durability crafting tools</li>
 *     <li>7 Screws ({@code <mat>_screw}), 6 Small Gears ({@code <mat>_small_gear}), 7 Reinforced Plates ({@code reinforced_<mat>_plate})</li>
 *     <li>6 Mechanical Transmissions &amp; Harnesses ({@code ball_bearing}, {@code cable_harness_lv}, 4 Multi-Gear Gearboxes)</li>
 *     <li>24 Tiered Sub-Components ({@code machine_frame_*}, {@code motor_*}, {@code pump_*}, {@code piston_*}, {@code conveyor_*}, {@code heating_unit_*})</li>
 *     <li>22 Circuit Boards, Discrete Electronics, Early Processors &amp; Tiered Circuits ({@code circuit_lv_primitive} .. {@code circuit_ev})</li>
 *     <li>12 Structural Chassis, Power/Control Groups &amp; Dedicated Machine Process Cores</li>
 * </ul>
 */
public final class MechanicalPartRegistry {

    public record PartSpec(
            String id,
            String nameDe,
            String nameEn,
            List<String> itemTags
    ) {
        public PartSpec {
            Objects.requireNonNull(id);
            Objects.requireNonNull(nameDe);
            Objects.requireNonNull(nameEn);
            itemTags = List.copyOf(itemTags);
        }

        public String fullItemId() {
            return SysCoreConstants.MOD_ID + ":" + id;
        }
    }

    public static final List<String> SCREW_MATERIALS = List.of(
            "iron", "bronze", "brass", "steel", "aluminum", "titanium", "tungsten"
    );

    public static final List<String> SMALL_GEAR_MATERIALS = List.of(
            "iron", "bronze", "brass", "steel", "cobalt", "titanium"
    );

    public static final List<String> REINFORCED_PLATE_MATERIALS = List.of(
            "iron", "bronze", "steel", "obsidian_steel", "aluminum", "titanium", "osmiridium"
    );

    private static final Map<String, String[]> MAT_LABELS = Map.ofEntries(
            Map.entry("iron", new String[]{"Eisen", "Iron"}),
            Map.entry("bronze", new String[]{"Bronze", "Bronze"}),
            Map.entry("brass", new String[]{"Messing", "Brass"}),
            Map.entry("steel", new String[]{"Stahl", "Steel"}),
            Map.entry("obsidian_steel", new String[]{"Obsidianstahl", "Obsidian-Steel"}),
            Map.entry("aluminum", new String[]{"Aluminium", "Aluminum"}),
            Map.entry("cobalt", new String[]{"Cobalt", "Cobalt"}),
            Map.entry("titanium", new String[]{"Titan", "Titanium"}),
            Map.entry("tungsten", new String[]{"Wolfram", "Tungsten"}),
            Map.entry("osmiridium", new String[]{"Osmiridium", "Osmiridium"})
    );

    private static final Map<String, PartSpec> ALL_PARTS = new LinkedHashMap<>();
    private static final Map<String, DeferredItem<Item>> REGISTERED_PART_ITEMS = new LinkedHashMap<>();
    private static final Map<T0HandTool, DeferredItem<? extends CraftingToolItem>> REGISTERED_T0_TOOLS =
            new EnumMap<>(T0HandTool.class);
    private static boolean initialized = false;

    static {
        defineAllParts();
    }

    private MechanicalPartRegistry() {
    }

    private static void addPart(String id, String de, String en, List<String> tags) {
        if (ALL_PARTS.put(id, new PartSpec(id, de, en, tags)) != null) {
            throw new IllegalStateException("Duplicate progression part ID: " + id);
        }
    }

    private static void defineAllParts() {
        // 1. Screws (7)
        for (String mat : SCREW_MATERIALS) {
            String[] lbl = MAT_LABELS.get(mat);
            List<String> tags = new ArrayList<>(List.of("c:screws", "c:screws/" + mat));
            if ("aluminum".equals(mat)) {
                tags.add("c:screws/aluminium");
            }
            addPart(mat + "_screw", lbl[0] + "schraube", lbl[1] + " Screw", tags);
        }

        // 2. Small Gears (6)
        for (String mat : SMALL_GEAR_MATERIALS) {
            String[] lbl = MAT_LABELS.get(mat);
            addPart(mat + "_small_gear", "Kleines " + lbl[0] + "zahnrad", "Small " + lbl[1] + " Gear",
                    List.of("c:small_gears", "c:small_gears/" + mat));
        }

        // 3. Reinforced Plates (7)
        for (String mat : REINFORCED_PLATE_MATERIALS) {
            String[] lbl = MAT_LABELS.get(mat);
            List<String> tags = new ArrayList<>(List.of("c:plates/reinforced", "c:reinforced_plates/" + mat));
            if ("aluminum".equals(mat)) {
                tags.add("c:reinforced_plates/aluminium");
            }
            addPart("reinforced_" + mat + "_plate", "Verstärkte " + lbl[0] + "platte", "Reinforced " + lbl[1] + " Plate", tags);
        }

        // 4. Bearings, Harnesses & Multi-Gear Gearboxes (6)
        addPart("ball_bearing", "Präzisions-Kugellager", "Precision Ball Bearing", List.of());
        addPart("cable_harness_lv", "LV-Industriekabelbaum", "LV Cable Harness", List.of());
        addPart("basic_gearbox", "Basis-Zweistufengetriebe (T1A)", "Basic Dual-Gearbox (T1A)", List.of("c:gearboxes"));
        addPart("precision_gearbox", "Präzisions-Dreistufengetriebe (T1B)", "Precision Triple-Gearbox (T1B)", List.of("c:gearboxes"));
        addPart("heavy_gearbox_mv", "Schwerlast-MV-Getriebe (T2)", "Heavy MV Gearbox (T2)", List.of("c:gearboxes"));
        addPart("planetary_gearbox_hv", "HV-Planetengetriebe (T3)", "HV Planetary Gearbox (T3)", List.of("c:gearboxes"));

        // 5. Standard 24 Tiered Sub-Components (LV, MV, HV, EV)
        for (TechTier tier : TechTier.values()) {
            String t = tier.id();
            String L = tier.labelDe();
            addPart("machine_frame_" + t, L + "-Maschinenrahmen", L + " Machine Frame", List.of());
            addPart("motor_" + t, L + "-Elektromotor", L + " Electric Motor", List.of());
            addPart("pump_" + t, L + "-Industriepumpe", L + " Electric Pump", List.of());
            addPart("piston_" + t, L + "-Stellkolben", L + " Electric Piston", List.of());
            addPart("conveyor_" + t, L + "-Fördermodul", L + " Conveyor Module", List.of());
            addPart("heating_unit_" + t, L + "-Heizregister", L + " Heating Unit", List.of());
        }

        // 6. Circuit Boards, Discrete Electronics, Processors & 4-Tier Circuits (22)
        addPart("phenolic_board", "Phenolharz-Hartpapierplatine", "Phenolic Circuit Board", List.of());
        addPart("primitive_circuit_board", "Primitive Leiterplatte (T1A)", "Primitive Circuit Board (T1A)", List.of());
        addPart("copper_clad_board", "Kupferkaschierte Leiterplatte", "Copper-Clad PCB", List.of());
        addPart("etched_bronze_board", "Geätzte Trägerplatine (T1B)", "Etched Carrier Board (T1B)", List.of());
        addPart("etched_pcb", "Geätzte Epoxid-Leiterplatte (MV)", "Etched Epoxy PCB (MV)", List.of());
        addPart("multilayer_pcb", "Mehrlagen-Goldleiterplatte (HV)", "Multilayer Gold PCB (HV)", List.of());
        addPart("ptfe_quantum_board", "PTFE-Quantenleiterplatte (EV)", "PTFE Quantum Board (EV)", List.of());

        addPart("red_alloy_bus", "Rotlegierungs-Signalbus", "Red Alloy Signal Bus", List.of());
        addPart("lapis_capacitor", "Lapis-Schichtkondensator", "Lapis Dielectric Capacitor", List.of());
        addPart("quartz_oscillator", "Quarz-Taktoszillator", "Quartz Crystal Oscillator", List.of());
        addPart("resistor", "Kohleschichtwiderstand", "Carbon-Film Resistor", List.of());
        addPart("vacuum_tube", "Elektronenröhre", "Vacuum Tube", List.of());
        addPart("capacitor", "Elektrolytkondensator", "Electrolytic Capacitor", List.of());
        addPart("smd_diode", "Silizium-SMD-Diode", "Silicon SMD Diode", List.of());
        addPart("smd_transistor", "Germanium-SMD-Transistor", "Germanium SMD Transistor", List.of());
        addPart("tantalum_capacitor", "Tantal-SMD-Kondensator", "Tantalum SMD Capacitor", List.of());

        addPart("circuit_lv_primitive", "Primitive LV-Logikplatine (T1A)", "Primitive LV Logic Board (T1A)",
                List.of("c:circuits/primitive"));
        addPart("simple_processor", "Einfacher Taktprozessor (T1B)", "Simple Clocked Processor (T1B)", List.of());
        addPart("circuit_lv", "LV-Industriesteuerplatine (T1B)", "Precision LV Control Circuit (T1B)",
                List.of("c:circuits", "c:circuits/lv"));
        addPart("circuit_mv", "MV-Mikroprozessorplatine (T2)", "MV Microprocessor Circuit (T2)",
                List.of("c:circuits", "c:circuits/mv"));
        addPart("circuit_hv", "HV-Signalprozessor-Array (T3)", "HV Signal Processor Array (T3)",
                List.of("c:circuits", "c:circuits/hv"));
        addPart("circuit_ev", "EV-Quantensteuerkern (T4)", "EV Quantum Control Core (T4)",
                List.of("c:circuits", "c:circuits/ev"));

        // 7. 4-Group Power, Control, Chassis & 7 Dedicated Process Cores (12)
        addPart("psu_lv", "LV-Schaltnetzteilgruppe", "LV Power Supply Unit", List.of());
        addPart("control_panel_lv", "LV-Industrie-Steuerkonsole (T1B)", "LV Industrial Control Panel (T1B)", List.of());

        addPart("heavy_chassis_t1a", "Verstärktes T1A-Maschinenchassis", "Reinforced T1A Machine Chassis", List.of());
        addPart("heavy_chassis_t1b", "Schweres T1B-Stahlchassis", "Heavy T1B Steel Chassis", List.of());
        addPart("heavy_chassis_obsidian", "Thermisches Obsidianstahl-Chassis", "Thermal Obsidian-Steel Chassis", List.of());

        addPart("crushing_drum", "Gehärtete Brechwalze", "Hardened Crushing Drum", List.of());
        addPart("hydraulic_press_head", "Hydraulischer Presskopf", "Hydraulic Press Head", List.of());
        addPart("wire_drawing_die", "Präzisions-Ziehsteinmodul", "Wire Drawing Die Assembly", List.of());
        addPart("thermal_chamber_lv", "Schamotte-Brennkammer", "Refractory Thermal Chamber", List.of());
        addPart("electrode_rack_lv", "Hochstrom-Elektrodenregister", "High-Current Electrode Rack", List.of());
        addPart("pressure_vessel_lv", "Verstärkter Reaktionsdruckbehälter", "Reinforced Pressure Vessel", List.of());
        addPart("arc_furnace_core", "Lichtbogen-Schmelzkern", "Electric Arc Furnace Core", List.of());
    }

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        for (T0HandTool tool : T0HandTool.values()) {
            DeferredItem<? extends CraftingToolItem> reg = tool.isWorldWrench()
                    ? ModItems.ITEMS.registerItem(tool.id(), p -> new WrenchItem(p, tool.durability()))
                    : ModItems.ITEMS.registerItem(tool.id(), p -> new CraftingToolItem(p, tool.durability()));
            REGISTERED_T0_TOOLS.put(tool, reg);
        }

        for (PartSpec part : ALL_PARTS.values()) {
            REGISTERED_PART_ITEMS.put(part.id(), ModItems.ITEMS.registerSimpleItem(part.id()));
        }
    }

    public static Map<String, PartSpec> getAllPartSpecs() {
        return Collections.unmodifiableMap(ALL_PARTS);
    }

    public static DeferredItem<Item> getPartItem(String id) {
        DeferredItem<Item> item = REGISTERED_PART_ITEMS.get(id);
        if (item == null) {
            throw new IllegalArgumentException("Unknown progression part: " + id);
        }
        return item;
    }

    public static DeferredItem<? extends CraftingToolItem> getT0Tool(T0HandTool tool) {
        return REGISTERED_T0_TOOLS.get(tool);
    }
}
