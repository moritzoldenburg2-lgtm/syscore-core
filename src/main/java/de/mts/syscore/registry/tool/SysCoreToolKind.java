package de.mts.syscore.registry.tool;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;

import java.util.List;
import java.util.Objects;

/**
 * The 5 standard handheld tool & weapon classes in SysCore Core (Vanilla+ / Industrial-Precision).
 * Every tool uses {@code minecraft:item/handheld} as its item model parent.
 */
public enum SysCoreToolKind {
    PICKAXE("pickaxe", "Spitzhacke", "Pickaxe", 1.0f, -2.8f, List.of("MMM", " H ", " H ")),
    SWORD("sword", "Schwert", "Sword", 3.0f, -2.4f, List.of(" M ", " M ", " H ")),
    AXE("axe", "Axt", "Axe", 5.0f, -3.0f, List.of("MM ", "MH ", " H ")),
    SHOVEL("shovel", "Schaufel", "Shovel", 1.5f, -3.0f, List.of(" M ", " H ", " H ")),
    HOE("hoe", "Hacke", "Hoe", 0.0f, -1.0f, List.of("MM ", " H ", " H "));

    private final String idSuffix;
    private final String nameDe;
    private final String nameEn;
    private final float baseAttackDamage;
    private final float attackSpeed;
    private final List<String> craftingPattern;

    SysCoreToolKind(
            String idSuffix,
            String nameDe,
            String nameEn,
            float baseAttackDamage,
            float attackSpeed,
            List<String> craftingPattern
    ) {
        this.idSuffix = Objects.requireNonNull(idSuffix);
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
        this.baseAttackDamage = baseAttackDamage;
        this.attackSpeed = attackSpeed;
        this.craftingPattern = List.copyOf(craftingPattern);
    }

    public String idSuffix() {
        return idSuffix;
    }

    public String nameDe() {
        return nameDe;
    }

    public String nameEn() {
        return nameEn;
    }

    public float baseAttackDamage() {
        return baseAttackDamage;
    }

    public float attackSpeed() {
        return attackSpeed;
    }

    public List<String> craftingPattern() {
        return craftingPattern;
    }

    public String formatRegistryId(String materialId) {
        return materialId + "_" + idSuffix;
    }

    public Item createItem(SysCoreToolTier tier, Item.Properties props) {
        ToolMaterial mat = tier.toolMaterial();
        if (tier.fireResistant()) {
            props = props.fireResistant();
        }
        float hoeAttack = this == HOE ? -tier.attackDamageBonus() : baseAttackDamage;
        float hoeSpeed = this == HOE ? tier.hoeAttackSpeed() : attackSpeed;
        return switch (this) {
            case PICKAXE -> new Item(props.pickaxe(mat, baseAttackDamage, attackSpeed));
            case SWORD -> new Item(props.sword(mat, baseAttackDamage, attackSpeed));
            case AXE -> new AxeItem(mat, tier.axeDamageOffset(), tier.axeAttackSpeed(), props);
            case SHOVEL -> new ShovelItem(mat, baseAttackDamage, attackSpeed, props);
            case HOE -> new HoeItem(mat, hoeAttack, hoeSpeed, props);
        };
    }
}
