package de.mts.syscore.platform.item;

import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import net.minecraft.world.item.Item;

import java.util.Objects;

/**
 * Dynamically generated material item carrying its MaterialDefinition, MaterialForm, and tint color.
 */
public class MaterialItem extends Item {

    private final MaterialDefinition material;
    private final MaterialForm form;

    public MaterialItem(Properties properties, MaterialDefinition material, MaterialForm form) {
        super(properties);
        this.material = Objects.requireNonNull(material, "material");
        this.form = Objects.requireNonNull(form, "form");
    }

    public MaterialDefinition getMaterial() {
        return material;
    }

    public MaterialForm getForm() {
        return form;
    }

    public int getTintColor() {
        return 0xFF000000 | (material.colorHex() & 0x00FFFFFF);
    }
}
