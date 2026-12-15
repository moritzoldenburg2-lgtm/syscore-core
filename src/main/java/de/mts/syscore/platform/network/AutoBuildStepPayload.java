package de.mts.syscore.platform.network;

import de.mts.syscore.SysCoreConstants;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Serverbound payload requesting one deterministic AR Auto-Build block placement step.
 */
public record AutoBuildStepPayload(BlockPos controllerPos, String patternId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AutoBuildStepPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "auto_build_step"));

    public static final StreamCodec<ByteBuf, AutoBuildStepPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AutoBuildStepPayload::controllerPos,
            ByteBufCodecs.STRING_UTF8, AutoBuildStepPayload::patternId,
            AutoBuildStepPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
