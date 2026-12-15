package de.mts.syscore.core.machine;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineControlEndpoint;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.ProcessModifier;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeRegistry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure-Java deterministic Tier-1 machine state machine supporting Zero-Tick power state updates,
 * frequency speed/efficiency scaling, external ProcessModifier hooks, and blueprint recipe execution.
 */
public class Tier1MachineLogic implements MachineControlEndpoint {

    private final String nodeId;
    private final Tier1MachineType machineType;

    private boolean enabled = true;
    private MachineState machineState = MachineState.IDLE;
    private LockoutReason lockoutReason = LockoutReason.NONE;
    private ProcessModifier processModifier = ProcessModifier.IDENTITY;
    private String assignedRecipeId = null;

    private double progressTicks = 0.0;
    private int targetTicks = 0;
    private double activePowerWatts = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double lastSpeedMultiplier = 0.0;
    private double lastEfficiencyFactor = 1.0;

    private BlueprintRecipe activeRecipe = null;

    public Tier1MachineLogic(String nodeId, Tier1MachineType machineType) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.machineType = Objects.requireNonNull(machineType, "machineType");
    }

    public Tier1MachineType getMachineType() {
        return machineType;
    }

    public double getProgressTicks() {
        return progressTicks;
    }

    public int getTargetTicks() {
        return targetTicks;
    }

    public double getActivePowerWatts() {
        return activePowerWatts;
    }

    public double getLastFrequencyHz() {
        return lastFrequencyHz;
    }

    public double getLastSpeedMultiplier() {
        return lastSpeedMultiplier;
    }

    public double getLastEfficiencyFactor() {
        return lastEfficiencyFactor;
    }

    /**
     * Zero-Tick-friendly power update called only when the electrical network state changes.
     */
    public void applyPowerState(PowerSolveResult powerResult) {
        Objects.requireNonNull(powerResult, "powerResult");
        this.lastFrequencyHz = powerResult.busFrequencyHz();

        LockoutReason nodeSpecific = powerResult.nodeLockouts().getOrDefault(nodeId, LockoutReason.NONE);
        LockoutReason effectiveFault = (nodeSpecific != LockoutReason.NONE) ? nodeSpecific : powerResult.lockoutReason();

        if (effectiveFault != LockoutReason.NONE) {
            this.lockoutReason = effectiveFault;
            this.machineState = (effectiveFault == LockoutReason.OVERCURRENT) ? MachineState.TRIPPED : MachineState.LOCKOUT;
            this.lastSpeedMultiplier = 0.0;
            this.lastEfficiencyFactor = powerResult.efficiencyFactor();
            this.activePowerWatts = 0.0;
            return;
        }

        // Stay latched if previously locked out until manual resetLockout()
        if (this.lockoutReason != LockoutReason.NONE) {
            this.activePowerWatts = 0.0;
            return;
        }

        this.lastSpeedMultiplier = powerResult.speedMultiplier();
        this.lastEfficiencyFactor = powerResult.efficiencyFactor() > 0.0 ? powerResult.efficiencyFactor() : 1.0;

        if (!enabled || powerResult.busVoltageV() <= 0.0 || this.lastSpeedMultiplier <= 0.0) {
            this.machineState = MachineState.IDLE;
            this.activePowerWatts = 0.0;
        } else {
            double baseWatts = (activeRecipe != null) ? activeRecipe.basePowerWatts() : machineType.getBasePowerWatts();
            this.activePowerWatts = baseWatts * processModifier.energyMultiplier() / Math.max(this.lastEfficiencyFactor, 1e-6);
            if (activeRecipe != null) {
                this.machineState = MachineState.RUNNING;
            }
        }
    }

    public double getEffectiveCycleRate() {
        if (lockoutReason != LockoutReason.NONE || !enabled) {
            return 0.0;
        }
        return lastSpeedMultiplier * processModifier.speedMultiplier();
    }

    /**
     * Deterministic craft advancement driven by elapsed ticks or scheduled completion deltas.
     *
     * @return true if a craft completed during this step
     */
    public boolean advanceWork(
            double elapsedTicks,
            Map<String, Integer> inputInventory,
            Map<String, Integer> outputInventory,
            RecipeRegistry recipes
    ) {
        Objects.requireNonNull(inputInventory, "inputInventory");
        Objects.requireNonNull(outputInventory, "outputInventory");
        Objects.requireNonNull(recipes, "recipes");

        if (elapsedTicks <= 0.0 || !enabled || lockoutReason != LockoutReason.NONE) {
            return false;
        }

        double cycleRate = getEffectiveCycleRate();
        if (cycleRate <= 0.0) {
            this.machineState = MachineState.IDLE;
            this.activePowerWatts = 0.0;
            return false;
        }

        Optional<BlueprintRecipe> matchOpt = recipes.findBestMatch(
                machineType.getId(),
                inputInventory,
                Optional.ofNullable(assignedRecipeId)
        );

        if (matchOpt.isEmpty()) {
            this.activeRecipe = null;
            this.progressTicks = 0.0;
            this.targetTicks = 0;
            this.machineState = MachineState.IDLE;
            this.activePowerWatts = 0.0;
            return false;
        }

        BlueprintRecipe recipe = matchOpt.get();
        if (activeRecipe == null || !activeRecipe.recipeId().equals(recipe.recipeId())) {
            this.activeRecipe = recipe;
            this.progressTicks = 0.0;
            this.targetTicks = recipe.baseDurationTicks();
        }

        this.machineState = MachineState.RUNNING;
        this.activePowerWatts = recipe.basePowerWatts() * processModifier.energyMultiplier()
                / Math.max(this.lastEfficiencyFactor, 1e-6);

        this.progressTicks += elapsedTicks * cycleRate;
        if (this.progressTicks >= this.targetTicks) {
            // Consume inputs
            for (Map.Entry<String, Integer> in : recipe.itemInputs().entrySet()) {
                int current = inputInventory.getOrDefault(in.getKey(), 0);
                int remaining = current - in.getValue();
                if (remaining <= 0) {
                    inputInventory.remove(in.getKey());
                } else {
                    inputInventory.put(in.getKey(), remaining);
                }
            }
            // Produce outputs
            for (Map.Entry<String, Integer> out : recipe.itemOutputs().entrySet()) {
                outputInventory.merge(out.getKey(), out.getValue(), Integer::sum);
            }
            this.progressTicks = 0.0;
            this.activeRecipe = null;
            this.targetTicks = 0;
            return true;
        }
        return false;
    }

    @Override
    public String getNodeId() {
        return nodeId;
    }

    @Override
    public Map<String, Double> getMetrics() {
        Map<String, Double> metrics = new LinkedHashMap<>();
        double ratio = (targetTicks > 0) ? Math.min(1.0, progressTicks / targetTicks) : 0.0;
        metrics.put("progressRatio", ratio);
        metrics.put("powerWatts", activePowerWatts);
        metrics.put("frequencyHz", lastFrequencyHz);
        metrics.put("speedMultiplier", getEffectiveCycleRate());
        metrics.put("efficiencyFactor", lastEfficiencyFactor);
        return Collections.unmodifiableMap(metrics);
    }

    @Override
    public LockoutReason getLockoutReason() {
        return lockoutReason;
    }

    @Override
    public MachineState getMachineState() {
        return machineState;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled && lockoutReason == LockoutReason.NONE) {
            this.machineState = MachineState.IDLE;
            this.activePowerWatts = 0.0;
        }
    }

    @Override
    public boolean resetLockout() {
        this.lockoutReason = LockoutReason.NONE;
        this.machineState = MachineState.IDLE;
        return true;
    }

    @Override
    public Optional<String> getAssignedRecipeId() {
        return Optional.ofNullable(assignedRecipeId);
    }

    @Override
    public boolean assignRecipe(String recipeId) {
        this.assignedRecipeId = recipeId;
        this.progressTicks = 0.0;
        this.activeRecipe = null;
        return true;
    }

    @Override
    public void setProcessModifier(ProcessModifier modifier) {
        this.processModifier = Objects.requireNonNull(modifier, "modifier");
    }

    @Override
    public ProcessModifier getProcessModifier() {
        return processModifier;
    }
}
