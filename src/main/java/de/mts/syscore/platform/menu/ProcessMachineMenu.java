package de.mts.syscore.platform.menu;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/**
 * ContainerMenu for all 6 Tier-1 {@link ProcessMachineType}s (212x186 extended Industrial Slate frame):
 * 2 Item Input slots (0..1), 4 Item Output slots (2..5), and ContainerData syncing electrical telemetry
 * plus all 6 Fluid/Gas tanks (2 inputs + 4 outputs).
 */
public class ProcessMachineMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 7 + ProcessMachineBlockEntity.TOTAL_FLUID_TANKS * 2 + 4; // 23 ints
    public static final int MACHINE_SLOTS = ProcessMachineBlockEntity.TOTAL_ITEM_SLOTS; // 6
    public static final int PLAYER_INV_X = 26;
    public static final int PLAYER_INV_Y = 104;
    public static final int HOTBAR_Y = 162;

    public static final int BTN_CYCLE_SIDE_BASE = 10; // 10..15 for Direction 0..5
    public static final int BTN_TANK_INTERACT_BASE = 20; // 20..25 for tank 0..5

    private final ContainerData data;
    private final ProcessMachineType machineType;
    private final @org.jetbrains.annotations.Nullable ProcessMachineBlockEntity serverBlockEntity;

    public static ProcessMachineMenu createClientMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf extraData
    ) {
        int ord = extraData != null && extraData.readableBytes() > 0 ? extraData.readVarInt() : 0;
        ProcessMachineType[] types = ProcessMachineType.values();
        ProcessMachineType resolved = types[Math.clamp(ord, 0, types.length - 1)];
        return new ProcessMachineMenu(
                menuType,
                containerId,
                playerInventory,
                new ItemStacksResourceHandler(MACHINE_SLOTS),
                new SimpleContainerData(DATA_COUNT),
                resolved,
                null
        );
    }

    public ProcessMachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler machineInventory,
            ContainerData data,
            ProcessMachineType machineType
    ) {
        this(menuType, containerId, playerInventory, machineInventory, data, machineType, null);
    }

    public ProcessMachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler machineInventory,
            ContainerData data,
            ProcessMachineType machineType,
            @org.jetbrains.annotations.Nullable ProcessMachineBlockEntity serverBlockEntity
    ) {
        super(menuType, containerId);
        this.data = data;
        this.machineType = machineType;
        this.serverBlockEntity = serverBlockEntity;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // 2 Stacked Item Input slots at x=53, y=26 and y=48
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, 53, 26));
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 1, 53, 48));

        // 2x2 Item Output slots at x=105/125, y=26/48 (extraction only)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                int slotIdx = 2 + row * 2 + col;
                addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, slotIdx, 105 + col * 20, 26 + row * 22) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Centered 9x3 Player Inventory + 1x9 Hotbar inside 212px frame
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, PLAYER_INV_X + col * 18, HOTBAR_Y));
        }
    }

    public ProcessMachineBlockEntity.FluidSideMode getFluidSideMode(net.minecraft.core.Direction side) {
        int idx = side.get3DDataValue();
        int packed = idx < 3 ? data.get(21) : data.get(22);
        int shift = (idx % 3) * 3;
        return ProcessMachineBlockEntity.FluidSideMode.byOrdinal((packed >>> shift) & 0x7);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (serverBlockEntity == null) {
            return false;
        }
        if (id >= BTN_CYCLE_SIDE_BASE && id < BTN_CYCLE_SIDE_BASE + 6) {
            net.minecraft.core.Direction dir = net.minecraft.core.Direction.from3DDataValue(id - BTN_CYCLE_SIDE_BASE);
            serverBlockEntity.cycleFluidSideMode(dir);
            broadcastChanges();
            return true;
        }
        if (id >= BTN_TANK_INTERACT_BASE && id < BTN_TANK_INTERACT_BASE + ProcessMachineBlockEntity.TOTAL_FLUID_TANKS) {
            return serverBlockEntity.tryInteractWithSpecificTankCarried(player, id - BTN_TANK_INTERACT_BASE, this);
        }
        return false;
    }

    public ProcessMachineType getMachineType() {
        return machineType;
    }

    public float getProgressRatio() {
        int target = data.get(1);
        return target <= 0 ? 0.0f : Math.clamp((float) data.get(0) / (float) target, 0.0f, 1.0f);
    }

    public int getStoredEnergyFe() {
        return Math.max(0, data.get(19));
    }

    public int getMaxEnergyFe() {
        int m = data.get(20);
        return m > 0 ? m : ProcessMachineBlockEntity.MAX_INTERNAL_BUFFER_FE;
    }

    public float getPowerSupplyRatio() {
        int max = getMaxEnergyFe();
        if (max <= 0) return 0.0f;
        return Math.clamp((float) getStoredEnergyFe() / (float) max, 0.0f, 1.0f);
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

    public Fluid getTankFluid(int tankIndex) {
        if (tankIndex < 0 || tankIndex >= ProcessMachineBlockEntity.TOTAL_FLUID_TANKS) {
            return Fluids.EMPTY;
        }
        int rawId = data.get(7 + tankIndex * 2);
        int amt = data.get(8 + tankIndex * 2);
        if (amt <= 0) {
            return Fluids.EMPTY;
        }
        return BuiltInRegistries.FLUID.byId(rawId);
    }

    public int getTankAmountMb(int tankIndex) {
        if (tankIndex < 0 || tankIndex >= ProcessMachineBlockEntity.TOTAL_FLUID_TANKS) {
            return 0;
        }
        return Math.max(0, data.get(8 + tankIndex * 2));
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
            } else if (!moveItemStackTo(stackInSlot, 0, ProcessMachineBlockEntity.INPUT_ITEM_SLOTS, false)) {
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
