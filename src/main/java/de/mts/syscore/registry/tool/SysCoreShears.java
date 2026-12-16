package de.mts.syscore.registry.tool;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Objects;

/**
 * The 2 SysCore industrial shears (Spec Shears §2.B).
 */
public enum SysCoreShears {
    TITANIUM("titanium_shears", "Titan-Industrieschere", "Titanium Shears",
            1500, 1.5f, "titanium", 12, false, "#c:plates/titanium", "#c:bolts/iron"),
    TUNGSTEN("tungsten_shears", "Wolfram-Industrieschere", "Tungsten Shears",
            3200, 2.0f, "tungsten", 10, true, "#c:plates/tungsten", "#c:bolts/titanium");

    /** 2x2 diagonal layout with the pivot bolt: {@code P} = plate, {@code B} = bolt. */
    public static final List<String> CRAFTING_PATTERN = List.of(" P", "PB");

    private final String id;
    private final String nameDe;
    private final String nameEn;
    private final int durability;
    private final float speedMultiplier;
    private final String materialId;
    private final int enchantmentValue;
    private final boolean fireResistant;
    private final String plateIngredient;
    private final String boltIngredient;

    SysCoreShears(String id, String nameDe, String nameEn, int durability, float speedMultiplier, String materialId,
                  int enchantmentValue, boolean fireResistant, String plateIngredient, String boltIngredient) {
        this.id = Objects.requireNonNull(id);
        this.nameDe = nameDe;
        this.nameEn = nameEn;
        this.durability = durability;
        this.speedMultiplier = speedMultiplier;
        this.materialId = materialId;
        this.enchantmentValue = enchantmentValue;
        this.fireResistant = fireResistant;
        this.plateIngredient = plateIngredient;
        this.boltIngredient = boltIngredient;
    }

    public String id() {
        return id;
    }

    public String nameDe() {
        return nameDe;
    }

    public String nameEn() {
        return nameEn;
    }

    public String materialId() {
        return materialId;
    }

    public boolean fireResistant() {
        return fireResistant;
    }

    public String plateIngredient() {
        return plateIngredient;
    }

    public String boltIngredient() {
        return boltIngredient;
    }

    public TagKey<Item> repairTag() {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/" + materialId));
    }

    public Item createItem(Item.Properties props) {
        return new IndustrialShearsItem(durability, speedMultiplier, repairTag(), enchantmentValue, fireResistant, props);
    }
}
