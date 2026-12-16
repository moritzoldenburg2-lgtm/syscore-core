package de.mts.syscore.platform.item;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Empty pressurized silver Gas Cylinder item ({@code syscore:gas_cylinder}) featuring a dark slate-gray
 * horizontal sight-window when empty, used to store gases from the Periodic Table.
 */
public class GasCylinderItem extends Item {

    private static final int COLOR_NUMERIC = 0x79BAFF;
    private static final int COLOR_SECONDARY = 0xA9B7CC;

    public GasCylinderItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("tooltip.syscore.gas_cylinder.empty")
                .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
        tooltipAdder.accept(Component.literal("0")
                .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                .append(Component.literal(" / ").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                .append(Component.literal("1000").withStyle(Style.EMPTY.withColor(COLOR_NUMERIC)))
                .append(Component.literal(" mB").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY))));
    }
}
