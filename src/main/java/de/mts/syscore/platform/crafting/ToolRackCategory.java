package de.mts.syscore.platform.crafting;

import de.mts.syscore.platform.item.CraftingToolItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

/**
 * The 7 dedicated T0 hand-tool categories in the Extended Workbench's integrated Tool Rack (Phase 1.4).
 * Pure common class (zero client imports) safe on Dedicated Servers.
 */
public enum ToolRackCategory {

    HAMMERS("hammers", "c", "tools/hammers"),
    WIRE_CUTTERS("wire_cutters", "c", "tools/wire_cutters"),
    FILES("files", "c", "tools/files"),
    MORTARS("mortars", "c", "tools/mortars"),
    SAWS("saws", "c", "tools/saws"),
    WRENCHES("wrenches", "c", "tools/wrenches"),
    SCREWDRIVERS("screwdrivers", "c", "tools/screwdrivers");

    public static final int SLOT_COUNT = values().length;

    private final String id;
    private final TagKey<Item> tagKey;
    private final String tooltipKey;

    ToolRackCategory(String id, String tagNamespace, String tagPath) {
        this.id = id;
        this.tagKey = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(tagNamespace, tagPath));
        this.tooltipKey = "ui.syscore.workbench.tool_slot." + id;
    }

    public String id() {
        return id;
    }

    public TagKey<Item> tagKey() {
        return tagKey;
    }

    public String tooltipKey() {
        return tooltipKey;
    }

    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(tagKey);
    }

    public boolean acceptsItem(Item item) {
        return new ItemStack(item).is(tagKey);
    }

    public static @Nullable ToolRackCategory forStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (ToolRackCategory cat : values()) {
            if (cat.accepts(stack)) {
                return cat;
            }
        }
        return null;
    }

    public static @Nullable ToolRackCategory forItem(Item item) {
        return forStack(new ItemStack(item));
    }

    /**
     * Checks whether {@code ingredient} represents one of the 7 T0 crafting tool categories.
     */
    public static boolean isToolIngredient(Ingredient ingredient) {
        if (ingredient.isEmpty()) {
            return false;
        }
        return ingredient.items().anyMatch(ToolRackCategory::isToolHolder);
    }

    private static boolean isToolHolder(Holder<Item> holder) {
        if (holder.value() instanceof CraftingToolItem) {
            return true;
        }
        for (ToolRackCategory cat : values()) {
            if (holder.is(cat.tagKey)) {
                return true;
            }
        }
        return false;
    }
}
