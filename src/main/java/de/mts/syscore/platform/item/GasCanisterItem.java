package de.mts.syscore.platform.item;

import de.mts.syscore.platform.registry.ModDataComponents;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Reusable pressurized silver Gas Canister ({@code syscore:gas_canister}) storing gaseous NeoForge {@link FluidStack}s
 * via {@link ModDataComponents#FLUID_CONTENT}.
 * Renders a dark slate-gray horizontal sight-window when empty (#333D4D) and tints the window
 * to the stored gas's exact {@link ChemicalElement#baseHex()} when filled.
 */
public class GasCanisterItem extends Item {

    public static final int EMPTY_WINDOW_COLOR = 0xFF333D4D;
    private static final int COLOR_PRIMARY = 0xF0F5FA;
    private static final int COLOR_NUMERIC = 0x79BAFF;
    private static final int COLOR_SECONDARY = 0xA9B7CC;

    public GasCanisterItem(Properties properties) {
        super(properties.stacksTo(16).component(ModDataComponents.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY));
    }

    public static FluidStack getStoredFluid(ItemStack stack) {
        SimpleFluidContent content = stack.getOrDefault(ModDataComponents.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY);
        return content.copy();
    }

    public static ItemStack createFilled(Item canisterItem, Fluid gasFluid, int amountMb) {
        ItemStack stack = new ItemStack(canisterItem);
        stack.set(ModDataComponents.FLUID_CONTENT.get(), SimpleFluidContent.copyOf(new FluidStack(gasFluid, amountMb)));
        return stack;
    }

    public static int getWindowTintColor(ItemStack stack) {
        FluidStack fs = getStoredFluid(stack);
        if (fs.isEmpty()) {
            return EMPTY_WINDOW_COLOR;
        }
        Optional<ChemicalElement> el = ElementRegistry.findElementForGasFluid(fs.getFluid());
        return el.map(e -> 0xFF000000 | e.baseHex()).orElse(0xFF79BAFF);
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack fs = getStoredFluid(stack);
        if (!fs.isEmpty()) {
            Optional<ChemicalElement> el = ElementRegistry.findElementForGasFluid(fs.getFluid());
            if (el.isPresent()) {
                return Component.translatable(
                        "item.syscore.gas_canister.filled",
                        Component.translatable("material.syscore." + el.get().id())
                );
            }
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        FluidStack fs = getStoredFluid(stack);
        if (fs.isEmpty()) {
            tooltipAdder.accept(Component.translatable("tooltip.syscore.gas_cylinder.empty")
                    .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
            tooltipAdder.accept(Component.literal("0")
                    .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                    .append(Component.literal(" / ").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                    .append(Component.literal(String.valueOf(FluidUnits.BUCKET_MB)).withStyle(Style.EMPTY.withColor(COLOR_NUMERIC)))
                    .append(Component.literal(" mB").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY))));
            return;
        }

        Optional<ChemicalElement> el = ElementRegistry.findElementForGasFluid(fs.getFluid());
        el.ifPresent(e -> tooltipAdder.accept(
                Component.literal(e.symbol())
                        .withStyle(Style.EMPTY.withColor(COLOR_PRIMARY))
                        .append(Component.literal(" (Z=").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                        .append(Component.literal(String.valueOf(e.atomicNumber())).withStyle(Style.EMPTY.withColor(COLOR_NUMERIC)))
                        .append(Component.literal(")").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
        ));
        tooltipAdder.accept(Component.literal(String.valueOf(fs.getAmount()))
                .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                .append(Component.literal(" / " + FluidUnits.BUCKET_MB + " mB — ").withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)))
                .append(fs.getHoverName().copy().withStyle(Style.EMPTY.withColor(COLOR_PRIMARY))));
    }
}
