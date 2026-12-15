package de.mts.syscore.core.crafting;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java deterministic Autocrafter logic executing a locked 3x3 crafting pattern
 * when inputs and output buffer space are available.
 */
public class AutocrafterLogic {

    private Map<String, Integer> requiredInputs = Collections.emptyMap();
    private String outputItemId = null;
    private int outputCount = 0;

    public void setPattern(Map<String, Integer> requiredInputs, String outputItemId, int outputCount) {
        Objects.requireNonNull(requiredInputs, "requiredInputs");
        Objects.requireNonNull(outputItemId, "outputItemId");
        if (outputCount <= 0) {
            throw new IllegalArgumentException("outputCount must be > 0");
        }
        this.requiredInputs = Collections.unmodifiableMap(new LinkedHashMap<>(requiredInputs));
        this.outputItemId = outputItemId;
        this.outputCount = outputCount;
    }

    public Map<String, Integer> getRequiredInputs() {
        return requiredInputs;
    }

    public String getOutputItemId() {
        return outputItemId;
    }

    public int getOutputCount() {
        return outputCount;
    }

    public boolean tryCraft(Map<String, Integer> inputBuffer, Map<String, Integer> outputBuffer, int maxOutputStack) {
        Objects.requireNonNull(inputBuffer, "inputBuffer");
        Objects.requireNonNull(outputBuffer, "outputBuffer");
        if (outputItemId == null || outputCount <= 0 || requiredInputs.isEmpty()) {
            return false;
        }
        int existingOut = outputBuffer.getOrDefault(outputItemId, 0);
        if (existingOut + outputCount > maxOutputStack) {
            return false;
        }
        for (Map.Entry<String, Integer> req : requiredInputs.entrySet()) {
            if (inputBuffer.getOrDefault(req.getKey(), 0) < req.getValue()) {
                return false;
            }
        }
        for (Map.Entry<String, Integer> req : requiredInputs.entrySet()) {
            int remaining = inputBuffer.getOrDefault(req.getKey(), 0) - req.getValue();
            if (remaining <= 0) {
                inputBuffer.remove(req.getKey());
            } else {
                inputBuffer.put(req.getKey(), remaining);
            }
        }
        outputBuffer.merge(outputItemId, outputCount, Integer::sum);
        return true;
    }
}
