package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * Shared 3D voxel & octagonal pipe/cable geometry builder for NeoForge 26.1.2 {@code SubmitNodeCollector.submitCustomGeometry},
 * modeled directly after {@code Syscore-unfinished-}'s {@code FluidPipeBlockEntityRenderer},
 * {@code CableBundleRenderer}, and {@code CableStrippedEndRenderer}.
 */
public final class SysCoreVoxelRenderHelper {

    public static final Identifier VOXEL_SURFACE_TEXTURE =
            Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "textures/block/voxel_surface.png");

    // Calm Industrial Slate & VDE/Cat conductor palettes (zero #000000 pixels!)
    public static final int RGB_POWER_JACKET = 0x2F3846;
    public static final int RGB_POWER_COLLAR = 0x445166;
    public static final int RGB_DATA_JACKET = 0x396CA3;
    public static final int RGB_DATA_COLLAR = 0x4E5D75;

    public static final int RGB_PIPE_SKIN = 0x76879E;
    public static final int RGB_PIPE_MUFFE = 0x58677C;
    public static final int RGB_PIPE_RIM = 0x99ACC4;
    public static final int RGB_PIPE_BORE = 0x191F28;

    public static final int RGB_TRAY_STEEL = 0x677891;
    public static final int RGB_TRAY_FLANGE = 0x8CA0BA;
    public static final int RGB_TRAY_RUNG = 0x4A586D;

    public static final int RGB_VDE_BROWN = 0x8F4A22;
    public static final int RGB_VDE_BLACK = 0x252D3A;
    public static final int RGB_VDE_BLUE = 0x2968C8;
    public static final int RGB_CAT_ORANGE = 0xD9772B;
    public static final int RGB_CAT_GREEN = 0x36B34E;
    public static final int RGB_COPPER_TIP = 0xE59E49;

    // Industrial-Slate Blackbox Transition Gland & 230V Power Splice Muffe palette (zero #000000!)
    public static final int RGB_GLAND_HOUSING = 0x1F2733;
    public static final int RGB_GLAND_BEVEL = 0x414E61;
    public static final int RGB_GLAND_GROMMET = 0x2A3444;
    public static final int RGB_MUFFE_BODY = 0x222A37;
    public static final int RGB_MUFFE_CLAMP = 0x5B6B85;
    public static final int RGB_MUFFE_AMBER = 0xE0A82E;

    private SysCoreVoxelRenderHelper() {
    }

    public static int axisIndex(Direction.Axis ax) {
        return switch (ax) {
            case X -> 0;
            case Y -> 1;
            case Z -> 2;
        };
    }

    public static float axisSign(Direction d) {
        return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0f : -1.0f;
    }

    /**
     * Draws a rounded 3-strip octagonal pipe/cable span along {@code axis} (`0=X, 1=Y, 2=Z`).
     */
    public static void drawRoundedOctagonalSpan(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float t0,
            float t1,
            float cu,
            float cv,
            float rad,
            int skinRgb,
            int light,
            int overlay
    ) {
        float minT = Math.min(t0, t1);
        float maxT = Math.max(t0, t1);
        if (maxT - minT <= 1.0e-4f) {
            return;
        }
        if (rad * 16.0f < 1.35f) {
            drawAxialBox(pose, vc, axis, minT, maxT, cu - rad, cu + rad, cv - rad, cv + rad, skinRgb, 255, light, overlay);
            return;
        }
        float inset = 0.68f * rad;
        drawAxialBox(pose, vc, axis, minT, maxT, cu - rad, cu + rad, cv - inset, cv + inset, skinRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, minT, maxT, cu - inset, cu + inset, cv - rad, cv - inset - 0.0008f, skinRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, minT, maxT, cu - inset, cu + inset, cv + inset + 0.0008f, cv + rad, skinRgb, 255, light, overlay);
    }

    /**
     * True 3D hollow octagonal open pipe Muffe / Spigot mouth with recessed dark interior bore.
     */
    public static void drawHollowOctagonalPipeMouth(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float t0,
            float t1,
            float outwardSign,
            float outerR,
            int outerRgb,
            int rimRgb,
            int light,
            int overlay
    ) {
        float ins = 0.68f * outerR;
        float holeR = outerR * 0.56f;

        // Top & bottom outer octagonal chamfer strips
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f - ins, 0.5f + ins, 0.5f - outerR, 0.5f - ins - 0.0008f, outerRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f - ins, 0.5f + ins, 0.5f + ins + 0.0008f, 0.5f + outerR, outerRgb, 255, light, overlay);

        // Disjoint 4-wall hollow ring
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f - outerR, 0.5f + outerR, 0.5f - ins, 0.5f - holeR, rimRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f - outerR, 0.5f + outerR, 0.5f + holeR, 0.5f + ins, rimRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f - outerR, 0.5f - holeR, 0.5f - holeR + 0.0008f, 0.5f + holeR - 0.0008f, rimRgb, 255, light, overlay);
        drawAxialBox(pose, vc, axis, t0, t1, 0.5f + holeR, 0.5f + outerR, 0.5f - holeR + 0.0008f, 0.5f + holeR - 0.0008f, rimRgb, 255, light, overlay);

        // Recessed dark interior bore plug set back 45% from mouth
        float depth = t1 - t0;
        float plug0 = outwardSign > 0 ? t0 : (t0 + depth * 0.45f);
        float plug1 = outwardSign > 0 ? (t1 - depth * 0.45f) : t1;
        drawAxialBox(pose, vc, axis, plug0, plug1,
                0.5f - holeR + 0.0015f, 0.5f + holeR - 0.0015f,
                0.5f - holeR + 0.0015f, 0.5f + holeR - 0.0015f,
                RGB_PIPE_BORE, 255, light, overlay);
    }

    /**
     * Smooth 90-degree rounded mitered elbow for pipes and cables (centered at `(cx, cy, cz)`).
     */
    public static void drawSmoothVoxelBend(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float cx,
            float cy,
            float cz,
            float rad,
            Direction d1,
            Direction d2,
            int skinRgb,
            int light,
            int overlay
    ) {
        int ax1 = axisIndex(d1.getAxis());
        int ax2 = axisIndex(d2.getAxis());
        int ax3 = 3 - ax1 - ax2;
        float s1 = axisSign(d1);
        float s2 = axisSign(d2);
        float c1 = cAxis(cx, cy, cz, ax1);
        float c2 = cAxis(cx, cy, cz, ax2);
        float c3 = cAxis(cx, cy, cz, ax3);

        float arm1Start = c1 + s1 * (rad + 0.0015f);
        float arm1End = s1 > 0 ? 1.0f : 0.0f;
        if ((s1 > 0 && arm1Start < 1.0f) || (s1 < 0 && arm1Start > 0.0f)) {
            drawRoundedOctagonalSpan(pose, vc, ax1, arm1Start, arm1End, cU(cx, cy, cz, ax1), cV(cx, cy, cz, ax1), rad, skinRgb, light, overlay);
        }

        float arm2Start = c2 + s2 * (rad + 0.0015f);
        float arm2End = s2 > 0 ? 1.0f : 0.0f;
        if ((s2 > 0 && arm2Start < 1.0f) || (s2 < 0 && arm2Start > 0.0f)) {
            drawRoundedOctagonalSpan(pose, vc, ax2, arm2Start, arm2End, cU(cx, cy, cz, ax2), cV(cx, cy, cz, ax2), rad, skinRgb, light, overlay);
        }

        boolean thick = (rad * 16.0f) >= 1.35f;
        float inset = 0.68f * rad;
        float wHalf = thick ? inset : rad;

        drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -rad, rad, 0.20f * rad, rad, -wHalf, wHalf, skinRgb, light, overlay);
        drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -0.65f * rad, rad, -0.35f * rad, 0.198f * rad, -wHalf, wHalf, skinRgb, light, overlay);
        drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -0.35f * rad, rad, -0.65f * rad, -0.352f * rad, -wHalf, wHalf, skinRgb, light, overlay);
        drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, 0.20f * rad, rad, -rad, -0.652f * rad, -wHalf, wHalf, skinRgb, light, overlay);

        if (thick) {
            for (float side : new float[]{-1.0f, 1.0f}) {
                float w0 = side < 0 ? -rad : (inset + 0.0008f);
                float w1 = side < 0 ? (-inset - 0.0008f) : rad;
                drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -inset, inset, inset + 0.0008f, rad, w0, w1, skinRgb, light, overlay);
                drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -inset, rad, 0.20f * rad, inset, w0, w1, skinRgb, light, overlay);
                drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, -0.25f * rad, rad, -0.25f * rad, 0.198f * rad, w0, w1, skinRgb, light, overlay);
                drawLocalBendBox(pose, vc, ax1, ax2, ax3, c1, c2, c3, s1, s2, 0.20f * rad, rad, -inset, -0.252f * rad, w0, w1, skinRgb, light, overlay);
            }
        }
    }

    /**
     * 3D stripped VDE 230V AC 3-wire termination (Brown L, Black/Slate, Blue N + bare copper tips).
     */
    public static void drawStripped230vEnd(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float tBase,
            float outSign,
            float length,
            float cu,
            float cv,
            float rad,
            int light,
            int overlay
    ) {
        if (length < 0.008f) {
            return;
        }
        float capR = (rad * 16.0f >= 1.35f) ? (rad * 0.72f) : rad;
        float tIns = tBase + outSign * (length * 0.58f);
        float tTip = tBase + outSign * length;

        // Inner rubber filler cap
        drawAxialBox(pose, vc, axis, tBase, tBase + outSign * 0.012f, cu - capR, cu + capR, cv - capR, cv + capR, RGB_POWER_COLLAR, 255, light, overlay);

        // Brown (L), Slate-Black, Blue (N) + bare copper conductor tips
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, capR, 3.0f, 3.0f, 7.0f, 7.0f, RGB_VDE_BROWN, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, capR, 9.0f, 3.0f, 13.0f, 7.0f, RGB_VDE_BLACK, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, capR, 6.0f, 9.0f, 10.0f, 13.0f, RGB_VDE_BLUE, light, overlay);
    }

    /**
     * 3D stripped Cat Twisted-Pair copper data cable termination (4 color-coded pairs + bare copper tips).
     */
    public static void drawStrippedCatDataEnd(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float tBase,
            float outSign,
            float length,
            float cu,
            float cv,
            float rad,
            int light,
            int overlay
    ) {
        if (length < 0.008f) {
            return;
        }
        float tIns = tBase + outSign * (length * 0.56f);
        float tTip = tBase + outSign * length;

        drawAxialBox(pose, vc, axis, tBase, tBase + outSign * 0.010f, cu - rad, cu + rad, cv - rad, cv + rad, RGB_DATA_COLLAR, 255, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, rad, 3.2f, 3.2f, 6.6f, 6.6f, RGB_VDE_BLUE, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, rad, 9.4f, 3.2f, 12.8f, 6.6f, RGB_CAT_ORANGE, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, rad, 3.2f, 9.4f, 6.6f, 12.8f, RGB_CAT_GREEN, light, overlay);
        drawSubLead(pose, vc, axis, tBase, tIns, tTip, cu, cv, rad, 9.4f, 9.4f, 12.8f, 12.8f, RGB_VDE_BROWN, light, overlay);
    }

    private static void drawSubLead(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float tBase,
            float tIns,
            float tTip,
            float cu,
            float cv,
            float halfR,
            float px0,
            float py0,
            float px1,
            float py1,
            int insRgb,
            int light,
            int overlay
    ) {
        drawSubPrism(pose, vc, axis, tBase, tIns, cu, cv, halfR, px0, py0, px1, py1, insRgb, light, overlay);
        drawSubPrism(pose, vc, axis, tIns, tTip, cu, cv, halfR, px0 + 0.8f, py0 + 0.8f, px1 - 0.8f, py1 - 0.8f, RGB_COPPER_TIP, light, overlay);
    }

    private static void drawSubPrism(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float t0,
            float t1,
            float cu,
            float cv,
            float halfR,
            float px0,
            float py0,
            float px1,
            float py1,
            int rgb,
            int light,
            int overlay
    ) {
        float nx0 = (px0 - 8.0f) / 8.0f;
        float nx1 = (px1 - 8.0f) / 8.0f;
        float ny0 = (py0 - 8.0f) / 8.0f;
        float ny1 = (py1 - 8.0f) / 8.0f;
        float u0 = cu + nx0 * halfR;
        float u1 = cu + nx1 * halfR;
        float v0 = cv + ny0 * halfR;
        float v1 = cv + ny1 * halfR;
        drawAxialBox(pose, vc, axis, t0, t1, u0, u1, v0, v1, rgb, 255, light, overlay);
    }

    private static void drawLocalBendBox(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int ax1,
            int ax2,
            int ax3,
            float c1,
            float c2,
            float c3,
            float s1,
            float s2,
            float a0,
            float a1,
            float b0,
            float b1,
            float w0,
            float w1,
            int rgb,
            int light,
            int overlay
    ) {
        float[] lo = new float[3];
        float[] hi = new float[3];
        float pa0 = c1 + s1 * a0;
        float pa1 = c1 + s1 * a1;
        float pb0 = c2 + s2 * b0;
        float pb1 = c2 + s2 * b1;
        lo[ax1] = Math.min(pa0, pa1);
        hi[ax1] = Math.max(pa0, pa1);
        lo[ax2] = Math.min(pb0, pb1);
        hi[ax2] = Math.max(pb0, pb1);
        lo[ax3] = c3 + Math.min(w0, w1);
        hi[ax3] = c3 + Math.max(w0, w1);
        drawShadedBox(pose, vc, lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], rgb, 255, light, overlay);
    }

    public static void drawAxialBox(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int axis,
            float t0,
            float t1,
            float u0,
            float u1,
            float v0,
            float v1,
            int rgb,
            int alpha,
            int light,
            int overlay
    ) {
        if (axis == 0) {
            drawShadedBox(pose, vc, t0, u0, v0, t1, u1, v1, rgb, alpha, light, overlay);
        } else if (axis == 1) {
            drawShadedBox(pose, vc, u0, t0, v0, u1, t1, v1, rgb, alpha, light, overlay);
        } else {
            drawShadedBox(pose, vc, u0, v0, t0, u1, v1, t1, rgb, alpha, light, overlay);
        }
    }

    /**
     * Emits a 6-face axis-aligned box with proportional world UVs and subtle JAPPA directional shading.
     */
    public static void drawShadedBox(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            int rgb,
            int alpha,
            int light,
            int overlay
    ) {
        float minX = Math.min(x0, x1), maxX = Math.max(x0, x1);
        float minY = Math.min(y0, y1), maxY = Math.max(y0, y1);
        float minZ = Math.min(z0, z1), maxZ = Math.max(z0, z1);
        if (maxX - minX < 1.0e-4f || maxY - minY < 1.0e-4f || maxZ - minZ < 1.0e-4f) {
            return;
        }

        Matrix4f m = pose.pose();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        float ux0 = clamp01(minX), ux1 = clamp01(maxX);
        float uy0 = clamp01(minY), uy1 = clamp01(maxY);
        float uz0 = clamp01(minZ), uz1 = clamp01(maxZ);

        // UP (+Y, 1.00f)
        emitQuad(pose, m, vc, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ,
                ux0, uz0, ux0, uz1, ux1, uz1, ux1, uz0, 0, 1, 0, r, g, b, alpha, light, overlay);

        // DOWN (-Y, 0.62f — cool JAPPA shadow floor, never #000000)
        int rd = Math.max(20, Math.round(r * 0.62f));
        int gd = Math.max(24, Math.round(g * 0.63f));
        int bd = Math.max(32, Math.round(b * 0.66f));
        emitQuad(pose, m, vc, minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ,
                ux0, uz1, ux0, uz0, ux1, uz0, ux1, uz1, 0, -1, 0, rd, gd, bd, alpha, light, overlay);

        // NORTH (-Z) & SOUTH (+Z) (0.86f)
        int rn = Math.max(22, Math.round(r * 0.86f));
        int gn = Math.max(26, Math.round(g * 0.86f));
        int bn = Math.max(34, Math.round(b * 0.88f));
        emitQuad(pose, m, vc, minX, minY, minZ, maxX, minY, minZ, maxX, maxY, minZ, minX, maxY, minZ,
                ux0, uy1, ux1, uy1, ux1, uy0, ux0, uy0, 0, 0, -1, rn, gn, bn, alpha, light, overlay);
        emitQuad(pose, m, vc, maxX, minY, maxZ, minX, minY, maxZ, minX, maxY, maxZ, maxX, maxY, maxZ,
                ux1, uy1, ux0, uy1, ux0, uy0, ux1, uy0, 0, 0, 1, rn, gn, bn, alpha, light, overlay);

        // WEST (-X) & EAST (+X) (0.74f)
        int rw = Math.max(21, Math.round(r * 0.74f));
        int gw = Math.max(25, Math.round(g * 0.75f));
        int bw = Math.max(33, Math.round(b * 0.77f));
        emitQuad(pose, m, vc, minX, minY, maxZ, minX, minY, minZ, minX, maxY, minZ, minX, maxY, maxZ,
                uz1, uy1, uz0, uy1, uz0, uy0, uz1, uy0, -1, 0, 0, rw, gw, bw, alpha, light, overlay);
        emitQuad(pose, m, vc, maxX, minY, minZ, maxX, minY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ,
                uz0, uy1, uz1, uy1, uz1, uy0, uz0, uy0, 1, 0, 0, rw, gw, bw, alpha, light, overlay);
    }

    public static void emitQuad(
            PoseStack.Pose pose,
            Matrix4f m,
            VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0,
            float u1, float v1,
            float u2, float v2,
            float u3, float v3,
            float nx, float ny, float nz,
            int r, int g, int b, int alpha,
            int light, int overlay
    ) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, alpha).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, alpha).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, alpha).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, alpha).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    public static float cAxis(float cx, float cy, float cz, int axis) {
        return axis == 0 ? cx : (axis == 1 ? cy : cz);
    }

    public static float cU(float cx, float cy, float cz, int axis) {
        return axis == 0 ? cy : cx;
    }

    public static float cV(float cx, float cy, float cz, int axis) {
        return axis == 2 ? cy : cz;
    }

    private static float clamp01(float v) {
        return Math.clamp(v, 0.02f, 0.98f);
    }
}
