package de.mts.syscore.platform.menu;

import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity;
import de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * ContainerMenu for the Bidirectional FE &lt;-&gt; 230V AC Inverter ({@code 176x166px} Industrial Slate layout).
 */
public class FeAcInverterMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 10;
    public static final int BTN_TOGGLE_MODE = 0;
    public static final int PLAYER_INV_Y = 84;
    public static final int HOTBAR_Y = 142;

    private final ContainerData data;
    private final @Nullable FeAcInverterBlockEntity blockEntity;

    public static FeAcInverterMenu createClientMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            @Nullable RegistryFriendlyByteBuf extraData
    ) {
        FeAcInverterBlockEntity be = null;
        if (extraData != null && extraData.readableBytes() >= 8) {
            BlockPos pos = extraData.readBlockPos();
            if (playerInventory.player.level().getBlockEntity(pos) instanceof FeAcInverterBlockEntity found) {
                be = found;
            }
        }
        return new FeAcInverterMenu(menuType, containerId, playerInventory, new SimpleContainerData(DATA_COUNT), be);
    }

    public FeAcInverterMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ContainerData data,
            @Nullable FeAcInverterBlockEntity blockEntity
    ) {
        super(menuType, containerId);
        this.data = data;
        this.blockEntity = blockEntity;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // Player inventory (0..26)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        // Hotbar (27..35)
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, HOTBAR_Y));
        }
    }

    public Mode getMode() {
        return data.get(0) == Mode.AC_TO_FE.ordinal() ? Mode.AC_TO_FE : Mode.FE_TO_AC;
    }

    public int getStoredFe() {
        return data.get(1);
    }

    public float getBufferRatio() {
        return Math.clamp((float) getStoredFe() / (float) FeAcInverterBlockEntity.MAX_FE_BUFFER, 0.0f, 1.0f);
    }

    public MachineState getMachineState() {
        int ord = data.get(2);
        MachineState[] vals = MachineState.values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : MachineState.IDLE;
    }

    public LockoutReason getLockoutReason() {
        int ord = data.get(3);
        java.util.List<LockoutReason> vals = LockoutReason.values();
        return (ord >= 0 && ord < vals.size()) ? vals.get(ord) : LockoutReason.NONE;
    }

    public double getVoltageV() {
        return data.get(4);
    }

    public double getLoadAmps() {
        return data.get(5) / 10.0;
    }

    public double getFrequencyHz() {
        int raw = data.get(6);
        return raw > 0 ? (raw / 10.0) : FeAcInverterBlockEntity.NOMINAL_FREQUENCY_HZ;
    }

    public boolean isConfigEnabled() {
        return data.get(7) != 0;
    }

    public int getFePerWattTick() {
        int raw = data.get(8);
        return raw > 0 ? raw : 4;
    }

    public int getLossPercent() {
        return Math.max(0, data.get(9));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_TOGGLE_MODE && blockEntity != null) {
            blockEntity.toggleMode();
            broadcastChanges();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            result = inSlot.copy();
            if (index < 27) {
                if (!moveItemStackTo(inSlot, 27, 36, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(inSlot, 0, 27, false)) {
                return ItemStack.EMPTY;
            }
            if (inSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity == null || blockEntity.isRemoved()) {
            return blockEntity == null;
        }
        return player.distanceToSqr(
                blockEntity.getBlockPos().getX() + 0.5,
                blockEntity.getBlockPos().getY() + 0.5,
                blockEntity.getBlockPos().getZ() + 0.5
        ) <= 64.0;
    }
}
