package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.qol.clipboard.ClipboardConfig;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.gui.GuiLayer;

/** Passive in-world top-left checklist HUD. */
public final class ClipboardHudOverlay implements GuiLayer {

    @Override
    public void render(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui || mc.player == null || !ClipboardConfig.hudEnabled()) {
            return;
        }
        ClipboardLocator.FoundClipboard found = ClipboardLocator.findActive(mc.player);
        if (found == null) {
            return;
        }
        ClipboardData data = found.data();
        if (data.pages().size() == 1 && data.page().entries().isEmpty()) {
            return;
        }
        ClipboardOverlayRenderer.Layout layout = ClipboardOverlayRenderer.layout(data, false, 0);
        ClipboardOverlayRenderer.render(gui, mc.font, layout, data, -1, -1);
    }
}
