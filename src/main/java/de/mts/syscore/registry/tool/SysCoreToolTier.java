package de.mts.syscore.registry.tool;

import de.mts.syscore.platform.registry.ModBlockTags;
import de.mts.syscore.registry.element.ChemicalElement;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The 5 balanced SysCore elemental tool tiers (Spec: {@code docs/TOOL_TIERS_SPEC.md}).
 *
 * <p>MC 26.1 / NeoForge 26.1 replaces the 1.21.1 {@code SimpleTier} with the record {@link ToolMaterial}
 * ({@code incorrectBlocksForDrops, uses, speed, attackDamageBonus, enchantmentValue, repairItems}).
 * Attack values per tool follow the fine-balancing matrix of Spec §2.B; the effective damage is
 * {@code 1 + baseDamage + attackDamageBonus}, identical to 1.21.1 {@code createAttributes}.</p>
 */
public enum SysCoreToolTier {
    SILVER(ChemicalElement.SILVER, "Silber", "Silver",
            BlockTags.INCORRECT_FOR_IRON_TOOL, 190, 8.0f, 1.5f, 20, 305,
            "#c:rods/wooden", false,
            atk(3f, -2.3f, 1.0f, -2.7f, 5.5f, -3.0f, 1.5f, -2.9f, -1.5f, -1.0f, 5.0f, -3.0f)),
    COBALT(ChemicalElement.COBALT, "Cobalt", "Cobalt",
            BlockTags.INCORRECT_FOR_IRON_TOOL, 680, 7.0f, 2.5f, 14, 1090,
            "#c:rods/iron", false,
            atk(3f, -2.4f, 1.0f, -2.8f, 5.5f, -3.1f, 1.5f, -3.0f, -2.5f, -0.5f, 5.0f, -3.1f)),
    TITANIUM(ChemicalElement.TITANIUM, "Titan", "Titanium",
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1450, 9.0f, 3.0f, 12, 2320,
            "#c:rods/iron", false,
            atk(3f, -2.3f, 1.0f, -2.7f, 5.0f, -2.9f, 1.5f, -2.9f, -3.0f, 0.0f, 4.5f, -2.9f)),
    TUNGSTEN(ChemicalElement.TUNGSTEN, "Wolfram", "Tungsten",
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 8.5f, 4.5f, 10, 3840,
            "#c:rods/carbon", true,
            atk(3f, -2.5f, 1.0f, -2.9f, 5.0f, -3.1f, 1.5f, -3.1f, -4.5f, 0.0f, 4.5f, -3.1f)),
    OSMIUM(ChemicalElement.OSMIUM, "Osmium", "Osmium",
            ModBlockTags.INCORRECT_FOR_OSMIUM_TOOL, 3200, 10.5f, 5.0f, 16, 5120,
            "#c:rods/tungsten", true,
            atk(3f, -2.4f, 1.0f, -2.8f, 5.0f, -3.0f, 1.5f, -3.0f, -5.0f, 0.0f, 4.5f, -3.0f));

    /** Attack damage (base, before tier bonus) and attack speed modifier for one tool kind. */
    public record ToolAttributes(float baseDamage, float attackSpeed) {
    }

    private final ChemicalElement element;
    private final String prefixDe;
    private final String prefixEn;
    private final int paxeDurability;
    private final String handleIngredient;
    private final boolean fireResistant;
    private final Map<SysCoreToolKind, ToolAttributes> attributes;
    private final TagKey<Item> repairTag;
    private final ToolMaterial toolMaterial;

    SysCoreToolTier(
            ChemicalElement element,
            String prefixDe,
            String prefixEn,
            TagKey<Block> incorrectBlocksTag,
            int uses,
            float speed,
            float attackDamageBonus,
            int enchantmentValue,
            int paxeDurability,
            String handleIngredient,
            boolean fireResistant,
            Map<SysCoreToolKind, ToolAttributes> attributes
    ) {
        this.element = Objects.requireNonNull(element);
        this.prefixDe = Objects.requireNonNull(prefixDe);
        this.prefixEn = Objects.requireNonNull(prefixEn);
        this.paxeDurability = paxeDurability;
        this.handleIngredient = Objects.requireNonNull(handleIngredient);
        this.fireResistant = fireResistant;
        this.attributes = attributes;
        this.repairTag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/" + element.id()));
        this.toolMaterial = new ToolMaterial(incorrectBlocksTag, uses, speed, attackDamageBonus, enchantmentValue, repairTag);
    }

    private static Map<SysCoreToolKind, ToolAttributes> atk(
            float swordDmg, float swordSpd,
            float pickDmg, float pickSpd,
            float axeDmg, float axeSpd,
            float shovelDmg, float shovelSpd,
            float hoeDmg, float hoeSpd,
            float paxeDmg, float paxeSpd
    ) {
        Map<SysCoreToolKind, ToolAttributes> map = new EnumMap<>(SysCoreToolKind.class);
        map.put(SysCoreToolKind.SWORD, new ToolAttributes(swordDmg, swordSpd));
        map.put(SysCoreToolKind.PICKAXE, new ToolAttributes(pickDmg, pickSpd));
        map.put(SysCoreToolKind.AXE, new ToolAttributes(axeDmg, axeSpd));
        map.put(SysCoreToolKind.SHOVEL, new ToolAttributes(shovelDmg, shovelSpd));
        map.put(SysCoreToolKind.HOE, new ToolAttributes(hoeDmg, hoeSpd));
        map.put(SysCoreToolKind.PAXE, new ToolAttributes(paxeDmg, paxeSpd));
        return map;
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

    public int uses() {
        return toolMaterial.durability();
    }

    /** Paxe durability (≈ {@code uses * 1.6}, Spec Paxe §1.B). */
    public int paxeDurability() {
        return paxeDurability;
    }

    public ToolAttributes attributes(SysCoreToolKind kind) {
        return attributes.get(kind);
    }

    /** Recipe ingredient for the tool head (common ingot tag). */
    public String headIngredient() {
        return "#c:ingots/" + element.id();
    }

    /** Recipe ingredient for the tool handle (tier-scaled common rod tag). */
    public String handleIngredient() {
        return handleIngredient;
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
