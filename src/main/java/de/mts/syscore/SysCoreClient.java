package de.mts.syscore;

import com.mojang.serialization.MapCodec;
import de.mts.syscore.platform.client.render.ArVisionClientRenderer;
import de.mts.syscore.platform.client.screen.AutocrafterScreen;
import de.mts.syscore.platform.client.screen.ExtendedWorkbenchScreen;
import de.mts.syscore.platform.client.screen.SysCoreManualScreen;
import de.mts.syscore.platform.client.screen.Tier1MachineScreen;
import de.mts.syscore.platform.item.MaterialItem;
import de.mts.syscore.platform.item.SysCoreManualItem;
import de.mts.syscore.platform.registry.ModMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Physical client-only initialization for SysCore Core (screens, MaterialItem tint source, manual hook, AR Vision tick).
 */
@Mod(value = SysCoreConstants.MOD_ID, dist = Dist.CLIENT)
public class SysCoreClient {

    public static final class MaterialTintSource implements ItemTintSource {
        public static final MaterialTintSource INSTANCE = new MaterialTintSource();
        public static final MapCodec<MaterialTintSource> MAP_CODEC = MapCodec.unit(INSTANCE);

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
            if (stack.getItem() instanceof MaterialItem materialItem) {
                return materialItem.getTintColor();
            }
            return 0xFFFFFFFF;
        }

        @Override
        public MapCodec<? extends ItemTintSource> type() {
            return MAP_CODEC;
        }
    }

    public SysCoreClient(IEventBus modEventBus) {
        modEventBus.addListener(this::onRegisterMenuScreens);
        modEventBus.addListener(this::onRegisterItemTintSources);

        NeoForge.EVENT_BUS.addListener(this::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(this::onRenderGuiLayerPost);

        SysCoreManualItem.setClientOpenHook(player -> {
            Minecraft mc = Minecraft.getInstance();
            String lang = mc.getLanguageManager().getSelected();
            mc.setScreen(new SysCoreManualScreen(lang));
        });
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TIER1_MACHINE.get(), Tier1MachineScreen::new);
        event.register(ModMenus.EXTENDED_WORKBENCH.get(), ExtendedWorkbenchScreen::new);
        event.register(ModMenus.AUTOCRAFTER.get(), AutocrafterScreen::new);
    }

    private void onRegisterItemTintSources(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(
                Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "material_tint"),
                MaterialTintSource.MAP_CODEC
        );
    }

    private void onClientTickPost(ClientTickEvent.Post event) {
        ArVisionClientRenderer.onClientTick();
    }

    private void onRenderGuiLayerPost(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
        if (event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)) {
            ArVisionClientRenderer.renderHudOverlay(event.getGuiGraphics());
        }
    }
}

