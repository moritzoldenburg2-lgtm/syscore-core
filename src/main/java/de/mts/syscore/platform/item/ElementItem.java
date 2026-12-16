package de.mts.syscore.platform.item;

import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementCategory;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.HazardFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Data-driven elemental item carrying its {@link ChemicalElement} and {@link ElementForm}
 * with Industrial Slate tooltip typography (#F0F5FA primary, #79BAFF numeric values, #A9B7CC labels, semantic hazard badges).
 */
public class ElementItem extends Item {

    private static final int COLOR_PRIMARY = 0xF0F5FA;
    private static final int COLOR_NUMERIC = 0x79BAFF;
    private static final int COLOR_SECONDARY = 0xA9B7CC;
    private static final int COLOR_WARN = 0xFFE0A82E;
    private static final int COLOR_CRIT = 0xFFFF8C85;

    private final ChemicalElement element;
    private final ElementForm form;

    public ElementItem(Properties properties, ChemicalElement element, ElementForm form) {
        super(properties);
        this.element = Objects.requireNonNull(element, "element");
        this.form = Objects.requireNonNull(form, "form");
    }

    public ChemicalElement getElement() {
        return element;
    }

    public ElementForm getForm() {
        return form;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        MutableComponent line1 = Component.literal(element.symbol())
                .withStyle(Style.EMPTY.withColor(COLOR_PRIMARY))
                .append(Component.literal(" (Z=").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                .append(Component.literal(String.valueOf(element.atomicNumber())).withStyle(Style.EMPTY.withColor(COLOR_NUMERIC)))
                .append(Component.literal(")").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
        tooltipAdder.accept(line1);

        String tempLabel = element.category() == ElementCategory.GAS ? " T_b | " : " T_m | ";
        MutableComponent line2 = Component.literal(String.valueOf(element.phaseTransitionK()))
                .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                .append(Component.literal(" K" + tempLabel + form.name())
                        .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
        tooltipAdder.accept(line2);

        HazardFlag hazard = element.hazardFlag();
        if (hazard != HazardFlag.NONE) {
            int hColor = hazard.isRadioactive() ? COLOR_CRIT : COLOR_WARN;
            tooltipAdder.accept(Component.translatable("hazard.syscore." + hazard.name().toLowerCase())
                    .withStyle(Style.EMPTY.withColor(hColor)));
        }
    }
}
