package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.TrayStrand;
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
 * <ul>
 *     <li>Renders a galvanized Industrial-Slate U-channel tray whose sidewalls open/close strictly by {@code trayConnMask}.</li>
 *     <li>Renders 8 discrete {@link TrayStrand} lanes (`0..7`) strictly from each strand's own {@code connectionMask}
 *         — NEVER falling back to {@code trayConnMask}, so empty adjacent trays produce zero ghost branches.</li>
 *     <li>Renders clean 3D stripped VDE/Cat wire endcaps whenever a strand terminates (`degree <= 1`), even when the
 *         empty tray housing continues behind it.</li>
 *     <li>Renders an Industrial-Slate <b>Transition Blackbox / Cable Gland</b> (`Übergangs-Blende / Blackbox-Durchführung`)
 *         horizontally or vertically whenever a strand exits the tray into an external cable or machine (`isExternalExit`),
 *         routing ONLY the exiting strand into the gland while all other strands pass straight behind/beside it.</li>
 * </ul>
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
            renderState.strands[i] = bundle.getStrand(i);
            renderState.cableRgb[i] = blockEntity.cableRgb(i);
        }
        java.util.Arrays.fill(renderState.dockStubPx, 0);
        if (blockEntity.getLevel() != null) {
            for (Direction dir : DIRS) {
                BlockState nb = blockEntity.getLevel().getBlockState(blockEntity.getBlockPos().relative(dir));
                if (nb.getBlock() instanceof de.mts.syscore.api.conduit.ICableTrayDockable dockable
                        && dockable.dockingProfile(nb) == de.mts.syscore.api.conduit.CableTrayDockingProfile.BACK_HALF_BLOCK
                        && dockable.backDirection(nb) == dir) {
                    renderState.dockStubPx[dir.get3DDataValue()] =
                            de.mts.syscore.api.conduit.CableTrayDockingProfile.BACK_HALF_BLOCK.frontGapPx();
                }
            }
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

                    // 1. Galvanized U-channel housing
                    renderTrayChannel(pose, vc, renderState.trayConnMask, light, overlay);

                    // 2. Industrial-Slate Transition Blackboxes / Cable Glands on every face with an external exit
                    int externalExitFaceMask = 0;
                    boolean[] faceHasPowerExit = new boolean[6];
                    boolean[] faceHasDataExit = new boolean[6];
                    for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                        TrayStrand strand = renderState.strands[slot];
                        if (strand == null || strand.isEmpty()) {
                            continue;
                        }
                        for (Direction d : DIRS) {
                            int di = d.get3DDataValue();
                            if (strand.isExternalExit(di)) {
                                externalExitFaceMask |= (1 << di);
                                if (strand.isPower()) {
                                    faceHasPowerExit[di] = true;
                                } else {
                                    faceHasDataExit[di] = true;
                                }
                            }
                        }
                    }
                    for (Direction d : DIRS) {
                        int di = d.get3DDataValue();
                        if ((externalExitFaceMask & (1 << di)) != 0) {
                            renderTransitionBlackboxGland(pose, vc, d, faceHasPowerExit[di], faceHasDataExit[di], light, overlay);
                        }
                    }

                    // 2b. Docking stubs: cable continues flush into 0.5-block back-half cabinets (front gap = 8 px)
                    for (Direction d : DIRS) {
                        int di = d.get3DDataValue();
                        int stub = renderState.dockStubPx[di];
                        if (stub > 0 && (externalExitFaceMask & (1 << di)) != 0) {
                            float len = stub / 16.0f;
                            float r = 1.6f / 16.0f;
                            int rgb = faceHasPowerExit[di] ? RGB_POWER_JACKET : RGB_DATA_JACKET;
                            float a = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0f : -len;
                            float b = a + len;
                            float c0 = 0.5f - r;
                            float c1 = 0.5f + r;
                            switch (d.getAxis()) {
                                case X -> drawShadedBox(pose, vc, a, c0, c0, b, c1, c1, rgb, 255, light, overlay);
                                case Y -> drawShadedBox(pose, vc, c0, a, c0, c1, b, c1, rgb, 255, light, overlay);
                                default -> drawShadedBox(pose, vc, c0, c0, a, c1, c1, b, rgb, 255, light, overlay);
                            }
                        }
                    }

                    // 3. Individual isolated strands (lanes 0..7)
                    for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                        TrayStrand strand = renderState.strands[slot];
                        if (strand != null && !strand.isEmpty()) {
                            renderBundledStrand(pose, vc, slot, strand, renderState.cableRgb[slot], light, overlay);
                        }
                    }
                }
        );
    }

    private static float laneCoord(int slot) {
        int col = slot & 3;
        return (4.7f + col * 2.2f) / 16.0f;
    }

    private static float laneY(int slot) {
        int layer = (slot >> 2) & 1;
        return (4.1f + layer * 1.9f) / 16.0f;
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

        drawShadedBox(pose, vc, c0, floor0, c0, c1, floor1, c1, RGB_TRAY_STEEL, 255, light, overlay);
        drawShadedBox(pose, vc, c0 + 0.04f, floor1, c0 + 0.04f, c1 - 0.04f, floor1 + 0.015f, c1 - 0.04f, RGB_TRAY_RUNG, 255, light, overlay);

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

        if (u) {
            drawVerticalRiserLadder(pose, vc, wallTop, 1.0f, c0, c1, wallThick, light, overlay);
        }
        if (d) {
            drawVerticalRiserLadder(pose, vc, 0.0f, floor0, c0, c1, wallThick, light, overlay);
        }
    }

    /**
     * Renders the Transition Blackbox / Bulkhead Cable Gland (`Übergangs-Blende / Blackbox-Durchführung`) on {@code dir}
     * where one or more strands leave the U-channel into a standalone cable or machine port (`neighborSlot == -1`).
     * Hides the vertical/lateral offset between flat tray lanes (`y ≈ 4..6 px`) and centered external cables (`8, 8, 8 px`).
     */
    private static void renderTransitionBlackboxGland(
            PoseStack.Pose pose,
            VertexConsumer vc,
            Direction dir,
            boolean hasPower,
            boolean hasData,
            int light,
            int overlay
    ) {
        int accentRgb = (hasPower && !hasData) ? RGB_MUFFE_AMBER : 0x3B8DF8;

        if (dir == Direction.UP) {
            // Vertical riser bulkhead bridging from tray bed top up to y=1.0 centered on (0.5, 0.5)
            drawShadedBox(pose, vc, 4.6f / 16f, 6.6f / 16f, 4.6f / 16f, 11.4f / 16f, 15.2f / 16f, 11.4f / 16f,
                    RGB_GLAND_HOUSING, 255, light, overlay);
            drawShadedBox(pose, vc, 4.2f / 16f, 6.6f / 16f, 4.2f / 16f, 11.8f / 16f, 7.6f / 16f, 11.8f / 16f,
                    RGB_GLAND_BEVEL, 255, light, overlay);
            drawShadedBox(pose, vc, 5.4f / 16f, 15.2f / 16f, 5.4f / 16f, 10.6f / 16f, 1.0f, 10.6f / 16f,
                    RGB_GLAND_GROMMET, 255, light, overlay);
            drawShadedBox(pose, vc, 7.2f / 16f, 10.2f / 16f, 4.45f / 16f, 8.8f / 16f, 11.8f / 16f, 4.6f / 16f,
                    accentRgb, 255, light, overlay);
            return;
        }

        if (dir == Direction.DOWN) {
            // Bottom exit gland bridging from tray floor down to y=0.0 centered on (0.5, 0.5)
            drawShadedBox(pose, vc, 4.6f / 16f, 0.8f / 16f, 4.6f / 16f, 11.4f / 16f, 2.2f / 16f, 11.4f / 16f,
                    RGB_GLAND_HOUSING, 255, light, overlay);
            drawShadedBox(pose, vc, 5.4f / 16f, 0.0f, 5.4f / 16f, 10.6f / 16f, 0.8f / 16f, 10.6f / 16f,
                    RGB_GLAND_GROMMET, 255, light, overlay);
            return;
        }

        // Horizontal (NORTH, SOUTH, WEST, EAST) bulkhead shield & centered cable gland collar at the outer 3px tray lip
        int ax = axisIndex(dir.getAxis());
        float s = axisSign(dir);
        float tInner = s > 0 ? (13.1f / 16.0f) : (0.9f / 16.0f);
        float tOuter = s > 0 ? (15.1f / 16.0f) : (2.9f / 16.0f);
        float g0 = s > 0 ? (15.1f / 16.0f) : 0.0f;
        float g1 = s > 0 ? 1.0f : (0.9f / 16.0f);

        // Shield box sitting cleanly across the tray mouth (y = 2.85..10.8 px, cross-span = 3.8..12.2 px)
        if (ax == 0) { // X axis: u = Y, v = Z
            drawAxialBox(pose, vc, 0, tInner, tOuter, 2.85f / 16f, 10.8f / 16f, 3.8f / 16f, 12.2f / 16f,
                    RGB_GLAND_HOUSING, 255, light, overlay);
            drawAxialBox(pose, vc, 0, tInner - 0.01f, tOuter + 0.01f, 10.3f / 16f, 11.0f / 16f, 3.6f / 16f, 12.4f / 16f,
                    RGB_GLAND_BEVEL, 255, light, overlay);
            // Centered external cable entry grommet aligned with (y=0.5, z=0.5)
            drawAxialBox(pose, vc, 0, g0, g1, 5.4f / 16f, 10.6f / 16f, 5.4f / 16f, 10.6f / 16f,
                    RGB_GLAND_GROMMET, 255, light, overlay);
            // Top micro-LED / media marker
            drawAxialBox(pose, vc, 0, tInner + 0.02f, tOuter - 0.02f, 11.0f / 16f, 11.2f / 16f, 7.2f / 16f, 8.8f / 16f,
                    accentRgb, 255, light, overlay);
        } else { // Z axis: u = X, v = Y
            drawAxialBox(pose, vc, 2, tInner, tOuter, 3.8f / 16f, 12.2f / 16f, 2.85f / 16f, 10.8f / 16f,
                    RGB_GLAND_HOUSING, 255, light, overlay);
            drawAxialBox(pose, vc, 2, tInner - 0.01f, tOuter + 0.01f, 3.6f / 16f, 12.4f / 16f, 10.3f / 16f, 11.0f / 16f,
                    RGB_GLAND_BEVEL, 255, light, overlay);
            drawAxialBox(pose, vc, 2, g0, g1, 5.4f / 16f, 10.6f / 16f, 5.4f / 16f, 10.6f / 16f,
                    RGB_GLAND_GROMMET, 255, light, overlay);
            drawAxialBox(pose, vc, 2, tInner + 0.02f, tOuter - 0.02f, 7.2f / 16f, 8.8f / 16f, 11.0f / 16f, 11.2f / 16f,
                    accentRgb, 255, light, overlay);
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

    /**
     * Renders a single isolated tray strand (`slot 0..7`) strictly from {@link TrayStrand#connectionMask()}:
     * - Never uses {@code trayConnMask} as fallback!
     * - Draws 3D stripped VDE/Cat endcaps whenever {@code deg == 0} or {@code deg == 1} (even inside continuing empty trays).
     * - Routes external exits cleanly into the face's Transition Blackbox gland.
     * - Renders a compact inline Power Splice Muffe housing if {@code strand.hasMuffe()}.
     */
    private static void renderBundledStrand(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int slot,
            TrayStrand strand,
            int cableRgbOverride,
            int light,
            int overlay
    ) {
        boolean isPower = strand.isPower();
        int jacketRgb = isPower ? (cableRgbOverride != 0 ? cableRgbOverride : RGB_POWER_JACKET) : RGB_DATA_JACKET;
        float rad = (isPower ? 1.05f : 0.86f) / 16.0f;

        float lane = laneCoord(slot);
        float cy = laneY(slot);
        float cx = lane;
        float cz = lane;

        int connMask = strand.connectionMask() & 0x3F;
        Direction[] conn = new Direction[6];
        int deg = 0;
        for (Direction d : DIRS) {
            if ((connMask & (1 << d.get3DDataValue())) != 0) {
                conn[deg++] = d;
            }
        }

        // Inline 230V Power Splice Muffe sleeve on this lane if installed
        if (isPower && strand.hasMuffe()) {
            float mr = rad * 1.48f;
            drawShadedBox(pose, vc, cx - mr, cy - mr, cz - mr, cx + mr, cy + mr, cz + mr, RGB_MUFFE_BODY, 255, light, overlay);
            drawShadedBox(pose, vc, cx - mr * 0.55f, cy + mr, cz - mr * 0.55f, cx + mr * 0.55f, cy + mr + 0.015f, cz + mr * 0.55f,
                    RGB_MUFFE_AMBER, 255, light, overlay);
        }

        if (deg == 0) {
            // Isolated 1-block strand with clean 3D stripped wire terminations on both ends
            float z0 = 0.24f;
            float z1 = 0.76f;
            drawAxialBox(pose, vc, 2, z0, z1, cx - rad, cx + rad, cy - rad, cy + rad, jacketRgb, 255, light, overlay);
            if (isPower) {
                drawStripped230vEnd(pose, vc, 2, z0, -1.0f, 0.072f, cx, cy, rad, light, overlay);
                drawStripped230vEnd(pose, vc, 2, z1, 1.0f, 0.072f, cx, cy, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, 2, z0, -1.0f, 0.072f, cx, cy, rad, light, overlay);
                drawStrippedCatDataEnd(pose, vc, 2, z1, 1.0f, 0.072f, cx, cy, rad, light, overlay);
            }
            return;
        }

        if (deg == 1) {
            // Open-ended strand: enters from conn[0] and terminates inside this tray with a 3D stripped wire endcap
            // (never cut flat at the block boundary even if empty tray segments continue behind it!)
            Direction d = conn[0];
            renderStrandArmFromHubToFace(pose, vc, slot, strand, d, cx, cy, cz, rad, jacketRgb, light, overlay);

            // Draw short tail + stripped VDE/Cat wire termination pointing away from d
            int tailAxis = d.getAxis() == Direction.Axis.Y ? 2 : axisIndex(d.getAxis());
            float outSign = d.getAxis() == Direction.Axis.Y ? 1.0f : -axisSign(d);
            float ca = cAxis(cx, cy, cz, tailAxis);
            float cu = cU(cx, cy, cz, tailAxis);
            float cv = cV(cx, cy, cz, tailAxis);
            float tEnd = ca + outSign * 0.14f;
            drawAxialBox(pose, vc, tailAxis, ca - outSign * rad, tEnd, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            if (isPower) {
                drawStripped230vEnd(pose, vc, tailAxis, tEnd, outSign, 0.075f, cu, cv, rad, light, overlay);
            } else {
                drawStrippedCatDataEnd(pose, vc, tailAxis, tEnd, outSign, 0.075f, cu, cv, rad, light, overlay);
            }
            return;
        }

        // Fast path: straight horizontal/vertical pass-through in the exact same lane with no external exit or cross-lane jog
        if (deg == 2
                && conn[0] == conn[1].getOpposite()
                && !strand.hasMuffe()
                && strand.neighborSlot(conn[0].get3DDataValue()) == slot
                && strand.neighborSlot(conn[1].get3DDataValue()) == slot) {
            int ax = axisIndex(conn[0].getAxis());
            float cu = cU(cx, cy, cz, ax);
            float cv = cV(cx, cy, cz, ax);
            drawAxialBox(pose, vc, ax, 0.0f, 1.0f, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            return;
        }

        // Fast path: smooth 90-degree same-lane tray bend with no external exit or cross-lane jog
        if (deg == 2
                && conn[0] != conn[1].getOpposite()
                && !strand.hasMuffe()
                && strand.neighborSlot(conn[0].get3DDataValue()) == slot
                && strand.neighborSlot(conn[1].get3DDataValue()) == slot) {
            drawSmoothVoxelBend(pose, vc, cx, cy, cz, rad, conn[0], conn[1], jacketRgb, light, overlay);
            return;
        }

        // General case: external gland exits, cross-lane jogs, or multi-branch Power Muffe inside the tray
        drawShadedBox(pose, vc, cx - rad, cy - rad, cz - rad, cx + rad, cy + rad, cz + rad, jacketRgb, 255, light, overlay);
        for (int i = 0; i < deg; i++) {
            renderStrandArmFromHubToFace(pose, vc, slot, strand, conn[i], cx, cy, cz, rad, jacketRgb, light, overlay);
        }
    }

    /**
     * Routes one strand arm from its lane anchor {@code (cx, cy, cz)} to {@code dir}:
     * - If {@code isExternalExit(dir)}, routes cleanly into the inner side of the face's Transition Blackbox gland.
     * - If paired to another tray lane {@code nbSlot != slot}, adds a neat inner-boundary jog so neighboring blocks meet seamlessly.
     */
    private static void renderStrandArmFromHubToFace(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int slot,
            TrayStrand strand,
            Direction dir,
            float cx,
            float cy,
            float cz,
            float rad,
            int jacketRgb,
            int light,
            int overlay
    ) {
        int di = dir.get3DDataValue();
        int ax = axisIndex(dir.getAxis());
        float s = axisSign(dir);
        float ca = cAxis(cx, cy, cz, ax);
        float cu = cU(cx, cy, cz, ax);
        float cv = cV(cx, cy, cz, ax);

        if (strand.isExternalExit(di)) {
            if (dir == Direction.UP) {
                // Rise from lane (cx, cy, cz) straight up into the vertical Blackbox riser gland base (y = 7.0/16)
                float topY = 7.2f / 16.0f;
                if (cx < 4.8f / 16f || cx > 11.2f / 16f || cz < 4.8f / 16f || cz > 11.2f / 16f) {
                    float tx = Math.clamp(cx, 5.4f / 16f, 10.6f / 16f);
                    float tz = Math.clamp(cz, 5.4f / 16f, 10.6f / 16f);
                    drawShadedBox(pose, vc,
                            Math.min(cx, tx) - rad, cy - rad, Math.min(cz, tz) - rad,
                            Math.max(cx, tx) + rad, cy + rad, Math.max(cz, tz) + rad,
                            jacketRgb, 255, light, overlay);
                    drawAxialBox(pose, vc, 1, cy, topY, tx - rad, tx + rad, tz - rad, tz + rad, jacketRgb, 255, light, overlay);
                } else {
                    drawAxialBox(pose, vc, 1, cy, topY, cx - rad, cx + rad, cz - rad, cz + rad, jacketRgb, 255, light, overlay);
                }
            } else if (dir == Direction.DOWN) {
                drawAxialBox(pose, vc, 1, 1.8f / 16.0f, cy, cx - rad, cx + rad, cz - rad, cz + rad, jacketRgb, 255, light, overlay);
            } else {
                // Horizontal exit: run along lane into the inner wall of the horizontal Transition Blackbox gland
                float tGland = s > 0 ? (13.3f / 16.0f) : (2.7f / 16.0f);
                drawAxialBox(pose, vc, ax, ca, tGland, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            }
            return;
        }

        int nbSlot = strand.neighborSlot(di);
        if (nbSlot >= 0 && nbSlot != slot) {
            // Paired with a different lane in the adjacent tray -> route to mid-boundary then jog halfway so both sides meet
            float nbCx = laneCoord(nbSlot);
            float nbCy = laneY(nbSlot);
            float nbCz = laneCoord(nbSlot);
            float midU = 0.5f * (cu + cU(nbCx, nbCy, nbCz, ax));
            float midV = 0.5f * (cv + cV(nbCx, nbCy, nbCz, ax));
            float tJog = s > 0 ? 0.86f : 0.14f;
            float tFace = s > 0 ? 1.0f : 0.0f;

            drawAxialBox(pose, vc, ax, ca, tJog, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
            drawAxialBox(pose, vc, ax, tJog - 0.02f, tJog + 0.02f,
                    Math.min(cu, midU) - rad, Math.max(cu, midU) + rad,
                    Math.min(cv, midV) - rad, Math.max(cv, midV) + rad,
                    jacketRgb, 255, light, overlay);
            drawAxialBox(pose, vc, ax, tJog, tFace, midU - rad, midU + rad, midV - rad, midV + rad, jacketRgb, 255, light, overlay);
            return;
        }

        // Standard same-lane arm to block boundary
        float tFace = s > 0 ? 1.0f : 0.0f;
        drawAxialBox(pose, vc, ax, ca, tFace, cu - rad, cu + rad, cv - rad, cv + rad, jacketRgb, 255, light, overlay);
    }
}
