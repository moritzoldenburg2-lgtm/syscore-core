package de.mts.syscore.platform.menu;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * ContainerMenu for Tier-1 machines syncing progress, state, lockout reason, voltage, current, and frequency.
 */
public class Tier1MachineMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 7;

    private final ContainerData data;

    public Tier1MachineMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(menuType, containerId, playerInventory, new SimpleContainerData(DATA_COUNT));
    }

    public Tier1MachineMenu(MenuType<?> menuType, int containerId, Inventory playerInventory, ContainerData data) {
        super(menuType, containerId);
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // Player inventory slots (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    public float getProgressRatio() {
        int target = data.get(1);
        if (target <= 0) {
            return 0.0f;
        }
        return Math.clamp((float) data.get(0) / (float) target, 0.0f, 1.0f);
    }

    public MachineState getMachineState() {
        int idx = Math.clamp(data.get(2), 0, MachineState.values().length - 1);
        return MachineState.values()[idx];
    }

    public LockoutReason getLockoutReason() {
        int idx = Math.clamp(data.get(3), 0, LockoutReason.values().length - 1);
        return LockoutReason.values()[idx];
    }

    public double getVoltageV() {
        return data.get(4);
    }

    public double getCurrentA() {
        return data.get(5) / 10.0;
    }

    public double getFrequencyHz() {
        return data.get(6) / 10.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
