package de.mts.syscore.registry.tool;

import de.mts.syscore.registry.element.ChemicalElement;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

import java.util.Objects;

/**
 * The 5 elemental industrial tool tiers in SysCore Core (5 tiers x 5 tool kinds = 25 Vanilla+ tools),
 * aligned directly with the 3-layer handle & collar material progression in {@code tools/generate_element_textures.py}:
 * <ul>
 *   <li>{@link #SILVER} — Early high-speed/high-enchantability tier with warm Walnut wood handle ({@code minecraft:stick})</li>
 *   <li>{@link #COBALT} — Hard alloy-grade tier with cool Industrial Iron handle ({@code syscore:iron_rod})</li>
 *   <li>{@link #TITANIUM} — Lightweight aerospace diamond-tier with Industrial Iron handle ({@code syscore:iron_rod})</li>
 *   <li>{@link #TUNGSTEN} — Heavy refractory Netherite+ tier with dark Tungsten/Slate handle ({@code syscore:tungsten_rod}), fire-resistant</li>
 *   <li>{@link #OSMIUM} — Ultra-dense endgame tier with Carbon/Slate handle ({@code syscore:carbon_rod}), fire-resistant</li>
 * </ul>
 */
public enum SysCoreToolTier {
    SILVER(
            ChemicalElement.SILVER,
            "Silber", "Silver",
            BlockTags.INCORRECT_FOR_IRON_TOOL,
            340, 8.5f, 2.0f, 22,
            6.0f, -3.0f, -1.0f,
            "minecraft:stick",
            false
    ),
    COBALT(
            ChemicalElement.COBALT,
            "Cobalt", "Cobalt",
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            980, 7.5f, 2.5f, 14,
            5.5f, -3.0f, -0.5f,
            "syscore:iron_rod",
            false
    ),
    TITANIUM(
            ChemicalElement.TITANIUM,
            "Titan", "Titanium",
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1750, 8.5f, 3.0f, 16,
            5.0f, -2.9f, 0.0f,
            "syscore:iron_rod",
            false
    ),
    TUNGSTEN(
            ChemicalElement.TUNGSTEN,
            "Wolfram", "Tungsten",
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            2450, 9.5f, 4.0f, 12,
            5.0f, -3.0f, 0.0f,
            "syscore:tungsten_rod",
            true
    ),
    OSMIUM(
            ChemicalElement.OSMIUM,
            "Osmium", "Osmium",
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            3100, 10.5f, 5.0f, 18,
            5.0f, -2.9f, 0.0f,
            "syscore:carbon_rod",
            true
    );

    private final ChemicalElement element;
    private final String prefixDe;
    private final String prefixEn;
    private final int durability;
    private final float miningSpeed;
    private final float attackDamageBonus;
    private final int enchantmentValue;
    private final float axeDamageOffset;
    private final float axeAttackSpeed;
    private final float hoeAttackSpeed;
    private final String handleItemId;
    private final boolean fireResistant;
    private final TagKey<Item> repairTag;
    private final ToolMaterial toolMaterial;

    SysCoreToolTier(
            ChemicalElement element,
            String prefixDe,
            String prefixEn,
            TagKey<Block> incorrectBlocksTag,
            int durability,
            float miningSpeed,
            float attackDamageBonus,
            int enchantmentValue,
            float axeDamageOffset,
            float axeAttackSpeed,
            float hoeAttackSpeed,
            String handleItemId,
            boolean fireResistant
    ) {
        this.element = Objects.requireNonNull(element);
        this.prefixDe = Objects.requireNonNull(prefixDe);
        this.prefixEn = Objects.requireNonNull(prefixEn);
        this.durability = durability;
        this.miningSpeed = miningSpeed;
        this.attackDamageBonus = attackDamageBonus;
        this.enchantmentValue = enchantmentValue;
        this.axeDamageOffset = axeDamageOffset;
        this.axeAttackSpeed = axeAttackSpeed;
        this.hoeAttackSpeed = hoeAttackSpeed;
        this.handleItemId = Objects.requireNonNull(handleItemId);
        this.fireResistant = fireResistant;
        this.repairTag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/" + element.id()));
        this.toolMaterial = new ToolMaterial(
                incorrectBlocksTag,
                durability,
                miningSpeed,
                attackDamageBonus,
                enchantmentValue,
                this.repairTag
        );
    }

    public ChemicalElement element() {
        return element;
    }

    public String id() {
        return element.id();
    }

    public String prefixDe() {
        return prefixDe;
    }

    public String prefixEn() {
        return prefixEn;
    }

    public int durability() {
        return durability;
    }

    public float miningSpeed() {
        return miningSpeed;
    }

    public float attackDamageBonus() {
        return attackDamageBonus;
    }

    public int enchantmentValue() {
        return enchantmentValue;
    }

    public float axeDamageOffset() {
        return axeDamageOffset;
    }

    public float axeAttackSpeed() {
        return axeAttackSpeed;
    }

    public float hoeAttackSpeed() {
        return hoeAttackSpeed;
    }

    public String headItemId() {
        return "syscore:" + element.id() + "_ingot";
    }

    public String handleItemId() {
        return handleItemId;
    }

    public boolean fireResistant() {
        return fireResistant;
    }

    public TagKey<Item> repairTag() {
        return repairTag;
    }

    public ToolMaterial toolMaterial() {
        return toolMaterial;
    }
}
