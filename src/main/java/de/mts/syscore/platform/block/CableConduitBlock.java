package de.mts.syscore.platform.block;

import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Multi-medium 3D 6-way conduit block supporting POWER (400V 3-phase), DATA (1Gbps copper), and FLUID (basic pipe).
 * Uses a compact 6x6x6 core hitbox plus per-direction connection arms, individually toggleable via {@code syscore:wrench}.
 */
public class CableConduitBlock extends AbstractSysCoreBlock {

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    public static final Map<Direction, BooleanProperty> SIDE_PROPERTIES;
    private static final VoxelShape CORE_SHAPE = Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0);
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
        arms.put(Direction.DOWN, Block.box(5.0, 0.0, 5.0, 11.0, 5.0, 11.0));
        arms.put(Direction.UP, Block.box(5.0, 11.0, 5.0, 11.0, 16.0, 11.0));
        arms.put(Direction.NORTH, Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 5.0));
        arms.put(Direction.SOUTH, Block.box(5.0, 5.0, 11.0, 11.0, 11.0, 16.0));
        arms.put(Direction.WEST, Block.box(0.0, 5.0, 5.0, 5.0, 11.0, 11.0));
        arms.put(Direction.EAST, Block.box(11.0, 5.0, 5.0, 16.0, 11.0, 11.0));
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

    private final MediumType mediumType;
    private final Supplier<? extends BlockEntityType<CableConduitBlockEntity>> blockEntityType;

    public CableConduitBlock(
            Properties properties,
            MediumType mediumType,
            Supplier<? extends BlockEntityType<CableConduitBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.mediumType = Objects.requireNonNull(mediumType, "mediumType");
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

    public MediumType getMediumType() {
        return mediumType;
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
        if (state.getValue(prop) != connect) {
            BlockState next = state.setValue(prop, connect);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.getServer().execute(() -> {
                    if (serverLevel.isLoaded(pos)) {
                        WorldNetworkBridge.recomputeAround(serverLevel, pos);
                    }
                });
            }
            return next;
        }
        return state;
    }

    public BlockState computeConnections(BlockState base, LevelReader level, BlockPos pos) {
        BlockState cur = base;
        for (Direction dir : Direction.values()) {
            cur = cur.setValue(SIDE_PROPERTIES.get(dir), canConnectSide(level, pos, dir));
        }
        return cur;
    }

    public boolean canConnectSide(LevelReader levelReader, BlockPos pos, Direction dir) {
        if (levelReader.getBlockEntity(pos) instanceof CableConduitBlockEntity selfBe && selfBe.isSideDisconnected(dir)) {
            return false;
        }
        BlockPos neighborPos = pos.relative(dir);
        BlockState neighborState = levelReader.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof CableConduitBlock neighborConduit) {
            if (neighborConduit.mediumType != this.mediumType) {
                return false;
            }
            if (levelReader.getBlockEntity(neighborPos) instanceof CableConduitBlockEntity neighborBe
                    && neighborBe.isSideDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        if (neighborState.getBlock() instanceof CableTrayBlock) {
            if (this.mediumType != MediumType.POWER && this.mediumType != MediumType.DATA) {
                return false;
            }
            if (levelReader.getBlockEntity(neighborPos) instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity trayBe
                    && trayBe.isSideDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        if (levelReader instanceof Level level) {
            Direction opp = dir.getOpposite();
            return switch (this.mediumType) {
                case POWER -> level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, opp) != null
                        || (!(neighborState.getBlock() instanceof CableTrayBlock)
                        && level.getCapability(SysCoreCapabilities.POWER_NODE, neighborPos, null) != null);
                case DATA -> level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, opp) != null
                        || (!(neighborState.getBlock() instanceof CableTrayBlock)
                        && level.getCapability(SysCoreCapabilities.DATA_NODE, neighborPos, null) != null);
                case FLUID -> level.getCapability(SysCoreCapabilities.FLUID_NODE, neighborPos, opp) != null
                        || level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, opp) != null
                        || level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, null) != null;
                case ITEM -> level.getCapability(Capabilities.Item.BLOCK, neighborPos, opp) != null;
            };
        }
        return false;
    }

    /**
     * Resolves which directional arm (or face) a player clicked on this conduit so the Wrench toggles the intended side.
     */
    public static Direction resolveHitArmOrFace(net.minecraft.world.phys.Vec3 localHit, Direction fallbackFace) {
        double dx = localHit.x - 0.5;
        double dy = localHit.y - 0.5;
        double dz = localHit.z - 0.5;
        double threshold = 3.0 / 16.0; // outside 6x6x6 core ([5..11]/16 => +/-3/16 from center)
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        if (ax > threshold || ay > threshold || az > threshold) {
            if (ax >= ay && ax >= az) {
                return dx > 0 ? Direction.EAST : Direction.WEST;
            }
            if (ay >= ax && ay >= az) {
                return dy > 0 ? Direction.UP : Direction.DOWN;
            }
            return dz > 0 ? Direction.SOUTH : Direction.NORTH;
        }
        return fallbackFace;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CableConduitBlockEntity(blockEntityType.get(), pos, state, mediumType);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type
    ) {
        if (level.isClientSide() || mediumType != MediumType.FLUID || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel serverLevel && be instanceof CableConduitBlockEntity conduitBe) {
                conduitBe.serverFluidTick(serverLevel);
            }
        };
    }
}
