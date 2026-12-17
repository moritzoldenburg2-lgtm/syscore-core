package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.mts.syscore.api.multiblock.ArGhostBlock;
import de.mts.syscore.api.multiblock.ArGhostState;
import de.mts.syscore.platform.item.ArGogglesItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * In-world AR projection of multiblock blueprints: missing blocks as 1 px {@code #3B8DF8} wireframe with a
 * 25 % filled face, wrong blocks as a pulsing {@code #D93838} frame. Correct blocks are hidden.
 */
public final class ArGhostGeometryRenderer {

    private static final int MISSING_RGB = 0x3B8DF8;
    private static final int WRONG_RGB = 0xD93838;
    private static final float EDGE = 1.0f / 16.0f;

    private ArGhostGeometryRenderer() {
    }

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ArGogglesItem.isWearingArGoggles(mc.player)) {
            return;
        }
        var ghosts = ArVisionClientRenderer.getLastGhosts();
        if (ghosts.isEmpty()) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack stack = event.getPoseStack();
        float pulse = 0.55f + 0.45f * (float) Math.sin((mc.level != null ? mc.level.getGameTime() : 0L) * 0.35);
        event.getSubmitNodeCollector().submitCustomGeometry(stack, RenderTypes.debugQuads(), (pose, vc) -> {
            for (ArGhostBlock g : ghosts) {
                if (g.state() == ArGhostState.CORRECT) {
                    continue;
                }
                float x = (float) (g.pos().x() - cam.x);
                float y = (float) (g.pos().y() - cam.y);
                float z = (float) (g.pos().z() - cam.z);
                if (g.state() == ArGhostState.MISSING) {
                    box(pose, vc, x, y, z, x + 1, y + 1, z + 1, MISSING_RGB, 64, true);
                    edges(pose, vc, x, y, z, MISSING_RGB, 255);
                } else {
                    int a = (int) (255 * pulse);
                    box(pose, vc, x, y, z, x + 1, y + 1, z + 1, WRONG_RGB, (int) (90 * pulse), true);
                    edges(pose, vc, x, y, z, WRONG_RGB, a);
                }
            }
        });
    }

    /** Twelve 1 px edge bars of a unit cube at the given camera-relative origin. */
    private static void edges(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int rgb, int alpha) {
        float e = EDGE;
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                float a = i == 0 ? 0 : 1 - e;
                float b = j == 0 ? 0 : 1 - e;
                box(pose, vc, x, y + a, z + b, x + 1, y + a + e, z + b + e, rgb, alpha, false); // X-axis bars
                box(pose, vc, x + a, y, z + b, x + a + e, y + 1, z + b + e, rgb, alpha, false); // Y-axis bars
                box(pose, vc, x + a, y + b, z, x + a + e, y + b + e, z + 1, rgb, alpha, false); // Z-axis bars
            }
        }
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0,
                            float x1, float y1, float z1, int rgb, int alpha, boolean inflate) {
        if (inflate) {
            float d = 0.002f;
            x0 -= d; y0 -= d; z0 -= d; x1 += d; y1 += d; z1 += d;
        }
        int argb = (alpha << 24) | (rgb & 0xFFFFFF);
        quad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, argb); // down
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, argb); // up
        quad(pose, vc, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, argb); // north
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, argb); // south
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, argb); // west
        quad(pose, vc, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, argb); // east
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int argb) {
        vc.addVertex(pose, ax, ay, az).setColor(argb);
        vc.addVertex(pose, bx, by, bz).setColor(argb);
        vc.addVertex(pose, cx, cy, cz).setColor(argb);
        vc.addVertex(pose, dx, dy, dz).setColor(argb);
    }
}
