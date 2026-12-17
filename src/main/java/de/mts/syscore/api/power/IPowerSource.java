package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;

/** Feeding block with a fixed solver priority. */
@ApiStatus.Stable
public interface IPowerSource extends IPowerEndpoint {

    SourcePriority priority();

    long availableWatts();

    boolean supportsDroopSharing();
}
