package de.mts.syscore.api.multiblock;

import de.mts.syscore.api.ApiStatus;

/** AR projection state of one blueprint position. */
@ApiStatus.Stable
public enum ArGhostState {
    /** Correct block placed: hidden by the projection. */
    CORRECT,
    /** Block missing: 1px wireframe in #3B8DF8 plus 25 % filled face. */
    MISSING,
    /** Wrong block: pulsing #D93838 frame plus layer HUD. */
    WRONG
}
