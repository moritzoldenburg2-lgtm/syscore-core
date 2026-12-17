package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.platform.block.AutocrafterBlock;
import de.mts.syscore.platform.block.BasicFluidTankBlock;
import de.mts.syscore.platform.block.BasicNetworkSwitchBlock;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.platform.block.CoalAlternatorBlock;
import de.mts.syscore.platform.block.CreativePowerSourceBlock;
import de.mts.syscore.platform.block.ExtendedWorkbenchBlock;
import de.mts.syscore.platform.block.FeAcInverterBlock;
import de.mts.syscore.platform.block.ProcessMachineBlock;
import de.mts.syscore.platform.block.Tier1MachineBlock;
import de.mts.syscore.platform.block.WaterPumpBlock;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all SysCore Core machine/conduit/utility blocks plus all data-driven
 * Native Elemental Ore blocks, Compound Ore blocks, Storage/Raw blocks, and LiquidBlocks from {@link ElementRegistry}.
 */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SysCoreConstants.MOD_ID);

    // 3D 6-Way Conduits & Pure Electrical/IT Cable Tray (230V AC Power, 1 Gbps Data, Fluid/Gas Pipe, Kabelkanal)
    public static final DeferredBlock<CableConduitBlock> POWER_CABLE_230V = BLOCKS.registerBlock(
            "power_cable_230v",
            props -> new CableConduitBlock(props, MediumType.POWER, ModBlockEntities.CABLE_CONDUIT),
            ModBlocks::conduitProperties
    );

    public static final DeferredBlock<CableConduitBlock> COPPER_DATA_CABLE = BLOCKS.registerBlock(
            "copper_data_cable",
            props -> new CableConduitBlock(props, MediumType.DATA, ModBlockEntities.CABLE_CONDUIT),
            ModBlocks::conduitProperties
    );

    public static final DeferredBlock<CableConduitBlock> BASIC_FLUID_PIPE = BLOCKS.registerBlock(
            "basic_fluid_pipe",
            props -> new CableConduitBlock(props, MediumType.FLUID, ModBlockEntities.CABLE_CONDUIT),
            ModBlocks::conduitProperties
    );

    public static final DeferredBlock<CableTrayBlock> CABLE_TRAY = BLOCKS.registerBlock(
            "cable_tray",
            props -> new CableTrayBlock(props, ModBlockEntities.CABLE_TRAY),
            ModBlocks::conduitProperties
    );

    // 230V AC Power, FE Inverter, 4-Port Data Switch, Water Pump & Sight-Glass Fluid/Gas Storage Infrastructure
    public static final DeferredBlock<CreativePowerSourceBlock> CREATIVE_POWER_SOURCE = BLOCKS.registerBlock(
            "creative_power_source",
            props -> new CreativePowerSourceBlock(props, ModBlockEntities.CREATIVE_POWER_SOURCE),
            props -> props.strength(-1.0f, 3600000.0f).sound(SoundType.METAL).noLootTable()
    );

    public static final DeferredBlock<CoalAlternatorBlock> COAL_ALTERNATOR_230V = BLOCKS.registerBlock(
            "coal_alternator_230v",
            props -> new CoalAlternatorBlock(props, ModBlockEntities.COAL_ALTERNATOR_230V, ModMenus.COAL_ALTERNATOR_230V),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<FeAcInverterBlock> FE_AC_INVERTER = BLOCKS.registerBlock(
            "fe_ac_inverter",
            props -> new FeAcInverterBlock(props, ModBlockEntities.FE_AC_INVERTER, ModMenus.FE_AC_INVERTER),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<WaterPumpBlock> WATER_PUMP = BLOCKS.registerBlock(
            "water_pump",
            props -> new WaterPumpBlock(props, ModBlockEntities.WATER_PUMP),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<BasicNetworkSwitchBlock> BASIC_NETWORK_SWITCH = BLOCKS.registerBlock(
            "basic_network_switch",
            props -> new BasicNetworkSwitchBlock(props, ModBlockEntities.BASIC_NETWORK_SWITCH),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<BasicFluidTankBlock> BASIC_FLUID_TANK = BLOCKS.registerBlock(
            "basic_fluid_tank",
            props -> new BasicFluidTankBlock(props, ModBlockEntities.BASIC_FLUID_TANK),
            props -> machineProperties(props).noOcclusion()
    );

    // 5 Mechanical Tier-1 Single-Block Machines (230V / 50Hz AC)
    public static final DeferredBlock<Tier1MachineBlock> CRUSHER = registerTier1Machine("crusher", Tier1MachineType.CRUSHER);
    public static final DeferredBlock<Tier1MachineBlock> PLATE_BENDER = registerTier1Machine("plate_bender", Tier1MachineType.PLATE_BENDER);
    public static final DeferredBlock<Tier1MachineBlock> WIREMILL = registerTier1Machine("wiremill", Tier1MachineType.WIREMILL);
    public static final DeferredBlock<Tier1MachineBlock> ELECTRIC_FURNACE = registerTier1Machine("electric_furnace", Tier1MachineType.ELECTRIC_FURNACE);
    public static final DeferredBlock<Tier1MachineBlock> ASSEMBLER = registerTier1Machine("assembler", Tier1MachineType.ASSEMBLER);

    // 7 Chemical, Thermal, Cryogenic, Nuclear & Polymer Process Machines (230V / 50Hz AC)
    public static final DeferredBlock<ProcessMachineBlock> ARC_SMELTER = registerProcessMachine("arc_smelter", ProcessMachineType.ARC_SMELTER);
    public static final DeferredBlock<ProcessMachineBlock> FLUID_CASTER = registerProcessMachine("fluid_caster", ProcessMachineType.FLUID_CASTER);
    public static final DeferredBlock<ProcessMachineBlock> ELECTROLYZER = registerProcessMachine("electrolyzer", ProcessMachineType.ELECTROLYZER);
    public static final DeferredBlock<ProcessMachineBlock> CHEMICAL_REACTOR = registerProcessMachine("chemical_reactor", ProcessMachineType.CHEMICAL_REACTOR);
    public static final DeferredBlock<ProcessMachineBlock> CRYO_SEPARATOR = registerProcessMachine("cryo_separator", ProcessMachineType.CRYO_SEPARATOR);
    public static final DeferredBlock<ProcessMachineBlock> NUCLEAR_CELL = registerProcessMachine("nuclear_cell", ProcessMachineType.NUCLEAR_CELL);
    public static final DeferredBlock<ProcessMachineBlock> WOOD_EXTRACTOR = registerProcessMachine("wood_extractor", ProcessMachineType.WOOD_EXTRACTOR);

    // Crafting Workstations
    public static final DeferredBlock<ExtendedWorkbenchBlock> EXTENDED_WORKBENCH = BLOCKS.registerBlock(
            "extended_workbench",
            props -> new ExtendedWorkbenchBlock(props, ModBlockEntities.EXTENDED_WORKBENCH, ModMenus.EXTENDED_WORKBENCH),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<AutocrafterBlock> AUTOCRAFTER = BLOCKS.registerBlock(
            "autocrafter",
            props -> new AutocrafterBlock(props, ModBlockEntities.AUTOCRAFTER, ModMenus.AUTOCRAFTER),
            ModBlocks::machineProperties
    );

    static {
        ElementRegistry.bootstrap();
    }

    private ModBlocks() {
    }

    private static DeferredBlock<Tier1MachineBlock> registerTier1Machine(String id, Tier1MachineType type) {
        return BLOCKS.registerBlock(
                id,
                props -> new Tier1MachineBlock(props, type, ModBlockEntities.TIER1_MACHINE, ModMenus.TIER1_MACHINE),
                ModBlocks::machineProperties
        );
    }

    private static DeferredBlock<ProcessMachineBlock> registerProcessMachine(String id, ProcessMachineType type) {
        return BLOCKS.registerBlock(
                id,
                props -> new ProcessMachineBlock(props, type, ModBlockEntities.PROCESS_MACHINE, ModMenus.PROCESS_MACHINE),
                ModBlocks::machineProperties
        );
    }

    private static BlockBehaviour.Properties machineProperties(BlockBehaviour.Properties props) {
        return props.strength(3.5f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties conduitProperties(BlockBehaviour.Properties props) {
        return props.strength(1.5f, 3.0f).sound(SoundType.METAL).noOcclusion();
    }
}
