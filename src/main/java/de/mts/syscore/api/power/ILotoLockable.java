package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Lock-out/tag-out maintenance lock. */
@ApiStatus.Stable
public interface ILotoLockable {

    boolean isLotoLocked();

    /** @return true if the lock state now equals {@code locked} */
    boolean setLotoLocked(boolean locked, @Nullable UUID actorId);
}
