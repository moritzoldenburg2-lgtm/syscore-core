package de.mts.syscore.qol.clipboard;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Self-contained entry point of the Engineer's Clipboard QoL module.
 * The main mod class only calls {@link #register(IEventBus)}; all events live in this package's subscribers.
 */
public final class ClipboardModule {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SysCoreConstants.MOD_ID);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SysCoreConstants.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ClipboardData>> CLIPBOARD_DATA =
            DATA_COMPONENTS.registerComponentType(
                    "clipboard_data",
                    builder -> builder.persistent(ClipboardData.CODEC).networkSynchronized(ClipboardData.STREAM_CODEC)
            );

    public static final DeferredItem<EngineersClipboardItem> ENGINEERS_CLIPBOARD = ITEMS.registerItem(
            "engineers_clipboard",
            props -> new EngineersClipboardItem(props.stacksTo(1).component(CLIPBOARD_DATA.get(), ClipboardData.EMPTY))
    );

    private ClipboardModule() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        ModLoadingContext.get().getActiveContainer()
                .registerConfig(ModConfig.Type.CLIENT, ClipboardConfig.SPEC, "syscore-clipboard-client.toml");
    }
}
