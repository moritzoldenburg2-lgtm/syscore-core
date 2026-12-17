package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.key.OpenRegistry;
import de.mts.syscore.api.key.OpenType;
import de.mts.syscore.api.ApiStatus;

import java.util.List;

/**
 * Industrial processing forms supported by the SysCore material system.
 * Open type: add-ons register additional values with {@link #register(Key)}.
 */
@ApiStatus.Stable
public final class MaterialForm extends OpenType<MaterialForm> {

    private static final OpenRegistry<MaterialForm> REGISTRY = new OpenRegistry<>(MaterialForm::new);

    public static final MaterialForm ORE = REGISTRY.register(Key.core("ore"));
    public static final MaterialForm DUST = REGISTRY.register(Key.core("dust"));
    public static final MaterialForm INGOT = REGISTRY.register(Key.core("ingot"));
    public static final MaterialForm PLATE = REGISTRY.register(Key.core("plate"));
    public static final MaterialForm WIRE = REGISTRY.register(Key.core("wire"));
    public static final MaterialForm FLUID = REGISTRY.register(Key.core("fluid"));
    public static final MaterialForm GAS = REGISTRY.register(Key.core("gas"));
    public static final MaterialForm WAFER = REGISTRY.register(Key.core("wafer"));

    private MaterialForm(Key key, int ordinal) {
        super(key, ordinal);
    }

    public static MaterialForm register(Key key) {
        return REGISTRY.register(key);
    }

    public static MaterialForm valueOf(String name) {
        return REGISTRY.valueOf(name);
    }

    public static List<MaterialForm> values() {
        return REGISTRY.values();
    }

    public static MaterialForm byOrdinal(int ordinal) {
        return REGISTRY.byOrdinal(ordinal);
    }
}
