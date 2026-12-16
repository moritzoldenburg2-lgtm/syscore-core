package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.qol.clipboard.EngineersClipboardItem;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Client wiring for the clipboard module (screen hook + HUD layer). */
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID, value = Dist.CLIENT)
public final class ClipboardClientSetup {

    private ClipboardClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        EngineersClipboardItem.setClientOpenHook(slot -> Minecraft.getInstance().setScreen(new ClipboardScreen(slot)));
    }

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "clipboard_hud"),
                new ClipboardHudOverlay());
    }
}
