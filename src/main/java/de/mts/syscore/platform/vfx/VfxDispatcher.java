package de.mts.syscore.platform.vfx;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Zero-tick VFX dispatcher sending one-shot particle bursts to chunk-tracking clients.
 */
public final class VfxDispatcher {

    private VfxDispatcher() {
    }

    public static void dispatch(ServerLevel level, BlockPos pos, VfxEventType type, float intensity) {
        if (level == null || pos == null || type == null) {
            return;
        }
        VfxPayload payload = new VfxPayload(pos, type, Math.clamp(intensity, 0.1f, 5.0f));
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4), payload);
    }

    public static void handleClient(VfxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Level level = context.player().level();
            if (level == null) {
                return;
            }
            BlockPos pos = payload.pos();
            RandomSource rand = level.getRandom();
            int count = Math.max(3, Math.round(8 * payload.intensity()));

            ParticleOptions particle = switch (payload.eventType()) {
                case ELECTRICAL_ARC -> ParticleTypes.ELECTRIC_SPARK;
                case OVERLOAD_SMOKE -> ParticleTypes.LARGE_SMOKE;
                case AR_SCAN_HIGHLIGHT -> ParticleTypes.END_ROD;
            };

            for (int i = 0; i < count; i++) {
                double px = pos.getX() + 0.5 + (rand.nextDouble() - 0.5) * 0.8;
                double py = pos.getY() + 0.6 + rand.nextDouble() * 0.5;
                double pz = pos.getZ() + 0.5 + (rand.nextDouble() - 0.5) * 0.8;
                double vx = (rand.nextDouble() - 0.5) * 0.06;
                double vy = 0.03 + rand.nextDouble() * 0.05;
                double vz = (rand.nextDouble() - 0.5) * 0.06;
                level.addParticle(particle, px, py, pz, vx, vy, vz);
            }
        });
    }
}
