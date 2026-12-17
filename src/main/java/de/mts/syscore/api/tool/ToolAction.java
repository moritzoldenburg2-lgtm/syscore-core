package de.mts.syscore.api.tool;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.key.OpenRegistry;
import de.mts.syscore.api.key.OpenType;

import java.util.List;

/** Open identifier of a tool interaction (wrench, multimeter, ...). Add-ons register their own actions. */
@ApiStatus.Stable
public final class ToolAction extends OpenType<ToolAction> {

    private static final OpenRegistry<ToolAction> REGISTRY = new OpenRegistry<>(ToolAction::new);

    /** Lossless dismantling with drops (sneak + wrench). */
    public static final ToolAction WRENCH_DISMANTLE = REGISTRY.register(Key.core("wrench_dismantle"));
    /** Configuration, e.g. toggling arms or rotating. */
    public static final ToolAction CONFIGURE = REGISTRY.register(Key.core("configure"));
    /** Lock-out/tag-out toggle. */
    public static final ToolAction LOTO_TOGGLE = REGISTRY.register(Key.core("loto_toggle"));
    /** Diagnostic measurement (multimeter, network tester). */
    public static final ToolAction DIAGNOSTIC_MEASURE = REGISTRY.register(Key.core("diagnostic_measure"));

    private ToolAction(Key key, int ordinal) {
        super(key, ordinal);
    }

    public static ToolAction register(Key key) {
        return REGISTRY.register(key);
    }

    public static ToolAction valueOf(String name) {
        return REGISTRY.valueOf(name);
    }

    public static List<ToolAction> values() {
        return REGISTRY.values();
    }
}
