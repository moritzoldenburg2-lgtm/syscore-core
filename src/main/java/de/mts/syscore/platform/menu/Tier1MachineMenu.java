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
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/**
 * ContainerMenu for Tier-1 machines exposing 2 input slots, 2 output slots, player inventory,
 * and ContainerData telemetry sync (progress, state, lockout reason, voltage, current, frequency).
 */
public class Tier1MachineMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 7;
    public static final int MACHINE_SLOTS = 4; // 0-1 input, 2-3 output

    private final ContainerData data;

    public Tier1MachineMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(menuType, containerId, playerInventory, new ItemStacksResourceHandler(MACHINE_SLOTS), new SimpleContainerData(DATA_COUNT));
    }

    public Tier1MachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler machineInventory,
            ContainerData data
    ) {
        super(menuType, containerId);
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // 2 Input slots (left of progress bar)
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, 16, 26));
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 1, 36, 26));

        // 2 Output slots (right of progress bar — extraction only)
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 2, 124, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 3, 144, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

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
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            int playerStart = MACHINE_SLOTS;
            int playerEnd = this.slots.size();
            if (index < MACHINE_SLOTS) {
                if (!moveItemStackTo(stackInSlot, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stackInSlot, 0, 2, false)) {
                return ItemStack.EMPTY;
            }
            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}

