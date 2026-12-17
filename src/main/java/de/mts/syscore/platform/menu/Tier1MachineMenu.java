package de.mts.syscore.platform.menu;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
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
import org.jetbrains.annotations.Nullable;

/**
 * ContainerMenu for Tier-1 mechanical machines supporting:
 * <ul>
 *     <li>1 input slot ({@code Crusher}, {@code Electric Furnace})</li>
 *     <li>2 input slots ({@code Wiremill} + {@code coiler})</li>
 *     <li>3 input slots ({@code Plate Bender})</li>
 *     <li>6 input slots (3x2 grid) + 2 fluid input tanks ({@code Assembler})</li>
 * </ul>
 * plus 2 output slots, player inventory, and persistent 230V energy buffer telemetry.
 */
public class Tier1MachineMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 13;
    public static final int BTN_TANK_INTERACT_BASE = 20; // 20..21 for Assembler input tanks 0..1

    public static final int SINGLE_INPUT_X = 36;
    public static final int DUAL_INPUT_0_X = 26;
    public static final int DUAL_INPUT_1_X = 46;
    public static final int TRIPLE_INPUT_BASE_X = 22;
    public static final int ASSEMBLER_GRID_X = 22;
    public static final int ASSEMBLER_GRID_Y = 22;
    public static final int ASSEMBLER_TANK_X = 80;
    public static final int SLOT_Y = 25;

    public static final int OUTPUT_0_X = 114;
    public static final int OUTPUT_1_X = 134;
    public static final int ASSEMBLER_OUTPUT_0_X = 130;
    public static final int ASSEMBLER_OUTPUT_1_X = 150;
    public static final int ASSEMBLER_OUTPUT_Y = 31;

    public static final int PLAYER_INV_Y = 90;
    public static final int HOTBAR_Y = 148;
    public static final int ASSEMBLER_PLAYER_INV_Y = 106;
    public static final int ASSEMBLER_HOTBAR_Y = 164;

    private final Tier1MachineType initialMachineType;
    private final int inputSlotCount;
    private final int activeMachineSlots;
    private final ContainerData data;
    private final @Nullable Tier1MachineBlockEntity serverBlockEntity;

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
                clientData,
                null
        );
    }

    public Tier1MachineMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(
                menuType,
                containerId,
                playerInventory,
                Tier1MachineType.CRUSHER,
                new ItemStacksResourceHandler(Tier1MachineBlockEntity.SLOT_COUNT),
                new SimpleContainerData(DATA_COUNT),
                null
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
        this(menuType, containerId, playerInventory, machineType, machineInventory, data, null);
    }

    public Tier1MachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            Tier1MachineType machineType,
            ItemStacksResourceHandler machineInventory,
            ContainerData data,
            @Nullable Tier1MachineBlockEntity serverBlockEntity
    ) {
        super(menuType, containerId);
        this.initialMachineType = machineType;
        this.inputSlotCount = machineType.getInputSlotCount();
        this.activeMachineSlots = this.inputSlotCount + Tier1MachineBlockEntity.OUTPUT_SLOT_COUNT;
        this.data = data;
        this.serverBlockEntity = serverBlockEntity;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        boolean assemblerLayout = this.inputSlotCount == 6;

        // Input slots: 1, 2, 3, or 6 (3x2 grid)
        if (this.inputSlotCount == 1) {
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, SINGLE_INPUT_X, SLOT_Y));
        } else if (this.inputSlotCount == 2) {
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 0, DUAL_INPUT_0_X, SLOT_Y));
            addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, 1, DUAL_INPUT_1_X, SLOT_Y));
        } else if (this.inputSlotCount == 3) {
            for (int i = 0; i < 3; i++) {
                addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, i, TRIPLE_INPUT_BASE_X + i * 18, SLOT_Y));
            }
        } else {
            for (int i = 0; i < this.inputSlotCount; i++) {
                int col = i % 3;
                int row = i / 3;
                addSlot(new ResourceHandlerSlot(
                        machineInventory,
                        machineInventory::set,
                        i,
                        ASSEMBLER_GRID_X + col * 18,
                        ASSEMBLER_GRID_Y + row * 18
                ));
            }
        }

        // 2 Output slots (backing indices OUTPUT_SLOT_START and OUTPUT_SLOT_START + 1 — extraction only)
        int out0X = assemblerLayout ? ASSEMBLER_OUTPUT_0_X : OUTPUT_0_X;
        int out1X = assemblerLayout ? ASSEMBLER_OUTPUT_1_X : OUTPUT_1_X;
        int outY = assemblerLayout ? ASSEMBLER_OUTPUT_Y : SLOT_Y;
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, Tier1MachineBlockEntity.OUTPUT_SLOT_START, out0X, outY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addSlot(new ResourceHandlerSlot(machineInventory, machineInventory::set, Tier1MachineBlockEntity.OUTPUT_SLOT_START + 1, out1X, outY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Player inventory slots (3 rows + hotbar)
        int invY = getPlayerInvY();
        int hotbarY = getHotbarY();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, invY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, hotbarY));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (serverBlockEntity == null) {
            return false;
        }
        if (id >= BTN_TANK_INTERACT_BASE && id < BTN_TANK_INTERACT_BASE + Tier1MachineBlockEntity.INPUT_FLUID_TANKS) {
            return serverBlockEntity.tryInteractWithSpecificTankCarried(player, id - BTN_TANK_INTERACT_BASE, this);
        }
        return false;
    }

    public boolean isAssemblerLayout() {
        return inputSlotCount == 6;
    }

    public int getPlayerInvY() {
        return isAssemblerLayout() ? ASSEMBLER_PLAYER_INV_Y : PLAYER_INV_Y;
    }

    public int getHotbarY() {
        return isAssemblerLayout() ? ASSEMBLER_HOTBAR_Y : HOTBAR_Y;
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

    public Fluid getTankFluid(int tankIndex) {
        if (tankIndex < 0 || tankIndex >= Tier1MachineBlockEntity.INPUT_FLUID_TANKS) {
            return Fluids.EMPTY;
        }
        int rawId = data.get(9 + tankIndex * 2);
        int amt = data.get(10 + tankIndex * 2);
        if (amt <= 0) {
            return Fluids.EMPTY;
        }
        return BuiltInRegistries.FLUID.byId(rawId);
    }

    public int getTankAmountMb(int tankIndex) {
        if (tankIndex < 0 || tankIndex >= Tier1MachineBlockEntity.INPUT_FLUID_TANKS) {
            return 0;
        }
        return Math.max(0, data.get(10 + tankIndex * 2));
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
