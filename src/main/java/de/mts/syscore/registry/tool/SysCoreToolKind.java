package de.mts.syscore.registry.tool;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;

import java.util.List;
import java.util.Objects;

/**
 * The 6 handheld tool &amp; weapon classes in SysCore Core (Vanilla+ / Industrial-Precision).
 * Declaration order is the fixed Creative-Tab order (sword, pickaxe, axe, shovel, hoe, paxe).
 * Every tool uses {@code minecraft:item/handheld} as its item model parent.
 */
public enum SysCoreToolKind {
    SWORD("sword", "Schwert", "Sword", List.of(" M ", " M ", " H ")),
    PICKAXE("pickaxe", "Spitzhacke", "Pickaxe", List.of("MMM", " H ", " H ")),
    AXE("axe", "Axt", "Axe", List.of("MM ", "MH ", " H ")),
    SHOVEL("shovel", "Schaufel", "Shovel", List.of(" M ", " H ", " H ")),
    HOE("hoe", "Hacke", "Hoe", List.of("MM ", " H ", " H ")),
    /** Pickaxe + Axe combination tool: {@code P = pickaxe, M = ingot binder, A = axe, H = handle}. */
    PAXE("paxe", "Spitzaxt", "Paxe", List.of("PMA", " H ", " H "));

    private final String idSuffix;
    private final String nameDe;
    private final String nameEn;
    private final List<String> craftingPattern;

    SysCoreToolKind(String idSuffix, String nameDe, String nameEn, List<String> craftingPattern) {
        this.idSuffix = Objects.requireNonNull(idSuffix);
        this.nameDe = Objects.requireNonNull(nameDe);
        this.nameEn = Objects.requireNonNull(nameEn);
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

    /** Shaped pattern: {@code M} = head ingot, {@code H} = handle rod, {@code P}/{@code A} = pickaxe/axe (Paxe only). */
    public List<String> craftingPattern() {
        return craftingPattern;
    }

    public String formatRegistryId(String materialId) {
        return materialId + "_" + idSuffix;
    }

    /** Vanilla item tag for this kind ({@code minecraft:swords} ...), {@code null} for the Paxe. */
    public String vanillaKindTag() {
        return this == PAXE ? null : "minecraft:" + idSuffix + "s";
    }

    public Item createItem(SysCoreToolTier tier, Item.Properties props) {
        ToolMaterial mat = tier.toolMaterial();
        SysCoreToolTier.ToolAttributes atk = tier.attributes(this);
        if (tier.fireResistant()) {
            props = props.fireResistant();
        }
        return switch (this) {
            case SWORD -> new Item(props.sword(mat, atk.baseDamage(), atk.attackSpeed()));
            case PICKAXE -> new Item(props.pickaxe(mat, atk.baseDamage(), atk.attackSpeed()));
            case AXE -> new AxeItem(mat, atk.baseDamage(), atk.attackSpeed(), props);
            case SHOVEL -> new ShovelItem(mat, atk.baseDamage(), atk.attackSpeed(), props);
            case HOE -> new HoeItem(mat, atk.baseDamage(), atk.attackSpeed(), props);
            case PAXE -> new PaxeItem(tier, atk.baseDamage(), atk.attackSpeed(), props);
        };
    }
}
