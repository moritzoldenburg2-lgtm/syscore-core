package de.mts.syscore.platform.item;

import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Dynamically generated material item carrying its {@link MaterialDefinition}, {@link MaterialForm}
 * (including filled Gas Cylinders for {@link MaterialForm#GAS} and Liquid/Molten Buckets for {@link MaterialForm#FLUID}),
 * tint color, and Industrial Slate hover tooltip typography (#F0F5FA symbols, #79BAFF numeric values, #A9B7CC units/labels).
 */
public class MaterialItem extends Item {

    private static final int COLOR_PRIMARY = 0xF0F5FA;
    private static final int COLOR_NUMERIC = 0x79BAFF;
    private static final int COLOR_SECONDARY = 0xA9B7CC;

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

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        MutableComponent line1 = Component.literal(material.symbol())
                .withStyle(Style.EMPTY.withColor(COLOR_PRIMARY));
        if (material.atomicNumber() > 0) {
            line1.append(Component.literal(" (Z=").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                 .append(Component.literal(String.valueOf(material.atomicNumber())).withStyle(Style.EMPTY.withColor(COLOR_NUMERIC)))
                 .append(Component.literal(")").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
        }
        tooltipAdder.accept(line1);

        String kValue = material.meltingPointK() < 10.0
                ? String.format(Locale.ROOT, "%.2f", material.meltingPointK())
                : String.format(Locale.ROOT, "%.0f", material.meltingPointK());
        MutableComponent line2 = Component.literal(kValue)
                .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                .append(Component.literal(" K | " + material.standardState().name() + " | " + form.name())
                        .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
        tooltipAdder.accept(line2);

        if (form == MaterialForm.GAS || form == MaterialForm.FLUID) {
            MutableComponent volumeLine = Component.literal("1000")
                    .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                    .append(Component.literal(" mB — ").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                    .append(Component.translatable("material.syscore." + material.id())
                            .withStyle(Style.EMPTY.withColor(COLOR_PRIMARY)));
            tooltipAdder.accept(volumeLine);
        }
    }
}
