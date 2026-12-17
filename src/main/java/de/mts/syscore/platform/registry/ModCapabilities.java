package de.mts.syscore.platform.registry;

import de.mts.syscore.api.platform.SysCoreCapabilities;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * NeoForge 26.1.2 Transfer API + Star-Topology {@link SysCoreCapabilities} registrations
 * for all SysCore Core BlockEntities (230V AC Power, 1 Gbps Data, Cable Tray, and Fluid/Gas).
 */
public final class ModCapabilities {

    private ModCapabilities() {
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        // =====================================================================
        // 1. Standard NeoForge Item / Fluid Transfer Capabilities
        // =====================================================================
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be.getItemHandler()
        );
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                ModBlockEntities.PROCESS_MACHINE.get(),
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
                Capabilities.Item.BLOCK,
                ModBlockEntities.COAL_ALTERNATOR_230V.get(),
                (be, side) -> be.getItemHandler()
        );

        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                ModBlockEntities.FE_AC_INVERTER.get(),
                (be, side) -> be.getEnergyHandler(side)
        );

        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.CABLE_CONDUIT.get(),
                (be, side) -> be.getFluidHandler(side)
        );
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.BASIC_FLUID_TANK.get(),
                (be, side) -> be.getFluidHandler()
        );
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.WATER_PUMP.get(),
                (be, side) -> be.getFluidHandler(side)
        );
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be.getFluidHandler(side)
        );
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.PROCESS_MACHINE.get(),
                (be, side) -> be.getFluidHandler(side)
        );

        // =====================================================================
        // 2. Official Star-Topology SysCore Capabilities (POWER, DATA, FLUID)
        // =====================================================================

        // POWER_NODE (230V / Single-Phase / 50Hz AC in Core)
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.CABLE_CONDUIT.get(),
                (be, side) -> be.getPowerNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.CABLE_TRAY.get(),
                (be, side) -> be.getPowerNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.CREATIVE_POWER_SOURCE.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.COAL_ALTERNATOR_230V.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.FE_AC_INVERTER.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.WATER_PUMP.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.PROCESS_MACHINE.get(),
                (be, side) -> be
        );
        event.registerBlockEntity(
                SysCoreCapabilities.POWER_NODE,
                ModBlockEntities.AUTOCRAFTER.get(),
                (be, side) -> be
        );

        // Stable add-on capabilities (POWER_ENDPOINT / POWER_SOURCE / TELEMETRY_PROVIDER)
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerSource(event,
                ModBlockEntities.COAL_ALTERNATOR_230V.get(), de.mts.syscore.api.power.SourcePriority.BASE_GENERATION);
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerSource(event,
                ModBlockEntities.CREATIVE_POWER_SOURCE.get(), de.mts.syscore.api.power.SourcePriority.BASE_GENERATION);
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerSource(event,
                ModBlockEntities.FE_AC_INVERTER.get(), de.mts.syscore.api.power.SourcePriority.FE_INFEED);
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerEndpoint(event, ModBlockEntities.WATER_PUMP.get());
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerEndpoint(event, ModBlockEntities.TIER1_MACHINE.get());
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerEndpoint(event, ModBlockEntities.PROCESS_MACHINE.get());
        de.mts.syscore.platform.power.PowerCapabilityAdapters.registerEndpoint(event, ModBlockEntities.AUTOCRAFTER.get());

        // DATA_NODE (1 Gbps P2P Copper, Cable Tray, 4-Port Switch, Machine Endpoints)
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.CABLE_CONDUIT.get(),
                (be, side) -> be.getDataNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.CABLE_TRAY.get(),
                (be, side) -> be.getDataNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.BASIC_NETWORK_SWITCH.get(),
                (be, side) -> be.getDataNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be.getDataNode()
        );
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.PROCESS_MACHINE.get(),
                (be, side) -> be.getDataNode()
        );
        event.registerBlockEntity(
                SysCoreCapabilities.DATA_NODE,
                ModBlockEntities.AUTOCRAFTER.get(),
                (be, side) -> be.getDataNode()
        );

        // FLUID_NODE (Fluid & Gas Topology Graph — strictly separate from Cable Tray!)
        event.registerBlockEntity(
                SysCoreCapabilities.FLUID_NODE,
                ModBlockEntities.CABLE_CONDUIT.get(),
                (be, side) -> be.getFluidNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.FLUID_NODE,
                ModBlockEntities.BASIC_FLUID_TANK.get(),
                (be, side) -> be.getFluidNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.FLUID_NODE,
                ModBlockEntities.WATER_PUMP.get(),
                (be, side) -> be.getFluidNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.FLUID_NODE,
                ModBlockEntities.TIER1_MACHINE.get(),
                (be, side) -> be.getFluidNode(side)
        );
        event.registerBlockEntity(
                SysCoreCapabilities.FLUID_NODE,
                ModBlockEntities.PROCESS_MACHINE.get(),
                (be, side) -> be.getFluidNode(side)
        );
    }
}
