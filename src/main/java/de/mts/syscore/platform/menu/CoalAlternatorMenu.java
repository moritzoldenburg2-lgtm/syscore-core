package de.mts.syscore.platform.menu;

import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.platform.blockentity.CoalAlternatorBlockEntity;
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
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.Nullable;

/**
 * ContainerMenu for the 230V AC Survival Coal Alternator ({@code 176x166px} Industrial Slate layout).
 */
public class CoalAlternatorMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 9;
    public static final int FUEL_SLOT_X = 44;
    public static final int FUEL_SLOT_Y = 44;
    public static final int PLAYER_INV_Y = 84;
    public static final int HOTBAR_Y = 142;

    private final ContainerData data;
    private final @Nullable CoalAlternatorBlockEntity blockEntity;

    public static CoalAlternatorMenu createClientMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            @Nullable RegistryFriendlyByteBuf extraData
    ) {
        CoalAlternatorBlockEntity be = null;
        if (extraData != null && extraData.readableBytes() >= 8) {
            BlockPos pos = extraData.readBlockPos();
            if (playerInventory.player.level().getBlockEntity(pos) instanceof CoalAlternatorBlockEntity found) {
                be = found;
            }
        }
        ItemStacksResourceHandler fuel = be != null ? be.getFuelInventory() : new ItemStacksResourceHandler(1);
        return new CoalAlternatorMenu(menuType, containerId, playerInventory, fuel, new SimpleContainerData(DATA_COUNT), be);
    }

    public CoalAlternatorMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler fuelInventory,
            ContainerData data,
            @Nullable CoalAlternatorBlockEntity blockEntity
    ) {
        super(menuType, containerId);
        this.data = data;
        this.blockEntity = blockEntity;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // Slot 0: Fuel slot
        addSlot(new ResourceHandlerSlot(fuelInventory, fuelInventory::set, 0, FUEL_SLOT_X, FUEL_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CoalAlternatorBlockEntity.getFuelBurnTicks(playerInventory.player.level(), stack) > 0;
            }
        });

        // Slots 1..27: Player inventory (3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        // Slots 28..36: Player hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, HOTBAR_Y));
        }
    }

    public int getBurnTimeRemaining() {
        return data.get(0);
    }

    public int getBurnTimeTotal() {
        return data.get(1);
    }

    public float getBurnRatio() {
        int total = getBurnTimeTotal();
        return total <= 0 ? 0.0f : Math.clamp((float) getBurnTimeRemaining() / (float) total, 0.0f, 1.0f);
    }

    public int getStoredEnergyFe() {
        return data.get(2);
    }

    public float getBufferFillRatio() {
        return Math.clamp((float) getStoredEnergyFe() / (float) CoalAlternatorBlockEntity.MAX_BUFFER_FE, 0.0f, 1.0f);
    }

    public MachineState getMachineState() {
        int ord = data.get(3);
        MachineState[] vals = MachineState.values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : MachineState.IDLE;
    }

    public LockoutReason getLockoutReason() {
        int ord = data.get(4);
        java.util.List<LockoutReason> vals = LockoutReason.values();
        return (ord >= 0 && ord < vals.size()) ? vals.get(ord) : LockoutReason.NONE;
    }

    public double getVoltageV() {
        return data.get(5);
    }

    public double getLoadAmps() {
        return data.get(6) / 10.0;
    }

    public double getRatedAmps() {
        int raw = data.get(7);
        return raw > 0 ? (raw / 10.0) : CoalAlternatorBlockEntity.BASE_RATED_CURRENT_A;
    }

    public double getFrequencyHz() {
        int raw = data.get(8);
        return raw > 0 ? (raw / 10.0) : CoalAlternatorBlockEntity.NOMINAL_FREQUENCY_HZ;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            result = inSlot.copy();
            if (index == 0) {
                if (!moveItemStackTo(inSlot, 1, 37, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (CoalAlternatorBlockEntity.getFuelBurnTicks(player.level(), inSlot) > 0) {
                    if (!moveItemStackTo(inSlot, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 28) {
                    if (!moveItemStackTo(inSlot, 28, 37, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!moveItemStackTo(inSlot, 1, 28, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (inSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (inSlot.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, inSlot);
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
