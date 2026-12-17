package de.mts.syscore.compat.curios;

import de.mts.syscore.platform.item.ArGogglesItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Soft-dependency aware lookup for worn AR goggles. Checks the vanilla head slot first and only touches
 * the Curios API (via the isolated {@link CuriosCompatHelper}) when Curios is actually loaded.
 */
public final class ArGogglesLocator {

    private ArGogglesLocator() {
    }

    public static boolean isWearingGoggles(Player player) {
        if (player == null) {
            return false;
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.isEmpty() && head.getItem() instanceof ArGogglesItem) {
            return true;
        }
        return ModList.get().isLoaded("curios") && CuriosCompatHelper.hasGogglesCurio(player);
    }
}
