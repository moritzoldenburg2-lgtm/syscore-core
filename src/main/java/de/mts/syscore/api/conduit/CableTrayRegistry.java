package de.mts.syscore.api.conduit;

import de.mts.syscore.api.ApiStatus;
import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Lets add-ons hook their own power cables into the core {@code cable_tray} blocks. */
@ApiStatus.Stable
public final class CableTrayRegistry {

    private static final Map<Identifier, PowerCableSpec> POWER_CABLES = new LinkedHashMap<>();

    private CableTrayRegistry() {
    }

    public static synchronized void registerPowerCable(Identifier itemId, PowerCableSpec spec) {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(spec, "spec");
        if (POWER_CABLES.putIfAbsent(itemId, spec) != null) {
            throw new IllegalArgumentException("Power cable already registered: " + itemId);
        }
    }

    public static synchronized Optional<PowerCableSpec> getPowerCable(Identifier itemId) {
        return Optional.ofNullable(POWER_CABLES.get(itemId));
    }

    public static synchronized boolean isPowerCable(Identifier itemId) {
        return POWER_CABLES.containsKey(itemId);
    }

    public static synchronized Map<Identifier, PowerCableSpec> powerCables() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(POWER_CABLES));
    }
}
