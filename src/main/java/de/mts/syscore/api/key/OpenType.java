package de.mts.syscore.api.key;

import de.mts.syscore.api.ApiStatus;

import java.util.Locale;

/**
 * Base of the open, registry-backed "enum-like" value types (medium, port mode, lockout reason, material form).
 * Core defines constants in the {@code syscore} namespace; add-ons register their own via {@link OpenRegistry}.
 * Instances are singletons per key, so identity comparison ({@code ==}) is valid.
 */
@ApiStatus.Stable
public abstract class OpenType<T extends OpenType<T>> {

    private final Key key;
    private final int ordinal;

    protected OpenType(Key key, int ordinal) {
        this.key = key;
        this.ordinal = ordinal;
    }

    public final Key key() {
        return key;
    }

    /** Registration index; stable for core constants, depends on the loaded add-on set for others. */
    public final int ordinal() {
        return ordinal;
    }

    /** Enum-style name: upper-case path for core constants, the full key for add-on values. */
    public final String name() {
        return key.isCore() ? key.path().toUpperCase(Locale.ROOT) : key.toString();
    }

    @Override
    public final String toString() {
        return name();
    }
}
