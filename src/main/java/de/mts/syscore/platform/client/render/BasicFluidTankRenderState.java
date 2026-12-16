package de.mts.syscore.platform.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/**
 * Extracted render state for {@link BasicFluidTankBer}.
 */
public class BasicFluidTankRenderState extends BlockEntityRenderState {
    public int amountMb = 0;
    public int capacityMb = 16_000;
    public int fluidRgb = 0x3B8DF8;
    public boolean isGas = false;
    public boolean isMolten = false;
    public float animTime = 0.0f;
}
