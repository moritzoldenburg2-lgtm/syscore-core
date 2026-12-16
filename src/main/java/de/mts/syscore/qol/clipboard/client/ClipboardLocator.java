package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.qol.clipboard.EngineersClipboardItem;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Shared lookup: offhand (40) -> selected -> hotbar 0..8 -> main 9..35; first pinned clipboard wins. */
public final class ClipboardLocator {

    public record FoundClipboard(int slotIndex, ItemStack stack, ClipboardData data) {
    }

    private ClipboardLocator() {
    }

    public static FoundClipboard findActive(Player player) {
        if (player == null) {
            return null;
        }
        Inventory inv = player.getInventory();
        FoundClipboard f = check(inv, Inventory.SLOT_OFFHAND);
        if (f != null) {
            return f;
        }
        f = check(inv, inv.getSelectedSlot());
        if (f != null) {
            return f;
        }
        for (int i = 0; i < 36; i++) {
            f = check(inv, i);
            if (f != null) {
                return f;
            }
        }
        return null;
    }

    private static FoundClipboard check(Inventory inv, int slot) {
        if (slot < 0 || slot >= inv.getContainerSize()) {
            return null;
        }
        ItemStack stack = inv.getItem(slot);
        if (!(stack.getItem() instanceof EngineersClipboardItem)) {
            return null;
        }
        ClipboardData data = EngineersClipboardItem.dataOf(stack);
        return data.pinnedToHud() ? new FoundClipboard(slot, stack, data) : null;
    }
}
