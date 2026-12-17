package de.mts.syscore.api.key;

import de.mts.syscore.api.ApiStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Thread-safe, insertion-ordered registry of {@link OpenType} values. Registration is idempotent. */
@ApiStatus.Stable
public final class OpenRegistry<T extends OpenType<T>> {

    @FunctionalInterface
    public interface Factory<T> {
        T create(Key key, int ordinal);
    }

    private final Factory<T> factory;
    private final Map<Key, T> byKey = new LinkedHashMap<>();

    public OpenRegistry(Factory<T> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    public synchronized T register(Key key) {
        Objects.requireNonNull(key, "key");
        T existing = byKey.get(key);
        if (existing != null) {
            return existing;
        }
        T created = factory.create(key, byKey.size());
        byKey.put(key, created);
        return created;
    }

    public synchronized Optional<T> get(Key key) {
        return Optional.ofNullable(byKey.get(key));
    }

    /** Enum-style lookup: accepts {@code NAME}, {@code path} or {@code namespace:path}. */
    public synchronized T valueOf(String name) {
        Key key = name.indexOf(':') >= 0 ? Key.parse(name) : Key.core(name.toLowerCase(Locale.ROOT));
        T value = byKey.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown value: " + name);
        }
        return value;
    }

    public synchronized List<T> values() {
        return Collections.unmodifiableList(new ArrayList<>(byKey.values()));
    }

    public synchronized T byOrdinal(int ordinal) {
        return new ArrayList<>(byKey.values()).get(ordinal);
    }
}
