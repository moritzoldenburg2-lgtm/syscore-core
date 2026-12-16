package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.qol.clipboard.ClipboardConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.HashMap;
import java.util.Map;

/** Counts items in the local player's inventory with a small tick-based cache. */
public final class InventoryCountHelper {

    private static final Map<Item, Integer> CACHE = new HashMap<>();
    private static int lastTick = Integer.MIN_VALUE;
    private static Player lastPlayer;

    private InventoryCountHelper() {
    }

    public static int count(Identifier itemId) {
        refresh();
        return BuiltInRegistries.ITEM.getOptional(itemId).map(i -> CACHE.getOrDefault(i, 0)).orElse(0);
    }

    public static void invalidate() {
        lastTick = Integer.MIN_VALUE;
    }

    private static void refresh() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            CACHE.clear();
            return;
        }
        int tick = player.tickCount;
        if (player == lastPlayer && tick >= lastTick && tick - lastTick < 5) {
            return;
        }
        lastPlayer = player;
        lastTick = tick;
        CACHE.clear();
        boolean shulkers = ClipboardConfig.scanShulkers();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            CACHE.merge(stack.getItem(), stack.getCount(), Integer::sum);
            if (shulkers) {
                ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
                if (contents != null) {
                    contents.nonEmptyItems().forEach(t -> CACHE.merge(t.item().value(), t.count(), Integer::sum));
                }
            }
        }
    }
}
