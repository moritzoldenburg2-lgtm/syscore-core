package de.mts.syscore.platform.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Industrial Slate docked 22x22px Tab widget with 1px 45-degree micro-chamfered outer corners.
 * Active tabs merge seamlessly into {@link SysCoreUiTheme#PANEL_BASE} along their docked edge.
 */
public class SysCoreTabButton extends AbstractButton {

    public enum DockEdge {
        TOP,
        LEFT,
        RIGHT
    }

    private final DockEdge dockEdge;
    private final Consumer<SysCoreTabButton> onPressAction;
    private BooleanSupplier selectedSupplier = () -> false;
    private Supplier<ItemStack> iconSupplier = () -> ItemStack.EMPTY;

    public SysCoreTabButton(
            int x,
            int y,
            int width,
            int height,
            DockEdge dockEdge,
            Component message,
            Consumer<SysCoreTabButton> onPressAction
    ) {
        super(x, y, width, height, message);
        this.dockEdge = Objects.requireNonNull(dockEdge, "dockEdge");
        this.onPressAction = Objects.requireNonNull(onPressAction, "onPressAction");
    }

    public SysCoreTabButton withSelected(@Nullable BooleanSupplier supplier) {
        this.selectedSupplier = supplier != null ? supplier : () -> false;
        return this;
    }

    public SysCoreTabButton withIcon(@Nullable Supplier<ItemStack> supplier) {
        this.iconSupplier = supplier != null ? supplier : () -> ItemStack.EMPTY;
        return this;
    }

    @Override
    public void onPress(InputWithModifiers modifiers) {
        if (this.active && this.visible) {
            onPressAction.accept(this);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean selected = selectedSupplier.getAsBoolean();

        int bg;
        int outerBorder;
        int highlightEdge;
        int textColor;

        if (!this.active) {
            bg = SysCoreUiTheme.BTN_DISABLED_BG;
            outerBorder = SysCoreUiTheme.BTN_DISABLED_BORDER;
            highlightEdge = SysCoreUiTheme.BTN_DISABLED_BORDER;
            textColor = SysCoreUiTheme.BTN_DISABLED_TEXT;
        } else if (selected) {
            // Active tab merges seamlessly with PANEL_BASE (#333D4D)
            bg = SysCoreUiTheme.PANEL_BASE;
            outerBorder = SysCoreUiTheme.BORDER_DEEP;
            highlightEdge = SysCoreUiTheme.ACCENT_CORE;
            textColor = SysCoreUiTheme.TEXT_PRIMARY;
        } else if (this.isHoveredOrFocused()) {
            bg = SysCoreUiTheme.BTN_HOVER_BG;
            outerBorder = SysCoreUiTheme.ACCENT_CORE;
            highlightEdge = SysCoreUiTheme.ACCENT_CORE;
            textColor = SysCoreUiTheme.BTN_HOVER_TEXT;
        } else {
            bg = SysCoreUiTheme.SURFACE_ELEVATED;
            outerBorder = SysCoreUiTheme.BORDER_DEEP;
            highlightEdge = SysCoreUiTheme.BEVEL_HIGHLIGHT;
            textColor = SysCoreUiTheme.TEXT_SECONDARY;
        }

        // Fill tab body excluding the 2 outer chamfered corner pixels
        switch (dockEdge) {
            case TOP -> {
                int ext = selected ? 2 : 0;
                gui.fill(x + 1, y + 1, x + w - 1, y + h + ext, bg);
                gui.fill(x + 1, y, x + w - 1, y + 1, outerBorder);
                gui.fill(x, y + 1, x + 1, y + h, outerBorder);
                gui.fill(x + w - 1, y + 1, x + w, y + h, outerBorder);
                // 1px micro-chamfer diagonal inset pixels at top-left and top-right
                gui.fill(x + 1, y + 1, x + 2, y + 2, outerBorder);
                gui.fill(x + w - 2, y + 1, x + w - 1, y + 2, outerBorder);
                gui.fill(x + 2, y + 1, x + w - 2, y + 2, highlightEdge);
                if (!selected) {
                    gui.fill(x, y + h - 1, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);
                }
            }
            case LEFT -> {
                int ext = selected ? 2 : 0;
                gui.fill(x + 1, y + 1, x + w + ext, y + h - 1, bg);
                gui.fill(x + 1, y, x + w, y + 1, outerBorder);
                gui.fill(x + 1, y + h - 1, x + w, y + h, outerBorder);
                gui.fill(x, y + 1, x + 1, y + h - 1, outerBorder);
                // 1px micro-chamfer diagonal inset pixels at top-left and bottom-left
                gui.fill(x + 1, y + 1, x + 2, y + 2, outerBorder);
                gui.fill(x + 1, y + h - 2, x + 2, y + h - 1, outerBorder);
                gui.fill(x + 1, y + 2, x + 2, y + h - 2, highlightEdge);
                if (!selected) {
                    gui.fill(x + w - 1, y, x + w, y + h, SysCoreUiTheme.BORDER_DEEP);
                }
            }
            case RIGHT -> {
                int ext = selected ? 2 : 0;
                gui.fill(x - ext, y + 1, x + w - 1, y + h - 1, bg);
                gui.fill(x, y, x + w - 1, y + 1, outerBorder);
                gui.fill(x, y + h - 1, x + w - 1, y + h, outerBorder);
                gui.fill(x + w - 1, y + 1, x + w, y + h - 1, outerBorder);
                // 1px micro-chamfer diagonal inset pixels at top-right and bottom-right
                gui.fill(x + w - 2, y + 1, x + w - 1, y + 2, outerBorder);
                gui.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, outerBorder);
                gui.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, highlightEdge);
                if (!selected) {
                    gui.fill(x, y, x + 1, y + h, SysCoreUiTheme.BORDER_DEEP);
                }
            }
        }

        ItemStack icon = iconSupplier.get();
        Font font = Minecraft.getInstance().font;
        if (!icon.isEmpty()) {
            gui.pose().pushMatrix();
            gui.pose().translate(x + 3, y + 3);
            gui.pose().scale(0.625f, 0.625f); // 10x10px crisp block icon
            gui.fakeItem(icon, 0, 0);
            gui.pose().popMatrix();
            // Compact N/E/S/W badge in bottom-right corner of the 22x22 tab
            gui.text(font, getMessage(), x + w - font.width(getMessage()) - 2, y + h - 9, textColor, false);
        } else {
            int tx = x + (w - font.width(getMessage())) / 2;
            int ty = y + (h - 8) / 2;
            gui.text(font, getMessage(), tx, ty, textColor, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
