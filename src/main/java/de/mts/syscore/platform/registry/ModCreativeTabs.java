package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * CreativeModeTab registration displaying all SysCore Core items with AR Goggles as icon.
 */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SYSCORE_CORE =
            CREATIVE_TABS.register("syscore_core", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.syscore.core"))
                    .icon(() -> new ItemStack(ModItems.AR_GOGGLES.get()))
                    .displayItems((params, output) -> ModItems.ITEMS.getEntries()
                            .forEach(entry -> output.accept(entry.get())))
                    .build());

    private ModCreativeTabs() {
    }
}
