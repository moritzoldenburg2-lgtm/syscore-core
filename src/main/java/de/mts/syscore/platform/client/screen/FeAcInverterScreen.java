package de.mts.syscore.platform.client.screen;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity;
import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity.Mode;
import de.mts.syscore.platform.client.ui.SysCoreButton;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.menu.FeAcInverterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * Industrial Slate 176x166px GUI screen for the Bidirectional FE &lt;-&gt; 230V AC Inverter ({@code syscore:fe_ac_inverter}).
 */
public class FeAcInverterScreen extends AbstractContainerScreen<FeAcInverterMenu> {

    public static final int GUI_WIDTH = 176;
    public static final int GUI_HEIGHT = 166;
    private static final int BUFFER_BAR_X = 12;
    private static final int BUFFER_BAR_Y = 23;

    private SysCoreButton modeToggleButton;

    public FeAcInverterScreen(FeAcInverterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, GUI_WIDTH, GUI_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        modeToggleButton = addRenderableWidget(new SysCoreButton(
                this.leftPos + 28,
                this.topPos + 23,
                140,
                16,
                currentModeLabel(),
                b -> {
                    var gm = Minecraft.getInstance().gameMode;
                    if (gm != null) {
                        gm.handleInventoryButtonClick(this.menu.containerId, FeAcInverterMenu.BTN_TOGGLE_MODE);
                    }
                }
        ));
    }

    private Component currentModeLabel() {
        return Component.translatable(menu.getMode() == Mode.FE_TO_AC
                ? "ui.syscore.inverter.mode_fe_to_ac"
                : "ui.syscore.inverter.mode_ac_to_fe");
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        if (modeToggleButton != null) {
            modeToggleButton.setMessage(currentModeLabel());
            modeToggleButton.active = menu.isConfigEnabled();
        }
        gui.text(this.font, this.title, 8, 5, SysCoreUiTheme.TEXT_PRIMARY, false);
        gui.text(this.font, this.playerInventoryTitle, 8, FeAcInverterMenu.PLAYER_INV_Y - 10, SysCoreUiTheme.TEXT_SECONDARY, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, GUI_WIDTH, GUI_HEIGHT);

        MachineState state = menu.isConfigEnabled() ? menu.getMachineState() : MachineState.LOCKOUT;
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, GUI_WIDTH, state);
        SysCoreUiTheme.drawVerticalEnergyBar(gui, x + BUFFER_BAR_X, y + BUFFER_BAR_Y, menu.getBufferRatio());

        // Telemetry panel below mode button (x=28..168, y=43..72)
        int boxX = x + 28;
        int boxY = y + 43;
        int boxW = 140;
        int boxH = 29;
        gui.fill(boxX, boxY, boxX + boxW, boxY + boxH, SysCoreUiTheme.SLOT_RECESSED);
        gui.outline(boxX, boxY, boxW, boxH, SysCoreUiTheme.BORDER_DEEP);

        if (!menu.isConfigEnabled()) {
            gui.text(this.font, Component.translatable("tooltip.syscore.fe_inverter.disabled"),
                    boxX + 4, boxY + 10, SysCoreUiTheme.STATUS_CRIT_HI, false);
        } else {
            LockoutReason lockout = menu.getLockoutReason();
            String line1 = String.format(Locale.ROOT, "%.0f V | %.1f / 32.0 A | %.1f Hz",
                    menu.getVoltageV(), menu.getLoadAmps(), menu.getFrequencyHz());
            gui.text(this.font, line1, boxX + 4, boxY + 4,
                    lockout != LockoutReason.NONE ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.ACCENT_GLOW, false);

            String line2 = lockout != LockoutReason.NONE
                    ? Component.translatable("lockout.syscore." + lockout.name().toLowerCase(Locale.ROOT)).getString()
                    : String.format(Locale.ROOT, "1 W·t = %d FE | -%d%% Loss", menu.getFePerWattTick(), menu.getLossPercent());
            gui.text(this.font, line2, boxX + 4, boxY + 16,
                    lockout != LockoutReason.NONE ? SysCoreUiTheme.STATUS_CRIT_HI : SysCoreUiTheme.TEXT_SECONDARY, false);
        }

        SysCoreUiTheme.drawPlayerInventorySlots(gui, x, y, FeAcInverterMenu.PLAYER_INV_Y);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        super.extractTooltip(gui, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int x = this.leftPos;
        int y = this.topPos;
        if (mouseX >= x + BUFFER_BAR_X && mouseX < x + BUFFER_BAR_X + 10
                && mouseY >= y + BUFFER_BAR_Y && mouseY < y + BUFFER_BAR_Y + 52) {
            List<Component> lines = List.of(
                    Component.translatable("ui.syscore.energy_buffer").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_PRIMARY)),
                    Component.literal(menu.getStoredFe() + " / " + FeAcInverterBlockEntity.MAX_FE_BUFFER)
                            .withStyle(Style.EMPTY.withColor(SysCoreUiTheme.ACCENT_GLOW))
                            .append(Component.literal(" FE").withStyle(Style.EMPTY.withColor(SysCoreUiTheme.TEXT_SECONDARY)))
            );
            gui.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }
}
