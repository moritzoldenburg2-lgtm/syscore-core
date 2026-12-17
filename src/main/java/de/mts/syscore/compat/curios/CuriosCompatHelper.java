package de.mts.syscore.compat.curios;

import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Isolated Curios API access. Must only be referenced after verifying that Curios is loaded.
 */
final class CuriosCompatHelper {

    private CuriosCompatHelper() {
    }

    static boolean hasGogglesCurio(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(ModItems.AR_GOGGLES.get()).isPresent())
                .orElse(false);
    }
}
