package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.platform.block.AutocrafterBlock;
import de.mts.syscore.platform.block.BasicNetworkSwitchBlock;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.ExtendedWorkbenchBlock;
import de.mts.syscore.platform.block.FeConverterBlock;
import de.mts.syscore.platform.block.Tier1MachineBlock;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all 12 SysCore Core machine/conduit blocks plus all data-driven
 * Native Elemental Ore blocks, Storage/Raw blocks, and LiquidBlocks from {@link ElementRegistry}.
 */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SysCoreConstants.MOD_ID);

    public static final DeferredBlock<CableConduitBlock> UNIVERSAL_CABLE_400V = BLOCKS.registerBlock(
            "universal_cable_400v",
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

    public static final DeferredBlock<BasicNetworkSwitchBlock> BASIC_NETWORK_SWITCH = BLOCKS.registerBlock(
            "basic_network_switch",
            props -> new BasicNetworkSwitchBlock(props, ModBlockEntities.BASIC_NETWORK_SWITCH),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<FeConverterBlock> FE_CONVERTER = BLOCKS.registerBlock(
            "fe_converter",
            props -> new FeConverterBlock(props, ModBlockEntities.FE_CONVERTER),
            ModBlocks::machineProperties
    );

    public static final DeferredBlock<Tier1MachineBlock> CRUSHER = registerTier1Machine("crusher", Tier1MachineType.CRUSHER);
    public static final DeferredBlock<Tier1MachineBlock> PLATE_BENDER = registerTier1Machine("plate_bender", Tier1MachineType.PLATE_BENDER);
    public static final DeferredBlock<Tier1MachineBlock> WIREMILL = registerTier1Machine("wiremill", Tier1MachineType.WIREMILL);
    public static final DeferredBlock<Tier1MachineBlock> ELECTRIC_FURNACE = registerTier1Machine("electric_furnace", Tier1MachineType.ELECTRIC_FURNACE);
    public static final DeferredBlock<Tier1MachineBlock> ASSEMBLER = registerTier1Machine("assembler", Tier1MachineType.ASSEMBLER);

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

    private static BlockBehaviour.Properties machineProperties(BlockBehaviour.Properties props) {
        return props.strength(3.5f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties conduitProperties(BlockBehaviour.Properties props) {
        return props.strength(1.5f, 3.0f).sound(SoundType.METAL);
    }
}
