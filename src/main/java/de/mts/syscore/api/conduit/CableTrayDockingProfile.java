package de.mts.syscore.api.conduit;

import de.mts.syscore.api.ApiStatus;

/** How a block next to a cable tray docks the tray cable visually. */
@ApiStatus.Stable
public enum CableTrayDockingProfile {
    /** Standard machines and 1.0-block HV cabinets (depth z = 0..16). */
    FULL_BLOCK(0, 8),
    /** 0.5-block LV cabinets <= 1 kV (flush with the back wall, depth z = 8..16). */
    BACK_HALF_BLOCK(8, 12);

    private final int frontGapPx;
    private final int anchorDepthPx;

    CableTrayDockingProfile(int frontGapPx, int anchorDepthPx) {
        this.frontGapPx = frontGapPx;
        this.anchorDepthPx = anchorDepthPx;
    }

    /** Pixels between the block boundary and the front of the block when approached from the front. */
    public int frontGapPx() {
        return frontGapPx;
    }

    /** Depth (pixels from the front boundary) at which the cable should attach. */
    public int anchorDepthPx() {
        return anchorDepthPx;
    }
}
