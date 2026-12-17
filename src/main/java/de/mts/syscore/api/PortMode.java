package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.key.OpenRegistry;
import de.mts.syscore.api.key.OpenType;
import de.mts.syscore.api.ApiStatus;

import java.util.List;

/**
 * Flow direction mode for a block or rack port.
 * Open type: add-ons register additional values with {@link #register(Key)}.
 */
@ApiStatus.Stable
public final class PortMode extends OpenType<PortMode> {

    private static final OpenRegistry<PortMode> REGISTRY = new OpenRegistry<>(PortMode::new);

    public static final PortMode NONE = REGISTRY.register(Key.core("none"));
    public static final PortMode INPUT = REGISTRY.register(Key.core("input"));
    public static final PortMode OUTPUT = REGISTRY.register(Key.core("output"));
    public static final PortMode BIDIRECTIONAL = REGISTRY.register(Key.core("bidirectional"));

    private PortMode(Key key, int ordinal) {
        super(key, ordinal);
    }

    public static PortMode register(Key key) {
        return REGISTRY.register(key);
    }

    public static PortMode valueOf(String name) {
        return REGISTRY.valueOf(name);
    }

    public static List<PortMode> values() {
        return REGISTRY.values();
    }

    public static PortMode byOrdinal(int ordinal) {
        return REGISTRY.byOrdinal(ordinal);
    }
}
