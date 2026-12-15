package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Asset-swap-ready SoundEvent registrations for SysCore Core.
 */
public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_HUM = register("machine_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> RELAY_CLICK = register("relay_click");
    public static final DeferredHolder<SoundEvent, SoundEvent> BREAKER_TRIP = register("breaker_trip");
    public static final DeferredHolder<SoundEvent, SoundEvent> AR_BUILD_PLACE = register("ar_build_place");
    public static final DeferredHolder<SoundEvent, SoundEvent> AR_SCAN_PING = register("ar_scan_ping");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
