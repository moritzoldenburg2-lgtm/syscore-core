package de.mts.syscore;

import de.mts.syscore.api.NodePos;
import de.mts.syscore.api.multiblock.MultiblockPattern;
import de.mts.syscore.api.multiblock.PatternRequirement;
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
import de.mts.syscore.config.SysCoreCommonConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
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

    public SysCoreMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, SysCoreCommonConfig.SPEC, "syscore-common.toml");
        de.mts.syscore.platform.registry.ModConditions.CONDITION_CODECS.register(modEventBus);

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
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            de.mts.syscore.api.conduit.CableTrayRegistry.registerPowerCable(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "power_cable_230v"),
                    new de.mts.syscore.api.conduit.PowerCableSpec(
                            de.mts.syscore.api.power.VoltageTier.AC_230V, 3_680L, 0.002, 0xC87A42, false));
            de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry registry =
                    de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry.instance();
            modEventBus.post(new de.mts.syscore.api.platform.RegisterMultiblockBlueprintsEvent(registry));
            registry.freeze();
        }));

        NeoForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(de.mts.syscore.registry.tool.ToolEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(this::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(this::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(de.mts.syscore.platform.command.SysCoreCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(de.mts.syscore.hazard.HazardHandler::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(de.mts.syscore.hazard.HazardHandler::onEntityTick);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
    }

    private static final String MANUAL_GIVEN_TAG = "syscore_given_manual_v1";

    private void onPlayerLoggedIn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !SysCoreCommonConfig.giveManualOnFirstJoin()
                || player.entityTags().contains(MANUAL_GIVEN_TAG)) {
            return;
        }
        player.addTag(MANUAL_GIVEN_TAG);
        net.minecraft.world.item.ItemStack manual = new net.minecraft.world.item.ItemStack(ModItems.SYSCORE_MANUAL.get());
        if (!player.getInventory().add(manual)) {
            player.drop(manual, false);
        }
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
}
