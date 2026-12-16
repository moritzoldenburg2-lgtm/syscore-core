package de.mts.syscore.registry.tool;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * High-strength industrial shears (Spec {@code docs/TOOL_TIERS_SPEC.md}, Shears §2).
 *
 * <p>Extends {@link ShearsItem}, so all {@code ItemAbilities.DEFAULT_SHEARS_ACTIONS} (dig, harvest, remove armor,
 * carve, disarm, trim) are kept. MC 26.1 moved anvil repair and enchantability into item components, so
 * {@code isValidRepairItem}/{@code getEnchantmentValue} become {@link Item.Properties#repairable(TagKey)} and
 * {@link Item.Properties#enchantable(int)}.</p>
 *
 * <p>Automation contract: SysCore machines must accept shears via
 * {@code stack.canPerformAction(ItemAbilities.SHEARS_HARVEST)} or {@code stack.is(Tags.Items.TOOLS_SHEAR)},
 * never by hard-coding {@code Items.SHEARS}.</p>
 */
public class IndustrialShearsItem extends ShearsItem {

    private final float speedMultiplier;

    public IndustrialShearsItem(
            int durability,
            float speedMultiplier,
            TagKey<Item> repairTag,
            int enchantmentValue,
            boolean fireResistant,
            Item.Properties props
    ) {
        super(applyProperties(props, durability, speedMultiplier, repairTag, enchantmentValue, fireResistant));
        this.speedMultiplier = speedMultiplier;
    }

    private static Item.Properties applyProperties(
            Item.Properties props,
            int durability,
            float speedMultiplier,
            TagKey<Item> repairTag,
            int enchantmentValue,
            boolean fireResistant
    ) {
        Item.Properties p = props
                .durability(durability)
                .repairable(repairTag)
                .enchantable(enchantmentValue)
                .component(DataComponents.TOOL, createToolProperties(speedMultiplier));
        return fireResistant ? p.fireResistant() : p;
    }

    /** Vanilla shear rules scaled by the industrial speed multiplier. */
    public static Tool createToolProperties(float speedMultiplier) {
        HolderGetter<Block> blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
        return new Tool(
                List.of(
                        Tool.Rule.minesAndDrops(HolderSet.direct(Blocks.COBWEB.builtInRegistryHolder()), 15.0f * speedMultiplier),
                        Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.LEAVES), 15.0f * speedMultiplier),
                        Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.WOOL), 5.0f * speedMultiplier),
                        Tool.Rule.overrideSpeed(
                                HolderSet.direct(Blocks.VINE.builtInRegistryHolder(), Blocks.GLOW_LICHEN.builtInRegistryHolder()),
                                2.0f * speedMultiplier)
                ),
                1.0f,
                1,
                true
        );
    }

    public float speedMultiplier() {
        return speedMultiplier;
    }
}
