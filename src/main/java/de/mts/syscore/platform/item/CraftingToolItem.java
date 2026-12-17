package de.mts.syscore.platform.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Tier-0 GregTech-style hand-crafting tool that remains in the crafting grid and consumes {@code 1} durability
 * per craft via NeoForge 26.1.2 {@link #getCraftingRemainder(ItemInstance)}, breaking cleanly when depleted.
 */
public class CraftingToolItem extends Item {

    public CraftingToolItem(Properties properties, int durability) {
        super(properties.stacksTo(1).durability(durability));
    }

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        if (instance.get(DataComponents.UNBREAKABLE) != null) {
            ItemStack unbreakable = instance instanceof ItemStack s ? s.copy() : new ItemStack(this);
            return ItemStackTemplate.fromNonEmptyStack(unbreakable);
        }
        Integer curObj = instance.get(DataComponents.DAMAGE);
        Integer maxObj = instance.get(DataComponents.MAX_DAMAGE);
        int cur = curObj != null ? curObj : 0;
        int max = maxObj != null ? maxObj : 128;
        int nextDamage = cur + 1;
        if (nextDamage >= max) {
            return null;
        }
        ItemStack copy = instance instanceof ItemStack s ? s.copy() : new ItemStack(this);
        copy.setCount(1);
        copy.setDamageValue(nextDamage);
        return ItemStackTemplate.fromNonEmptyStack(copy);
    }
}
