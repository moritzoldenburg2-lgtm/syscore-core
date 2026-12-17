package de.mts.syscore.api.platform;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.key.Key;
import net.minecraft.resources.Identifier;

/** Lossless conversion between the Minecraft-free {@link Key} and {@link Identifier}. */
@ApiStatus.Stable
public final class KeyBridge {

    private KeyBridge() {
    }

    public static Identifier toIdentifier(Key key) {
        return Identifier.fromNamespaceAndPath(key.namespace(), key.path());
    }

    public static Key toKey(Identifier id) {
        return new Key(id.getNamespace(), id.getPath());
    }
}
