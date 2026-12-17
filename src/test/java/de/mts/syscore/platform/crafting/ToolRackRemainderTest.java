package de.mts.syscore.platform.crafting;

import de.mts.syscore.registry.progression.T0HandTool;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the durability-based crafting remainder of T0 hand tools and how the Extended Workbench
 * Tool Rack applies it (tool stays in its slot, loses 1 durability, disappears cleanly when broken).
 * Runs inside the booted NeoForge unit-test environment so the mod's real registered items are used.
 */
class ToolRackRemainderTest {

    private static final int RACK_SLOT = 3;

    private static Item tool(String path) {
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("syscore", path));
        assertNotNull(item);
        bindToolComponents(item, path);
        assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("syscore", path)),
                "Tool not registered: " + path);
        return item;
    }

    /**
     * Default item components are normally bound while loading a world. The unit-test registries skip that step, so the
     * relevant components (durability from {@link T0HandTool}) are bound by hand for the tool under test.
     */
    private static void bindToolComponents(Item item, String path) {
        Holder.Reference<Item> holder = item.builtInRegistryHolder();
        if (holder.areComponentsBound()) {
            return;
        }
        int durability = java.util.Arrays.stream(T0HandTool.values())
                .filter(t -> t.id().equals(path)).findFirst().orElseThrow().durability();
        holder.bindComponents(DataComponentMap.builder()
                .addAll(DataComponents.COMMON_ITEM_COMPONENTS)
                .set(DataComponents.MAX_STACK_SIZE, 1)
                .set(DataComponents.MAX_DAMAGE, durability)
                .set(DataComponents.DAMAGE, 0)
                .build());
    }

    @Test
    void freshToolReturnsItselfWithOneDamage() {
        ItemStack stack = new ItemStack(tool("iron_hand_saw"));
        ItemStackTemplate remainder = stack.getCraftingRemainder();
        assertNotNull(remainder);
        ItemStack next = remainder.create();
        assertEquals(1, next.getCount());
        assertEquals(1, next.getDamageValue());
        assertEquals(stack.getItem(), next.getItem());
    }

    @Test
    void lastDurabilityPointBreaksTheTool() {
        ItemStack stack = new ItemStack(tool("iron_hand_saw"));
        stack.setDamageValue(stack.getMaxDamage() - 1);
        assertNull(stack.getCraftingRemainder(), "Tool with 1 durability left must break on the next craft");
    }

    @Test
    void unbreakableToolIsReturnedUnchanged() {
        ItemStack stack = new ItemStack(tool("steel_hand_saw"));
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        stack.setDamageValue(0);
        ItemStackTemplate remainder = stack.getCraftingRemainder();
        assertNotNull(remainder);
        assertEquals(0, remainder.create().getDamageValue());
    }

    @Test
    void rackToolLosesOneDurabilityPerCraftAndStaysInSlot() {
        ItemStacksResourceHandler rack = new ItemStacksResourceHandler(ToolRackCategory.SLOT_COUNT);
        ItemStack stack = new ItemStack(tool("iron_hand_saw"));
        rack.set(RACK_SLOT, ItemResource.of(stack), 1);

        ToolRackRecipeResolver.damageRackTool(rack, RACK_SLOT);

        assertEquals(1, rack.getAmountAsInt(RACK_SLOT));
        ItemStack after = rack.getResource(RACK_SLOT).toStack(1);
        assertEquals(stack.getItem(), after.getItem());
        assertEquals(1, after.getDamageValue());
    }

    @Test
    void brokenRackToolClearsOnlyItsOwnSlot() {
        ItemStacksResourceHandler rack = new ItemStacksResourceHandler(ToolRackCategory.SLOT_COUNT);
        ItemStack worn = new ItemStack(tool("iron_hand_saw"));
        worn.setDamageValue(worn.getMaxDamage() - 1);
        ItemStack neighbour = new ItemStack(tool("iron_forge_hammer"));
        rack.set(RACK_SLOT, ItemResource.of(worn), 1);
        rack.set(RACK_SLOT + 1, ItemResource.of(neighbour), 1);

        ToolRackRecipeResolver.damageRackTool(rack, RACK_SLOT);

        assertTrue(rack.getResource(RACK_SLOT).isEmpty());
        assertEquals(0, rack.getAmountAsInt(RACK_SLOT));
        assertEquals(1, rack.getAmountAsInt(RACK_SLOT + 1));
        assertEquals(0, rack.getResource(RACK_SLOT + 1).toStack(1).getDamageValue());
    }

    @Test
    void damagingEmptyOrOutOfRangeRackSlotIsANoOp() {
        ItemStacksResourceHandler rack = new ItemStacksResourceHandler(ToolRackCategory.SLOT_COUNT);
        ToolRackRecipeResolver.damageRackTool(rack, RACK_SLOT);
        ToolRackRecipeResolver.damageRackTool(rack, -1);
        ToolRackRecipeResolver.damageRackTool(rack, ToolRackCategory.SLOT_COUNT);
        for (int i = 0; i < rack.size(); i++) {
            assertEquals(0, rack.getAmountAsInt(i));
        }
    }
}
