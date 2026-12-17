package de.mts.syscore.platform.block;

import de.mts.syscore.api.MediumType;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity.RemovedStrandItems;
import de.mts.syscore.api.platform.SysCoreCapabilities;
import de.mts.syscore.platform.item.PowerSpliceItem;
import de.mts.syscore.platform.item.WrenchItem;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Pure Electrical & IT Cable Tray ({@code syscore:cable_tray} / {@code Kabelkanal}) routing up to 8
 * discrete, electrically and logically isolated {@code 230V AC} Power and {@code Cat} Data strands.
 *
 * <p>Supports two complementary laying workflows:
 * <ol>
 *     <li><b>Point-to-Point BFS Pulling (`Shift + Right-Click` Point A -> Point B with cable item):</b>
 *         Routes 1 isolated strand along the shortest tray path with lane continuity.</li>
 *     <li><b>Direct Single-Block Placement (`Right-Click` with cable item):</b>
 *         Inserts 1 strand and links 1:1 only to adjacent open ends (`degree <= 1` or Power Muffe).</li>
 * </ol>
 */
public class CableTrayBlock extends AbstractSysCoreBlock {

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    public static final Map<Direction, BooleanProperty> SIDE_PROPERTIES;
    private static final VoxelShape CORE_SHAPE = Block.box(3.0, 2.0, 3.0, 13.0, 9.0, 13.0);
    private static final Map<Direction, VoxelShape> ARM_SHAPES;
    private static final VoxelShape[] SHAPE_CACHE = new VoxelShape[64];

    private record PendingPull(ResourceKey<Level> dimension, BlockPos startPos, Direction startFace, CableMedia media) {
    }

    private static final Map<UUID, PendingPull> PENDING_PULLS = new ConcurrentHashMap<>();

    static {
        EnumMap<Direction, BooleanProperty> props = new EnumMap<>(Direction.class);
        props.put(Direction.DOWN, DOWN);
        props.put(Direction.UP, UP);
        props.put(Direction.NORTH, NORTH);
        props.put(Direction.SOUTH, SOUTH);
        props.put(Direction.WEST, WEST);
        props.put(Direction.EAST, EAST);
        SIDE_PROPERTIES = Map.copyOf(props);

        EnumMap<Direction, VoxelShape> arms = new EnumMap<>(Direction.class);
        arms.put(Direction.DOWN, Block.box(3.0, 0.0, 3.0, 13.0, 4.0, 13.0));
        arms.put(Direction.UP, Block.box(3.0, 9.0, 3.0, 13.0, 16.0, 13.0));
        arms.put(Direction.NORTH, Block.box(3.0, 2.0, 0.0, 13.0, 9.0, 3.0));
        arms.put(Direction.SOUTH, Block.box(3.0, 2.0, 13.0, 13.0, 9.0, 16.0));
        arms.put(Direction.WEST, Block.box(0.0, 2.0, 3.0, 3.0, 9.0, 13.0));
        arms.put(Direction.EAST, Block.box(13.0, 2.0, 3.0, 16.0, 9.0, 13.0));
        ARM_SHAPES = Map.copyOf(arms);

        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = CORE_SHAPE;
            for (Direction dir : Direction.values()) {
                if ((mask & (1 << dir.get3DDataValue())) != 0) {
                    shape = Shapes.or(shape, ARM_SHAPES.get(dir));
                }
            }
            SHAPE_CACHE[mask] = shape;
        }
    }

    private final Supplier<? extends BlockEntityType<CableTrayBlockEntity>> blockEntityType;

    public CableTrayBlock(
            Properties properties,
            Supplier<? extends BlockEntityType<CableTrayBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        registerDefaultState(defaultBlockState()
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction dir : Direction.values()) {
            if (state.getValue(SIDE_PROPERTIES.get(dir))) {
                mask |= (1 << dir.get3DDataValue());
            }
        }
        return SHAPE_CACHE[mask];
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = super.getStateForPlacement(context);
        if (base == null) {
            return null;
        }
        return computeConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide()) {
            BlockState refreshed = computeConnections(state, level, pos);
            if (refreshed != state) {
                level.setBlock(pos, refreshed, Block.UPDATE_ALL);
            }
            if (level.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe) {
                trayBe.pruneBrokenStrandLinks();
            }
        }
        super.onPlace(state, level, pos, oldState, movedByPiston);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            LevelReader level,
            ScheduledTickAccess ticks,
            BlockPos pos,
            Direction directionToNeighbour,
            BlockPos neighbourPos,
            BlockState neighbourState,
            RandomSource random
    ) {
        boolean connect = canConnectSide(level, pos, directionToNeighbour);
        BooleanProperty prop = SIDE_PROPERTIES.get(directionToNeighbour);
        BlockState next = state.getValue(prop) != connect ? state.setValue(prop, connect) : state;
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().execute(() -> {
                if (serverLevel.isLoaded(pos)) {
                    // Only prune broken links when a neighbor is removed — NEVER add ghost branches into empty trays!
                    if (serverLevel.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe) {
                        trayBe.pruneBrokenStrandLinks();
                    }
                    WorldNetworkBridge.recomputeAround(serverLevel, pos);
                }
            });
        }
        return next;
    }

    public BlockState computeConnections(BlockState base, LevelReader level, BlockPos pos) {
        BlockState cur = base;
        for (Direction dir : Direction.values()) {
            cur = cur.setValue(SIDE_PROPERTIES.get(dir), canConnectSide(level, pos, dir));
        }
        return cur;
    }

    public boolean canConnectSide(LevelReader levelReader, BlockPos pos, Direction dir) {
        if (levelReader.getBlockEntity(pos) instanceof CableTrayBlockEntity selfBe && selfBe.isSideDisconnected(dir)) {
            return false;
        }
        BlockPos neighborPos = pos.relative(dir);
        BlockState neighborState = levelReader.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof CableTrayBlock) {
            if (levelReader.getBlockEntity(neighborPos) instanceof CableTrayBlockEntity nbTray
                    && nbTray.isSideDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        if (neighborState.getBlock() instanceof CableConduitBlock conduit) {
            if (conduit.getMediumType() != MediumType.POWER && conduit.getMediumType() != MediumType.DATA) {
                return false;
            }
            if (levelReader.getBlockEntity(neighborPos) instanceof CableConduitBlockEntity nbConduit) {
                return !nbConduit.isSideDisconnected(dir.getOpposite()) && nbConduit.isConnected(dir.getOpposite());
            }
            return false;
        }
        if (levelReader instanceof Level level && levelReader.getBlockEntity(pos) instanceof CableTrayBlockEntity selfBe) {
            // Only open tray housing wall toward a machine if a strand actually exits into that machine!
            if (selfBe.findExternalExitSlot(CableMedia.POWER_230V, dir) >= 0
                    || selfBe.findExternalExitSlot(CableMedia.DATA_COPPER, dir) >= 0) {
                Direction opp = dir.getOpposite();
                return level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, opp) != null
                        || level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, null) != null
                        || level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, opp) != null
                        || level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, null) != null;
            }
        }
        return false;
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (stack.getItem() instanceof WrenchItem || stack.getItem() instanceof PowerSpliceItem) {
            return InteractionResult.PASS;
        }
        if (!(level.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        if (stack.is(ModItems.BASIC_FLUID_PIPE.get())) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.no_fluids"));
            }
            return InteractionResult.SUCCESS;
        }

        net.minecraft.resources.Identifier stackId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean registeredCable = de.mts.syscore.api.conduit.CableTrayRegistry.isPowerCable(stackId);
        CableMedia media = (stack.is(ModItems.POWER_CABLE_230V.get()) || registeredCable)
                ? CableMedia.POWER_230V
                : (stack.is(ModItems.COPPER_DATA_CABLE.get()) ? CableMedia.DATA_COPPER : CableMedia.NONE);
        if (media == CableMedia.NONE) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        Item cableItem = stack.getItem();
        // Mode 1: Shift + Right-Click Point-to-Point BFS Cable Pulling
        if (player.isShiftKeyDown()) {
            PendingPull prev = PENDING_PULLS.get(player.getUUID());
            if (prev == null || !prev.dimension().equals(level.dimension()) || prev.media() != media) {
                if (!trayBe.getBundle().canAddMedia(media)) {
                    player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.full"));
                    return InteractionResult.SUCCESS;
                }
                PENDING_PULLS.put(player.getUUID(), new PendingPull(level.dimension(), pos.immutable(), hitResult.getDirection(), media));
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7f, 1.3f);
                player.sendOverlayMessage(Component.translatable(
                        "diagnostic.syscore.cable_tray.pull_start",
                        pos.getX(), pos.getY(), pos.getZ()
                ));
                return InteractionResult.SUCCESS;
            }
            PENDING_PULLS.remove(player.getUUID());
            if (prev.startPos().equals(pos)) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.pull_cancelled"));
                return InteractionResult.SUCCESS;
            }
            List<BlockPos> path = CableTrayBlockEntity.findShortestTrayPullPath(level, prev.startPos(), pos, media);
            if (path.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.pull_no_path"));
                return InteractionResult.SUCCESS;
            }
            int needed = path.size();
            if (!player.getAbilities().instabuild && countItemInInventory(player.getInventory(), cableItem) < needed) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.pull_not_enough", String.valueOf(needed)));
                return InteractionResult.SUCCESS;
            }
            int lane = CableTrayBlockEntity.commitPulledStrandPath(level, path, media, prev.startFace(), hitResult.getDirection());
            if (lane < 0) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.full"));
                return InteractionResult.SUCCESS;
            }
            if (media == CableMedia.POWER_230V && lane >= 0) {
                for (BlockPos tp : path) {
                    if (level.getBlockEntity(tp) instanceof CableTrayBlockEntity tbe && tbe.getStrand(lane).isPower()) {
                        tbe.setCableItem(lane, registeredCable ? stackId : null);
                    }
                }
            }
            if (!player.getAbilities().instabuild) {
                consumeItemsFromHandAndInventory(player, hand, cableItem, needed);
            }
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.8f, 1.3f);
            player.sendOverlayMessage(Component.translatable(
                    "diagnostic.syscore.cable_tray.pull_done",
                    String.valueOf(needed),
                    String.valueOf(lane + 1)
            ));
            return InteractionResult.SUCCESS;
        }

        // Mode 2: Direct Single-Block Placement (clears any pending pull start)
        PENDING_PULLS.remove(player.getUUID());
        int slot = trayBe.placeSingleStrand(media, hitResult.getDirection());
        if (slot >= 0) {
            if (media == CableMedia.POWER_230V) {
                trayBe.setCableItem(slot, registeredCable ? stackId : null);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7f, 1.25f);
            player.sendOverlayMessage(trayBe.buildStatusMessage());
        } else {
            player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.full"));
        }
        return InteractionResult.SUCCESS;
    }

    private static int countItemInInventory(Inventory inv, Item item) {
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static void consumeItemsFromHandAndInventory(Player player, InteractionHand hand, Item item, int count) {
        int rem = count;
        ItemStack handStack = player.getItemInHand(hand);
        if (handStack.is(item)) {
            int take = Math.min(rem, handStack.getCount());
            handStack.shrink(take);
            rem -= take;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && rem > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(rem, s.getCount());
                s.shrink(take);
                rem -= take;
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe) {
            if (player.isShiftKeyDown()) {
                RemovedStrandItems removed = trayBe.removeLastStrandWithItems();
                if (!removed.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(removed.cableStack());
                    if (!removed.muffeStack().isEmpty()) {
                        player.getInventory().placeItemBackInInventory(removed.muffeStack());
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.1f);
                }
            }
            player.sendOverlayMessage(trayBe.buildStatusMessage());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CableTrayBlockEntity(blockEntityType.get(), pos, state);
    }
}
