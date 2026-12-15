package de.mts.syscore.core.power;

import de.mts.syscore.SysCoreConstants;

/**
 * Operating frequency bounds and speed/efficiency physics for AC electrical machines and networks.
 */
public record FrequencyProfile(double nominalHz, double minHz, double maxHz) {

    public static final FrequencyProfile STANDARD_50HZ = new FrequencyProfile(
            SysCoreConstants.NOMINAL_FREQUENCY_HZ, 40.0, 65.0
    );

    public FrequencyProfile {
        if (nominalHz < 0.0 || minHz < 0.0 || maxHz < minHz) {
            throw new IllegalArgumentException("Invalid frequency profile: nominal=" + nominalHz + ", min=" + minHz + ", max=" + maxHz);
        }
    }

    public boolean isInOperatingRange(double actualHz) {
        return actualHz >= minHz && actualHz <= maxHz;
    }

    public double computeSpeedMultiplier(double actualHz) {
        if (!isInOperatingRange(actualHz) || nominalHz <= 0.0) {
            return 0.0;
        }
        return actualHz / nominalHz;
    }

    public double computeEfficiencyFactor(double actualHz) {
        if (!isInOperatingRange(actualHz)) {
            return 0.0;
        }
        double delta = actualHz - nominalHz;
        return 1.0 / (1.0 + 0.015 * delta * delta);
    }
}
