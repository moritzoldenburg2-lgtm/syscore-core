package de.mts.syscore;

import com.mojang.serialization.MapCodec;
import de.mts.syscore.platform.client.render.ArVisionClientRenderer;
import de.mts.syscore.platform.client.render.ExtendedWorkbenchBer;
import de.mts.syscore.platform.client.screen.AutocrafterScreen;
import de.mts.syscore.platform.client.screen.ExtendedWorkbenchScreen;
import de.mts.syscore.platform.client.screen.PeriodicTableScreen;
import de.mts.syscore.platform.client.screen.SysCoreManualScreen;
import de.mts.syscore.platform.client.screen.Tier1MachineScreen;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.item.SysCoreManualItem;
import de.mts.syscore.platform.registry.ModBlockEntities;
import de.mts.syscore.platform.registry.ModMenus;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Physical client-only initialization for SysCore Core (Industrial Slate screens, ExtendedWorkbench 3D BER,
 * GasCanister window tint source, NeoForge FluidModels, Industrial Slate tooltip renderer, manual hook, and AR Vision HUD).
 */
@Mod(value = SysCoreConstants.MOD_ID, dist = Dist.CLIENT)
public class SysCoreClient {

    public static final class GasCanisterTintSource implements ItemTintSource {
        public static final GasCanisterTintSource INSTANCE = new GasCanisterTintSource();
        public static final MapCodec<GasCanisterTintSource> MAP_CODEC = MapCodec.unit(INSTANCE);

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
            return GasCanisterItem.getWindowTintColor(stack);
        }

        @Override
        public MapCodec<? extends ItemTintSource> type() {
            return MAP_CODEC;
        }
    }

    public SysCoreClient(IEventBus modEventBus) {
        modEventBus.addListener(this::onRegisterMenuScreens);
        modEventBus.addListener(this::onRegisterItemTintSources);
        modEventBus.addListener(this::onRegisterBlockTintSources);
        modEventBus.addListener(this::onRegisterFluidModels);
        modEventBus.addListener(this::onRegisterClientExtensions);
        modEventBus.addListener(this::onRegisterRenderers);

        NeoForge.EVENT_BUS.addListener(de.mts.syscore.platform.client.render.ArGhostGeometryRenderer::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(this::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(this::onRenderGuiLayerPost);
        NeoForge.EVENT_BUS.addListener(this::onRenderTooltipPre);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) ->
                de.mts.syscore.registry.tool.ToolEvents.appendTooltip(event.getItemStack(), event.getToolTip()));

        SysCoreManualItem.setClientOpenHook(player -> {
            Minecraft mc = Minecraft.getInstance();
            String lang = mc.getLanguageManager().getSelected();
            mc.setScreen(new SysCoreManualScreen(lang));
        });

        de.mts.syscore.platform.client.screen.ProcessMachineScreen.setOpenRecipesHook(machineId -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new de.mts.syscore.platform.client.screen.SysCoreRecipeBrowserScreen(mc.screen, machineId));
        });
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TIER1_MACHINE.get(), Tier1MachineScreen::new);
        event.register(ModMenus.PROCESS_MACHINE.get(), de.mts.syscore.platform.client.screen.ProcessMachineScreen::new);
        event.register(ModMenus.EXTENDED_WORKBENCH.get(), ExtendedWorkbenchScreen::new);
        event.register(ModMenus.AUTOCRAFTER.get(), AutocrafterScreen::new);
        event.register(ModMenus.COAL_ALTERNATOR_230V.get(), de.mts.syscore.platform.client.screen.CoalAlternatorScreen::new);
        event.register(ModMenus.FE_AC_INVERTER.get(), de.mts.syscore.platform.client.screen.FeAcInverterScreen::new);
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.EXTENDED_WORKBENCH.get(), ExtendedWorkbenchBer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CABLE_CONDUIT.get(), de.mts.syscore.platform.client.render.ConduitBer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CABLE_TRAY.get(), de.mts.syscore.platform.client.render.CableTrayBer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BASIC_FLUID_TANK.get(), de.mts.syscore.platform.client.render.BasicFluidTankBer::new);
    }

    /** Rubber leaves are grayscale textures tinted by the biome foliage colour (like vanilla oak/jungle leaves). */
    private void onRegisterBlockTintSources(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(
                java.util.List.of(net.minecraft.client.color.block.BlockTintSources.foliage()),
                de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_LEAVES.get()
        );
    }

    private void onRegisterItemTintSources(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(
                Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "gas_canister_tint"),
                GasCanisterTintSource.MAP_CODEC
        );
    }

    private void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        Material waterStill = new Material(Identifier.withDefaultNamespace("block/water_still"));
        Material waterFlow = new Material(Identifier.withDefaultNamespace("block/water_flow"));
        Material moltenStill = new Material(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "block/molten_still"));
        Material moltenFlow = new Material(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "block/molten_flow"));

        for (ElementRegistry.FluidEntry entry : ElementRegistry.getAllFluidEntries().values()) {
            int argb = 0xFF000000 | entry.element().baseHex();
            boolean viscous = entry.form() == de.mts.syscore.registry.element.ElementForm.MOLTEN;
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    viscous ? moltenStill : waterStill,
                    viscous ? moltenFlow : waterFlow,
                    null,
                    FluidTintSources.constant(argb)
            );
            event.register(model, entry.source(), entry.flowing());
        }

        for (de.mts.syscore.registry.mineral.MineralRegistry.AuxFluidEntry aux :
                de.mts.syscore.registry.mineral.MineralRegistry.getAllAuxFluids().values()) {
            int argb = 0xFF000000 | aux.spec().baseHex();
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    waterStill,
                    waterFlow,
                    null,
                    FluidTintSources.constant(argb)
            );
            event.register(model, aux.source(), aux.flowing());
        }

        for (de.mts.syscore.registry.rubber.RubberRegistry.PolymerFluidEntry pf :
                de.mts.syscore.registry.rubber.RubberRegistry.getAllPolymerFluids().values()) {
            int argb = 0xFF000000 | pf.spec().baseHex();
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    moltenStill,
                    moltenFlow,
                    null,
                    FluidTintSources.constant(argb)
            );
            event.register(model, pf.source(), pf.flowing());
        }

        for (de.mts.syscore.registry.alloy.AlloyRegistry.AlloyFluidEntry af :
                de.mts.syscore.registry.alloy.AlloyRegistry.getAllAlloyFluids().values()) {
            int argb = 0xFF000000 | af.alloy().baseHex();
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    moltenStill,
                    moltenFlow,
                    null,
                    FluidTintSources.constant(argb)
            );
            event.register(model, af.source(), af.flowing());
        }
    }

    private void onRegisterClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        for (ElementRegistry.FluidEntry entry : ElementRegistry.getAllFluidEntries().values()) {
            event.registerFluidType(createTintedFluidExtension(entry.element().baseHex()), entry.fluidType());
        }
        for (de.mts.syscore.registry.mineral.MineralRegistry.AuxFluidEntry aux :
                de.mts.syscore.registry.mineral.MineralRegistry.getAllAuxFluids().values()) {
            event.registerFluidType(createTintedFluidExtension(aux.spec().baseHex()), aux.fluidType());
        }
        for (de.mts.syscore.registry.rubber.RubberRegistry.PolymerFluidEntry pf :
                de.mts.syscore.registry.rubber.RubberRegistry.getAllPolymerFluids().values()) {
            event.registerFluidType(createTintedFluidExtension(pf.spec().baseHex()), pf.fluidType());
        }
        for (de.mts.syscore.registry.alloy.AlloyRegistry.AlloyFluidEntry af :
                de.mts.syscore.registry.alloy.AlloyRegistry.getAllAlloyFluids().values()) {
            event.registerFluidType(createTintedFluidExtension(af.alloy().baseHex()), af.fluidType());
        }
    }

    private static net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions createTintedFluidExtension(int rgbHex) {
        final float r = ((rgbHex >> 16) & 0xFF) / 255.0f;
        final float g = ((rgbHex >> 8) & 0xFF) / 255.0f;
        final float b = (rgbHex & 0xFF) / 255.0f;
        return new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override
            public void modifyFogColor(
                    net.minecraft.client.Camera camera,
                    float partialTick,
                    ClientLevel level,
                    int renderDistance,
                    float darkenWorldAmount,
                    org.joml.Vector4f fluidFogColor
            ) {
                fluidFogColor.set(r, g, b, 1.0f);
            }
        };
    }

    private void onClientTickPost(ClientTickEvent.Post event) {
        ArVisionClientRenderer.onClientTick();
    }

    private void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            ArVisionClientRenderer.renderHudOverlay(event.getGuiGraphics());
        }
    }

    private void onRenderTooltipPre(RenderTooltipEvent.Pre event) {
        Screen current = Minecraft.getInstance().screen;
        boolean inSysCoreScreen = current instanceof Tier1MachineScreen
                || current instanceof de.mts.syscore.platform.client.screen.ProcessMachineScreen
                || current instanceof de.mts.syscore.platform.client.screen.SysCoreRecipeBrowserScreen
                || current instanceof ExtendedWorkbenchScreen
                || current instanceof AutocrafterScreen
                || current instanceof de.mts.syscore.platform.client.screen.CoalAlternatorScreen
                || current instanceof de.mts.syscore.platform.client.screen.FeAcInverterScreen
                || current instanceof SysCoreManualScreen
                || current instanceof PeriodicTableScreen;

        ItemStack stack = event.getItemStack();
        boolean isSysCoreItem = false;
        if (!stack.isEmpty()) {
            Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
            isSysCoreItem = SysCoreConstants.MOD_ID.equals(key.getNamespace());
        }

        if (!inSysCoreScreen && !isSysCoreItem) {
            return;
        }

        boolean technicalAccent = stack.isEmpty() || (isSysCoreItem && stack.getItem() instanceof BlockItem);
        SysCoreUiTheme.drawIndustrialTooltip(
                event.getGraphics(),
                event.getFont(),
                event.getComponents(),
                event.getX(),
                event.getY(),
                event.getTooltipPositioner(),
                technicalAccent
        );
        event.setCanceled(true);
    }
}
