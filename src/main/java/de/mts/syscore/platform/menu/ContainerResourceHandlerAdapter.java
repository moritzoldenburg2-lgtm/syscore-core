package de.mts.syscore.platform.menu;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;

import java.util.Objects;

/**
 * Transaction-safe NeoForge 26.1.2 {@link ResourceHandler} adapter wrapping a Vanilla {@link Container}
 * (specifically enabling per-player {@code PlayerEnderChestContainer} access on the Extended Workbench).
 */
public final class ContainerResourceHandlerAdapter implements ResourceHandler<ItemResource> {

    private final Container container;

    public ContainerResourceHandlerAdapter(Container container) {
        this.container = Objects.requireNonNull(container, "container");
    }

    private final class SlotJournal extends SnapshotJournal<ItemStack> {
        private final int slot;

        private SlotJournal(int slot) {
            this.slot = slot;
        }

        @Override
        protected ItemStack createSnapshot() {
            return container.getItem(slot).copy();
        }

        @Override
        protected void revertToSnapshot(ItemStack snapshot) {
            container.setItem(slot, snapshot);
        }

        @Override
        protected void onRootCommit(ItemStack originalState) {
            container.setChanged();
        }
    }

    @Override
    public int size() {
        return container.getContainerSize();
    }

    @Override
    public ItemResource getResource(int index) {
        if (index < 0 || index >= size()) return ItemResource.EMPTY;
        ItemStack st = container.getItem(index);
        return st.isEmpty() ? ItemResource.EMPTY : ItemResource.of(st);
    }

    @Override
    public long getAmountAsLong(int index) {
        if (index < 0 || index >= size()) return 0L;
        ItemStack st = container.getItem(index);
        return st.isEmpty() ? 0L : st.getCount();
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        if (index < 0 || index >= size()) return 0L;
        if (resource == null || resource.isEmpty()) {
            return container.getMaxStackSize();
        }
        return Math.min(container.getMaxStackSize(), resource.toStack(1).getMaxStackSize());
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        if (index < 0 || index >= size() || resource == null || resource.isEmpty()) {
            return false;
        }
        return container.canPlaceItem(index, resource.toStack(1));
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= size() || resource == null || resource.isEmpty() || amount <= 0 || !isValid(index, resource)) {
            return 0;
        }
        ItemStack existing = container.getItem(index);
        int maxCap = (int) getCapacityAsLong(index, resource);
        if (existing.isEmpty()) {
            int put = Math.min(maxCap, amount);
            if (put > 0) {
                new SlotJournal(index).updateSnapshots(transaction);
                container.setItem(index, resource.toStack(put));
            }
            return put;
        }
        if (ItemResource.of(existing).equals(resource) && existing.getCount() < maxCap) {
            int add = Math.min(maxCap - existing.getCount(), amount);
            if (add > 0) {
                new SlotJournal(index).updateSnapshots(transaction);
                ItemStack updated = existing.copy();
                updated.grow(add);
                container.setItem(index, updated);
            }
            return add;
        }
        return 0;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= size() || resource == null || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        ItemStack existing = container.getItem(index);
        if (existing.isEmpty() || !ItemResource.of(existing).equals(resource)) {
            return 0;
        }
        int take = Math.min(existing.getCount(), amount);
        if (take > 0) {
            new SlotJournal(index).updateSnapshots(transaction);
            ItemStack updated = existing.copy();
            updated.shrink(take);
            container.setItem(index, updated.isEmpty() ? ItemStack.EMPTY : updated);
        }
        return take;
    }
}
