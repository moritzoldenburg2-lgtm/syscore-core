package de.mts.syscore.core.api;

import java.util.Map;
import java.util.Optional;

/**
 * Generic modular slot bay contract (e.g. DIN_RAIL, RACK_U) for cabinet and rack add-ons.
 */
public interface ModularBay {
    String getBayType();

    int getSlotCapacity();

    Optional<String> getModuleId(int slot);

    boolean installModule(int slot, String moduleId);

    boolean removeModule(int slot);

    Map<Integer, String> getInstalledModules();
}
