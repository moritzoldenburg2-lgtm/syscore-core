package de.mts.syscore.platform.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Equippable AR Industrial Goggles enabling multiblock hologram overlays and server Auto-Build.
 */
public class ArGogglesItem extends Item {

    public ArGogglesItem(Properties properties) {
        super(properties
                .stacksTo(1)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).build()));
    }

    public static boolean isWearingArGoggles(Player player) {
        if (player == null) {
            return false;
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && head.getItem() instanceof ArGogglesItem;
    }
}
