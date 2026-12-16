package de.mts.syscore.platform.menu;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
 * ContainerMenu for Tier-1 machines exposing 1 input slot for single-input machines
 * ({@code Crusher}, {@code Plate Bender}, {@code Wiremill}, {@code Electric Furnace}) or 2 input slots
 * for {@code Assembler}, plus 2 output slots, player inventory, and persistent 230V energy buffer telemetry.
 */
public class Tier1MachineMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 9;
    public static final int SINGLE_INPUT_X = 36;
    public static final int DUAL_INPUT_0_X = 26;
    public static final int DUAL_INPUT_1_X = 46;
    public static final int SLOT_Y = 25;
    public static final int OUTPUT_0_X = 114;
    public static final int OUTPUT_1_X = 134;
    public static final int PLAYER_INV_Y = 90;
    public static final int HOTBAR_Y = 148;

    private final Tier1MachineType initialMachineType;
    private final int inputSlotCount;
    private final int activeMachineSlots;
    private final ContainerData data;

    public static Tier1MachineMenu createClientMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf extraData
    ) {
        var vals = Tier1MachineType.values();
        int ord = extraData != null && extraData.readableBytes() > 0 ? extraData.readVarInt() : 0;
        Tier1MachineType type = vals[Math.clamp(ord, 0, vals.length - 1)];
        SimpleContainerData clientData = new SimpleContainerData(DATA_COUNT);
        clientData.set(7, type.ordinal());
        return new Tier1MachineMenu(
                menuType,
                containerId,
                playerInventory,
                type,
                new ItemStacksResourceHandler(Tier1MachineBlockEntity.SLOT_COUNT),
                clientData
        );
    }

    public Tier1MachineMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(
                menuType,
                containerId,
                playerInventory,
                Tier1MachineType.CRUSHER,
                new ItemStacksResourceHandler(Tier1MachineBlockEntity.SLOT_COUNT),
                new SimpleContainerData(DATA_COUNT)
        );
    }

    public Tier1MachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            Tier1MachineType machineType,
            ItemStacksResourceHandler machineInventory,
            ContainerData data
    ) {
        super(menuType, containerId);
        this.initialMachineType = machineType;
        this.inputSlotCount = machineType.getInputSlotCount();
        this.activeMachineSlots = this.inputSlotCount + 2;
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // Input slots: 1 centered slot (x=36) for single-input machines, 2 slots (x=26, 46) for Assembler
        if (this.inputSlotCount == 1) {
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, SINGLE_INPUT_X, SLOT_Y));
        } else {
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, DUAL_INPUT_0_X, SLOT_Y));
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 1, DUAL_INPUT_1_X, SLOT_Y));
        }

        // 2 Output slots (backing indices 2 and 3 — extraction only)
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 2, OUTPUT_0_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 3, OUTPUT_1_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Player inventory slots (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, HOTBAR_Y));
        }
    }

    public Tier1MachineType getMachineType() {
        var vals = Tier1MachineType.values();
        int synced = data.get(7);
        if (synced >= 0 && synced < vals.length) {
            return vals[synced];
        }
        return initialMachineType;
    }

    public int getInputSlotCount() {
        return inputSlotCount;
    }

    public float getProgressRatio() {
        int target = data.get(1);
        if (target <= 0) {
            return 0.0f;
        }
        return Math.clamp((float) data.get(0) / (float) target, 0.0f, 1.0f);
    }

    public int getStoredEnergyFe() {
        return Math.max(0, data.get(8));
    }

    public int getMaxEnergyFe() {
        return Tier1MachineBlockEntity.MAX_INTERNAL_BUFFER_FE;
    }

    public float getPowerSupplyRatio() {
        return Math.clamp((float) getStoredEnergyFe() / (float) getMaxEnergyFe(), 0.0f, 1.0f);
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
            int playerStart = activeMachineSlots;
            int playerEnd = this.slots.size();
            if (index < activeMachineSlots) {
                if (!moveItemStackTo(stackInSlot, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stackInSlot, 0, inputSlotCount, false)) {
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
