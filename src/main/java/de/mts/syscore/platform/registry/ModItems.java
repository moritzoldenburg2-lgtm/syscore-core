package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.item.NetworkTesterItem;
import de.mts.syscore.platform.item.SysCoreManualItem;
import de.mts.syscore.registry.element.ElementRegistry;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DeferredRegister for all 12 core BlockItems, utility tools, reusable Gas Canister & Empty Ampoule containers,
 * and all data-driven items/buckets/block-items populated by {@link ElementRegistry}.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SysCoreConstants.MOD_ID);

    // BlockItems for all 12 core machine & conduit blocks
    public static final DeferredItem<BlockItem> UNIVERSAL_CABLE_400V = ITEMS.registerSimpleBlockItem(ModBlocks.UNIVERSAL_CABLE_400V);
    public static final DeferredItem<BlockItem> COPPER_DATA_CABLE = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_DATA_CABLE);
    public static final DeferredItem<BlockItem> BASIC_FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.BASIC_FLUID_PIPE);
    public static final DeferredItem<BlockItem> BASIC_NETWORK_SWITCH = ITEMS.registerSimpleBlockItem(ModBlocks.BASIC_NETWORK_SWITCH);
    public static final DeferredItem<BlockItem> FE_CONVERTER = ITEMS.registerSimpleBlockItem(ModBlocks.FE_CONVERTER);
    public static final DeferredItem<BlockItem> CRUSHER = ITEMS.registerSimpleBlockItem(ModBlocks.CRUSHER);
    public static final DeferredItem<BlockItem> PLATE_BENDER = ITEMS.registerSimpleBlockItem(ModBlocks.PLATE_BENDER);
    public static final DeferredItem<BlockItem> WIREMILL = ITEMS.registerSimpleBlockItem(ModBlocks.WIREMILL);
    public static final DeferredItem<BlockItem> ELECTRIC_FURNACE = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_FURNACE);
    public static final DeferredItem<BlockItem> ASSEMBLER = ITEMS.registerSimpleBlockItem(ModBlocks.ASSEMBLER);
    public static final DeferredItem<BlockItem> EXTENDED_WORKBENCH = ITEMS.registerSimpleBlockItem(ModBlocks.EXTENDED_WORKBENCH);
    public static final DeferredItem<BlockItem> AUTOCRAFTER = ITEMS.registerSimpleBlockItem(ModBlocks.AUTOCRAFTER);

    // Utility tools & reusable chemical containers
    public static final DeferredItem<ArGogglesItem> AR_GOGGLES = ITEMS.registerItem("ar_goggles", ArGogglesItem::new);
    public static final DeferredItem<SysCoreManualItem> SYSCORE_MANUAL = ITEMS.registerItem("syscore_manual", SysCoreManualItem::new);
    public static final DeferredItem<NetworkTesterItem> NETWORK_TESTER = ITEMS.registerItem("network_tester", NetworkTesterItem::new);
    public static final DeferredItem<Item> EMPTY_AMPOULE = ITEMS.registerSimpleItem("empty_ampoule");
    public static final DeferredItem<GasCanisterItem> GAS_CANISTER = ITEMS.registerItem("gas_canister", GasCanisterItem::new);

    static {
        ElementRegistry.bootstrap();
    }

    private ModItems() {
    }
}
