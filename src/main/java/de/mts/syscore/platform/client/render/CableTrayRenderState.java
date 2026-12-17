package de.mts.syscore.platform.client.render;

import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.TrayStrand;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

import java.util.Arrays;

/**
 * Extracted render state for {@link CableTrayBer} ({@code Kabelkanal}) with 8 discrete {@link TrayStrand} lanes.
 */
public class CableTrayRenderState extends BlockEntityRenderState {
    public int trayConnMask = 0;
    /** Per-lane jacket colour of registered power cables (0 = default). */
    public final int[] cableRgb = new int[CableBundleNode.MAX_SLOTS];
    /** Per-face stub length in px for externally docked back-half-block cabinets (0 = none). */
    public final int[] dockStubPx = new int[6];
    public final TrayStrand[] strands = new TrayStrand[CableBundleNode.MAX_SLOTS];

    public CableTrayRenderState() {
        Arrays.fill(strands, TrayStrand.EMPTY);
    }
}
