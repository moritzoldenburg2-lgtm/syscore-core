package de.mts.syscore.core.machine;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * Six compact Tier-1 Single-Block (400V / 50Hz) chemical, thermal, cryogenic, and nuclear process machines
 * enabling 100% standalone Survival production of all 51 {@code ChemicalElement}s in {@code syscore-core} (Variant B).
 * Pure Java — zero Minecraft or NeoForge imports.
 */
public enum ProcessMachineType {

    ARC_SMELTER(
            "arc_smelter",
            3200.0,
            Set.of("arc_smelter", "induction_smelter", "arc_furnace", "thermal_extractor", "crystal_grower")
    ),
    FLUID_CASTER(
            "fluid_caster",
            1600.0,
            Set.of("fluid_caster", "fluid_bottler")
    ),
    ELECTROLYZER(
            "electrolyzer",
            3600.0,
            Set.of("electrolyzer", "evaporator")
    ),
    CHEMICAL_REACTOR(
            "chemical_reactor",
            3200.0,
            Set.of("chemical_reactor", "chemical_mixer", "chemical_refiner")
    ),
    CRYO_SEPARATOR(
            "cryo_separator",
            4000.0,
            Set.of("cryo_separator", "air_collector", "air_separator", "cryo_condenser", "cryo_fractionator")
    ),
    NUCLEAR_CELL(
            "nuclear_cell",
            4800.0,
            Set.of("nuclear_cell", "breeder_reactor", "nuclear_reprocessor")
    ),
    WOOD_EXTRACTOR(
            "wood_extractor",
            1800.0,
            Set.of("wood_extractor")
    );

    private final String id;
    private final double basePowerWatts;
    private final Set<String> acceptedRecipeMachines;

    ProcessMachineType(String id, double basePowerWatts, Set<String> acceptedRecipeMachines) {
        this.id = id;
        this.basePowerWatts = basePowerWatts;
        this.acceptedRecipeMachines = Set.copyOf(acceptedRecipeMachines);
    }

    public String getId() {
        return id;
    }

    public double getBasePowerWatts() {
        return basePowerWatts;
    }

    public Set<String> getAcceptedRecipeMachines() {
        return acceptedRecipeMachines;
    }

    public boolean acceptsRecipeMachine(String recipeMachineId) {
        return recipeMachineId != null && acceptedRecipeMachines.contains(recipeMachineId);
    }

    public static Optional<ProcessMachineType> forRecipeMachine(String recipeMachineId) {
        if (recipeMachineId == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(t -> t.acceptsRecipeMachine(recipeMachineId))
                .findFirst();
    }
}
