package de.mts.syscore.platform.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.mts.syscore.platform.blockentity.BasicFluidTankBlockEntity;
import de.mts.syscore.platform.client.screen.ProcessMachineScreen;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import static de.mts.syscore.platform.client.render.SysCoreVoxelRenderHelper.VOXEL_SURFACE_TEXTURE;
import static de.mts.syscore.platform.client.render.SysCoreVoxelRenderHelper.emitQuad;

/**
 * 3D Sight-Glass Tank renderer modeled on {@code Syscore-unfinished-}'s {@code FluidTankBlockEntityRenderer}:
 * - Liquids, Cryo Liquids, Acids & Brines render with a live rising 3D fluid column and animated 4-corner meniscus ripples.
 * - Molten Metals & Lava glow at {@link LightTexture#FULL_BRIGHT} with heavy incandescent thermal convection.
 * - Pressurized Gases fill the internal glass chamber with swirling translucent vapor whose density scales with tank fill.
 */
public class BasicFluidTankBer extends AbstractSysCoreBer<BasicFluidTankBlockEntity, BasicFluidTankRenderState> {

    public BasicFluidTankBer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public BasicFluidTankRenderState createRenderState() {
        return new BasicFluidTankRenderState();
    }

    @Override
    public void extractRenderState(
            BasicFluidTankBlockEntity blockEntity,
            BasicFluidTankRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        super.extractRenderState(blockEntity, renderState, partialTick, cameraPosition, breakProgress);
        FluidResource res = blockEntity.getStoredFluid();
        int amt = blockEntity.getStoredAmountMb();
        renderState.capacityMb = BasicFluidTankBlockEntity.CAPACITY_MB;
        if (res.isEmpty() || amt <= 0) {
            renderState.amountMb = 0;
            return;
        }
        Fluid fluid = res.getFluid();
        renderState.amountMb = amt;
        renderState.fluidRgb = ProcessMachineScreen.resolveFluidDisplayColor(fluid) & 0xFFFFFF;
        renderState.isGas = ElementRegistry.findElementForGasFluid(fluid).isPresent();
        String path = BuiltInRegistries.FLUID.getKey(fluid).getPath();
        renderState.isMolten = fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA || path.startsWith("molten_");

        Level level = blockEntity.getLevel();
        long gt = level != null ? level.getGameTime() : 0L;
        renderState.animTime = (float) (gt & 0x3FFFFL) + partialTick;
    }

    @Override
    public void submit(
            BasicFluidTankRenderState renderState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (renderState.amountMb <= 0) {
            return;
        }
        float ratio = Math.clamp((float) renderState.amountMb / (float) Math.max(1, renderState.capacityMb), 0.03f, 1.0f);
        float time = renderState.animTime;

        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(VOXEL_SURFACE_TEXTURE),
                (pose, vc) -> {
                    Matrix4f m = pose.pose();
                    int baseR = (renderState.fluidRgb >> 16) & 0xFF;
                    int baseG = (renderState.fluidRgb >> 8) & 0xFF;
                    int baseB = renderState.fluidRgb & 0xFF;

                    float x0 = 2.18f / 16.0f;
                    float x1 = 13.82f / 16.0f;
                    float z0 = 2.18f / 16.0f;
                    float z1 = 13.82f / 16.0f;
                    float y0 = 2.08f / 16.0f;

                    float w00, w01, w11, w10;
                    int alpha;
                    int light;
                    float pulse = 1.0f;

                    if (renderState.isGas) {
                        // Pressurized gas fills chamber volume; opacity scales with pressure/fill ratio!
                        float yTop = 13.90f / 16.0f;
                        w00 = yTop;
                        w01 = yTop;
                        w11 = yTop;
                        w10 = yTop;
                        alpha = 48 + Math.round(145.0f * ratio);
                        light = renderState.lightCoords;
                        pulse = 0.94f + 0.06f * (float) Math.sin(time * 0.14f);
                    } else {
                        float baseTopY = y0 + (11.80f / 16.0f) * ratio;
                        float waveAmp = renderState.isMolten ? 0.0065f : 0.0085f;
                        float waveFreq = renderState.isMolten ? 0.09f : 0.16f;
                        float damp = ratio > 0.96f ? (1.0f - ratio) * 25.0f : 1.0f;

                        w00 = baseTopY + waveAmp * damp * (float) Math.sin(time * waveFreq);
                        w01 = baseTopY + waveAmp * damp * (float) Math.sin(time * waveFreq + 1.6f);
                        w11 = baseTopY + waveAmp * damp * (float) Math.sin(time * waveFreq + 3.1f);
                        w10 = baseTopY + waveAmp * damp * (float) Math.sin(time * waveFreq + 4.7f);

                        alpha = renderState.isMolten ? 248 : 228;
                        light = renderState.isMolten ? LightCoordsUtil.FULL_BRIGHT : renderState.lightCoords;
                        if (renderState.isMolten) {
                            pulse = 0.92f + 0.08f * (0.5f + 0.5f * (float) Math.sin(time * 0.11f));
                        }
                    }

                    int rTop = Math.clamp(Math.round(baseR * pulse * 1.06f), 0, 255);
                    int gTop = Math.clamp(Math.round(baseG * pulse * 1.06f), 0, 255);
                    int bTop = Math.clamp(Math.round(baseB * pulse * 1.06f), 0, 255);

                    int rNS = Math.clamp(Math.round(baseR * pulse * 0.90f), 0, 255);
                    int gNS = Math.clamp(Math.round(baseG * pulse * 0.90f), 0, 255);
                    int bNS = Math.clamp(Math.round(baseB * pulse * 0.92f), 0, 255);

                    int rEW = Math.clamp(Math.round(baseR * pulse * 0.80f), 0, 255);
                    int gEW = Math.clamp(Math.round(baseG * pulse * 0.80f), 0, 255);
                    int bEW = Math.clamp(Math.round(baseB * pulse * 0.82f), 0, 255);

                    int overlay = OverlayTexture.NO_OVERLAY;

                    // Animated 3D Meniscus Top
                    emitQuad(pose, m, vc, x0, w00, z0, x0, w01, z1, x1, w11, z1, x1, w10, z0,
                            0.1f, 0.1f, 0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.1f,
                            0, 1, 0, rTop, gTop, bTop, alpha, light, overlay);

                    // Bottom
                    emitQuad(pose, m, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
                            0.1f, 0.9f, 0.1f, 0.1f, 0.9f, 0.1f, 0.9f, 0.9f,
                            0, -1, 0, rEW, gEW, bEW, alpha, light, overlay);

                    // 4 Vertical Sight-Glass Fluid Walls matching exact corner wave heights w00..w10
                    emitQuad(pose, m, vc, x1, y0, z0, x0, y0, z0, x0, w00, z0, x1, w10, z0,
                            0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.1f, 0.1f, 0.1f,
                            0, 0, -1, rNS, gNS, bNS, alpha, light, overlay);
                    emitQuad(pose, m, vc, x0, y0, z1, x1, y0, z1, x1, w11, z1, x0, w01, z1,
                            0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.1f, 0.1f, 0.1f,
                            0, 0, 1, rNS, gNS, bNS, alpha, light, overlay);
                    emitQuad(pose, m, vc, x0, y0, z0, x0, y0, z1, x0, w01, z1, x0, w00, z0,
                            0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.1f, 0.1f, 0.1f,
                            -1, 0, 0, rEW, gEW, bEW, alpha, light, overlay);
                    emitQuad(pose, m, vc, x1, y0, z1, x1, y0, z0, x1, w10, z0, x1, w11, z1,
                            0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.1f, 0.1f, 0.1f,
                            1, 0, 0, rEW, gEW, bEW, alpha, light, overlay);
                }
        );
    }
}
