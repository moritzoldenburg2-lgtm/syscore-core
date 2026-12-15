package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.item.MaterialItem;
import de.mts.syscore.platform.item.NetworkTesterItem;
import de.mts.syscore.platform.item.SysCoreManualItem;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * DeferredRegister for all 12 BlockItems, 3 core utility tools, and dynamically generated Tier-1 MaterialItems.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SysCoreConstants.MOD_ID);

    // BlockItems for all 12 core blocks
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

    // Utility tools
    public static final DeferredItem<ArGogglesItem> AR_GOGGLES = ITEMS.registerItem("ar_goggles", ArGogglesItem::new);
    public static final DeferredItem<SysCoreManualItem> SYSCORE_MANUAL = ITEMS.registerItem("syscore_manual", SysCoreManualItem::new);
    public static final DeferredItem<NetworkTesterItem> NETWORK_TESTER = ITEMS.registerItem("network_tester", NetworkTesterItem::new);

    // Dynamically generated MaterialItems for active Tier-1 materials
    private static final Map<String, DeferredItem<MaterialItem>> MATERIAL_ITEMS = new LinkedHashMap<>();

    static {
        for (MaterialDefinition mat : MaterialRegistry.getInstance().getActiveMaterials()) {
            for (MaterialForm form : mat.forms()) {
                if (form == MaterialForm.FLUID || form == MaterialForm.GAS) {
                    continue;
                }
                String itemId = mat.id() + "_" + form.name().toLowerCase(Locale.ROOT);
                DeferredItem<MaterialItem> registered = ITEMS.registerItem(
                        itemId,
                        props -> new MaterialItem(props, mat, form)
                );
                MATERIAL_ITEMS.put(itemId, registered);
            }
        }
    }

    private ModItems() {
    }

    public static Map<String, DeferredItem<MaterialItem>> getMaterialItems() {
        return Collections.unmodifiableMap(MATERIAL_ITEMS);
    }
}
