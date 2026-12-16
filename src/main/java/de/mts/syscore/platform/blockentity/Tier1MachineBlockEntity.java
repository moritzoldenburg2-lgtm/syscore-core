package de.mts.syscore.platform.blockentity;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.machine.Tier1MachineLogic;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.platform.audio.MachineAudioHook;
import de.mts.syscore.platform.block.Tier1MachineBlock;
import de.mts.syscore.platform.menu.Tier1MachineMenu;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * BlockEntity adapter wrapping {@link Tier1MachineLogic}, exposing an {@link ItemStacksResourceHandler}
 * (2 input slots + 2 output slots), ContainerData telemetry sync, audio/VFX transition hooks,
 * and ValueInput/ValueOutput persistence.
 */
public class Tier1MachineBlockEntity extends AbstractSysCoreBlockEntity implements MenuProvider {

    public static final int SLOT_COUNT = 4; // 0-1 input, 2-3 output

    private final Tier1MachineType machineType;
    private final Tier1MachineLogic logic;
    private final @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier;
    private final ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(SLOT_COUNT);

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(logic.getProgressTicks());
                case 1 -> logic.getTargetTicks();
                case 2 -> logic.getMachineState().ordinal();
                case 3 -> logic.getLockoutReason().ordinal();
                case 4 -> (int) Math.round(lastVoltageV);
                case 5 -> (int) Math.round(lastCurrentA * 10.0);
                case 6 -> (int) Math.round(logic.getLastFrequencyHz() * 10.0);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative telemetry
        }

        @Override
        public int getCount() {
            return Tier1MachineMenu.DATA_COUNT;
        }
    };

    public Tier1MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        this(
                type,
                pos,
                blockState,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb.getMachineType() : Tier1MachineType.CRUSHER,
                blockState.getBlock() instanceof Tier1MachineBlock mb ? mb::getMenuType : null
        );
    }

    public Tier1MachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState blockState,
            Tier1MachineType machineType,
            @Nullable Supplier<? extends MenuType<Tier1MachineMenu>> menuTypeSupplier
    ) {
        super(type, pos, blockState);
        this.machineType = machineType;
        this.menuTypeSupplier = menuTypeSupplier;
        this.logic = new Tier1MachineLogic(
                machineType.getId() + "_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ(),
                machineType
        );
    }

    public Tier1MachineType getMachineType() {
        return machineType;
    }

    public Tier1MachineLogic getLogic() {
        return logic;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return inventory;
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public void applyPowerSolveResult(PowerSolveResult result) {
        MachineState previous = logic.getMachineState();
        logic.applyPowerState(result);
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.machineState = logic.getMachineState();
        this.lockoutReason = logic.getLockoutReason();

        updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);

        if (level != null && !level.isClientSide() && previous != this.machineState) {
            MachineAudioHook.onStateTransition(level, worldPosition, previous, this.machineState, result.busFrequencyHz());
            if (level instanceof ServerLevel serverLevel
                    && (this.machineState == MachineState.LOCKOUT || this.machineState == MachineState.TRIPPED)) {
                VfxEventType vfx = (this.lockoutReason == LockoutReason.OVERCURRENT)
                        ? VfxEventType.ELECTRICAL_ARC
                        : VfxEventType.OVERLOAD_SMOKE;
                VfxDispatcher.dispatch(serverLevel, worldPosition, vfx, 1.0f);
            }
        }
        setChanged();
    }

    /**
     * Advances active Tier-1 recipe processing on the server using Tier1MachineLogic.advanceWork()
     * with cached Zero-Tick frequency speed/efficiency factors.
     */
    public void serverTick() {
        if (level == null || level.isClientSide()) {
            return;
        }
        if (lastVoltageV < 360.0 || lockoutReason != LockoutReason.NONE || !logic.isEnabled()) {
            return;
        }
        java.util.Map<String, Integer> inputs = collectInputCounts();
        java.util.Map<String, Integer> outputs = new java.util.LinkedHashMap<>();
        MachineState prev = logic.getMachineState();

        boolean completed = logic.advanceWork(1.0, inputs, outputs, de.mts.syscore.core.recipe.RecipeRegistry.getInstance());
        this.machineState = logic.getMachineState();

        if (completed && !outputs.isEmpty()) {
            java.util.Optional<de.mts.syscore.core.recipe.BlueprintRecipe> finished =
                    de.mts.syscore.core.recipe.RecipeRegistry.getInstance().findBestMatch(
                            machineType.getId(),
                            collectInputCounts(),
                            logic.getAssignedRecipeId()
                    );
            if (finished.isPresent() && canFitOutputs(finished.get())) {
                consumeRecipeInputs(finished.get());
                insertRecipeOutputs(finished.get());
                setChanged();
            }
        }
        if (prev != this.machineState) {
            updateBlockStateFlags(this.machineState == MachineState.RUNNING, this.lockoutReason != LockoutReason.NONE);
            setChanged();
        }
    }

    private java.util.Map<String, Integer> collectInputCounts() {
        java.util.Map<String, Integer> map = new java.util.HashMap<>();
        for (int i = 0; i < 2; i++) {
            ItemResource res = inventory.getResource(i);
            int amt = (int) inventory.getAmountAsLong(i);
            if (!res.isEmpty() && amt > 0) {
                String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
                map.merge(id, amt, Integer::sum);
            }
        }
        return map;
    }

    private boolean canFitOutputs(de.mts.syscore.core.recipe.BlueprintRecipe recipe) {
        for (var entry : recipe.itemOutputs().entrySet()) {
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(entry.getKey());
            if (id == null) {
                return false;
            }
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
            if (item == net.minecraft.world.item.Items.AIR) {
                return false;
            }
            int needed = entry.getValue();
            boolean fits = false;
            for (int slot = 2; slot < SLOT_COUNT; slot++) {
                ItemResource existing = inventory.getResource(slot);
                int count = (int) inventory.getAmountAsLong(slot);
                if (existing.isEmpty() || (existing.getItem() == item && count + needed <= 64)) {
                    fits = true;
                    break;
                }
            }
            if (!fits) {
                return false;
            }
        }
        return true;
    }

    private void consumeRecipeInputs(de.mts.syscore.core.recipe.BlueprintRecipe recipe) {
        for (var entry : recipe.itemInputs().entrySet()) {
            int remaining = entry.getValue();
            for (int i = 0; i < 2 && remaining > 0; i++) {
                ItemResource res = inventory.getResource(i);
                int amt = (int) inventory.getAmountAsLong(i);
                if (!res.isEmpty() && amt > 0) {
                    String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
                    if (id.equals(entry.getKey())) {
                        int take = Math.min(amt, remaining);
                        int next = amt - take;
                        inventory.set(i, next > 0 ? res : ItemResource.EMPTY, next);
                        remaining -= take;
                    }
                }
            }
        }
    }

    private void insertRecipeOutputs(de.mts.syscore.core.recipe.BlueprintRecipe recipe) {
        for (var entry : recipe.itemOutputs().entrySet()) {
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(entry.getKey());
            if (id == null) {
                continue;
            }
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
            if (item == net.minecraft.world.item.Items.AIR) {
                continue;
            }
            ItemResource outRes = ItemResource.of(item);
            int remaining = entry.getValue();
            for (int slot = 2; slot < SLOT_COUNT && remaining > 0; slot++) {
                ItemResource existing = inventory.getResource(slot);
                int count = (int) inventory.getAmountAsLong(slot);
                if (existing.isEmpty()) {
                    inventory.set(slot, outRes, remaining);
                    remaining = 0;
                } else if (existing.getItem() == item && count < 64) {
                    int add = Math.min(64 - count, remaining);
                    inventory.set(slot, outRes, count + add);
                    remaining -= add;
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.syscore." + machineType.getId());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (menuTypeSupplier == null) {
            return null;
        }
        return new Tier1MachineMenu(menuTypeSupplier.get(), containerId, playerInventory, inventory, containerData);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.serialize(output.child("Inventory"));
        output.putDouble("LastVoltageV", lastVoltageV);
        output.putDouble("LastCurrentA", lastCurrentA);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::deserialize);
        this.lastVoltageV = input.getDoubleOr("LastVoltageV", 0.0);
        this.lastCurrentA = input.getDoubleOr("LastCurrentA", 0.0);
        this.logic.setEnabled(this.enabled);
    }
}
