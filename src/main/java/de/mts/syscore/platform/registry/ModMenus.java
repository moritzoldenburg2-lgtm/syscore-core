package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.menu.AutocrafterMenu;
import de.mts.syscore.platform.menu.CoalAlternatorMenu;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import de.mts.syscore.platform.menu.FeAcInverterMenu;
import de.mts.syscore.platform.menu.ProcessMachineMenu;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all SysCore Core MenuTypes.
 */
public final class ModMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<Tier1MachineMenu>> TIER1_MACHINE =
            MENUS.register("tier1_machine", () -> IMenuTypeExtension.create(
                    (containerId, inv, extraData) -> Tier1MachineMenu.createClientMenu(
                            ModMenus.TIER1_MACHINE.get(),
                            containerId,
                            inv,
                            extraData
                    )
            ));

    public static final DeferredHolder<MenuType<?>, MenuType<ProcessMachineMenu>> PROCESS_MACHINE =
            MENUS.register("process_machine", () -> IMenuTypeExtension.create(
                    (containerId, inv, extraData) -> ProcessMachineMenu.createClientMenu(
                            ModMenus.PROCESS_MACHINE.get(),
                            containerId,
                            inv,
                            extraData
                    )
            ));

    public static final DeferredHolder<MenuType<?>, MenuType<ExtendedWorkbenchMenu>> EXTENDED_WORKBENCH =
            MENUS.register("extended_workbench", () -> IMenuTypeExtension.create(
                    (containerId, inv, extraData) -> ExtendedWorkbenchMenu.createClientMenu(
                            ModMenus.EXTENDED_WORKBENCH.get(),
                            containerId,
                            inv,
                            extraData
                    )
            ));

    public static final DeferredHolder<MenuType<?>, MenuType<AutocrafterMenu>> AUTOCRAFTER =
            MENUS.register("autocrafter", () -> new MenuType<>(
                    (containerId, inv) -> new AutocrafterMenu(ModMenus.AUTOCRAFTER.get(), containerId, inv),
                    FeatureFlags.DEFAULT_FLAGS
            ));

    public static final DeferredHolder<MenuType<?>, MenuType<CoalAlternatorMenu>> COAL_ALTERNATOR_230V =
            MENUS.register("coal_alternator_230v", () -> IMenuTypeExtension.create(
                    (containerId, inv, extraData) -> CoalAlternatorMenu.createClientMenu(
                            ModMenus.COAL_ALTERNATOR_230V.get(),
                            containerId,
                            inv,
                            extraData
                    )
            ));

    public static final DeferredHolder<MenuType<?>, MenuType<FeAcInverterMenu>> FE_AC_INVERTER =
            MENUS.register("fe_ac_inverter", () -> IMenuTypeExtension.create(
                    (containerId, inv, extraData) -> FeAcInverterMenu.createClientMenu(
                            ModMenus.FE_AC_INVERTER.get(),
                            containerId,
                            inv,
                            extraData
                    )
            ));

    private ModMenus() {
    }
}
