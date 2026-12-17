package de.mts.syscore.api.platform;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.multiblock.IMultiblockBlueprint;
import de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Fired once on the mod event bus during common setup. Add-ons register their multiblocks here; the registry is
 * frozen right afterwards.
 */
@ApiStatus.Stable
public final class RegisterMultiblockBlueprintsEvent extends Event implements IModBusEvent {

    private final MultiblockBlueprintRegistry registry;

    @ApiStatus.Internal
    public RegisterMultiblockBlueprintsEvent(MultiblockBlueprintRegistry registry) {
        this.registry = registry;
    }

    public void register(Key id, IMultiblockBlueprint blueprint) {
        registry.register(id, blueprint);
    }
}
