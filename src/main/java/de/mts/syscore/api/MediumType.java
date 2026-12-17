package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.key.OpenRegistry;
import de.mts.syscore.api.key.OpenType;
import de.mts.syscore.api.ApiStatus;

import java.util.List;

/**
 * Transport medium handled by SysCore topology layers.
 * Open type: add-ons register additional values with {@link #register(Key)}.
 */
@ApiStatus.Stable
public final class MediumType extends OpenType<MediumType> {

    private static final OpenRegistry<MediumType> REGISTRY = new OpenRegistry<>(MediumType::new);

    public static final MediumType POWER = REGISTRY.register(Key.core("power"));
    public static final MediumType DATA = REGISTRY.register(Key.core("data"));
    public static final MediumType FLUID = REGISTRY.register(Key.core("fluid"));
    public static final MediumType ITEM = REGISTRY.register(Key.core("item"));

    private MediumType(Key key, int ordinal) {
        super(key, ordinal);
    }

    public static MediumType register(Key key) {
        return REGISTRY.register(key);
    }

    public static MediumType valueOf(String name) {
        return REGISTRY.valueOf(name);
    }

    public static List<MediumType> values() {
        return REGISTRY.values();
    }

    public static MediumType byOrdinal(int ordinal) {
        return REGISTRY.byOrdinal(ordinal);
    }
}
