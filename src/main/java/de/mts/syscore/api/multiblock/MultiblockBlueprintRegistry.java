package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.key.Key;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of all multiblock blueprints (core and add-ons). Add-ons register on the mod bus through
 * {@code RegisterMultiblockBlueprintsEvent}; the core freezes the registry afterwards, so there is no
 * runtime {@code clear()}. Instances are independent (tests); {@link #instance()} is the shared game instance.
 */
@ApiStatus.Stable
public final class MultiblockBlueprintRegistry {

    private static final MultiblockBlueprintRegistry INSTANCE = new MultiblockBlueprintRegistry();

    private final Map<Key, IMultiblockBlueprint> blueprints = new LinkedHashMap<>();
    private boolean frozen;

    public static MultiblockBlueprintRegistry instance() {
        return INSTANCE;
    }

    public MultiblockBlueprintRegistry() {
    }

    public synchronized void register(Key id, IMultiblockBlueprint blueprint) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(blueprint, "blueprint");
        if (frozen) {
            throw new IllegalStateException("MultiblockBlueprintRegistry is frozen; register during RegisterMultiblockBlueprintsEvent");
        }
        if (blueprints.putIfAbsent(id, blueprint) != null) {
            throw new IllegalArgumentException("Duplicate multiblock blueprint: " + id);
        }
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    public synchronized Optional<IMultiblockBlueprint> get(Key id) {
        return Optional.ofNullable(blueprints.get(id));
    }

    /** Looks a blueprint up by the pattern id string used on the network (the blueprint key string). */
    public synchronized Optional<IMultiblockBlueprint> get(String idString) {
        try {
            return get(Key.parse(idString));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public synchronized List<IMultiblockBlueprint> all() {
        return Collections.unmodifiableList(new ArrayList<>(blueprints.values()));
    }

    public synchronized Optional<IMultiblockBlueprint> findByController(String blockId) {
        return blueprints.values().stream().filter(b -> b.isControllerBlock(blockId)).findFirst();
    }
}
