package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static de.mts.syscore.platform.client.render.SysCoreVoxelRenderHelper.*;

/**
 * 3D BlockEntityRenderer for {@link CableTrayBlock} ({@code Kabelkanal}):
 * Renders a perforated galvanized Industrial Slate steel U-channel cable tray plus up to 8 individual
 * {@code 230V AC} Power and {@code Cat} Data strands routed neatly in parallel lanes.
 */
public class CableTrayBer extends AbstractSysCoreBer<CableTrayBlockEntity, CableTrayRenderState> {

    private static final Direction[] DIRS = Direction.values();

    public CableTrayBer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public CableTrayRenderState createRenderState() {
        return new CableTrayRenderState();
    }

    @Override
    public void extractRenderState(
            CableTrayBlockEntity blockEntity,
            CableTrayRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        super.extractRenderState(blockEntity, renderState, partialTick, cameraPosition, breakProgress);
        BlockState state = blockEntity.getBlockState();
        int mask = 0;
        for (Direction dir : DIRS) {
            var prop = CableTrayBlock.SIDE_PROPERTIES.get(dir);
            if (prop != null && state.hasProperty(prop) && state.getValue(prop)) {
                mask |= (1 << dir.get3DDataValue());
            }
        }
        renderState.trayConnMask = mask;
        CableBundleNode bundle = blockEntity.getBundle();
        for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
            renderState.strandWords[i] = bundle.getSlotWord(i);
        }
    }

    @Override
    public void submit(
            CableTrayRenderState renderState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityCutout(VOXEL_SURFACE_TEXTURE),
                (pose, vc) -> {
                    int light = renderState.lightCoords;
                    int overlay = OverlayTexture.NO_OVERLAY;
                    renderTrayChannel(pose, vc, renderState.trayConnMask, light, overlay);
                    for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                        int word = renderState.strandWords[slot];
                        if (CableBundleNode.strandKind(word) != CableBundleNode.KIND_EMPTY) {
                            renderBundledStrand(pose, vc, slot, word, renderState.trayConnMask, light, overlay);
                        }
                    }
                }
        );
    }

    private static void renderTrayChannel(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int mask,
            int light,
            int overlay
    ) {
        boolean n = (mask & (1 << Direction.NORTH.get3DDataValue())) != 0;
        boolean s = (mask & (1 << Direction.SOUTH.get3DDataValue())) != 0;
        boolean w = (mask & (1 << Direction.WEST.get3DDataValue())) != 0;
        boolean e = (mask & (1 << Direction.EAST.get3DDataValue())) != 0;
        boolean u = (mask & (1 << Direction.UP.get3DDataValue())) != 0;
        boolean d = (mask & (1 << Direction.DOWN.get3DDataValue())) != 0;

        // Default Z-oriented U-channel when isolated so a freshly placed Kabelkanal looks immediately recognizable!
        boolean isolated = !n && !s && !w && !e && !u && !d;
        float c0 = 3.0f / 16.0f;
        float c1 = 13.0f / 16.0f;
        float floor0 = 2.0f / 16.0f;
        float floor1 = 2.85f / 16.0f;
        float wallTop = 7.4f / 16.0f;
        float wallThick = 0.80f / 16.0f;

        if (isolated) {
            drawUChannelSegmentZ(pose, vc, 1.5f / 16.0f, 14.5f / 16.0f, c0, c1, floor0, floor1, wallTop, wallThick, light, overlay);
            return;
        }

        // Center tray floor junction
        drawShadedBox(pose, vc, c0, floor0, c0, c1, floor1, c1, RGB_TRAY_STEEL, 255, light, overlay);
        drawShadedBox(pose, vc, c0 + 0.04f, floor1, c0 + 0.04f, c1 - 0.04f, floor1 + 0.015f, c1 - 0.04f, RGB_TRAY_RUNG, 255, light, overlay);

        // Close outer center sidewalls on non-connected horizontal sides so bends, T-junctions, and straights form continuous U-walls!
        if (!n) {
            drawTrayWallX(pose, vc, c0, c1, c0, c0 + wallThick, floor1, wallTop, light, overlay);
        } else {
            drawUChannelSegmentZ(pose, vc, 0.0f, c0, c0, c1, floor0, floor1, wallTop, wallThick, light, overlay);
        }
        if (!s) {
            drawTrayWallX(pose, vc, c0, c1, c1 - wallThick, c1, floor1, wallTop, light, overlay);
        } else {
            drawUChannelSegmentZ(pose, vc, c1, 1.0f, c0, c1, floor0, floor1, wallTop, wallThick, light, overlay);
        }
        if (!w) {
            drawTrayWallZ(pose, vc, c0, c0 + wallThick, c0, c1, floor1, wallTop, light, overlay);
        } else {
            drawUChannelSegmentX(pose, vc, 0.0f, c0, c0, c1, floor0, floor1, wallTop, wallThick, light, overlay);
        }
        if (!e) {
            drawTrayWallZ(pose, vc, c1 - wallThick, c1, c0, c1, floor1, wallTop, light, overlay);
        } else {
            drawUChannelSegmentX(pose, vc, c1, 1.0f, c0, c1, floor0, floor1, wallTop, wallThick, light, overlay);
        }

        // Vertical cable ladder rails for UP / DOWN risers
        if (u) {
            drawVerticalRiserLadder(pose, vc, wallTop, 1.0f, c0, c1, wallThick, light, overlay);
        }
        if (d) {
            drawVerticalRiserLadder(pose, vc, 0.0f, floor0, c0, c1, wallThick, light, overlay);
        }
    }

    private static void drawUChannelSegmentZ(
            PoseStack.Pose pose, VertexConsumer vc,
            float z0, float z1, float x0, float x1,
            float floor0, float floor1, float wallTop, float wt,
            int light, int overlay
    ) {
        drawShadedBox(pose, vc, x0, floor0, z0, x1, floor1, z1, RGB_TRAY_STEEL, 255, light, overlay);
        float midZ = 0.5f * (z0 + z1);
        drawShadedBox(pose, vc, x0 + wt, floor1, midZ - 0.025f, x1 - wt, floor1 + 0.018f, midZ + 0.025f, RGB_TRAY_RUNG, 255, light, overlay);
        drawTrayWallZ(pose, vc, x0, x0 + wt, z0, z1, floor1, wallTop, light, overlay);
        drawTrayWallZ(pose, vc, x1 - wt, x1, z0, z1, floor1, wallTop, light, overlay);
    }

    private static void drawUChannelSegmentX(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float x1, float z0, float z1,
            float floor0, float floor1, float wallTop, float wt,
            int light, int overlay
    ) {
        drawShadedBox(pose, vc, x0, floor0, z0, x1, floor1, z1, RGB_TRAY_STEEL, 255, light, overlay);
        float midX = 0.5f * (x0 + x1);
        drawShadedBox(pose, vc, midX - 0.025f, floor1, z0 + wt, midX + 0.025f, floor1 + 0.018f, z1 - wt, RGB_TRAY_RUNG, 255, light, overlay);
        drawTrayWallX(pose, vc, x0, x1, z0, z0 + wt, floor1, wallTop, light, overlay);
        drawTrayWallX(pose, vc, x0, x1, z1 - wt, z1, floor1, wallTop, light, overlay);
    }

    private static void drawTrayWallZ(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float x1, float z0, float z1, float y0, float y1,
            int light, int overlay
    ) {
        drawShadedBox(pose, vc, x0, y0, z0, x1, y1 - 0.035f, z1, RGB_TRAY_STEEL, 255, light, overlay);
        // Rolled top stiffening lip flange
        drawShadedBox(pose, vc, x0 - 0.008f, y1 - 0.035f, z0, x1 + 0.008f, y1, z1, RGB_TRAY_FLANGE, 255, light, overlay);
    }

    private static void drawTrayWallX(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float x1, float z0, float z1, float y0, float y1,
            int light, int overlay
    ) {
        drawShadedBox(pose, vc, x0, y0, z0, x1, y1 - 0.035f, z1, RGB_TRAY_STEEL, 255, light, overlay);
        drawShadedBox(pose, vc, x0, y1 - 0.035f, z0 - 0.008f, x1, y1, z1 + 0.008f, RGB_TRAY_FLANGE, 255, light, overlay);
    }

    private static void drawVerticalRiserLadder(
            PoseStack.Pose pose, VertexConsumer vc,
            float y0, float y1, float c0, float c1, float wt,
            int light, int overlay
    ) {
        if (y1 - y0 <= 0.005f) {
            return;
        }
        drawShadedBox(pose, vc, c0, y0, c0, c0 + wt, y1, c0 + wt * 1.4f, RGB_TRAY_FLANGE, 255, light, overlay);
        drawShadedBox(pose, vc, c1 - wt, y0, c0, c1, y1, c0 + wt * 1.4f, RGB_TRAY_FLANGE, 255, light, overlay);
        float midY = 0.5f * (y0 + y1);
        drawShadedBox(pose, vc, c0 + wt, midY - 0.02f, c0, c1 - wt, midY + 0.02f, c0 + wt, RGB_TRAY_RUNG, 255, light, overlay);
    }

    private static void renderBundledStrand(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int slot,
            int word,
            int fallbackTrayMask,
            int light,
            int overlay
    ) {
        boolean isPower = CableBundleNode.strandKind(word) == CableBundleNode.KIND_POWER;
        int jacketRgb = isPower ? RGB_POWER_JACKET : RGB_DATA_JACKET;
        float rad = (isPower ? 1.10f : 0.88f) / 16.0f;

        // Position strands neatly inside the U-channel floor (x/z within 4.4..11.6 px, y layered at 4.1..6.2 px)
        int col = slot & 3; // 0..3 across tray width
        int layer = (slot >> 2) & 1; // 0..1 vertical layer
        float laneOffset = (4.7f + col * 2.2f) / 16.0f;
        float cy = (4.1f + layer * 1.9f) / 16.0f;
        float cx = laneOffset;
        float cz = laneOffset;

        int connMask = CableBundleNode.strandConnMask(word);
        if (connMask == 0) {
            connMask = fallbackTrayMask;
        }

        Direction[] conn = new Direction[6];
        int deg = 0;
        for (Direction d : DIRS) {
            if ((connMask & (1 << d.get3DDataValue())) != 0) {
                conn[deg++] = d;
            }
        }

        if (deg == 0) {
            float z0 = 0.22f;
            float z1 = 0.78f;
            drawAxialBox(pose, vc, 2, z0, z1, cx - rad, cx + rad, cy - rad, cy + rad, jacketRgb, 255, light, overlay);
            if (isPower) {
                drawStripped230vEnd(pose, vc, 2, z0, -1.0f, 0.07f, cx, cy, rad, light, overlay);
                drawStripped230vEnd(pose, vc, 2, z1, 1.0f, 0.07f, cx, cy, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, 2, z0, -1.0f, 0.07f, cx, cy, rad, light, overlay);
                drawStrippedCatDataEnd(pose, vc, 2, z1, 1.0f, 0.07f, cx, cy, rad, light, overlay);
            }
        } else if (deg == 1) {
            Direction d = conn[0];
            int ax = axisIndex(d.getAxis());
            float s = axisSign(d);
            float cu = cU(cx, cy, cz, ax);
            float cv = cV(cx, cy, cz, ax);
            float tFace = s > 0 ? 1.0f : 0.0f;
            float tBase = s > 0 ? 0.42f : 0.58f;
            drawAxialBox(pose, vc, ax, tFace, tBase, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            if (isPower) {
                drawStripped230vEnd(pose, vc, ax, tBase, -s, 0.075f, cu, cv, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, ax, tBase, -s, 0.075f, cu, cv, rad, light, overlay);
            }
        } else if (deg == 2 && conn[0] == conn[1].getOpposite()) {
            int ax = axisIndex(conn[0].getAxis());
            float cu = cU(cx, cy, cz, ax);
            float cv = cV(cx, cy, cz, ax);
            drawAxialBox(pose, vc, ax, 0.0f, 1.0f, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
        } else if (deg == 2) {
            drawSmoothVoxelBend(pose, vc, cx, cy, cz, rad, conn[0], conn[1], jacketRgb, light, overlay);
        } else {
            drawShadedBox(pose, vc, cx - rad, cy - rad, cz - rad, cx + rad, cy + rad, cz + rad, jacketRgb, 255, light, overlay);
            for (int i = 0; i < deg; i++) {
                Direction d = conn[i];
                int ax = axisIndex(d.getAxis());
                float s = axisSign(d);
                float ca = cAxis(cx, cy, cz, ax);
                float cu = cU(cx, cy, cz, ax);
                float cv = cV(cx, cy, cz, ax);
                float t0 = s > 0 ? (ca + rad) : 0.0f;
                float t1 = s > 0 ? 1.0f : (ca - rad);
                drawAxialBox(pose, vc, ax, t0, t1, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            }
        }
    }
}
