package de.mts.syscore.core.api;

/**
 * External processing modifier (e.g. from compute/GPU add-on servers) scaling speed and energy consumption.
 */
public record ProcessModifier(double speedMultiplier, double energyMultiplier) {
    public static final ProcessModifier IDENTITY = new ProcessModifier(1.0, 1.0);

    public ProcessModifier {
        if (!Double.isFinite(speedMultiplier) || speedMultiplier <= 0.0) {
            throw new IllegalArgumentException("speedMultiplier must be finite and > 0, got: " + speedMultiplier);
        }
        if (!Double.isFinite(energyMultiplier) || energyMultiplier <= 0.0) {
            throw new IllegalArgumentException("energyMultiplier must be finite and > 0, got: " + energyMultiplier);
        }
    }
}
