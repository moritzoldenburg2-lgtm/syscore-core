package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.mts.syscore.platform.block.AbstractSysCoreBlock;
import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntityRenderer visually rendering the 3x3 persistent crafting grid items lying flat
 * on top of the Extended Workbench (Tinkers' Construct Crafting Station style),
 * aligned to the engraved 3x3 pads on {@code extended_workbench_top.png} and block FACING.
 */
public class ExtendedWorkbenchBer extends AbstractSysCoreBer<ExtendedWorkbenchBlockEntity, ExtendedWorkbenchRenderState> {

    private static final float CELL_SPACING = 5.0f / 16.0f; // 0.3125f — exact centers of 4x4px square pads at 3.0, 8.0, 13.0 px!
    private static final float ITEM_SCALE = 0.22f;
    private static final float TOP_Y = 1.015625f;

    private final ItemModelResolver itemModelResolver;

    public ExtendedWorkbenchBer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public ExtendedWorkbenchRenderState createRenderState() {
        return new ExtendedWorkbenchRenderState();
    }

    @Override
    public void extractRenderState(
            ExtendedWorkbenchBlockEntity blockEntity,
            ExtendedWorkbenchRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        super.extractRenderState(blockEntity, renderState, partialTick, cameraPosition, breakProgress);
        BlockState state = blockEntity.getBlockState();
        if (state.hasProperty(AbstractSysCoreBlock.FACING)) {
            renderState.facing = state.getValue(AbstractSysCoreBlock.FACING);
        }
        Level level = blockEntity.getLevel();
        if (level != null) {
            // Sample light directly above the workbench top face so items on top are properly illuminated!
            renderState.lightCoords = LevelRenderer.getLightCoords(level, blockEntity.getBlockPos().above());
        }
        int seed = (int) blockEntity.getBlockPos().asLong();
        for (int slot = 0; slot < ExtendedWorkbenchBlockEntity.GRID_SIZE; slot++) {
            ItemStack stack = blockEntity.getGridStack(slot);
            ItemStackRenderState itemState = renderState.gridItems[slot];
            itemState.clear();
            if (!stack.isEmpty()) {
                this.itemModelResolver.updateForTopItem(
                        itemState,
                        stack,
                        ItemDisplayContext.FIXED,
                        level,
                        null,
                        seed + slot
                );
            }
        }
    }

    @Override
    public void submit(
            ExtendedWorkbenchRenderState renderState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        float yRot = -renderState.facing.toYRot() + 180.0f;
        for (int slot = 0; slot < ExtendedWorkbenchBlockEntity.GRID_SIZE; slot++) {
            ItemStackRenderState itemState = renderState.gridItems[slot];
            if (itemState.isEmpty()) {
                continue;
            }
            int row = slot / 3;
            int col = slot % 3;

            poseStack.pushPose();
            poseStack.translate(0.5f, TOP_Y, 0.5f);
            poseStack.mulPose(Axis.YP.rotationDegrees(yRot));
            poseStack.translate((col - 1) * CELL_SPACING, 0.0f, (row - 1) * CELL_SPACING);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
            poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            itemState.submit(poseStack, collector, renderState.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
