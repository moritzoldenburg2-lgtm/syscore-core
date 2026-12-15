package de.mts.syscore.platform.network;

import de.mts.syscore.SysCoreConstants;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Clientbound diagnostic snapshot sent by the Network Tester for power or data inspection.
 */
public record NetworkDiagnosticPayload(
        BlockPos targetPos,
        String summaryKey,
        double metricA,
        double metricB,
        String lockoutName
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NetworkDiagnosticPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "network_diagnostic"));

    public static final StreamCodec<ByteBuf, NetworkDiagnosticPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, NetworkDiagnosticPayload::targetPos,
            ByteBufCodecs.STRING_UTF8, NetworkDiagnosticPayload::summaryKey,
            ByteBufCodecs.DOUBLE, NetworkDiagnosticPayload::metricA,
            ByteBufCodecs.DOUBLE, NetworkDiagnosticPayload::metricB,
            ByteBufCodecs.STRING_UTF8, NetworkDiagnosticPayload::lockoutName,
            NetworkDiagnosticPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
