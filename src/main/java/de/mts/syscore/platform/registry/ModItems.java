package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.item.NetworkTesterItem;
import de.mts.syscore.platform.item.PowerSpliceItem;
import de.mts.syscore.platform.item.SysCoreManualItem;
import de.mts.syscore.platform.item.WrenchItem;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all Core BlockItems (including {@code power_cable_230v} and {@code cable_tray}),
 * {@code power_splice_muffe}, utility tools (including {@code syscore:wrench}), reusable Gas Canister & Empty Ampoule
 * containers, and all data-driven items/buckets/block-items populated by {@link ElementRegistry}.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SysCoreConstants.MOD_ID);

    // BlockItems for Conduits, Cable Tray & Power/Fluid Infrastructure
    public static final DeferredItem<BlockItem> POWER_CABLE_230V = ITEMS.registerSimpleBlockItem(ModBlocks.POWER_CABLE_230V);
    public static final DeferredItem<BlockItem> COPPER_DATA_CABLE = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_DATA_CABLE);
    public static final DeferredItem<BlockItem> BASIC_FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.BASIC_FLUID_PIPE);
    public static final DeferredItem<BlockItem> CABLE_TRAY = ITEMS.registerSimpleBlockItem(ModBlocks.CABLE_TRAY);
    public static final DeferredItem<PowerSpliceItem> POWER_SPLICE_MUFFE = ITEMS.registerItem("power_splice_muffe", PowerSpliceItem::new);
    public static final DeferredItem<BlockItem> CREATIVE_POWER_SOURCE = ITEMS.registerSimpleBlockItem(ModBlocks.CREATIVE_POWER_SOURCE);
    public static final DeferredItem<BlockItem> COAL_ALTERNATOR_230V = ITEMS.registerSimpleBlockItem(ModBlocks.COAL_ALTERNATOR_230V);
    public static final DeferredItem<BlockItem> FE_AC_INVERTER = ITEMS.registerItem(
            "fe_ac_inverter",
            props -> new BlockItem(ModBlocks.FE_AC_INVERTER.get(), props.useBlockDescriptionPrefix()) {
                @Override
                public void appendHoverText(
                        net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.item.Item.TooltipContext context,
                        net.minecraft.world.item.component.TooltipDisplay display,
                        java.util.function.Consumer<net.minecraft.network.chat.Component> tooltip,
                        net.minecraft.world.item.TooltipFlag flag
                ) {
                    if (!de.mts.syscore.config.SysCoreCommonConfig.enableFeInverter()) {
                        tooltip.accept(net.minecraft.network.chat.Component.translatable("tooltip.syscore.fe_inverter.disabled")
                                .withColor(0xFFE54845));
                    }
                    super.appendHoverText(stack, context, display, tooltip, flag);
                }
            }
    );
    public static final DeferredItem<BlockItem> WATER_PUMP = ITEMS.registerSimpleBlockItem(ModBlocks.WATER_PUMP);
    public static final DeferredItem<BlockItem> BASIC_NETWORK_SWITCH = ITEMS.registerSimpleBlockItem(ModBlocks.BASIC_NETWORK_SWITCH);
    public static final DeferredItem<BlockItem> BASIC_FLUID_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.BASIC_FLUID_TANK);

    // BlockItems for 5 Mechanical Tier-1 Machines
    public static final DeferredItem<BlockItem> CRUSHER = ITEMS.registerSimpleBlockItem(ModBlocks.CRUSHER);
    public static final DeferredItem<BlockItem> PLATE_BENDER = ITEMS.registerSimpleBlockItem(ModBlocks.PLATE_BENDER);
    public static final DeferredItem<BlockItem> WIREMILL = ITEMS.registerSimpleBlockItem(ModBlocks.WIREMILL);
    public static final DeferredItem<BlockItem> ELECTRIC_FURNACE = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_FURNACE);
    public static final DeferredItem<BlockItem> ASSEMBLER = ITEMS.registerSimpleBlockItem(ModBlocks.ASSEMBLER);

    // BlockItems for 7 Chemical / Thermal / Cryo / Nuclear / Polymer Process Machines
    public static final DeferredItem<BlockItem> ARC_SMELTER = ITEMS.registerSimpleBlockItem(ModBlocks.ARC_SMELTER);
    public static final DeferredItem<BlockItem> FLUID_CASTER = ITEMS.registerSimpleBlockItem(ModBlocks.FLUID_CASTER);
    public static final DeferredItem<BlockItem> ELECTROLYZER = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTROLYZER);
    public static final DeferredItem<BlockItem> CHEMICAL_REACTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CHEMICAL_REACTOR);
    public static final DeferredItem<BlockItem> CRYO_SEPARATOR = ITEMS.registerSimpleBlockItem(ModBlocks.CRYO_SEPARATOR);
    public static final DeferredItem<BlockItem> NUCLEAR_CELL = ITEMS.registerSimpleBlockItem(ModBlocks.NUCLEAR_CELL);
    public static final DeferredItem<BlockItem> WOOD_EXTRACTOR = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_EXTRACTOR);

    // Crafting Workstations
    public static final DeferredItem<BlockItem> EXTENDED_WORKBENCH = ITEMS.registerSimpleBlockItem(ModBlocks.EXTENDED_WORKBENCH);
    public static final DeferredItem<BlockItem> AUTOCRAFTER = ITEMS.registerSimpleBlockItem(ModBlocks.AUTOCRAFTER);

    // Utility tools & reusable chemical containers
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.registerItem("wrench", WrenchItem::new);
    public static final DeferredItem<ArGogglesItem> AR_GOGGLES = ITEMS.registerItem("ar_goggles", ArGogglesItem::new);
    public static final DeferredItem<SysCoreManualItem> SYSCORE_MANUAL = ITEMS.registerItem("syscore_manual", SysCoreManualItem::new);
    public static final DeferredItem<NetworkTesterItem> NETWORK_TESTER = ITEMS.registerItem("network_tester", NetworkTesterItem::new);
    public static final DeferredItem<Item> EMPTY_AMPOULE = ITEMS.registerSimpleItem("empty_ampoule");
    public static final DeferredItem<GasCanisterItem> GAS_CANISTER = ITEMS.registerItem("gas_canister", GasCanisterItem::new);

    static {
        ElementRegistry.bootstrap();
        de.mts.syscore.registry.tool.ToolRegistry.bootstrap();
    }

    private ModItems() {
    }
}
