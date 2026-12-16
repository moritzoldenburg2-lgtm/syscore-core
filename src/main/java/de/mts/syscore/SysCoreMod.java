package de.mts.syscore;

import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.multiblock.MultiblockPattern;
import de.mts.syscore.core.multiblock.MultiblockRegistry;
import de.mts.syscore.core.multiblock.PatternRequirement;
import de.mts.syscore.datagen.SysCoreDataGenerators;
import de.mts.syscore.platform.manual.ManualReloadListener;
import de.mts.syscore.platform.registry.ModBlockEntities;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModCapabilities;
import de.mts.syscore.platform.registry.ModCreativeTabs;
import de.mts.syscore.platform.registry.ModDataComponents;
import de.mts.syscore.platform.registry.ModFluids;
import de.mts.syscore.platform.registry.ModItems;
import de.mts.syscore.platform.registry.ModMenus;
import de.mts.syscore.platform.registry.ModPayloads;
import de.mts.syscore.platform.registry.ModRecipes;
import de.mts.syscore.platform.registry.ModSounds;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Main NeoForge 26.1.2 mod entrypoint for SysCore Core v1.0.
 */
@Mod(SysCoreConstants.MOD_ID)
public class SysCoreMod {

    public SysCoreMod(IEventBus modEventBus) {
        ElementRegistry.bootstrap();

        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModRecipes.RECIPE_TYPES.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        de.mts.syscore.qol.clipboard.ClipboardModule.register(modEventBus);

        modEventBus.addListener(ModPayloads::onRegisterPayloads);
        modEventBus.addListener(ModCapabilities::onRegisterCapabilities);
        modEventBus.addListener(SysCoreDataGenerators::onGatherClientData);
        modEventBus.addListener(de.mts.syscore.registry.tool.ToolEvents::onCommonSetup);

        NeoForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(de.mts.syscore.registry.tool.ToolEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(this::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(this::onNeighborNotify);

        registerDefaultCoreMultiblocks();
    }

    private void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(
                Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "manual_loader"),
                new ManualReloadListener()
        );
    }

    private void onBlockPlaced(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel
                && event.getPlacedBlock().getBlock() instanceof de.mts.syscore.platform.block.AbstractSysCoreBlock) {
            de.mts.syscore.platform.network.WorldNetworkBridge.recomputeAround(serverLevel, event.getPos());
        }
    }

    private void onNeighborNotify(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel
                && event.getState().getBlock() instanceof de.mts.syscore.platform.block.AbstractSysCoreBlock) {
            de.mts.syscore.platform.network.WorldNetworkBridge.recomputeAround(serverLevel, event.getPos());
        }
    }

    private static void registerDefaultCoreMultiblocks() {
        MultiblockPattern referenceCabinet = new MultiblockPattern(
                "syscore:reference_cabinet_1x2",
                1, 2, 1,
                List.of(
                        new PatternRequirement(
                                new NodePos(0, 0, 0),
                                Set.of("syscore:solid_fuel_generator"),
                                "syscore:solid_fuel_generator",
                                true,
                                false,
                                Map.of()
                        ),
                        new PatternRequirement(
                                new NodePos(0, 1, 0),
                                Set.of("syscore:basic_network_switch"),
                                "syscore:basic_network_switch",
                                false,
                                false,
                                Map.of()
                        )
                )
        );
        MultiblockRegistry.getInstance().register(referenceCabinet);
    }
}
