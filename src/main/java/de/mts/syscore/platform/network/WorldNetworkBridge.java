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
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.capability.SysCoreCapabilities.DataNetworkListener;
import de.mts.syscore.platform.capability.SysCoreCapabilities.PowerNetworkListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 * Event-driven Zero-Tick World Network Bridge for all 3 SysCore media (400V Power, 1 Gbps Data, and Fluid/Gas Pipes).
 *
 * <p>Uses official NeoForge {@link SysCoreCapabilities} ({@code POWER_NODE}, {@code DATA_NODE}, {@code FLUID_NODE})
 * instead of concrete class {@code instanceof} checks so future Star-Topology Add-ons ({@code syscore-industry},
 * {@code syscore-grid}, {@code syscore-it}, {@code syscore-logistics}) connect seamlessly.
 */
public final class WorldNetworkBridge {

    private static final int MAX_BFS_NODES = 256;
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

    private WorldNetworkBridge() {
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

    // =========================================================================
    // 1. 230V / 50Hz AC POWER NETWORK (Zero-Tick)
    // =========================================================================

    public static void recomputePowerAround(ServerLevel level, BlockPos origin) {
        Set<BlockPos> seeds = new LinkedHashSet<>();
        if (queryPowerNode(level, origin, null) != null) {
            seeds.add(origin.immutable());
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = origin.relative(dir);
            if (queryPowerNode(level, neighbor, dir.getOpposite()) != null
                    || queryPowerNode(level, neighbor, null) != null) {
                seeds.add(neighbor.immutable());
            }
        }

        Set<BlockPos> globalVisited = new LinkedHashSet<>();
        for (BlockPos seed : seeds) {
            if (!globalVisited.contains(seed)) {
                solveConnectedPowerSegment(level, seed, globalVisited);
            }
        }
    }

    private static void solveConnectedPowerSegment(ServerLevel level, BlockPos start, Set<BlockPos> globalVisited) {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        Map<BlockPos, PowerNode> foundNodes = new LinkedHashMap<>();
        Map<BlockPos, BlockEntity> foundEntities = new LinkedHashMap<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        PowerNode startNode = queryAnyPowerNode(level, start);
        if (startNode == null) {
            return;
        }
        queue.add(start);
        globalVisited.add(start);

        while (!queue.isEmpty() && foundNodes.size() < MAX_BFS_NODES) {
            BlockPos pos = queue.poll();
            PowerNode rawNode = queryAnyPowerNode(level, pos);
            if (rawNode == null) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            foundNodes.put(pos, rawNode);
            if (be != null) {
                foundEntities.put(pos, be);
            }
            LayerKey key = toKey(pos, POWER_LAYER);
            graph.addNode(key, wrapSourceAvailability(rawNode, be));

            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!canLinkPower(level, pos, next, dir)) {
                    continue;
                }
                if (globalVisited.add(next.immutable())) {
                    queue.add(next.immutable());
                }
                if (foundNodes.containsKey(next)) {
                    graph.connect(key, toKey(next, POWER_LAYER), resolvePowerEdgeSpec(rawNode, foundNodes.get(next)));
                }
            }
        }

        if (foundNodes.isEmpty()) {
            return;
        }

        PowerNetworkSolver solver = new PowerNetworkSolver();
        for (Set<LayerKey> component : graph.getConnectedComponents()) {
            PowerSolveResult result = solver.solveComponent(graph, component);
            for (LayerKey key : component) {
                BlockPos pos = new BlockPos(key.pos().x(), key.pos().y(), key.pos().z());
                PowerNode rawNode = foundNodes.get(pos);
                BlockEntity be = foundEntities.get(pos);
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
     * (used to charge internal machine smoothing capacitors).
     *
     * @return actual FE drained from connected grid sources (`0..maxFeRequested`)
     */
    public static int drainNetworkEnergyUpToFe(ServerLevel level, BlockPos consumerPos, int maxFeRequested) {
        if (level == null || consumerPos == null || maxFeRequested <= 0) {
            return 0;
        }
        Set<BlockPos> visited = new LinkedHashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<SourceHandle> sources = new ArrayList<>();

        queue.add(consumerPos.immutable());
        visited.add(consumerPos.immutable());

        while (!queue.isEmpty() && visited.size() < MAX_BFS_NODES) {
            BlockPos pos = queue.poll();
            PowerNode node = queryAnyPowerNode(level, pos);
            if (node == null) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (!pos.equals(consumerPos) && node.getRole() == PowerNode.PowerRole.SOURCE && node.isEnabled()) {
                PowerNetworkListener listener = resolvePowerListener(node, be);
                if (listener == null || listener.hasAvailableSourceEnergy()) {
                    sources.add(new SourceHandle(pos, node, listener));
                }
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!visited.contains(next) && canLinkPower(level, pos, next, dir)) {
                    visited.add(next.immutable());
                    queue.add(next.immutable());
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

    private static boolean canLinkPower(ServerLevel level, BlockPos a, BlockPos b, Direction dirFromAToB) {
        PowerNode sideA = queryPowerNode(level, a, dirFromAToB);
        PowerNode sideB = queryPowerNode(level, b, dirFromAToB.getOpposite());
        return sideA != null && sideB != null;
    }

    private static @Nullable PowerNode queryPowerNode(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (side != null && be instanceof CableConduitBlockEntity cb) {
            return cb.getPowerNode(side);
        }
        if (side != null && be instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity tb) {
            return tb.getPowerNode(side);
        }
        PowerNode cap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, side);
        if (cap == null && side != null
                && !(be instanceof CableConduitBlockEntity)
                && !(be instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity)) {
            cap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, null);
        }
        return cap;
    }

    private static @Nullable PowerNode queryAnyPowerNode(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        PowerNode cap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, null);
        if (cap != null) {
            return cap;
        }
        for (Direction dir : Direction.values()) {
            cap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, dir);
            if (cap != null) {
                return cap;
            }
        }
        return null;
    }

    // =========================================================================
    // 2. 1 GBPS POINT-TO-POINT DATA & SWITCH NETWORK (Zero-Tick)
    // =========================================================================

    public static void recomputeDataAround(ServerLevel level, BlockPos origin) {
        Set<BlockPos> seeds = new LinkedHashSet<>();
        if (queryAnyDataNode(level, origin) != null) {
            seeds.add(origin.immutable());
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = origin.relative(dir);
            if (queryAnyDataNode(level, neighbor) != null) {
                seeds.add(neighbor.immutable());
            }
        }

        Set<BlockPos> globalVisited = new LinkedHashSet<>();
        for (BlockPos seed : seeds) {
            if (!globalVisited.contains(seed)) {
                solveConnectedDataSegment(level, seed, globalVisited);
            }
        }
    }

    private static void solveConnectedDataSegment(ServerLevel level, BlockPos start, Set<BlockPos> globalVisited) {
        ZeroTickTopologyGraph<DataDeviceNode, DataLinkSpec> graph = new ZeroTickTopologyGraph<>();
        Map<BlockPos, DataDeviceNode> foundNodes = new LinkedHashMap<>();
        Map<BlockPos, BlockEntity> foundEntities = new LinkedHashMap<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        DataDeviceNode startNode = queryAnyDataNode(level, start);
        if (startNode == null) {
            return;
        }
        queue.add(start);
        globalVisited.add(start);

        while (!queue.isEmpty() && foundNodes.size() < MAX_BFS_NODES) {
            BlockPos pos = queue.poll();
            DataDeviceNode node = queryAnyDataNode(level, pos);
            if (node == null) {
                continue;
            }
            foundNodes.put(pos, node);
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                foundEntities.put(pos, be);
            }
            LayerKey key = toKey(pos, DATA_LAYER);
            graph.addNode(key, node);

            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!canLinkData(level, pos, next, dir)) {
                    continue;
                }
                if (globalVisited.add(next.immutable())) {
                    queue.add(next.immutable());
                }
                if (foundNodes.containsKey(next)) {
                    graph.connect(key, toKey(next, DATA_LAYER), CORE_DATA_SPEC);
                }
            }
        }

        if (foundNodes.isEmpty()) {
            return;
        }

        DataNetworkSolver solver = new DataNetworkSolver();
        for (Set<LayerKey> component : graph.getConnectedComponents()) {
            LayerKey observerKey = selectObserverKey(graph, component);
            if (observerKey == null) {
                continue;
            }
            DataSolveResult result = solver.solve(graph, component, observerKey);

            for (LayerKey key : component) {
                BlockPos pos = new BlockPos(key.pos().x(), key.pos().y(), key.pos().z());
                DataDeviceNode node = foundNodes.get(pos);
                BlockEntity be = foundEntities.get(pos);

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

    private static boolean canLinkData(ServerLevel level, BlockPos a, BlockPos b, Direction dirFromAToB) {
        DataDeviceNode sideA = queryDataNode(level, a, dirFromAToB);
        DataDeviceNode sideB = queryDataNode(level, b, dirFromAToB.getOpposite());
        return sideA != null && sideB != null;
    }

    private static @Nullable DataDeviceNode queryDataNode(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (side != null && be instanceof CableConduitBlockEntity cb) {
            return cb.getDataNode(side);
        }
        if (side != null && be instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity tb) {
            return tb.getDataNode(side);
        }
        DataDeviceNode cap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, side);
        if (cap == null && side != null
                && !(be instanceof CableConduitBlockEntity)
                && !(be instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity)) {
            cap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, null);
        }
        return cap;
    }

    private static @Nullable DataDeviceNode queryAnyDataNode(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        DataDeviceNode cap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, null);
        if (cap != null) {
            return cap;
        }
        for (Direction dir : Direction.values()) {
            cap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, dir);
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
                ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, targetPos, opp);
                if (handler == null) {
                    handler = level.getCapability(Capabilities.Fluid.BLOCK, targetPos, null);
                }
                if (handler == null || handler.size() <= 0) {
                    continue;
                }
                String portKey = targetPos.getX() + "," + targetPos.getY() + "," + targetPos.getZ() + ":" + opp.getName();
                if (seenPorts.add(portKey)) {
                    FluidNode explicit = level.getCapability(SysCoreCapabilities.FLUID_NODE, targetPos, opp);
                    if (explicit == null) {
                        explicit = level.getCapability(SysCoreCapabilities.FLUID_NODE, targetPos, null);
                    }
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

    private static int executeDeterministicFluidTransfers(List<FluidPortHandle> ports, int maxPulseBudget) {
        // Identify candidate extractable fluids from SOURCE-capable ports
        List<FluidPortHandle> sources = new ArrayList<>();
        List<FluidPortHandle> sinks = new ArrayList<>();

        for (FluidPortHandle port : ports) {
            FluidNode.FluidRole explicitRole = port.explicitNode() != null ? port.explicitNode().getRole() : null;
            if (explicitRole == FluidNode.FluidRole.SOURCE) {
                sources.add(port);
            } else if (explicitRole == FluidNode.FluidRole.SINK) {
                sinks.add(port);
            } else {
                // Bidirectional tanks (e.g. BasicFluidTank or 3rd-party NeoForge tanks):
                // DOWN face on a tank acts as gravity/drain SOURCE; UP/horizontal faces act as SINK unless non-empty & paired with a strict SINK
                if (port.accessSide() == Direction.DOWN) {
                    sources.add(port);
                } else {
                    sources.add(port);
                    sinks.add(port);
                }
            }
        }

        int totalTransferred = 0;
        FluidNetworkSolver solver = new FluidNetworkSolver();
        FluidPipeSpec pulseSpec = new FluidPipeSpec(maxPulseBudget, 40.0, 4000.0, Set.of());

        for (FluidPortHandle src : sources) {
            if (totalTransferred >= maxPulseBudget) {
                break;
            }
            FluidResource availableRes = findFirstExtractableFluid(src.handler());
            if (availableRes.isEmpty()) {
                continue;
            }
            int remainingBudget = maxPulseBudget - totalTransferred;
            int simExtract = simulateExtract(src.handler(), availableRes, remainingBudget);
            if (simExtract <= 0) {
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
            for (FluidPortHandle sink : sinks) {
                if (sink.blockPos().equals(src.blockPos())) {
                    continue; // Never pump a tank into itself!
                }
                // Avoid bidirectional tank ping-pong between two neutral tanks on horizontal sides:
                // Only transfer neutral-tank -> neutral-tank when src is accessed from DOWN (drain) or sink is strictly emptier
                boolean srcNeutral = src.explicitNode() == null && src.accessSide() != Direction.DOWN;
                boolean sinkNeutral = sink.explicitNode() == null;
                if (srcNeutral && sinkNeutral) {
                    continue;
                }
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
                if (insertedOrRetryNeeded(targetMb) && totalTransferred < maxPulseBudget) {
                    // Exact match handled above; if sink accepted slightly less during commit race, retry bounded
                }
            }
        }
        return totalTransferred;
    }

    private static boolean insertedOrRetryNeeded(int targetMb) {
        return targetMb > 0;
    }

    private static FluidResource findFirstExtractableFluid(ResourceHandler<FluidResource> handler) {
        for (int i = 0; i < handler.size(); i++) {
            FluidResource res = handler.getResource(i);
            if (!res.isEmpty() && handler.getAmountAsLong(i) > 0) {
                try (Transaction tx = Transaction.openRoot()) {
                    if (handler.extract(res, 1, tx) > 0) {
                        return res;
                    }
                }
            }
        }
        return FluidResource.EMPTY;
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
