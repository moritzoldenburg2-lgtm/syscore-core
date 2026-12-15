package de.mts.syscore.core.api;

import java.util.Optional;

/**
 * Combined telemetry and control endpoint for recipe-driven SysCore machines.
 */
public interface MachineControlEndpoint extends ControlEndpoint, TelemetryNode {
    Optional<String> getAssignedRecipeId();

    boolean assignRecipe(String recipeId);

    void setProcessModifier(ProcessModifier modifier);

    ProcessModifier getProcessModifier();
}
