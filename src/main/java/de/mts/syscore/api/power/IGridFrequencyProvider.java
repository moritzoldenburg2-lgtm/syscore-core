package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;

/** Frequency view of a solved power network graph. 0.00 Hz at blackout, 50.00 Hz at nominal operation. */
@ApiStatus.Stable
public interface IGridFrequencyProvider {

    double getGridFrequencyHz();

    boolean isBlackout();

    double getTotalInertia();
}
