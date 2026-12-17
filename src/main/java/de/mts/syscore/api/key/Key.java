package de.mts.syscore.api.key;

import de.mts.syscore.api.ApiStatus;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Minecraft-free namespaced key ({@code namespace:path}) used by the pure-Java kernel.
 * The platform layer converts it 1:1 to {@code net.minecraft.resources.Identifier}
 * (see {@code de.mts.syscore.api.platform.KeyBridge}).
 */
@ApiStatus.Stable
public record Key(String namespace, String path) implements Comparable<Key> {

    public static final String CORE_NAMESPACE = "syscore";
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    public Key {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!NAMESPACE.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid key namespace: " + namespace);
        }
        if (!PATH.matcher(path).matches()) {
            throw new IllegalArgumentException("Invalid key path: " + path);
        }
    }

    /** Key in the {@code syscore} namespace. */
    public static Key core(String path) {
        return new Key(CORE_NAMESPACE, path);
    }

    /** Parses {@code namespace:path}; a bare path defaults to the {@code syscore} namespace. */
    public static Key parse(String text) {
        int idx = text.indexOf(':');
        return idx < 0 ? core(text) : new Key(text.substring(0, idx), text.substring(idx + 1));
    }

    public boolean isCore() {
        return CORE_NAMESPACE.equals(namespace);
    }

    @Override
    public int compareTo(Key o) {
        int c = namespace.compareTo(o.namespace);
        return c != 0 ? c : path.compareTo(o.path);
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
