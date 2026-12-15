package de.mts.syscore.core.fluid;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Physical and chemical rating specification of a fluid pipe.
 */
public record FluidPipeSpec(
        int maxFlowMbPerTick,
        double maxPressureBar,
        double maxTemperatureK,
        Set<String> resistantChemicalFlags
) {
    public FluidPipeSpec {
        if (maxFlowMbPerTick < 0) {
            throw new IllegalArgumentException("maxFlowMbPerTick must be >= 0");
        }
        if (maxPressureBar < 0.0) {
            throw new IllegalArgumentException("maxPressureBar must be >= 0");
        }
        if (maxTemperatureK < 0.0) {
            throw new IllegalArgumentException("maxTemperatureK must be >= 0");
        }
        resistantChemicalFlags = (resistantChemicalFlags == null || resistantChemicalFlags.isEmpty())
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(resistantChemicalFlags));
    }

    public boolean supportsFluid(double pressureBar, double temperatureK, Set<String> requiredFlags) {
        if (pressureBar > maxPressureBar || temperatureK > maxTemperatureK) {
            return false;
        }
        if (requiredFlags == null || requiredFlags.isEmpty()) {
            return true;
        }
        return resistantChemicalFlags.containsAll(requiredFlags);
    }
}
