package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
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
 * 3D BlockEntityRenderer for {@code power_cable_230v}, {@code copper_data_cable}, and {@code basic_fluid_pipe}:
 * <ul>
 *     <li><b>{@code power_cable_230v}:</b> Calm matte NYY-J slate rubber jacket, smooth 90° voxel bends,
 *         3D VDE stripped 3-wire copper tips on unconnected ends, and an unmistakable Industrial-Slate
 *         <b>230V Abzweig-Muffe</b> junction housing whenever {@code hasMuffe == true}.</li>
 *     <li><b>{@code copper_data_cable}:</b> Strict point-to-point shielded Cat-6 blue jacket, smooth 90° bends,
 *         and 4 twisted-pair stripped copper tips on unconnected ends.</li>
 *     <li><b>{@code basic_fluid_pipe}:</b> 3-strip rounded octagonal steel pipe, proportional Muffe collar,
 *         smooth 90° mitered pipe elbow, and true 3D hollow octagonal open mouth with recessed dark bore.</li>
 * </ul>
 */
public class ConduitBer extends AbstractSysCoreBer<CableConduitBlockEntity, ConduitRenderState> {

    private static final Direction[] DIRS = Direction.values();

    public ConduitBer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public ConduitRenderState createRenderState() {
        return new ConduitRenderState();
    }

    @Override
    public void extractRenderState(
            CableConduitBlockEntity blockEntity,
            ConduitRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        super.extractRenderState(blockEntity, renderState, partialTick, cameraPosition, breakProgress);
        renderState.mediumType = blockEntity.getMediumType();
        renderState.hasMuffe = blockEntity.hasMuffe();
        if (blockEntity.isStrictCable()) {
            renderState.connectedMask = blockEntity.getConnectionMask();
        } else {
            BlockState state = blockEntity.getBlockState();
            int mask = 0;
            for (Direction dir : DIRS) {
                var prop = CableConduitBlock.SIDE_PROPERTIES.get(dir);
                if (prop != null && state.hasProperty(prop) && state.getValue(prop)) {
                    mask |= (1 << dir.get3DDataValue());
                }
            }
            renderState.connectedMask = mask;
        }
    }

    @Override
    public void submit(
            ConduitRenderState renderState,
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
                    Direction[] conn = new Direction[6];
                    int deg = 0;
                    for (Direction d : DIRS) {
                        if ((renderState.connectedMask & (1 << d.get3DDataValue())) != 0) {
                            conn[deg++] = d;
                        }
                    }
                    if (renderState.mediumType == MediumType.FLUID) {
                        renderFluidPipe(pose, vc, conn, deg, light, overlay);
                    } else if (renderState.mediumType == MediumType.DATA) {
                        renderCable(pose, vc, conn, deg, false, false, 1.65f / 16.0f, RGB_DATA_JACKET, RGB_DATA_COLLAR, light, overlay);
                    } else {
                        renderCable(pose, vc, conn, deg, true, renderState.hasMuffe, 2.10f / 16.0f, RGB_POWER_JACKET, RGB_POWER_COLLAR, light, overlay);
                    }
                }
        );
    }

    private static void renderFluidPipe(
            PoseStack.Pose pose,
            VertexConsumer vc,
            Direction[] conn,
            int deg,
            int light,
            int overlay
    ) {
        float rad = 2.85f / 16.0f;
        float bellR = 3.30f / 16.0f;

        if (deg == 0) {
            drawRoundedOctagonalSpan(pose, vc, 2, 0.23f, 0.75f, 0.5f, 0.5f, rad, RGB_PIPE_SKIN, light, overlay);
            drawHollowOctagonalPipeMouth(pose, vc, 2, 0.75f, 0.92f, 1.0f, bellR, RGB_PIPE_MUFFE, RGB_PIPE_RIM, light, overlay);
            drawHollowOctagonalPipeMouth(pose, vc, 2, 0.08f, 0.23f, -1.0f, rad, RGB_PIPE_SKIN, RGB_PIPE_RIM, light, overlay);
        } else if (deg == 1) {
            Direction d = conn[0];
            int ax = axisIndex(d.getAxis());
            float s = axisSign(d);
            if (s < 0) {
                drawRoundedOctagonalSpan(pose, vc, ax, 0.0f, 0.60f, 0.5f, 0.5f, rad, RGB_PIPE_SKIN, light, overlay);
                drawHollowOctagonalPipeMouth(pose, vc, ax, 0.60f, 0.79f, 1.0f, bellR, RGB_PIPE_MUFFE, RGB_PIPE_RIM, light, overlay);
            } else {
                drawRoundedOctagonalSpan(pose, vc, ax, 0.40f, 1.0f, 0.5f, 0.5f, rad, RGB_PIPE_SKIN, light, overlay);
                drawHollowOctagonalPipeMouth(pose, vc, ax, 0.21f, 0.40f, -1.0f, bellR, RGB_PIPE_MUFFE, RGB_PIPE_RIM, light, overlay);
            }
        } else if (deg == 2 && conn[0] == conn[1].getOpposite()) {
            int ax = axisIndex(conn[0].getAxis());
            drawRoundedOctagonalSpan(pose, vc, ax, 0.18f, 1.00f, 0.5f, 0.5f, rad, RGB_PIPE_SKIN, light, overlay);
            drawRoundedOctagonalSpan(pose, vc, ax, 0.00f, 0.18f, 0.5f, 0.5f, bellR, RGB_PIPE_MUFFE, light, overlay);
        } else if (deg == 2) {
            drawSmoothVoxelBend(pose, vc, 0.5f, 0.5f, 0.5f, rad, conn[0], conn[1], RGB_PIPE_SKIN, light, overlay);
        } else {
            float hubR = rad * 1.12f;
            drawShadedBox(pose, vc, 0.5f - hubR, 0.5f - hubR, 0.5f - hubR, 0.5f + hubR, 0.5f + hubR, 0.5f + hubR, RGB_PIPE_MUFFE, 255, light, overlay);
            for (int i = 0; i < deg; i++) {
                Direction d = conn[i];
                int ax = axisIndex(d.getAxis());
                float s = axisSign(d);
                float t0 = s > 0 ? (0.5f + hubR + 0.0015f) : 0.0f;
                float t1 = s > 0 ? 1.0f : (0.5f - hubR - 0.0015f);
                if (t1 > t0) {
                    drawRoundedOctagonalSpan(pose, vc, ax, t0, t1, 0.5f, 0.5f, rad, RGB_PIPE_SKIN, light, overlay);
                }
            }
        }
    }

    private static void renderCable(
            PoseStack.Pose pose,
            VertexConsumer vc,
            Direction[] conn,
            int deg,
            boolean isPower230v,
            boolean hasMuffe,
            float rad,
            int jacketRgb,
            int collarRgb,
            int light,
            int overlay
    ) {
        // Explicit 230V Power Splice Muffe junction box (rendered regardless of current branch count 0..6)
        if (isPower230v && hasMuffe) {
            renderPowerSpliceMuffe(pose, vc, conn, deg, rad, jacketRgb, light, overlay);
            return;
        }

        if (deg == 0) {
            float sh = 0.18f;
            float stripLen = 0.095f;
            drawRoundedOctagonalSpan(pose, vc, 2, 0.5f - sh, 0.5f + sh, 0.5f, 0.5f, rad, jacketRgb, light, overlay);
            if (isPower230v) {
                drawStripped230vEnd(pose, vc, 2, 0.5f - sh, -1.0f, stripLen, 0.5f, 0.5f, rad, light, overlay);
                drawStripped230vEnd(pose, vc, 2, 0.5f + sh, 1.0f, stripLen, 0.5f, 0.5f, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, 2, 0.5f - sh, -1.0f, stripLen, 0.5f, 0.5f, rad, light, overlay);
                drawStrippedCatDataEnd(pose, vc, 2, 0.5f + sh, 1.0f, stripLen, 0.5f, 0.5f, rad, light, overlay);
            }
        } else if (deg == 1) {
            Direction d = conn[0];
            int ax = axisIndex(d.getAxis());
            float fSign = axisSign(d);
            float tFace = fSign > 0 ? 1.0f : 0.0f;
            float stripLen = 0.105f;
            float tBase = fSign > 0 ? 0.44f : 0.56f;
            drawRoundedOctagonalSpan(pose, vc, ax, tFace, tBase, 0.5f, 0.5f, rad, jacketRgb, light, overlay);
            if (isPower230v) {
                drawStripped230vEnd(pose, vc, ax, tBase, -fSign, stripLen, 0.5f, 0.5f, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, ax, tBase, -fSign, stripLen, 0.5f, 0.5f, rad, light, overlay);
            }
        } else if (deg == 2 && conn[0] == conn[1].getOpposite()) {
            int ax = axisIndex(conn[0].getAxis());
            drawRoundedOctagonalSpan(pose, vc, ax, 0.0f, 1.0f, 0.5f, 0.5f, rad, jacketRgb, light, overlay);
            // Subtle calm strain-relief sleeve at midpoint
            drawRoundedOctagonalSpan(pose, vc, ax, 0.46f, 0.54f, 0.5f, 0.5f, rad * 1.08f, collarRgb, light, overlay);
        } else if (deg == 2) {
            drawSmoothVoxelBend(pose, vc, 0.5f, 0.5f, 0.5f, rad, conn[0], conn[1], jacketRgb, light, overlay);
        } else {
            // Fallback hub (strictly unreachable without Muffe)
            float hubR = rad * 1.16f;
            drawShadedBox(pose, vc, 0.5f - hubR, 0.5f - hubR, 0.5f - hubR, 0.5f + hubR, 0.5f + hubR, 0.5f + hubR, collarRgb, 255, light, overlay);
            for (int i = 0; i < deg; i++) {
                Direction d = conn[i];
                int ax = axisIndex(d.getAxis());
                float s = axisSign(d);
                float t0 = s > 0 ? (0.5f + hubR + 0.001f) : 0.0f;
                float t1 = s > 0 ? 1.0f : (0.5f - hubR - 0.001f);
                if (t1 > t0) {
                    drawRoundedOctagonalSpan(pose, vc, ax, t0, t1, 0.5f, 0.5f, rad, jacketRgb, light, overlay);
                }
            }
        }
    }

    /**
     * Renders the 3D Industrial-Slate 230V Power Splice Muffe Blackbox (`Abzweig-Muffe`) with beveled clamp lid,
     * 230V amber hazard badge, and strain-relief grommets on every connected cable arm.
     */
    private static void renderPowerSpliceMuffe(
            PoseStack.Pose pose,
            VertexConsumer vc,
            Direction[] conn,
            int deg,
            float rad,
            int jacketRgb,
            int light,
            int overlay
    ) {
        float boxR = 3.55f / 16.0f; // 7.1x7.1x7.1 px rugged cast-resin / slate junction box
        float lidR = 3.20f / 16.0f;
        float gromR = rad * 1.24f;

        // Main dark Industrial-Slate junction body
        drawShadedBox(pose, vc,
                0.5f - boxR, 0.5f - boxR, 0.5f - boxR,
                0.5f + boxR, 0.5f + boxR, 0.5f + boxR,
                RGB_MUFFE_BODY, 255, light, overlay);

        // Top & bottom beveled steel clamping lids
        drawShadedBox(pose, vc,
                0.5f - lidR, 0.5f + boxR, 0.5f - lidR,
                0.5f + lidR, 0.5f + boxR + 0.022f, 0.5f + lidR,
                RGB_MUFFE_CLAMP, 255, light, overlay);
        drawShadedBox(pose, vc,
                0.5f - lidR, 0.5f - boxR - 0.018f, 0.5f - lidR,
                0.5f + lidR, 0.5f - boxR, 0.5f + lidR,
                RGB_GLAND_BEVEL, 255, light, overlay);

        // High-visibility 2x2px 230V amber voltage indicator on top lid
        float badgeR = 1.05f / 16.0f;
        drawShadedBox(pose, vc,
                0.5f - badgeR, 0.5f + boxR + 0.022f, 0.5f - badgeR,
                0.5f + badgeR, 0.5f + boxR + 0.032f, 0.5f + badgeR,
                RGB_MUFFE_AMBER, 255, light, overlay);

        // Connected arms + strain-relief grommet collars
        for (int i = 0; i < deg; i++) {
            Direction d = conn[i];
            int ax = axisIndex(d.getAxis());
            float s = axisSign(d);
            float g0 = s > 0 ? (0.5f + boxR) : (0.5f - boxR - 0.048f);
            float g1 = s > 0 ? (0.5f + boxR + 0.048f) : (0.5f - boxR);
            drawAxialBox(pose, vc, ax, g0, g1, 0.5f - gromR, 0.5f + gromR, 0.5f - gromR, 0.5f + gromR, RGB_GLAND_BEVEL, 255, light, overlay);

            float t0 = s > 0 ? g1 : 0.0f;
            float t1 = s > 0 ? 1.0f : g0;
            if (t1 > t0) {
                drawRoundedOctagonalSpan(pose, vc, ax, t0, t1, 0.5f, 0.5f, rad, jacketRgb, light, overlay);
            }
        }
    }
}
