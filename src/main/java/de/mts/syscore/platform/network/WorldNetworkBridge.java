package de.mts.syscore.platform.network;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataLinkSpec;
import de.mts.syscore.core.data.DataNetworkSolver;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.SwitchNode;
import de.mts.syscore.core.fluid.FluidNetworkSolver;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.fluid.FluidPipeSpec;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph.LayerKey;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNetworkSolver;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.TrayStrand;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.capability.SysCoreCapabilities.DataNetworkListener;
import de.mts.syscore.platform.capability.SysCoreCapabilities.PowerNetworkListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Event-driven Zero-Tick World Network Bridge for all 3 SysCore media (230V/400V Power, 1 Gbps Data, and Fluid/Gas Pipes).
 *
 * <p>Traverses {@code (BlockPos, slotIndex)} pairs (`NetVertex`) so up to 8 completely isolated Power or Data circuits
 * can run side-by-side through the same {@link CableTrayBlockEntity} without merging or ticking at runtime.
 */
public final class WorldNetworkBridge {

    private static final int MAX_BFS_NODES = 512;
    private static final String POWER_LAYER = "power_230v";
    private static final String DATA_LAYER = "data_1gbps";
    private static final String FLUID_LAYER = "fluid_pipe";

    public static final PowerSpec CORE_CABLE_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

    public static final DataLinkSpec CORE_DATA_SPEC = new DataLinkSpec(
            SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS,
            0.2,
            64,
            Set.of()
    );

    /**
     * Discrete topology vertex: {@code slot} is `0..7` inside a {@link CableTrayBlockEntity}, or `-1` for all other blocks.
     */
    private record NetVertex(BlockPos pos, int slot) {
        NetVertex {
            pos = pos.immutable();
        }
    }

    public record NetworkStats(
            int powerNetworks,
            int dataNetworks,
            int fluidNetworks,
            int activeLockouts
    ) {
    }

    private static final Map<ServerLevel, Set<BlockPos>> LOADED_BLOCK_ENTITIES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private WorldNetworkBridge() {
    }

    public static void trackLoadedBlockEntity(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        Set<BlockPos> set = LOADED_BLOCK_ENTITIES.computeIfAbsent(
                level, k -> java.util.Collections.synchronizedSet(new LinkedHashSet<>()));
        set.add(pos.immutable());
    }

    public static void untrackLoadedBlockEntity(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        Set<BlockPos> set = LOADED_BLOCK_ENTITIES.get(level);
        if (set != null) {
            set.remove(pos);
        }
    }

    private static List<BlockPos> snapshotLoadedPositions(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        Set<BlockPos> set = LOADED_BLOCK_ENTITIES.get(level);
        if (set == null || set.isEmpty()) {
            return List.of();
        }
        List<BlockPos> snapshot;
        synchronized (set) {
            snapshot = new ArrayList<>(set);
        }
        List<BlockPos> valid = new ArrayList<>(snapshot.size());
        for (BlockPos pos : snapshot) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity) {
                valid.add(pos);
            } else {
                set.remove(pos);
            }
        }
        return valid;
    }

    /**
     * Computes live counts of connected 230V Power, 1 Gbps Data, Fluid Pipe networks, and active lockouts
     * across loaded chunks in {@code level} (used by {@code /syscore network stats}).
     */
    public static NetworkStats computeNetworkStats(ServerLevel level) {
        List<BlockPos> positions = snapshotLoadedPositions(level);
        int lockouts = 0;
        Set<NetVertex> powerSeeds = new LinkedHashSet<>();
        Set<NetVertex> dataSeeds = new LinkedHashSet<>();
        Set<BlockPos> fluidPipes = new LinkedHashSet<>();

        for (BlockPos pos : positions) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity sysBe
                    && sysBe.getLockoutReason() != LockoutReason.NONE) {
                lockouts++;
            }
            collectSeedVertices(level, pos, MediumType.POWER, powerSeeds);
            collectSeedVertices(level, pos, MediumType.DATA, dataSeeds);
            if (be instanceof CableConduitBlockEntity cb && cb.getMediumType() == MediumType.FLUID && cb.isEnabled()) {
                fluidPipes.add(pos);
            }
        }

        int powerCount = countVertexComponents(level, powerSeeds, MediumType.POWER);
        int dataCount = countVertexComponents(level, dataSeeds, MediumType.DATA);
        int fluidCount = countFluidPipeComponents(level, fluidPipes);
        return new NetworkStats(powerCount, dataCount, fluidCount, lockouts);
    }

    private static int countVertexComponents(ServerLevel level, Set<NetVertex> seeds, MediumType medium) {
        int components = 0;
        Set<NetVertex> visited = new LinkedHashSet<>();
        for (NetVertex seed : seeds) {
            if (!visited.add(seed)) {
                continue;
            }
            components++;
            Queue<NetVertex> q = new ArrayDeque<>();
            q.add(seed);
            while (!q.isEmpty() && visited.size() < MAX_BFS_NODES * 16) {
                NetVertex cur = q.poll();
                for (NetVertex nb : expandNeighbors(level, cur, medium)) {
                    if (visited.add(nb)) {
                        q.add(nb);
                    }
                }
            }
        }
        return components;
    }

    private static int countFluidPipeComponents(ServerLevel level, Set<BlockPos> pipes) {
        int components = 0;
        Set<BlockPos> visited = new LinkedHashSet<>();
        for (BlockPos start : pipes) {
            if (!visited.add(start)) {
                continue;
            }
            components++;
            Queue<BlockPos> q = new ArrayDeque<>();
            q.add(start);
            while (!q.isEmpty()) {
                BlockPos cur = q.poll();
                if (!(level.getBlockEntity(cur) instanceof CableConduitBlockEntity cb) || cb.getMediumType() != MediumType.FLUID) {
                    continue;
                }
                for (Direction dir : Direction.values()) {
                    if (cb.isSideDisconnected(dir)) {
                        continue;
                    }
                    BlockPos nb = cur.relative(dir);
                    if (pipes.contains(nb)
                            && !visited.contains(nb)
                            && level.getBlockEntity(nb) instanceof CableConduitBlockEntity ncb
                            && ncb.getMediumType() == MediumType.FLUID
                            && !ncb.isSideDisconnected(dir.getOpposite())) {
                        visited.add(nb);
                        q.add(nb);
                    }
                }
            }
        }
        return components;
    }

    /**
     * Forces a clean Zero-Tick rebuild of all loaded Power and Data networks in {@code level}.
     *
     * @return number of loaded SysCore blocks synchronized
     */
    public static int rebuildLoadedNetworks(ServerLevel level) {
        List<BlockPos> positions = snapshotLoadedPositions(level);
        Set<NetVertex> powerSeeds = new LinkedHashSet<>();
        Set<NetVertex> dataSeeds = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            collectSeedVertices(level, pos, MediumType.POWER, powerSeeds);
            collectSeedVertices(level, pos, MediumType.DATA, dataSeeds);
        }
        Set<NetVertex> visitedPower = new LinkedHashSet<>();
        for (NetVertex seed : powerSeeds) {
            if (!visitedPower.contains(seed)) {
                solveConnectedPowerSegment(level, seed, visitedPower);
            }
        }
        Set<NetVertex> visitedData = new LinkedHashSet<>();
        for (NetVertex seed : dataSeeds) {
            if (!visitedData.contains(seed)) {
                solveConnectedDataSegment(level, seed, visitedData);
            }
        }
        return positions.size();
    }

    /**
     * Resets all latched lockouts on loaded SysCore BlockEntities within {@code radius} blocks of {@code center}.
     *
     * @return number of blocks whose lockout was cleared
     */
    public static int clearLockoutsInRadius(ServerLevel level, BlockPos center, int radius) {
        if (level == null || center == null || radius < 0) {
            return 0;
        }
        double maxDistSq = (double) radius * (double) radius;
        Set<BlockPos> candidates = new LinkedHashSet<>(snapshotLoadedPositions(level));
        if (radius <= 24) {
            for (BlockPos p : BlockPos.betweenClosed(
                    center.offset(-radius, -radius, -radius),
                    center.offset(radius, radius, radius))) {
                if (level.isLoaded(p)) {
                    candidates.add(p.immutable());
                }
            }
        }
        int cleared = 0;
        for (BlockPos pos : candidates) {
            if (pos.distSqr(center) <= maxDistSq
                    && level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity sysBe) {
                if (sysBe.resetBlockLockout()) {
                    cleared++;
                }
            }
        }
        return cleared;
    }

    /**
     * Event-driven Zero-Tick topology re-solve for both 230V Power and 1 Gbps Data networks around {@code origin}.
     */
    public static void recomputeAround(ServerLevel level, BlockPos origin) {
        if (level == null || origin == null) {
            return;
        }
        recomputePowerAround(level, origin);
        recomputeDataAround(level, origin);
    }

    /**
     * Checks whether two cable/tray vertices {@code (posA, slotA)} and {@code (posB, slotB)} already belong to the same
     * connected component for {@code medium} (used to prevent closing unintended loops when laying standalone cables
     * or single-block tray strands).
     */
    public static boolean areTwoNodesAlreadyConnected(
            ServerLevel level,
            BlockPos posA,
            int slotA,
            BlockPos posB,
            int slotB,
            MediumType medium
    ) {
        if (level == null || posA == null || posB == null || (medium != MediumType.POWER && medium != MediumType.DATA)) {
            return false;
        }
        NetVertex start = new NetVertex(posA, slotA);
        NetVertex goal = new NetVertex(posB, slotB);
        if (start.equals(goal)) {
            return true;
        }
        Set<NetVertex> visited = new LinkedHashSet<>();
        Queue<NetVertex> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);

        while (!queue.isEmpty() && visited.size() < MAX_BFS_NODES) {
            NetVertex cur = queue.poll();
            for (NetVertex nb : expandNeighbors(level, cur, medium)) {
                if (nb.equals(goal)) {
                    return true;
                }
                if (visited.add(nb)) {
                    queue.add(nb);
                }
            }
        }
        return false;
    }

    /**
     * Loop guard helper for {@link CableConduitBlockEntity}: checks if {@code (targetPos, targetTraySlot)} is already
     * reachable from {@code startCablePos} through its existing connections.
     */
    public static boolean isCableNodeReachableFrom(
            ServerLevel level,
            BlockPos startCablePos,
            BlockPos targetPos,
            int targetTraySlot,
            MediumType medium
    ) {
        return areTwoNodesAlreadyConnected(level, startCablePos, -1, targetPos, targetTraySlot, medium);
    }

    private static LayerKey toVertexKey(NetVertex v, String baseLayer) {
        String layer = v.slot() >= 0 ? (baseLayer + "#" + v.slot()) : baseLayer;
        return new LayerKey(new NodePos(v.pos().getX(), v.pos().getY(), v.pos().getZ()), layer);
    }

    private static void collectSeedVertices(ServerLevel level, BlockPos pos, MediumType medium, Set<NetVertex> out) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof CableTrayBlockEntity tray) {
            for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                TrayStrand s = tray.getStrand(slot);
                if ((medium == MediumType.POWER && s.isPower()) || (medium == MediumType.DATA && s.isData())) {
                    out.add(new NetVertex(pos, slot));
                }
            }
            return;
        }
        if (medium == MediumType.POWER && queryVertexPowerNode(level, new NetVertex(pos, -1)) != null) {
            out.add(new NetVertex(pos, -1));
        } else if (medium == MediumType.DATA && queryVertexDataNode(level, new NetVertex(pos, -1)) != null) {
            out.add(new NetVertex(pos, -1));
        }
    }

    /**
     * Exact strand-aware neighbor expansion for both 230V Power and 1 Gbps Data networks.
     * Guarantees 100% isolation between parallel lanes `0..7` in {@link CableTrayBlockEntity} and strict `connectionMask`
     * compliance in {@link CableConduitBlockEntity}.
     */
    private static List<NetVertex> expandNeighbors(ServerLevel level, NetVertex cur, MediumType medium) {
        if (!level.isLoaded(cur.pos())) {
            return List.of();
        }
        CableMedia trayMedia = medium == MediumType.POWER ? CableMedia.POWER_230V : CableMedia.DATA_COPPER;
        BlockEntity curBe = level.getBlockEntity(cur.pos());
        List<NetVertex> neighbors = new ArrayList<>(6);

        if (cur.slot() >= 0) {
            if (!(curBe instanceof CableTrayBlockEntity trayA)) {
                return List.of();
            }
            TrayStrand strandA = trayA.getStrand(cur.slot());
            if (strandA.media() != trayMedia) {
                return List.of();
            }
            for (Direction dir : Direction.values()) {
                int d = dir.get3DDataValue();
                if (trayA.isSideDisconnected(dir) || !strandA.isConnected(d)) {
                    continue;
                }
                BlockPos nbPos = cur.pos().relative(dir);
                if (!level.isLoaded(nbPos)) {
                    continue;
                }
                Direction opp = dir.getOpposite();
                int opp3D = opp.get3DDataValue();
                int pairedSlot = strandA.neighborSlot(d);
                BlockEntity nbBe = level.getBlockEntity(nbPos);

                if (pairedSlot >= 0) {
                    // Paired 1:1 tray-to-tray lane link
                    if (nbBe instanceof CableTrayBlockEntity trayB && !trayB.isSideDisconnected(opp)) {
                        TrayStrand strandB = trayB.getStrand(pairedSlot);
                        if (strandB.media() == trayMedia
                                && strandB.isConnected(opp3D)
                                && strandB.neighborSlot(opp3D) == cur.slot()) {
                            neighbors.add(new NetVertex(nbPos, pairedSlot));
                        }
                    }
                } else {
                    // External exit (neighborSlot == -1) -> connects to standalone cable or machine endpoint
                    if (nbBe instanceof CableConduitBlockEntity cbB) {
                        if (cbB.getMediumType() == medium && !cbB.isSideDisconnected(opp) && cbB.isConnected(opp)) {
                            neighbors.add(new NetVertex(nbPos, -1));
                        }
                    } else if (!(nbBe instanceof CableTrayBlockEntity)) {
                        BlockState nbState = level.getBlockState(nbPos);
                        if (!(nbState.getBlock() instanceof CableConduitBlock)
                                && !(nbState.getBlock() instanceof CableTrayBlock)
                                && hasEndpointCapability(level, nbPos, opp, medium)) {
                            neighbors.add(new NetVertex(nbPos, -1));
                        }
                    }
                }
            }
            return neighbors;
        }

        // Non-tray vertex (slot == -1): standalone CableConduitBlockEntity or Machine/Endpoint
        if (curBe instanceof CableTrayBlockEntity) {
            return List.of();
        }
        CableConduitBlockEntity curCable = curBe instanceof CableConduitBlockEntity cb ? cb : null;
        if (curCable != null && curCable.getMediumType() != medium) {
            return List.of();
        }

        for (Direction dir : Direction.values()) {
            if (curCable != null) {
                if (curCable.isSideDisconnected(dir) || !curCable.isConnected(dir)) {
                    continue;
                }
            } else if (!hasEndpointCapability(level, cur.pos(), dir, medium)) {
                continue;
            }

            BlockPos nbPos = cur.pos().relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            Direction opp = dir.getOpposite();
            BlockEntity nbBe = level.getBlockEntity(nbPos);

            if (nbBe instanceof CableTrayBlockEntity trayB) {
                if (!trayB.isSideDisconnected(opp)) {
                    int exitSlot = trayB.findExternalExitSlot(trayMedia, opp);
                    if (exitSlot >= 0) {
                        neighbors.add(new NetVertex(nbPos, exitSlot));
                    }
                }
            } else if (nbBe instanceof CableConduitBlockEntity cbB) {
                if (cbB.getMediumType() == medium && !cbB.isSideDisconnected(opp) && cbB.isConnected(opp)) {
                    neighbors.add(new NetVertex(nbPos, -1));
                }
            } else {
                BlockState nbState = level.getBlockState(nbPos);
                if (!(nbState.getBlock() instanceof CableConduitBlock)
                        && !(nbState.getBlock() instanceof CableTrayBlock)
                        && hasEndpointCapability(level, nbPos, opp, medium)) {
                    neighbors.add(new NetVertex(nbPos, -1));
                }
            }
        }
        return neighbors;
    }

    private static boolean hasEndpointCapability(ServerLevel level, BlockPos pos, Direction side, MediumType medium) {
        if (medium == MediumType.POWER) {
            return level.getCapability(SysCoreCapabilities.POWER_NODE, pos, side) != null
                    || level.getCapability(SysCoreCapabilities.POWER_NODE, pos, null) != null;
        }
        if (medium == MediumType.DATA) {
            return level.getCapability(SysCoreCapabilities.DATA_NODE, pos, side) != null
                    || level.getCapability(SysCoreCapabilities.DATA_NODE, pos, null) != null;
        }
        return false;
    }

    // =========================================================================
    // 1. 230V / 50Hz AC POWER NETWORK (Zero-Tick, Strand-Isolated)
    // =========================================================================

    public static void recomputePowerAround(ServerLevel level, BlockPos origin) {
        Set<NetVertex> seeds = new LinkedHashSet<>();
        collectSeedVertices(level, origin, MediumType.POWER, seeds);
        for (Direction dir : Direction.values()) {
            collectSeedVertices(level, origin.relative(dir), MediumType.POWER, seeds);
        }

        Set<NetVertex> globalVisited = new LinkedHashSet<>();
        for (NetVertex seed : seeds) {
            if (!globalVisited.contains(seed)) {
                solveConnectedPowerSegment(level, seed, globalVisited);
            }
        }
    }

    private static void solveConnectedPowerSegment(ServerLevel level, NetVertex start, Set<NetVertex> globalVisited) {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        Map<NetVertex, PowerNode> foundNodes = new LinkedHashMap<>();
        Map<NetVertex, BlockEntity> foundEntities = new LinkedHashMap<>();
        Queue<NetVertex> queue = new ArrayDeque<>();

        PowerNode startNode = queryVertexPowerNode(level, start);
        if (startNode == null) {
            return;
        }
        queue.add(start);
        globalVisited.add(start);

        while (!queue.isEmpty() && foundNodes.size() < MAX_BFS_NODES) {
            NetVertex v = queue.poll();
            PowerNode rawNode = queryVertexPowerNode(level, v);
            if (rawNode == null) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(v.pos());
            foundNodes.put(v, rawNode);
            if (be != null) {
                foundEntities.put(v, be);
            }
            LayerKey key = toVertexKey(v, POWER_LAYER);
            graph.addNode(key, wrapSourceAvailability(rawNode, be));

            for (NetVertex next : expandNeighbors(level, v, MediumType.POWER)) {
                if (globalVisited.add(next)) {
                    queue.add(next);
                }
                if (foundNodes.containsKey(next)) {
                    graph.connect(key, toVertexKey(next, POWER_LAYER), resolvePowerEdgeSpec(rawNode, foundNodes.get(next)));
                }
            }
        }

        if (foundNodes.isEmpty()) {
            return;
        }

        Map<LayerKey, NetVertex> reverseLookup = new LinkedHashMap<>();
        for (NetVertex v : foundNodes.keySet()) {
            reverseLookup.put(toVertexKey(v, POWER_LAYER), v);
        }

        PowerNetworkSolver solver = new PowerNetworkSolver();
        for (Set<LayerKey> component : graph.getConnectedComponents()) {
            PowerSolveResult result = solver.solveComponent(graph, component);
            for (LayerKey key : component) {
                NetVertex v = reverseLookup.get(key);
                if (v == null) {
                    continue;
                }
                PowerNode rawNode = foundNodes.get(v);
                BlockEntity be = foundEntities.get(v);
                if (be instanceof PowerNetworkListener listener) {
                    listener.applyPowerSolveResult(result);
                } else if (rawNode instanceof PowerNetworkListener nodeListener) {
                    nodeListener.applyPowerSolveResult(result);
                }
            }
        }
    }

    /**
     * Drains up to {@code maxFeRequested} from active 230V {@code SOURCE} nodes connected to {@code consumerPos}
     * through strand-isolated power topology.
     *
     * @return actual FE drained from connected grid sources (`0..maxFeRequested`)
     */
    public static int drainNetworkEnergyUpToFe(ServerLevel level, BlockPos consumerPos, int maxFeRequested) {
        if (level == null || consumerPos == null || maxFeRequested <= 0) {
            return 0;
        }
        Set<NetVertex> visited = new LinkedHashSet<>();
        Queue<NetVertex> queue = new ArrayDeque<>();
        List<SourceHandle> sources = new ArrayList<>();
        Set<BlockPos> seenSourceBlocks = new LinkedHashSet<>();

        NetVertex start = new NetVertex(consumerPos, -1);
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && visited.size() < MAX_BFS_NODES) {
            NetVertex v = queue.poll();
            PowerNode node = queryVertexPowerNode(level, v);
            if (node == null) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(v.pos());
            if (v.slot() == -1
                    && !v.pos().equals(consumerPos)
                    && node.getRole() == PowerNode.PowerRole.SOURCE
                    && node.isEnabled()
                    && seenSourceBlocks.add(v.pos())) {
                PowerNetworkListener listener = resolvePowerListener(node, be);
                if (listener == null || listener.hasAvailableSourceEnergy()) {
                    sources.add(new SourceHandle(v.pos(), node, listener));
                }
            }
            for (NetVertex next : expandNeighbors(level, v, MediumType.POWER)) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }

        if (sources.isEmpty()) {
            return 0;
        }

        int remaining = maxFeRequested;
        List<BlockPos> depletedSources = new ArrayList<>();
        for (SourceHandle src : sources) {
            if (remaining <= 0) {
                break;
            }
            if (src.listener() == null) {
                remaining = 0;
                break;
            }
            int supplied = src.listener().drainSourceEnergyFe(remaining);
            remaining -= Math.max(0, supplied);
            if (!src.listener().hasAvailableSourceEnergy()) {
                depletedSources.add(src.pos());
            }
        }

        for (BlockPos depleted : depletedSources) {
            recomputePowerAround(level, depleted);
        }
        return maxFeRequested - remaining;
    }

    /**
     * Drains real FE-equivalent energy from active 230V {@code SOURCE} nodes connected to {@code consumerPos}.
     *
     * @return true if the full requested energy was supplied by connected 230V sources
     */
    public static boolean consumeNetworkEnergyFe(ServerLevel level, BlockPos consumerPos, int feRequested) {
        if (feRequested <= 0) {
            return true;
        }
        int drained = drainNetworkEnergyUpToFe(level, consumerPos, feRequested);
        if (drained <= 0 && level != null && consumerPos != null) {
            recomputePowerAround(level, consumerPos);
        }
        return drained >= feRequested;
    }

    private record SourceHandle(BlockPos pos, PowerNode node, @Nullable PowerNetworkListener listener) {
    }

    private static @Nullable PowerNetworkListener resolvePowerListener(PowerNode node, @Nullable BlockEntity be) {
        if (be instanceof PowerNetworkListener l) {
            return l;
        }
        if (node instanceof PowerNetworkListener l) {
            return l;
        }
        return null;
    }

    private static PowerNode wrapSourceAvailability(PowerNode raw, @Nullable BlockEntity be) {
        if (raw.getRole() != PowerNode.PowerRole.SOURCE) {
            return raw;
        }
        PowerNetworkListener listener = resolvePowerListener(raw, be);
        if (listener == null || listener.hasAvailableSourceEnergy()) {
            return raw;
        }
        return new PowerNode() {
            @Override
            public String getNodeId() {
                return raw.getNodeId();
            }

            @Override
            public PowerRole getRole() {
                return raw.getRole();
            }

            @Override
            public PowerSpec getPowerSpec() {
                return raw.getPowerSpec();
            }

            @Override
            public FrequencyProfile getFrequencyProfile() {
                return raw.getFrequencyProfile();
            }

            @Override
            public double getActivePowerWatts() {
                return 0.0;
            }

            @Override
            public double getActualFrequencyHz() {
                return raw.getActualFrequencyHz();
            }

            @Override
            public boolean isEnabled() {
                return false;
            }
        };
    }

    private static PowerSpec resolvePowerEdgeSpec(PowerNode a, @Nullable PowerNode b) {
        if (b == null) {
            return CORE_CABLE_SPEC;
        }
        boolean aCond = a.getRole() == PowerNode.PowerRole.CONDUIT;
        boolean bCond = b.getRole() == PowerNode.PowerRole.CONDUIT;
        if (aCond && bCond) {
            return a.getPowerSpec().maxCurrentA() <= b.getPowerSpec().maxCurrentA()
                    ? a.getPowerSpec()
                    : b.getPowerSpec();
        }
        if (aCond) {
            return a.getPowerSpec();
        }
        if (bCond) {
            return b.getPowerSpec();
        }
        return CORE_CABLE_SPEC;
    }

    private static @Nullable PowerNode queryVertexPowerNode(ServerLevel level, NetVertex v) {
        if (!level.isLoaded(v.pos())) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(v.pos());
        if (v.slot() >= 0) {
            if (be instanceof CableTrayBlockEntity tray) {
                return tray.getStrandPowerNode(v.slot());
            }
            return null;
        }
        if (be instanceof CableTrayBlockEntity) {
            return null;
        }
        if (be instanceof CableConduitBlockEntity cb) {
            return cb.getMediumType() == MediumType.POWER ? cb.getPowerNode(null) : null;
        }
        PowerNode cap = level.getCapability(SysCoreCapabilities.POWER_NODE, v.pos(), null);
        if (cap != null) {
            return cap;
        }
        for (Direction dir : Direction.values()) {
            cap = level.getCapability(SysCoreCapabilities.POWER_NODE, v.pos(), dir);
            if (cap != null) {
                return cap;
            }
        }
        return null;
    }

    // =========================================================================
    // 2. 1 GBPS POINT-TO-POINT DATA & SWITCH NETWORK (Zero-Tick, Strand-Isolated)
    // =========================================================================

    public static void recomputeDataAround(ServerLevel level, BlockPos origin) {
        Set<NetVertex> seeds = new LinkedHashSet<>();
        collectSeedVertices(level, origin, MediumType.DATA, seeds);
        for (Direction dir : Direction.values()) {
            collectSeedVertices(level, origin.relative(dir), MediumType.DATA, seeds);
        }

        Set<NetVertex> globalVisited = new LinkedHashSet<>();
        for (NetVertex seed : seeds) {
            if (!globalVisited.contains(seed)) {
                solveConnectedDataSegment(level, seed, globalVisited);
            }
        }
    }

    private static void solveConnectedDataSegment(ServerLevel level, NetVertex start, Set<NetVertex> globalVisited) {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        Map<NetVertex, DataDeviceNode> foundNodes = new LinkedHashMap<>();
        Map<NetVertex, BlockEntity> foundEntities = new LinkedHashMap<>();
        Queue<NetVertex> queue = new ArrayDeque<>();

        DataDeviceNode startNode = queryVertexDataNode(level, start);
        if (startNode == null) {
            return;
        }
        queue.add(start);
        globalVisited.add(start);

        while (!queue.isEmpty() && foundNodes.size() < MAX_BFS_NODES) {
            NetVertex v = queue.poll();
            DataDeviceNode node = queryVertexDataNode(level, v);
            if (node == null) {
                continue;
            }
            foundNodes.put(v, node);
            BlockEntity be = level.getBlockEntity(v.pos());
            if (be != null) {
                foundEntities.put(v, be);
            }
            LayerKey key = toVertexKey(v, DATA_LAYER);
            graph.addNode(key, node);

            for (NetVertex next : expandNeighbors(level, v, MediumType.DATA)) {
                if (globalVisited.add(next)) {
                    queue.add(next);
                }
                if (foundNodes.containsKey(next)) {
                    graph.connect(key, toVertexKey(next, DATA_LAYER), CORE_DATA_SPEC);
                }
            }
        }

        if (foundNodes.isEmpty()) {
            return;
        }

        Map<LayerKey, NetVertex> reverseLookup = new LinkedHashMap<>();
        for (NetVertex v : foundNodes.keySet()) {
            reverseLookup.put(toVertexKey(v, DATA_LAYER), v);
        }

        DataNetworkSolver solver = new DataNetworkSolver();
        for (Set<LayerKey> component : graph.getConnectedComponents()) {
            LayerKey observerKey = selectObserverKey(graph, component);
            if (observerKey == null) {
                continue;
            }
            DataSolveResult result = solver.solve(graph, component, observerKey);

            for (LayerKey key : component) {
                NetVertex v = reverseLookup.get(key);
                if (v == null) {
                    continue;
                }
                DataDeviceNode node = foundNodes.get(v);
                BlockEntity be = foundEntities.get(v);

                double localLoad = 0.0;
                double localCap = SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS;
                double localLatency = 0.2;

                if (node instanceof SwitchNode sw) {
                    localCap = sw.getBackplaneCapacityMbps();
                    localLatency = sw.getHopLatencyMs();
                    for (SwitchNode.PortTableEntry entry : sw.getPortTable()) {
                        localLoad += entry.requiredMbps();
                    }
                } else {
                    for (LayerKey nb : graph.getNeighbors(key)) {
                        if (component.contains(nb)) {
                            String edgeId = DataNetworkSolver.canonicalEdgeId(key, nb);
                            localLoad = Math.max(localLoad, result.edgeLoadMbps().getOrDefault(edgeId, 0.0));
                            localCap = result.edgeCapacityMbps().getOrDefault(edgeId, localCap);
                        }
                    }
                    localLatency = result.deviceLatencyMs().getOrDefault(node.getNodeId(), 0.2);
                }

                if (be instanceof DataNetworkListener listener) {
                    listener.applyDataSolveResult(result, localLoad, localCap, localLatency);
                } else if (node instanceof DataNetworkListener nodeListener) {
                    nodeListener.applyDataSolveResult(result, localLoad, localCap, localLatency);
                }
            }
        }
    }

    private static @Nullable LayerKey selectObserverKey(
            ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph,
            Set<LayerKey> component
    ) {
        LayerKey switchObserver = null;
        LayerKey endpointObserver = null;
        LayerKey fallback = null;
        for (LayerKey key : component) {
            if (fallback == null) {
                fallback = key;
            }
            Optional<DataDeviceNode> nodeOpt = graph.getNode(key);
            if (nodeOpt.isEmpty()) {
                continue;
            }
            DataDeviceNode.DataRole role = nodeOpt.get().getRole();
            if (role == DataDeviceNode.DataRole.SWITCH || role == DataDeviceNode.DataRole.ROUTER) {
                switchObserver = key;
                break;
            }
            if (role == DataDeviceNode.DataRole.ENDPOINT && endpointObserver == null) {
                endpointObserver = key;
            }
        }
        if (switchObserver != null) {
            return switchObserver;
        }
        return endpointObserver != null ? endpointObserver : fallback;
    }

    private static @Nullable DataDeviceNode queryVertexDataNode(ServerLevel level, NetVertex v) {
        if (!level.isLoaded(v.pos())) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(v.pos());
        if (v.slot() >= 0) {
            if (be instanceof CableTrayBlockEntity tray) {
                return tray.getStrandDataNode(v.slot());
            }
            return null;
        }
        if (be instanceof CableTrayBlockEntity) {
            return null;
        }
        if (be instanceof CableConduitBlockEntity cb) {
            return cb.getMediumType() == MediumType.DATA ? cb.getDataNode(null) : null;
        }
        DataDeviceNode cap = level.getCapability(SysCoreCapabilities.DATA_NODE, v.pos(), null);
        if (cap != null) {
            return cap;
        }
        for (Direction dir : Direction.values()) {
            cap = level.getCapability(SysCoreCapabilities.DATA_NODE, v.pos(), dir);
            if (cap != null) {
                return cap;
            }
        }
        return null;
    }

    // =========================================================================
    // 3. FLUID & GAS PIPE TRANSFER ENGINE (FluidNetworkSolver + NeoForge Transfer)
    // =========================================================================

    private record FluidPortHandle(
            BlockPos blockPos,
            Direction accessSide,
            String nodeId,
            ResourceHandler<FluidResource> handler,
            @Nullable FluidNode explicitNode
    ) {
    }

    /**
     * Executes deterministic fluid & gas transport across a connected {@code basic_fluid_pipe} segment once every 5 ticks.
     * Only the canonical minimum-coordinate pipe in the connected segment executes the solve so flow rates stay exact.
     */
    public static void pumpFluidPipeSegment(ServerLevel level, BlockPos triggerPipePos) {
        if (level == null || triggerPipePos == null) {
            return;
        }
        Set<BlockPos> pipes = new LinkedHashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(triggerPipePos.immutable());
        pipes.add(triggerPipePos.immutable());

        BlockPos canonicalMin = triggerPipePos;
        while (!queue.isEmpty() && pipes.size() < MAX_BFS_NODES) {
            BlockPos pos = queue.poll();
            if (pos.asLong() < canonicalMin.asLong()) {
                canonicalMin = pos;
            }
            if (!(level.getBlockEntity(pos) instanceof CableConduitBlockEntity cb) || cb.getMediumType() != MediumType.FLUID || !cb.isEnabled()) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                if (cb.isSideDisconnected(dir)) {
                    continue;
                }
                BlockPos next = pos.relative(dir);
                if (!pipes.contains(next)
                        && level.isLoaded(next)
                        && level.getBlockEntity(next) instanceof CableConduitBlockEntity ncb
                        && ncb.getMediumType() == MediumType.FLUID
                        && ncb.isEnabled()
                        && !ncb.isSideDisconnected(dir.getOpposite())) {
                    pipes.add(next.immutable());
                    queue.add(next.immutable());
                }
            }
        }

        // Only the canonical leader pipe pumps for this 5-tick window
        if (!canonicalMin.equals(triggerPipePos)) {
            return;
        }

        // Discover all external fluid/gas endpoints connected to any pipe in this segment
        List<FluidPortHandle> ports = new ArrayList<>();
        Set<String> seenPorts = new LinkedHashSet<>();
        for (BlockPos pipePos : pipes) {
            if (!(level.getBlockEntity(pipePos) instanceof CableConduitBlockEntity pipeBe)) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                if (pipeBe.isSideDisconnected(dir)) {
                    continue;
                }
                BlockPos targetPos = pipePos.relative(dir);
                if (pipes.contains(targetPos) || !level.isLoaded(targetPos)) {
                    continue;
                }
                Direction opp = dir.getOpposite();
                FluidNode explicit = level.getCapability(SysCoreCapabilities.FLUID_NODE, targetPos, opp);
                ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, targetPos, opp);
                // Only fall back to null-side capability for blocks that do not implement side-configured ProcessMachine ports
                if (handler == null && !(level.getBlockEntity(targetPos) instanceof de.mts.syscore.platform.blockentity.ProcessMachineBlockEntity)) {
                    handler = level.getCapability(Capabilities.Fluid.BLOCK, targetPos, null);
                    if (explicit == null) {
                        explicit = level.getCapability(SysCoreCapabilities.FLUID_NODE, targetPos, null);
                    }
                }
                if (handler == null || handler.size() <= 0) {
                    continue;
                }
                String portKey = targetPos.getX() + "," + targetPos.getY() + "," + targetPos.getZ() + ":" + opp.getName();
                if (seenPorts.add(portKey)) {
                    ports.add(new FluidPortHandle(targetPos.immutable(), opp, "port_" + portKey, handler, explicit));
                }
            }
        }

        int totalMovedMb = 0;
        int maxPulseBudget = SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK * 5;

        if (ports.size() >= 2) {
            ports.sort(Comparator.comparing(FluidPortHandle::nodeId));
            totalMovedMb = executeDeterministicFluidTransfers(ports, maxPulseBudget);
        }

        double flowPerTick = totalMovedMb / 5.0;
        for (BlockPos pipePos : pipes) {
            if (level.getBlockEntity(pipePos) instanceof CableConduitBlockEntity pipeBe) {
                pipeBe.updateDiagnostics(flowPerTick, SysCoreConstants.CORE_FLUID_FLOW_MB_PER_TICK, 0.0, LockoutReason.NONE);
            }
        }
    }

    private static boolean isActivePushSource(FluidPortHandle port) {
        if (port.explicitNode() == null) {
            return false;
        }
        FluidNode.FluidRole r = port.explicitNode().getRole();
        return r == FluidNode.FluidRole.SOURCE || r == FluidNode.FluidRole.ACTIVE_IO;
    }

    private static boolean isActivePullSink(FluidPortHandle port) {
        if (port.explicitNode() == null) {
            return false;
        }
        FluidNode.FluidRole r = port.explicitNode().getRole();
        return r == FluidNode.FluidRole.SINK || r == FluidNode.FluidRole.ACTIVE_IO;
    }

    private static boolean isPassiveStorage(FluidPortHandle port) {
        return port.explicitNode() == null || port.explicitNode().getRole() == FluidNode.FluidRole.PASSIVE_STORAGE;
    }

    public static int executeDeterministicFluidTransfers(List<FluidPortHandle> ports, int maxPulseBudget) {
        // Active Push Sources (Machine Output / AUTO) can push into Passive Tanks AND Active Machine Inputs.
        // Passive Storage Tanks can ONLY supply Active Machine Inputs (Tank <-> Tank remains 100% passive!).
        List<FluidPortHandle> candidateSources = new ArrayList<>();
        for (FluidPortHandle port : ports) {
            if (isActivePushSource(port) || isPassiveStorage(port)) {
                candidateSources.add(port);
            }
        }

        int totalTransferred = 0;
        FluidNetworkSolver solver = new FluidNetworkSolver();
        FluidPipeSpec pulseSpec = new FluidPipeSpec(maxPulseBudget, 40.0, 4000.0, Set.of());

        for (FluidPortHandle src : candidateSources) {
            if (totalTransferred >= maxPulseBudget) {
                break;
            }
            boolean srcIsActivePush = isActivePushSource(src);
            List<FluidResource> extractableFluids = findAllExtractableFluids(src.handler());
            if (extractableFluids.isEmpty()) {
                continue;
            }
            boolean multiFluidSource = extractableFluids.size() > 1;

            for (FluidResource availableRes : extractableFluids) {
                if (totalTransferred >= maxPulseBudget) {
                    break;
                }
                int remainingBudget = maxPulseBudget - totalTransferred;
                int simExtract = simulateExtract(src.handler(), availableRes, remainingBudget);
                if (simExtract <= 0) {
                    continue;
                }

                // Partition compatible sinks into Tier 1 (already holding availableRes) and Tier 2 (empty/other)
                List<FluidPortHandle> matchingLockedSinks = new ArrayList<>();
                List<FluidPortHandle> emptyOpenSinks = new ArrayList<>();
                for (FluidPortHandle dest : ports) {
                    if (dest.blockPos().equals(src.blockPos())) {
                        continue; // Never pump a block into itself!
                    }
                    boolean destAccepts = srcIsActivePush
                            ? (isPassiveStorage(dest) || isActivePullSink(dest))
                            : isActivePullSink(dest); // Passive Tank -> ONLY Active Machine Input (never Tank -> Tank)
                    if (!destAccepts) {
                        continue;
                    }
                    if (simulateInsert(dest.handler(), availableRes, simExtract) <= 0) {
                        continue;
                    }
                    if (handlerContainsFluid(dest.handler(), availableRes)) {
                        matchingLockedSinks.add(dest);
                    } else {
                        emptyOpenSinks.add(dest);
                    }
                }

                // Tank-Locking for multi-gas machines (e.g. Cryogenic Air Separator outputting N2 + O2 + Ar):
                // 1. If a tank on this network already holds this gas, prioritize filling locked tanks so empty tanks stay free for the other gases!
                // 2. If no tank holds this gas yet and multiple gases are waiting, claim ONE empty passive tank first so each gas gets its own tank.
                List<FluidPortHandle> chosenSinks = new ArrayList<>(matchingLockedSinks);
                if (chosenSinks.isEmpty() && !emptyOpenSinks.isEmpty()) {
                    if (multiFluidSource) {
                        // Allow all active machine inputs, plus at most 1 newly claimed passive storage tank for this gas
                        boolean claimedPassive = false;
                        for (FluidPortHandle open : emptyOpenSinks) {
                            if (isPassiveStorage(open)) {
                                if (!claimedPassive) {
                                    chosenSinks.add(open);
                                    claimedPassive = true;
                                }
                            } else {
                                chosenSinks.add(open);
                            }
                        }
                    } else {
                        chosenSinks.addAll(emptyOpenSinks);
                    }
                } else if (!multiFluidSource) {
                    chosenSinks.addAll(emptyOpenSinks);
                }

                if (chosenSinks.isEmpty()) {
                    continue;
                }

                String fluidId = BuiltInRegistries.FLUID.getKey(availableRes.getFluid()).toString();
                ZeroTickTopologyGraph<FluidNode, FluidPipeSpec> miniGraph = new ZeroTickTopologyGraph<>();
                LayerKey hubKey = new LayerKey(new NodePos(0, 0, 0), FLUID_LAYER);
                LayerKey srcKey = new LayerKey(new NodePos(-1, 0, 0), FLUID_LAYER);

                miniGraph.addNode(hubKey, simpleFluidNode("hub", FluidNode.FluidRole.PIPE, "", 0, pulseSpec));
                miniGraph.addNode(srcKey, simpleFluidNode(src.nodeId(), FluidNode.FluidRole.SOURCE, fluidId, simExtract, pulseSpec));
                miniGraph.connect(srcKey, hubKey, pulseSpec);

                Map<String, FluidPortHandle> sinkLookup = new LinkedHashMap<>();
                int sinkIdx = 1;
                for (FluidPortHandle sink : chosenSinks) {
                    int simInsert = simulateInsert(sink.handler(), availableRes, simExtract);
                    if (simInsert > 0) {
                        LayerKey sKey = new LayerKey(new NodePos(sinkIdx++, 0, 0), FLUID_LAYER);
                        miniGraph.addNode(sKey, simpleFluidNode(sink.nodeId(), FluidNode.FluidRole.SINK, fluidId, simInsert, pulseSpec));
                        miniGraph.connect(hubKey, sKey, pulseSpec);
                        sinkLookup.put(sink.nodeId(), sink);
                    }
                }

                if (sinkLookup.isEmpty()) {
                    continue;
                }

                Set<LayerKey> comp = miniGraph.getConnectedComponents().iterator().next();
                FluidNetworkSolver.FluidSolveResult solved = solver.solve(miniGraph, comp);
                for (Map.Entry<String, Integer> alloc : solved.deliveredMbPerSink().entrySet()) {
                    int targetMb = alloc.getValue();
                    if (targetMb <= 0) {
                        continue;
                    }
                    FluidPortHandle sinkPort = sinkLookup.get(alloc.getKey());
                    if (sinkPort == null) {
                        continue;
                    }
                    try (Transaction tx = Transaction.openRoot()) {
                        int extracted = src.handler().extract(availableRes, targetMb, tx);
                        if (extracted > 0) {
                            int inserted = sinkPort.handler().insert(availableRes, extracted, tx);
                            if (inserted == extracted) {
                                tx.commit();
                                totalTransferred += inserted;
                            }
                        }
                    }
                }
            }
        }
        return totalTransferred;
    }

    private static List<FluidResource> findAllExtractableFluids(ResourceHandler<FluidResource> handler) {
        List<FluidResource> out = new ArrayList<>();
        Set<FluidResource> seen = new LinkedHashSet<>();
        for (int i = 0; i < handler.size(); i++) {
            FluidResource res = handler.getResource(i);
            if (!res.isEmpty() && handler.getAmountAsLong(i) > 0 && seen.add(res)) {
                try (Transaction tx = Transaction.openRoot()) {
                    if (handler.extract(res, 1, tx) > 0) {
                        out.add(res);
                    }
                }
            }
        }
        return out;
    }

    private static boolean handlerContainsFluid(ResourceHandler<FluidResource> handler, FluidResource target) {
        for (int i = 0; i < handler.size(); i++) {
            if (target.equals(handler.getResource(i)) && handler.getAmountAsLong(i) > 0) {
                return true;
            }
        }
        return false;
    }

    private static int simulateExtract(ResourceHandler<FluidResource> handler, FluidResource res, int maxAmount) {
        try (Transaction tx = Transaction.openRoot()) {
            return handler.extract(res, maxAmount, tx);
        }
    }

    private static int simulateInsert(ResourceHandler<FluidResource> handler, FluidResource res, int maxAmount) {
        try (Transaction tx = Transaction.openRoot()) {
            return handler.insert(res, maxAmount, tx);
        }
    }

    private static FluidNode simpleFluidNode(
            String id,
            FluidNode.FluidRole role,
            String fluidId,
            int mb,
            FluidPipeSpec spec
    ) {
        return new FluidNode() {
            @Override
            public String getNodeId() {
                return id;
            }

            @Override
            public FluidRole getRole() {
                return role;
            }

            @Override
            public String getFluidId() {
                return fluidId;
            }

            @Override
            public int getAvailableOrDemandMbPerTick() {
                return mb;
            }

            @Override
            public double getPressureBar() {
                return 1.0;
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
                return spec;
            }
        };
    }

    private static LayerKey toKey(BlockPos pos, String layer) {
        return new LayerKey(new NodePos(pos.getX(), pos.getY(), pos.getZ()), layer);
    }
}
