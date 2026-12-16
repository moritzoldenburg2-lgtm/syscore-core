package de.mts.syscore.platform.item;

import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Equippable AR Industrial Goggles enabling multiblock hologram overlays and server Auto-Build.
 * Bound to the dedicated {@code syscore:ar_goggles} humanoid {@link EquipmentAsset} so it renders
 * sleekly across the player's eyes and head instead of floating above the head as a flat 2D item.
 */
public class ArGogglesItem extends Item {

    public static final ResourceKey<EquipmentAsset> EQUIPMENT_ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "ar_goggles")
    );

    public ArGogglesItem(Properties properties) {
        super(properties
                .stacksTo(1)
                .component(
                        DataComponents.EQUIPPABLE,
                        Equippable.builder(EquipmentSlot.HEAD)
                                .setAsset(EQUIPMENT_ASSET)
                                .build()
                ));
    }

    public static boolean isWearingArGoggles(Player player) {
        if (player == null) {
            return false;
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && head.getItem() instanceof ArGogglesItem;
    }
}
