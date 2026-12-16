package de.mts.syscore.registry.element;

/**
 * Material handling and hazard classification driving common hazard tags (radioactive, water_reactive, cryogenic).
 */
public enum HazardFlag {
    NONE,
    WATER_REACTIVE,
    MAGNETIC,
    RADIOACTIVE,
    RADIOACTIVE_LOW,
    RADIOACTIVE_HIGH,
    CRYOGENIC;

    public boolean isRadioactive() {
        return this == RADIOACTIVE || this == RADIOACTIVE_LOW || this == RADIOACTIVE_HIGH;
    }
}
