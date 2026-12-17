package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import de.mts.syscore.platform.blockentity.BasicFluidTankBlockEntity;
import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import de.mts.syscore.platform.blockentity.CoalAlternatorBlockEntity;
import de.mts.syscore.platform.blockentity.CreativePowerSourceBlockEntity;
import de.mts.syscore.platform.blockentity.ExtendedWorkbenchBlockEntity;
import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity;
import de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import de.mts.syscore.platform.blockentity.WaterPumpBlockEntity;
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
                    ModBlocks.POWER_CABLE_230V.get(),
                    ModBlocks.COPPER_DATA_CABLE.get(),
                    ModBlocks.BASIC_FLUID_PIPE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableTrayBlockEntity>> CABLE_TRAY =
            BLOCK_ENTITIES.register("cable_tray", () -> new BlockEntityType<>(
                    (pos, state) -> new CableTrayBlockEntity(ModBlockEntities.CABLE_TRAY.get(), pos, state),
                    ModBlocks.CABLE_TRAY.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativePowerSourceBlockEntity>> CREATIVE_POWER_SOURCE =
            BLOCK_ENTITIES.register("creative_power_source", () -> new BlockEntityType<>(
                    (pos, state) -> new CreativePowerSourceBlockEntity(ModBlockEntities.CREATIVE_POWER_SOURCE.get(), pos, state),
                    ModBlocks.CREATIVE_POWER_SOURCE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoalAlternatorBlockEntity>> COAL_ALTERNATOR_230V =
            BLOCK_ENTITIES.register("coal_alternator_230v", () -> new BlockEntityType<>(
                    (pos, state) -> new CoalAlternatorBlockEntity(ModBlockEntities.COAL_ALTERNATOR_230V.get(), pos, state),
                    ModBlocks.COAL_ALTERNATOR_230V.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FeAcInverterBlockEntity>> FE_AC_INVERTER =
            BLOCK_ENTITIES.register("fe_ac_inverter", () -> new BlockEntityType<>(
                    (pos, state) -> new FeAcInverterBlockEntity(ModBlockEntities.FE_AC_INVERTER.get(), pos, state),
                    ModBlocks.FE_AC_INVERTER.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterPumpBlockEntity>> WATER_PUMP =
            BLOCK_ENTITIES.register("water_pump", () -> new BlockEntityType<>(
                    (pos, state) -> new WaterPumpBlockEntity(ModBlockEntities.WATER_PUMP.get(), pos, state),
                    ModBlocks.WATER_PUMP.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicNetworkSwitchBlockEntity>> BASIC_NETWORK_SWITCH =
            BLOCK_ENTITIES.register("basic_network_switch", () -> new BlockEntityType<>(
                    (pos, state) -> new BasicNetworkSwitchBlockEntity(ModBlockEntities.BASIC_NETWORK_SWITCH.get(), pos, state),
                    ModBlocks.BASIC_NETWORK_SWITCH.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicFluidTankBlockEntity>> BASIC_FLUID_TANK =
            BLOCK_ENTITIES.register("basic_fluid_tank", () -> new BlockEntityType<>(
                    (pos, state) -> new BasicFluidTankBlockEntity(ModBlockEntities.BASIC_FLUID_TANK.get(), pos, state),
                    ModBlocks.BASIC_FLUID_TANK.get()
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessMachineBlockEntity>> PROCESS_MACHINE =
            BLOCK_ENTITIES.register("process_machine", () -> new BlockEntityType<>(
                    (pos, state) -> new ProcessMachineBlockEntity(ModBlockEntities.PROCESS_MACHINE.get(), pos, state),
                    ModBlocks.ARC_SMELTER.get(),
                    ModBlocks.FLUID_CASTER.get(),
                    ModBlocks.ELECTROLYZER.get(),
                    ModBlocks.CHEMICAL_REACTOR.get(),
                    ModBlocks.CRYO_SEPARATOR.get(),
                    ModBlocks.NUCLEAR_CELL.get(),
                    ModBlocks.WOOD_EXTRACTOR.get()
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
