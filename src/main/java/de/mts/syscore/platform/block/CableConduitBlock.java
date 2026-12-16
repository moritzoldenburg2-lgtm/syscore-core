package de.mts.syscore.platform.block;

import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.Vec3;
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
 * Multi-medium 3D conduit block supporting:
 * <ul>
 *     <li>{@code POWER} (230V AC): strict end-to-end (`degree <= 2`), expandable to 6-way via {@code power_splice_muffe}.</li>
 *     <li>{@code DATA} (1 Gbps Copper): strict point-to-point (`degree <= 2`, no Muffen, no loops).</li>
 *     <li>{@code FLUID} (Basic Fluid Pipe): 6-way manifold fluid/gas pipe.</li>
 * </ul>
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

    /** Transient server-side placement face hint so freshly placed cables prioritize the clicked block face. */
    private static final ThreadLocal<Direction> PLACEMENT_ATTACH_HINT = new ThreadLocal<>();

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
        if (mediumType == MediumType.POWER || mediumType == MediumType.DATA) {
            PLACEMENT_ATTACH_HINT.set(context.getClickedFace().getOpposite());
            return base;
        }
        return computeConnections(base, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        Direction hint = PLACEMENT_ATTACH_HINT.get();
        PLACEMENT_ATTACH_HINT.remove();
        if (!level.isClientSide() && !oldState.is(state.getBlock())) {
            if (mediumType == MediumType.POWER || mediumType == MediumType.DATA) {
                if (level.getBlockEntity(pos) instanceof CableConduitBlockEntity cableBe) {
                    cableBe.bindCableConnections(hint);
                }
            } else {
                BlockState refreshed = computeConnections(state, level, pos);
                if (refreshed != state) {
                    level.setBlock(pos, refreshed, Block.UPDATE_ALL);
                }
            }
        }
        super.onPlace(state, level, pos, oldState, movedByPiston);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && (mediumType == MediumType.POWER || mediumType == MediumType.DATA)) {
            if (level.getBlockEntity(pos) instanceof CableConduitBlockEntity cableBe) {
                cableBe.bindCableConnections(null);
            }
        }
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
        if (mediumType == MediumType.POWER || mediumType == MediumType.DATA) {
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.getServer().execute(() -> {
                    if (serverLevel.isLoaded(pos) && serverLevel.getBlockEntity(pos) instanceof CableConduitBlockEntity cableBe) {
                        cableBe.bindCableConnections(directionToNeighbour);
                        WorldNetworkBridge.recomputeAround(serverLevel, pos);
                    }
                });
            }
            return computeConnections(state, level, pos);
        }

        boolean connect = canConnectFluidPipeSide(level, pos, directionToNeighbour);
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
        if (mediumType == MediumType.POWER || mediumType == MediumType.DATA) {
            if (level.getBlockEntity(pos) instanceof CableConduitBlockEntity cableBe) {
                int mask = cableBe.getConnectionMask();
                for (Direction dir : Direction.values()) {
                    cur = cur.setValue(SIDE_PROPERTIES.get(dir), (mask & (1 << dir.get3DDataValue())) != 0);
                }
            }
            return cur;
        }
        for (Direction dir : Direction.values()) {
            cur = cur.setValue(SIDE_PROPERTIES.get(dir), canConnectFluidPipeSide(level, pos, dir));
        }
        return cur;
    }

    public boolean canConnectFluidPipeSide(LevelReader levelReader, BlockPos pos, Direction dir) {
        if (levelReader.getBlockEntity(pos) instanceof CableConduitBlockEntity selfBe && selfBe.isSideDisconnected(dir)) {
            return false;
        }
        BlockPos neighborPos = pos.relative(dir);
        BlockState neighborState = levelReader.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof CableConduitBlock neighborConduit) {
            if (neighborConduit.mediumType != MediumType.FLUID) {
                return false;
            }
            if (levelReader.getBlockEntity(neighborPos) instanceof CableConduitBlockEntity neighborBe
                    && neighborBe.isSideDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        if (neighborState.getBlock() instanceof CableTrayBlock) {
            return false;
        }
        if (levelReader instanceof Level level) {
            Direction opp = dir.getOpposite();
            if (level.getBlockEntity(neighborPos) instanceof de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity pm) {
                return pm.getFluidHandler(opp) != null;
            }
            return level.getCapability(SysCoreCapabilities.FLUID_NODE, neighborPos, opp) != null
                    || level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, opp) != null
                    || level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, null) != null;
        }
        return false;
    }

    public static Direction resolveHitArmOrFace(Vec3 localHit, Direction fallbackFace) {
        double dx = localHit.x - 0.5;
        double dy = localHit.y - 0.5;
        double dz = localHit.z - 0.5;
        double threshold = 3.0 / 16.0;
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
            if (lvl instanceof ServerLevel serverLevel && be instanceof CableConduitBlockEntity pipeBe) {
                pipeBe.serverFluidTick(serverLevel);
            }
        };
    }
}
