package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import de.mts.syscore.platform.blockentity.FeConverterBlockEntity;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all SysCore Core BlockEntityTypes.
 */
public final class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableConduitBlockEntity>> CABLE_CONDUIT =
            BLOCK_ENTITIES.register("cable_conduit", () -> new BlockEntityType<>(
                    (pos, state) -> new CableConduitBlockEntity(ModBlockEntities.CABLE_CONDUIT.get(), pos, state),
                    ModBlocks.UNIVERSAL_CABLE_400V.get(),
                    ModBlocks.COPPER_DATA_CABLE.get(),
                    ModBlocks.BASIC_FLUID_PIPE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicNetworkSwitchBlockEntity>> BASIC_NETWORK_SWITCH =
            BLOCK_ENTITIES.register("basic_network_switch", () -> new BlockEntityType<>(
                    (pos, state) -> new BasicNetworkSwitchBlockEntity(ModBlockEntities.BASIC_NETWORK_SWITCH.get(), pos, state),
                    ModBlocks.BASIC_NETWORK_SWITCH.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FeConverterBlockEntity>> FE_CONVERTER =
            BLOCK_ENTITIES.register("fe_converter", () -> new BlockEntityType<>(
                    (pos, state) -> new FeConverterBlockEntity(ModBlockEntities.FE_CONVERTER.get(), pos, state),
                    ModBlocks.FE_CONVERTER.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Tier1MachineBlockEntity>> TIER1_MACHINE =
            BLOCK_ENTITIES.register("tier1_machine", () -> new BlockEntityType<>(
                    (pos, state) -> new Tier1MachineBlockEntity(ModBlockEntities.TIER1_MACHINE.get(), pos, state),
                    ModBlocks.CRUSHER.get(),
                    ModBlocks.PLATE_BENDER.get(),
                    ModBlocks.WIREMILL.get(),
                    ModBlocks.ELECTRIC_FURNACE.get(),
                    ModBlocks.ASSEMBLER.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExtendedWorkbenchBlockEntity>> EXTENDED_WORKBENCH =
            BLOCK_ENTITIES.register("extended_workbench", () -> new BlockEntityType<>(
                    (pos, state) -> new ExtendedWorkbenchBlockEntity(ModBlockEntities.EXTENDED_WORKBENCH.get(), pos, state),
                    ModBlocks.EXTENDED_WORKBENCH.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutocrafterBlockEntity>> AUTOCRAFTER =
            BLOCK_ENTITIES.register("autocrafter", () -> new BlockEntityType<>(
                    (pos, state) -> new AutocrafterBlockEntity(ModBlockEntities.AUTOCRAFTER.get(), pos, state),
                    ModBlocks.AUTOCRAFTER.get()
            ));

    private ModBlockEntities() {
    }
}
