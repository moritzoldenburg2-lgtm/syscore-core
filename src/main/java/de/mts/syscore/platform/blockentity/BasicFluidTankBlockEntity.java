package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.platform.item.CryoBucketItem;
import de.mts.syscore.platform.item.ElementItem;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.platform.registry.ModItems;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;

/**
 * BlockEntity for the 16,000 mB Basic Fluid & Gas Tank.
 * Handles liquids, molten metals, cryogenic liquids, and pressurized gases cleanly.
 */
public class BasicFluidTankBlockEntity extends AbstractSysCoreBlockEntity {

    public static final int CAPACITY_MB = 16_000;

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, CAPACITY_MB) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            super.onContentsChanged(index, previousContents);
            setChanged();
            updateBlockStateFlags(getAmountAsInt(0) > 0, false);
            syncToClients();
        }
    };

    public BasicFluidTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public ResourceHandler<FluidResource> getFluidHandler() {
        return tank;
    }

    public FluidResource getStoredFluid() {
        return tank.getResource(0);
    }

    public int getStoredAmountMb() {
        return tank.getAmountAsInt(0);
    }

    public FluidNode getFluidNode(@Nullable Direction side) {
        return new FluidNode() {
            @Override
            public String getNodeId() {
                return "basic_fluid_tank_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
            }

            @Override
            public FluidRole getRole() {
                return FluidRole.PASSIVE_STORAGE;
            }

            @Override
            public String getFluidId() {
                FluidResource res = tank.getResource(0);
                return res.isEmpty() ? "" : BuiltInRegistries.FLUID.getKey(res.getFluid()).toString();
            }

            @Override
            public int getAvailableOrDemandMbPerTick() {
                return tank.getAmountAsInt(0);
            }

            @Override
            public double getPressureBar() {
                return 2.0;
            }

            @Override
            public double getTemperatureK() {
                return 300.0;
            }

            @Override
            public Set<String> getChemicalFlags() {
                return Set.of();
            }

            @Override
            public FluidPipeSpec getPipeSpec() {
                return CableConduitBlockEntity.CORE_FLUID_PIPE_SPEC;
            }
        };
    }

    /**
     * Handles player right-click transfers for Buckets, CryoBuckets, GasCanisters, and Elemental Ampoules.
     */
    public boolean tryInteractWithContainer(Player player, InteractionHand hand, ItemStack stack) {
        return transferWithFluidHandler(tank, player, hand, stack);
    }

    /**
     * Reusable fluid/gas container <-> {@link ResourceHandler} transfer helper shared by {@code BasicFluidTank}
     * and {@code ProcessMachineBlockEntity}.
     */
    public static boolean transferWithFluidHandler(
            ResourceHandler<FluidResource> handler,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (stack.isEmpty()) {
            return false;
        }

        // 1. Reusable Gas Canister (empty -> fill with gas; filled -> drain gas into tank)
        if (stack.getItem() instanceof GasCanisterItem) {
            FluidStack storedGas = GasCanisterItem.getStoredFluid(stack);
            if (storedGas.isEmpty()) {
                // Fill empty gas canister with up to 1000 mB of stored GAS fluid
                for (int slot = 0; slot < handler.size(); slot++) {
                    FluidResource res = handler.getResource(slot);
                    if (res.isEmpty() || ElementRegistry.findElementForGasFluid(res.getFluid()).isEmpty()) {
                        continue;
                    }
                    if (!player.level().isClientSide()) {
                        try (Transaction tx = Transaction.openRoot()) {
                            int extracted = handler.extract(slot, res, FluidUnits.BUCKET_MB, tx);
                            if (extracted > 0) {
                                tx.commit();
                                ItemStack filled = GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), res.getFluid(), extracted);
                                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
                                player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.5f);
                                return true;
                            }
                        }
                    } else {
                        return true;
                    }
                }
                return false;
            } else {
                // Empty gas canister into tank
                FluidResource gasRes = FluidResource.of(storedGas);
                if (!player.level().isClientSide()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int inserted = handler.insert(gasRes, storedGas.getAmount(), tx);
                        if (inserted > 0) {
                            tx.commit();
                            int left = storedGas.getAmount() - inserted;
                            ItemStack replacement = left > 0
                                    ? GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), storedGas.getFluid(), left)
                                    : new ItemStack(ModItems.GAS_CANISTER.get());
                            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, replacement));
                            player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.2f);
                            return true;
                        }
                    }
                    return false;
                }
                return true;
            }
        }

        // 2. Empty Vanilla Bucket -> extract 1000 mB of non-gas liquid (Standard Bucket or CryoBucket)
        if (stack.is(Items.BUCKET)) {
            for (int slot = 0; slot < handler.size(); slot++) {
                FluidResource res = handler.getResource(slot);
                if (res.isEmpty() || handler.getAmountAsLong(slot) < FluidUnits.BUCKET_MB) {
                    continue;
                }
                Fluid fluid = res.getFluid();
                if (ElementRegistry.findElementForGasFluid(fluid).isPresent()) {
                    continue; // Gases require Gas Canister, never open buckets!
                }
                Item bucketItem = fluid.getBucket();
                if (bucketItem == Items.AIR) {
                    continue;
                }
                if (!player.level().isClientSide()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int extracted = handler.extract(slot, res, FluidUnits.BUCKET_MB, tx);
                        if (extracted == FluidUnits.BUCKET_MB) {
                            tx.commit();
                            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(bucketItem)));
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.8f, 1.0f);
                            return true;
                        }
                    }
                } else {
                    return true;
                }
            }
            return false;
        }

        // 3. Filled BucketItem or CryoBucketItem -> insert 1000 mB into tank
        Fluid bucketFluid = Fluids.EMPTY;
        if (stack.getItem() instanceof BucketItem bi) {
            bucketFluid = bi.getContent();
        } else if (stack.getItem() instanceof CryoBucketItem cbi) {
            bucketFluid = cbi.getFluid();
        }
        if (bucketFluid != Fluids.EMPTY) {
            FluidResource res = FluidResource.of(bucketFluid);
            if (!player.level().isClientSide()) {
                try (Transaction tx = Transaction.openRoot()) {
                    int inserted = handler.insert(res, FluidUnits.BUCKET_MB, tx);
                    if (inserted == FluidUnits.BUCKET_MB) {
                        tx.commit();
                        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                        player.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8f, 1.0f);
                        return true;
                    }
                }
                return false;
            }
            return true;
        }

        // 4. Empty Ampoule -> fill 250 mB into sealed <element>_ampoule
        if (stack.is(ModItems.EMPTY_AMPOULE.get())) {
            for (int slot = 0; slot < handler.size(); slot++) {
                FluidResource res = handler.getResource(slot);
                if (res.isEmpty() || handler.getAmountAsLong(slot) < FluidUnits.AMPOULE_MB) {
                    continue;
                }
                Optional<Item> filledAmpoule = resolveFilledAmpouleForFluid(res.getFluid());
                if (filledAmpoule.isEmpty()) {
                    continue;
                }
                if (!player.level().isClientSide()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int extracted = handler.extract(slot, res, FluidUnits.AMPOULE_MB, tx);
                        if (extracted == FluidUnits.AMPOULE_MB) {
                            tx.commit();
                            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(filledAmpoule.get())));
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 1.2f);
                            return true;
                        }
                    }
                } else {
                    return true;
                }
            }
            return false;
        }

        // 5. Filled Elemental Ampoule (<element>_ampoule) -> empty 250 mB into tank
        if (stack.getItem() instanceof ElementItem ei && ei.getForm() == ElementForm.AMPOULE) {
            Optional<Fluid> ampouleFluid = resolveFluidForAmpouleElement(ei.getElement());
            if (ampouleFluid.isPresent()) {
                FluidResource res = FluidResource.of(ampouleFluid.get());
                if (!player.level().isClientSide()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int inserted = handler.insert(res, FluidUnits.AMPOULE_MB, tx);
                        if (inserted == FluidUnits.AMPOULE_MB) {
                            tx.commit();
                            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(ModItems.EMPTY_AMPOULE.get())));
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8f, 1.2f);
                            return true;
                        }
                    }
                    return false;
                }
                return true;
            }
        }

        return false;
    }

    /**
     * Transfers fluid/gas between a cursor-carried container stack in a GUI menu and a specific {@code slot}
     * of {@code handler} (e.g. clicking Output Tank 3 in {@code ProcessMachineScreen} with an Empty Gas Canister
     * to extract Argon specifically).
     */
    public static Optional<ItemStack> transferCarriedWithSlot(
            ResourceHandler<FluidResource> handler,
            int slot,
            Player player,
            boolean allowInsert,
            boolean allowExtract,
            ItemStack carried
    ) {
        if (carried.isEmpty() || slot < 0 || slot >= handler.size()) {
            return Optional.empty();
        }
        // 1. Gas Canister
        if (carried.getItem() instanceof GasCanisterItem) {
            FluidStack storedGas = GasCanisterItem.getStoredFluid(carried);
            if (storedGas.isEmpty() && allowExtract) {
                FluidResource res = handler.getResource(slot);
                if (res.isEmpty() || ElementRegistry.findElementForGasFluid(res.getFluid()).isEmpty()) {
                    return Optional.empty();
                }
                try (Transaction tx = Transaction.openRoot()) {
                    int extracted = handler.extract(slot, res, FluidUnits.BUCKET_MB, tx);
                    if (extracted > 0) {
                        tx.commit();
                        ItemStack filled = GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), res.getFluid(), extracted);
                        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.5f);
                        return Optional.of(replaceOneCarried(player, carried, filled));
                    }
                }
                return Optional.empty();
            } else if (!storedGas.isEmpty() && allowInsert) {
                FluidResource gasRes = FluidResource.of(storedGas);
                try (Transaction tx = Transaction.openRoot()) {
                    int inserted = handler.insert(slot, gasRes, storedGas.getAmount(), tx);
                    if (inserted > 0) {
                        tx.commit();
                        int left = storedGas.getAmount() - inserted;
                        ItemStack replacement = left > 0
                                ? GasCanisterItem.createFilled(ModItems.GAS_CANISTER.get(), storedGas.getFluid(), left)
                                : new ItemStack(ModItems.GAS_CANISTER.get());
                        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.2f);
                        return Optional.of(replaceOneCarried(player, carried, replacement));
                    }
                }
                return Optional.empty();
            }
        }
        // 2. Empty Bucket
        if (carried.is(Items.BUCKET) && allowExtract) {
            FluidResource res = handler.getResource(slot);
            if (!res.isEmpty() && handler.getAmountAsLong(slot) >= FluidUnits.BUCKET_MB
                    && ElementRegistry.findElementForGasFluid(res.getFluid()).isEmpty()) {
                Item bucketItem = res.getFluid().getBucket();
                if (bucketItem != Items.AIR) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int extracted = handler.extract(slot, res, FluidUnits.BUCKET_MB, tx);
                        if (extracted == FluidUnits.BUCKET_MB) {
                            tx.commit();
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.8f, 1.0f);
                            return Optional.of(replaceOneCarried(player, carried, new ItemStack(bucketItem)));
                        }
                    }
                }
            }
            return Optional.empty();
        }
        // 3. Filled Bucket / CryoBucket
        Fluid bucketFluid = Fluids.EMPTY;
        if (carried.getItem() instanceof BucketItem bi) {
            bucketFluid = bi.getContent();
        } else if (carried.getItem() instanceof CryoBucketItem cbi) {
            bucketFluid = cbi.getFluid();
        }
        if (bucketFluid != Fluids.EMPTY && allowInsert) {
            FluidResource res = FluidResource.of(bucketFluid);
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = handler.insert(slot, res, FluidUnits.BUCKET_MB, tx);
                if (inserted == FluidUnits.BUCKET_MB) {
                    tx.commit();
                    player.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8f, 1.0f);
                    return Optional.of(replaceOneCarried(player, carried, new ItemStack(Items.BUCKET)));
                }
            }
            return Optional.empty();
        }
        // 4. Empty Ampoule
        if (carried.is(ModItems.EMPTY_AMPOULE.get()) && allowExtract) {
            FluidResource res = handler.getResource(slot);
            if (!res.isEmpty() && handler.getAmountAsLong(slot) >= FluidUnits.AMPOULE_MB) {
                Optional<Item> filledAmpoule = resolveFilledAmpouleForFluid(res.getFluid());
                if (filledAmpoule.isPresent()) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int extracted = handler.extract(slot, res, FluidUnits.AMPOULE_MB, tx);
                        if (extracted == FluidUnits.AMPOULE_MB) {
                            tx.commit();
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 1.2f);
                            return Optional.of(replaceOneCarried(player, carried, new ItemStack(filledAmpoule.get())));
                        }
                    }
                }
            }
            return Optional.empty();
        }
        // 5. Filled Ampoule
        if (carried.getItem() instanceof ElementItem ei && ei.getForm() == ElementForm.AMPOULE && allowInsert) {
            Optional<Fluid> ampouleFluid = resolveFluidForAmpouleElement(ei.getElement());
            if (ampouleFluid.isPresent()) {
                FluidResource res = FluidResource.of(ampouleFluid.get());
                try (Transaction tx = Transaction.openRoot()) {
                    int inserted = handler.insert(slot, res, FluidUnits.AMPOULE_MB, tx);
                    if (inserted == FluidUnits.AMPOULE_MB) {
                        tx.commit();
                        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8f, 1.2f);
                        return Optional.of(replaceOneCarried(player, carried, new ItemStack(ModItems.EMPTY_AMPOULE.get())));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static ItemStack replaceOneCarried(Player player, ItemStack carried, ItemStack resultSingle) {
        if (player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(resultSingle);
            return carried;
        }
        if (carried.getCount() <= 1) {
            return resultSingle;
        }
        ItemStack rem = carried.copy();
        rem.shrink(1);
        player.getInventory().placeItemBackInInventory(resultSingle);
        return rem;
    }

    private static Optional<Fluid> resolveFluidForAmpouleElement(ChemicalElement element) {
        if (element.has(ElementForm.LIQUID_RT)) {
            return ElementRegistry.getFluidEntry(element, ElementForm.LIQUID_RT).map(e -> e.source().get());
        }
        if (element.has(ElementForm.MOLTEN)) {
            return ElementRegistry.getFluidEntry(element, ElementForm.MOLTEN).map(e -> e.source().get());
        }
        return Optional.empty();
    }

    private static Optional<Item> resolveFilledAmpouleForFluid(Fluid fluid) {
        for (ChemicalElement el : ChemicalElement.values()) {
            if (!el.has(ElementForm.AMPOULE)) {
                continue;
            }
            Optional<Fluid> expected = resolveFluidForAmpouleElement(el);
            if (expected.isPresent() && expected.get() == fluid) {
                return Optional.of(ElementRegistry.getItem(el, ElementForm.AMPOULE).asItem());
            }
        }
        return Optional.empty();
    }

    public Component buildStatusMessage() {
        FluidResource res = tank.getResource(0);
        int amt = tank.getAmountAsInt(0);
        if (res.isEmpty() || amt <= 0) {
            return Component.translatable("diagnostic.syscore.tank_empty", String.valueOf(CAPACITY_MB));
        }
        FluidStack fs = res.toStack(amt);
        return Component.translatable(
                "diagnostic.syscore.tank_status",
                fs.getHoverName(),
                String.valueOf(amt),
                String.valueOf(CAPACITY_MB)
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("FluidTank"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("FluidTank").ifPresent(tank::deserialize);
    }
}
