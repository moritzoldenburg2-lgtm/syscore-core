package de.mts.syscore.platform.registry;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * NeoForge 26.1.2 Transfer API capability registrations for all SysCore Core BlockEntities.
 */
public final class ModCapabilities {

    private ModCapabilities() {
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be.getItemHandler()
        );
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                ModBlockEntities.EXTENDED_WORKBENCH.get(),
                (be, side) -> be.getItemHandler()
        );
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                ModBlockEntities.AUTOCRAFTER.get(),
                (be, side) -> be.getItemHandler()
        );
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.CABLE_CONDUIT.get(),
                (be, side) -> be.getFluidHandler()
        );
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                ModBlockEntities.FE_CONVERTER.get(),
                (be, side) -> be.getEnergyHandler()
        );
    }
}
