package de.mts.syscore.qol.clipboard;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.registry.ModCreativeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Common (both sides) event hooks of the clipboard module.
 */
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID)
public final class ClipboardCommonEvents {

    private ClipboardCommonEvents() {
    }

    /** Adds the clipboard to the SysCore Core creative tab without touching the tab registry. */
    @SubscribeEvent
    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == ModCreativeTabs.SYSCORE_CORE.get()) {
            event.accept(ClipboardModule.ENGINEERS_CLIPBOARD.get());
        }
    }
}
