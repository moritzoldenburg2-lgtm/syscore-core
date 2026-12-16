package de.mts.syscore.platform.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Industrial Slate UI button widget strictly implementing the 4 binding interaction states
 * (Default, Hover, Active/On, Disabled) without any Vanilla #C6C6C6 or #000000 sprites.
 */
public class SysCoreButton extends AbstractButton {

    private final Consumer<SysCoreButton> onPressAction;
    private BooleanSupplier activeToggleSupplier = () -> false;
    private boolean criticalSemantic = false;

    public SysCoreButton(
            int x,
            int y,
            int width,
            int height,
            Component message,
            Consumer<SysCoreButton> onPressAction
    ) {
        super(x, y, width, height, message);
        this.onPressAction = Objects.requireNonNull(onPressAction, "onPressAction");
    }

    public SysCoreButton withActiveToggle(@Nullable BooleanSupplier supplier) {
        this.activeToggleSupplier = supplier != null ? supplier : () -> false;
        return this;
    }

    public SysCoreButton withCriticalSemantic(boolean critical) {
        this.criticalSemantic = critical;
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
        boolean toggledOn = activeToggleSupplier.getAsBoolean();

        int bg;
        int topLeftBorder;
        int bottomRightBorder;
        int textColor;

        if (!this.active) {
            bg = SysCoreUiTheme.BTN_DISABLED_BG;
            topLeftBorder = SysCoreUiTheme.BTN_DISABLED_BORDER;
            bottomRightBorder = SysCoreUiTheme.BTN_DISABLED_BORDER;
            textColor = SysCoreUiTheme.BTN_DISABLED_TEXT;
        } else if (toggledOn) {
            bg = criticalSemantic ? SysCoreUiTheme.STATUS_CRIT : SysCoreUiTheme.BTN_ACTIVE_BG;
            topLeftBorder = SysCoreUiTheme.BORDER_DEEP;
            bottomRightBorder = criticalSemantic ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.ACCENT_CORE;
            textColor = criticalSemantic ? SysCoreUiTheme.TEXT_PRIMARY : SysCoreUiTheme.ACCENT_GLOW;
        } else if (this.isHoveredOrFocused()) {
            bg = SysCoreUiTheme.BTN_HOVER_BG;
            int hoverBorder = criticalSemantic ? SysCoreUiTheme.STATUS_CRIT : SysCoreUiTheme.ACCENT_CORE;
            topLeftBorder = hoverBorder;
            bottomRightBorder = hoverBorder;
            textColor = criticalSemantic ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.BTN_HOVER_TEXT;
        } else {
            bg = SysCoreUiTheme.BTN_DEFAULT_BG;
            topLeftBorder = SysCoreUiTheme.BEVEL_HIGHLIGHT;
            bottomRightBorder = SysCoreUiTheme.BORDER_DEEP;
            textColor = criticalSemantic ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.TEXT_PRIMARY;
        }

        gui.fill(x, y, x + w, y + h, bg);
        // Top & left 1px frame
        gui.fill(x, y, x + w, y + 1, topLeftBorder);
        gui.fill(x, y, x + 1, y + h, topLeftBorder);
        // Bottom & right 1px frame
        gui.fill(x, y + h - 1, x + w, y + h, bottomRightBorder);
        gui.fill(x + w - 1, y + 1, x + w, y + h, bottomRightBorder);

        Font font = Minecraft.getInstance().font;
        Component label = getMessage();
        int textW = font.width(label);
        int tx = x + (w - textW) / 2;
        int ty = y + (h - 8) / 2;
        gui.text(font, label, tx, ty, textColor, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
