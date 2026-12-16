package de.mts.syscore.platform.block;

import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.cabling.DataCableType;
import de.mts.syscore.core.power.VoltageTier;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.item.WrenchItem;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Pure Electrical & IT Cable Tray ({@code syscore:cable_tray} / {@code Kabelkanal}) routing up to 8
 * {@code 230V AC} Power and {@code Cat} Data strands in a single galvanized Industrial Slate U-channel tray.
 * Fluid pipes always run separately and are rejected cleanly with diagnostic feedback.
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
                trayBe.refreshStrandConnectionMasks();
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
                    if (serverLevel.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe) {
                        trayBe.refreshStrandConnectionMasks();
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
                return false; // Never connect to FLUID pipes!
            }
            if (levelReader.getBlockEntity(neighborPos) instanceof CableConduitBlockEntity nbConduit
                    && nbConduit.isSideDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        if (levelReader instanceof Level level) {
            Direction opp = dir.getOpposite();
            return level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, opp) != null
                    || level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, null) != null
                    || level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, opp) != null
                    || level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, null) != null;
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
        if (stack.getItem() instanceof WrenchItem) {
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
        if (stack.is(ModItems.POWER_CABLE_230V.get())) {
            if (!level.isClientSide()) {
                if (trayBe.tryInsertPowerStrand(VoltageTier.AC_230V)) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7f, 1.25f);
                    player.sendOverlayMessage(trayBe.buildStatusMessage());
                } else {
                    player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.full"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(ModItems.COPPER_DATA_CABLE.get())) {
            if (!level.isClientSide()) {
                if (trayBe.tryInsertDataStrand(DataCableType.CAT_5E)) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7f, 1.35f);
                    player.sendOverlayMessage(trayBe.buildStatusMessage());
                } else {
                    player.sendOverlayMessage(Component.translatable("diagnostic.syscore.cable_tray.full"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CableTrayBlockEntity trayBe) {
            if (player.isShiftKeyDown()) {
                ItemStack removed = trayBe.removeLastStrandAsItem();
                if (!removed.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(removed);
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
