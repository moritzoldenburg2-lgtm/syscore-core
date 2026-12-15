package de.mts.syscore.platform.vfx;

import de.mts.syscore.SysCoreConstants;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Clientbound network payload triggering a one-shot industrial VFX burst at a BlockPos.
 */
public record VfxPayload(BlockPos pos, VfxEventType eventType, float intensity) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<VfxPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "vfx_event"));

    private static final StreamCodec<ByteBuf, VfxEventType> VFX_TYPE_CODEC =
            ByteBufCodecs.VAR_INT.map(
                    idx -> VfxEventType.values()[Math.clamp(idx, 0, VfxEventType.values().length - 1)],
                    Enum::ordinal
            );

    public static final StreamCodec<ByteBuf, VfxPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, VfxPayload::pos,
            VFX_TYPE_CODEC, VfxPayload::eventType,
            ByteBufCodecs.FLOAT, VfxPayload::intensity,
            VfxPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
