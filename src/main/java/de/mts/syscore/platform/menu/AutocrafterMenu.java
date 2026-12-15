package de.mts.syscore.platform.menu;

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
 * ContainerMenu for the Autocrafter.
 */
public class AutocrafterMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 2;

    private final ContainerData data;

    public AutocrafterMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(menuType, containerId, playerInventory, new SimpleContainerData(DATA_COUNT));
    }

    public AutocrafterMenu(MenuType<?> menuType, int containerId, Inventory playerInventory, ContainerData data) {
        super(menuType, containerId);
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    public boolean isEnabledFlag() {
        return data.get(0) != 0;
    }

    public MachineState getMachineState() {
        int idx = Math.clamp(data.get(1), 0, MachineState.values().length - 1);
        return MachineState.values()[idx];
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
