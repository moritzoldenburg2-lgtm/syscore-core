package de.mts.syscore.platform.item;

import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialForm;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Dynamically generated material item carrying its MaterialDefinition, MaterialForm, tint color,
 * and Periodic Table hover tooltip metadata.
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

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        String formula = material.atomicNumber() > 0
                ? String.format(Locale.ROOT, "%s (Z=%d)", material.symbol(), material.atomicNumber())
                : material.symbol();
        tooltipAdder.accept(Component.literal(formula).withStyle(ChatFormatting.AQUA));
        String props = String.format(
                Locale.ROOT,
                "%.0f K | %s | %s",
                material.meltingPointK(),
                material.standardState().name(),
                form.name()
        );
        tooltipAdder.accept(Component.literal(props).withStyle(ChatFormatting.GRAY));
    }
}

