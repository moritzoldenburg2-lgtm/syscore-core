package de.mts.syscore.platform.registry;

import de.mts.syscore.platform.multiblock.AutoBuildServerHandler;
import de.mts.syscore.platform.network.AutoBuildStepPayload;
import de.mts.syscore.platform.network.NetworkDiagnosticPayload;
import de.mts.syscore.platform.network.TransferWorkbenchRecipePayload;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxPayload;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Network payload registration for SysCore Core (NeoForge 26.1.2).
 */
public final class ModPayloads {

    private ModPayloads() {
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(
                VfxPayload.TYPE,
                VfxPayload.STREAM_CODEC,
                VfxDispatcher::handleClient
        );

        registrar.playToServer(
                AutoBuildStepPayload.TYPE,
                AutoBuildStepPayload.STREAM_CODEC,
                AutoBuildServerHandler::handleAutoBuildStep
        );

        registrar.playToServer(
                TransferWorkbenchRecipePayload.TYPE,
                TransferWorkbenchRecipePayload.STREAM_CODEC,
                TransferWorkbenchRecipePayload::handleServer
        );

        registrar.playToClient(
                NetworkDiagnosticPayload.TYPE,
                NetworkDiagnosticPayload.STREAM_CODEC,
                ModPayloads::handleNetworkDiagnosticClient
        );
    }

    private static void handleNetworkDiagnosticClient(NetworkDiagnosticPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null) {
                context.player().sendOverlayMessage(Component.translatable(
                        payload.summaryKey(),
                        String.format("%.1f", payload.metricA()),
                        String.format("%.1f", payload.metricB())
                ));
            }
        });
    }
}
