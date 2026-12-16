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
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/**
 * ContainerMenu for the Autocrafter exposing 3x3 pattern slots, 3x3 input buffer slots,
 * 2x2 output buffer slots, AUTO toggle action, and player inventory.
 */
public class AutocrafterMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 2;
    public static final int PATTERN_COUNT = 9;
    public static final int INPUT_COUNT = 9;
    public static final int OUTPUT_COUNT = 4;
    public static final int TOTAL_MACHINE_SLOTS = PATTERN_COUNT + INPUT_COUNT + OUTPUT_COUNT;
    public static final int PLAYER_INV_Y = 92;
    public static final int HOTBAR_Y = 150;

    private final ContainerData data;

    public AutocrafterMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(
                menuType,
                containerId,
                playerInventory,
                new ItemStacksResourceHandler(PATTERN_COUNT),
                new ItemStacksResourceHandler(INPUT_COUNT),
                new ItemStacksResourceHandler(OUTPUT_COUNT),
                new SimpleContainerData(DATA_COUNT)
        );
    }

    public AutocrafterMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler patternSlots,
            ItemStacksResourceHandler inputBuffer,
            ItemStacksResourceHandler outputBuffer,
            ContainerData data
    ) {
        super(menuType, containerId);
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // 3x3 pattern slots (left)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new ResourceHandlerSlot(patternSlots, patternSlots::set, row * 3 + col, 8 + col * 18, 22 + row * 18));
            }
        }
        // 3x3 input buffer (center)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new ResourceHandlerSlot(inputBuffer, inputBuffer::set, row * 3 + col, 68 + col * 18, 22 + row * 18));
            }
        }
        // 2x2 output buffer (right — extraction only)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                addSlot(new ResourceHandlerSlot(outputBuffer, outputBuffer::set, row * 2 + col, 132 + col * 18, 22 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Player inventory (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, HOTBAR_Y));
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
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0) {
            data.set(0, isEnabledFlag() ? 0 : 1);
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
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            int playerStart = TOTAL_MACHINE_SLOTS;
            int playerEnd = this.slots.size();
            if (index < TOTAL_MACHINE_SLOTS) {
                if (!moveItemStackTo(stackInSlot, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stackInSlot, PATTERN_COUNT, PATTERN_COUNT + INPUT_COUNT, false)) {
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
