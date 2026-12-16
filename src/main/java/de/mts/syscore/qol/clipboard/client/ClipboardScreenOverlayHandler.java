package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.qol.clipboard.ClipboardConfig;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import de.mts.syscore.qol.clipboard.data.ClipboardEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Clickable checklist overlay shown in the top-left corner of every container screen. */
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID, value = Dist.CLIENT)
public final class ClipboardScreenOverlayHandler {

    private static int scrollOffset;

    private ClipboardScreenOverlayHandler() {
    }

    private static boolean applies(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> && !(screen instanceof ClipboardScreen)
                && ClipboardConfig.menuOverlayEnabled() && Minecraft.getInstance().player != null;
    }

    private static ClipboardLocator.FoundClipboard found() {
        return ClipboardLocator.findActive(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!applies(event.getScreen())) {
            return;
        }
        ClipboardLocator.FoundClipboard f = found();
        if (f == null) {
            return;
        }
        ClipboardOverlayRenderer.Layout l = ClipboardOverlayRenderer.layout(f.data(), true, scrollOffset);
        ClipboardOverlayRenderer.render(event.getGuiGraphics(), Minecraft.getInstance().font, l, f.data(),
                event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!applies(event.getScreen())) {
            return;
        }
        ClipboardLocator.FoundClipboard f = found();
        if (f == null) {
            return;
        }
        ClipboardData data = f.data();
        ClipboardOverlayRenderer.Layout l = ClipboardOverlayRenderer.layout(data, true, scrollOffset);
        double mx = event.getMouseX(), my = event.getMouseY();
        if (!l.contains(mx, my)) {
            return;
        }
        event.setCanceled(true);
        if (event.getButton() != 0) {
            return;
        }
        int slot = f.slotIndex();
        if (ClipboardOverlayRenderer.Layout.hit(l.collapseBtn(), mx, my)) {
            ClipboardClientActions.apply(slot, data.withCollapsed(!data.overlayCollapsed()));
        } else if (ClipboardOverlayRenderer.Layout.hit(l.openBtn(), mx, my)) {
            ClipboardClientActions.playClick();
            Minecraft.getInstance().setScreen(new ClipboardScreen(slot));
            return;
        } else if (ClipboardOverlayRenderer.Layout.hit(l.prevBtn(), mx, my)) {
            scrollOffset = 0;
            ClipboardClientActions.apply(slot, data.withActivePage(data.safeActivePage() - 1));
        } else if (ClipboardOverlayRenderer.Layout.hit(l.nextBtn(), mx, my)) {
            scrollOffset = 0;
            ClipboardClientActions.apply(slot, data.withActivePage(data.safeActivePage() + 1));
        } else {
            int idx = l.entryAt(mx, my);
            if (idx < 0) {
                return;
            }
            ClipboardEntry e = data.page().entries().get(idx);
            ClipboardClientActions.apply(slot, data.withPage(data.page().withEntry(idx, e.withChecked(!e.checked()))));
        }
        ClipboardClientActions.playClick();
    }

    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (!applies(event.getScreen())) {
            return;
        }
        ClipboardLocator.FoundClipboard f = found();
        if (f == null) {
            return;
        }
        ClipboardOverlayRenderer.Layout l = ClipboardOverlayRenderer.layout(f.data(), true, scrollOffset);
        if (!l.contains(event.getMouseX(), event.getMouseY())) {
            return;
        }
        event.setCanceled(true);
        int max = Math.max(0, ClipboardOverlayRenderer.orderedIndices(f.data()).size() - ClipboardConfig.maxEntries());
        scrollOffset = Math.max(0, Math.min(max, scrollOffset - (int) Math.signum(event.getScrollDeltaY())));
    }
}
