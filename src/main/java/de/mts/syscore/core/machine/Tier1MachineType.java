package de.mts.syscore.core.machine;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * Five core mechanical Tier-1 single-block processing machine types, mapped to all mechanical
 * {@code SysCoreMachineRecipe} categories. Pure Java — zero Minecraft or NeoForge imports.
 */
public enum Tier1MachineType {
    CRUSHER("crusher", 1200.0, 1, Set.of("crusher", "pulverizer", "centrifuge", "precision_saw")),
    PLATE_BENDER("plate_bender", 1600.0, 3, Set.of("plate_bender", "rolling_mill", "metal_former", "compactor", "extruder", "weaving_press")),
    WIREMILL("wiremill", 1400.0, 2, Set.of("wiremill", "coiler")),
    ELECTRIC_FURNACE("electric_furnace", 2400.0, 1, Set.of("electric_furnace")),
    ASSEMBLER("assembler", 2000.0, 6, Set.of("assembler"));

    private final String id;
    private final double basePowerWatts;
    private final int inputSlotCount;
    private final Set<String> acceptedRecipeMachines;

    Tier1MachineType(String id, double basePowerWatts, int inputSlotCount, Set<String> acceptedRecipeMachines) {
        this.id = id;
        this.basePowerWatts = basePowerWatts;
        this.inputSlotCount = inputSlotCount;
        this.acceptedRecipeMachines = Set.copyOf(acceptedRecipeMachines);
    }

    public String getId() {
        return id;
    }

    public double getBasePowerWatts() {
        return basePowerWatts;
    }

    public int getInputSlotCount() {
        return inputSlotCount;
    }

    public Set<String> getAcceptedRecipeMachines() {
        return acceptedRecipeMachines;
    }

    public boolean acceptsRecipeMachine(String recipeMachineId) {
        return recipeMachineId != null && acceptedRecipeMachines.contains(recipeMachineId);
    }

    public static Optional<Tier1MachineType> forRecipeMachine(String recipeMachineId) {
        if (recipeMachineId == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(t -> t.acceptsRecipeMachine(recipeMachineId))
                .findFirst();
    }
}
