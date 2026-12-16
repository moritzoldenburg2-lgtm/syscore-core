package de.mts.syscore.platform.client.render;

import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;

/**
 * RenderState holding the 3x3 crafting grid ItemStackRenderStates and horizontal facing
 * for {@link ExtendedWorkbenchBer}.
 */
public class ExtendedWorkbenchRenderState extends BlockEntityRenderState {

    public Direction facing = Direction.NORTH;
    public final ItemStackRenderState[] gridItems = new ItemStackRenderState[ExtendedWorkbenchBlockEntity.GRID_SIZE];

    public ExtendedWorkbenchRenderState() {
        for (int i = 0; i < gridItems.length; i++) {
            gridItems[i] = new ItemStackRenderState();
        }
    }
}
