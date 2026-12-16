package de.mts.syscore.platform.client.render;

import de.mts.syscore.core.api.MediumType;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/**
 * Extracted render state for {@link ConduitBer} (230V AC Power Cable, Copper Data Cable, Basic Fluid Pipe).
 */
public class ConduitRenderState extends BlockEntityRenderState {
    public MediumType mediumType = MediumType.POWER;
    public int connectedMask = 0;
    public boolean hasMuffe = false;
}
