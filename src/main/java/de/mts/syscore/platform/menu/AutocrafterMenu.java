package de.mts.syscore.platform.menu;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.Nullable;

/**
 * ContainerMenu for the extended 212x196px Autocrafter UI exposing:
 * - Zone 1: 3x3 virtual recipe GhostSlots (x=22, y=32) + Clear Pattern button action (buttonId=1)
 * - Live recipe preview item & validity sync
 * - Zone 2: 3x3 input material storage slots (x=102, y=32)
 * - Zone 3: 2x2 output slots (x=168, y=32) + AUTO toggle button action (buttonId=0)
 * - Persistent 8,000 FE 230V AC energy buffer & telemetry sync
 * - Centered 9x3 player inventory + hotbar (x=25).
 */
public class AutocrafterMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 11;
    public static final int PATTERN_COUNT = 9;
    public static final int INPUT_COUNT = 9;
    public static final int OUTPUT_COUNT = 4;
    public static final int TOTAL_MACHINE_SLOTS = PATTERN_COUNT + INPUT_COUNT + OUTPUT_COUNT;

    public static final int PATTERN_X = 22;
    public static final int INPUT_X = 102;
    public static final int OUTPUT_X = 168;
    public static final int GRID_Y = 32;

    public static final int PLAYER_INV_X = 25;
    public static final int PLAYER_INV_Y = 114;
    public static final int HOTBAR_Y = 172;

    /**
     * Dedicated virtual template/filter slot for {@code 1. Pattern}: never consumes player items on set
     * and never yields real items on clear.
     */
    public static final class GhostSlot extends ResourceHandlerSlot {
        private final ItemStacksResourceHandler backing;
        private final int patternIndex;

        public GhostSlot(ItemStacksResourceHandler backing, int index, int xPosition, int yPosition) {
            super(backing, backing::set, index, xPosition, yPosition);
            this.backing = backing;
            this.patternIndex = index;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        public void setGhostTemplate(ItemStack template) {
            if (template.isEmpty()) {
                backing.set(patternIndex, ItemResource.EMPTY, 0);
            } else {
                ItemStack single = template.copyWithCount(1);
                backing.set(patternIndex, ItemResource.of(single), 1);
            }
            setChanged();
        }
    }

    private final ItemStacksResourceHandler patternSlots;
    private final ContainerData data;
    private final @Nullable AutocrafterBlockEntity serverBlockEntity;

    public AutocrafterMenu(MenuType<?> menuType, int containerId, Inventory playerInventory) {
        this(
                menuType,
                containerId,
                playerInventory,
                new ItemStacksResourceHandler(PATTERN_COUNT),
                new ItemStacksResourceHandler(INPUT_COUNT),
                new ItemStacksResourceHandler(OUTPUT_COUNT),
                new SimpleContainerData(DATA_COUNT),
                null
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
        this(menuType, containerId, playerInventory, patternSlots, inputBuffer, outputBuffer, data, null);
    }

    public AutocrafterMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            ItemStacksResourceHandler patternSlots,
            ItemStacksResourceHandler inputBuffer,
            ItemStacksResourceHandler outputBuffer,
            ContainerData data,
            @Nullable AutocrafterBlockEntity serverBlockEntity
    ) {
        super(menuType, containerId);
        this.patternSlots = patternSlots;
        this.data = data;
        this.serverBlockEntity = serverBlockEntity;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);

        // Zone 1: 3x3 virtual recipe GhostSlots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new GhostSlot(patternSlots, row * 3 + col, PATTERN_X + col * 18, GRID_Y + row * 18));
            }
        }
        // Zone 2: 3x3 input material storage buffer
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new ResourceHandlerSlot(inputBuffer, inputBuffer::set, row * 3 + col, INPUT_X + col * 18, GRID_Y + row * 18));
            }
        }
        // Zone 3: 2x2 crafted output buffer (extraction only)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                addSlot(new ResourceHandlerSlot(outputBuffer, outputBuffer::set, row * 2 + col, OUTPUT_X + col * 18, GRID_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Centered player inventory (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, PLAYER_INV_X + col * 18, HOTBAR_Y));
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (slotId >= 0 && slotId < this.slots.size() && this.slots.get(slotId) instanceof GhostSlot ghostSlot) {
            ItemStack carried = this.getCarried();
            if (clickType == ContainerInput.PICKUP) {
                if (button == 1 || carried.isEmpty()) {
                    ghostSlot.setGhostTemplate(ItemStack.EMPTY);
                } else {
                    ghostSlot.setGhostTemplate(carried.copyWithCount(1));
                }
            } else if (clickType == ContainerInput.SWAP && (button >= 0 && button < 9 || button == Inventory.SLOT_OFFHAND)) {
                ItemStack hotbarStack = player.getInventory().getItem(button);
                ghostSlot.setGhostTemplate(hotbarStack.isEmpty() ? ItemStack.EMPTY : hotbarStack.copyWithCount(1));
            } else if (clickType == ContainerInput.QUICK_MOVE || clickType == ContainerInput.THROW || clickType == ContainerInput.CLONE) {
                ghostSlot.setGhostTemplate(ItemStack.EMPTY);
            }
            if (serverBlockEntity != null) {
                serverBlockEntity.setChanged();
            }
            broadcastChanges();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    public boolean isEnabledFlag() {
        return data.get(0) != 0;
    }

    public MachineState getMachineState() {
        int idx = Math.clamp(data.get(1), 0, MachineState.values().length - 1);
        return MachineState.values()[idx];
    }

    public LockoutReason getLockoutReason() {
        int idx = Math.clamp(data.get(2), 0, LockoutReason.values().length - 1);
        return LockoutReason.values()[idx];
    }

    public float getProgressRatio() {
        int target = data.get(4);
        if (target <= 0) {
            return 0.0f;
        }
        return Math.clamp((float) data.get(3) / (float) target, 0.0f, 1.0f);
    }

    public int getStoredEnergyFe() {
        return Math.max(0, data.get(5));
    }

    public int getMaxEnergyFe() {
        return AutocrafterBlockEntity.MAX_INTERNAL_BUFFER_FE;
    }

    public float getEnergyRatio() {
        return Math.clamp((float) getStoredEnergyFe() / (float) getMaxEnergyFe(), 0.0f, 1.0f);
    }

    public double getVoltageV() {
        return data.get(6);
    }

    public double getCurrentA() {
        return data.get(7) / 10.0;
    }

    public double getFrequencyHz() {
        return data.get(8) / 10.0;
    }

    public int getPatternState() {
        return (data.get(10) >> 8) & 0x3;
    }

    public ItemStack getPreviewResultStack() {
        int rawId = data.get(9);
        int count = data.get(10) & 0xFF;
        if (rawId <= 0 || count <= 0) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.byId(rawId);
        if (item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, count);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0) {
            data.set(0, isEnabledFlag() ? 0 : 1);
            broadcastChanges();
            return true;
        }
        if (id == 1) {
            if (serverBlockEntity != null) {
                serverBlockEntity.clearPattern();
            } else {
                for (int i = 0; i < PATTERN_COUNT; i++) {
                    patternSlots.set(i, ItemResource.EMPTY, 0);
                }
            }
            broadcastChanges();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= 0 && index < PATTERN_COUNT) {
            // Never shift-extract virtual ghost templates into player inventory!
            return ItemStack.EMPTY;
        }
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
