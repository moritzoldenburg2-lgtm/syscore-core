package de.mts.syscore.platform.client.render;

import de.mts.syscore.core.cabling.CableBundleNode;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/**
 * Extracted render state for {@link CableTrayBer} ({@code Kabelkanal}).
 */
public class CableTrayRenderState extends BlockEntityRenderState {
    public int trayConnMask = 0;
    public final int[] strandWords = new int[CableBundleNode.MAX_SLOTS];
}
