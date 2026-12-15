package de.mts.syscore.platform.network;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.graph.ZeroTickTopologyGraph;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PhaseConfig;
import de.mts.syscore.core.power.PowerNetworkSolver;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.power.PowerSpec;
import de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.FeConverterBlockEntity;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Event-driven Zero-Tick World Network Bridge.
 * Re-solves connected SysCore 400V electrical segments ONLY on block placement, break, or diagnostic inspection
 * (zero per-tick polling), pushing live Voltage/Current/Frequency/Lockout state to machines and cables.
 */
public final class WorldNetworkBridge {

    private static final int MAX_BFS_NODES = 256;
    private static final String POWER_LAYER = "power_400v";

    private static final PowerSpec CORE_CABLE_SPEC = new PowerSpec(
            SysCoreConstants.NOMINAL_VOLTAGE_V,
            SysCoreConstants.CORE_CABLE_MAX_AMPS,
            PhaseConfig.THREE_PHASE_N,
            SysCoreConstants.NOMINAL_FREQUENCY_HZ,
            0.01
    );

    private WorldNetworkBridge() {
    }

    public static void recomputeAround(ServerLevel level, BlockPos origin) {
        if (level == null || origin == null) {
            return;
        }
        Set<BlockPos> seeds = new HashSet<>();
        if (isPowerBlockEntity(level.getBlockEntity(origin))) {
            seeds.add(origin);
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = origin.relative(dir);
            if (isPowerBlockEntity(level.getBlockEntity(neighbor))) {
                seeds.add(neighbor);
            }
        }
        Set<BlockPos> globalVisited = new HashSet<>();
        for (BlockPos seed : seeds) {
            if (!globalVisited.contains(seed)) {
                solveConnectedPowerSegment(level, seed, globalVisited);
            }
        }
    }

    private static void solveConnectedPowerSegment(ServerLevel level, BlockPos start, Set<BlockPos> globalVisited) {
        ZeroTickTopologyGraph<PowerNode, PowerSpec> graph = new ZeroTickTopologyGraph<>();
        Map<BlockPos, BlockEntity> foundEntities = new HashMap<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        globalVisited.add(start);

        while (!queue.isEmpty() && foundEntities.size() < MAX_BFS_NODES) {
            BlockPos pos = queue.poll();
            BlockEntity be = level.getBlockEntity(pos);
            if (!isPowerBlockEntity(be)) {
                continue;
            }
            foundEntities.put(pos, be);
            ZeroTickTopologyGraph.LayerKey key = toKey(pos);
            graph.addNode(key, adaptPowerNode(pos, be));

            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                BlockEntity nextBe = level.getBlockEntity(next);
                if (isPowerBlockEntity(nextBe)) {
                    if (globalVisited.add(next)) {
                        queue.add(next);
                    }
                    if (foundEntities.containsKey(next)) {
                        graph.connect(key, toKey(next), CORE_CABLE_SPEC);
                    }
                }
            }
        }

        if (foundEntities.isEmpty()) {
            return;
        }

        PowerNetworkSolver solver = new PowerNetworkSolver();
        for (Set<ZeroTickTopologyGraph.LayerKey> component : graph.getConnectedComponents()) {
            PowerSolveResult result = solver.solveComponent(graph, component);
            double maxCurrent = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));

            for (ZeroTickTopologyGraph.LayerKey key : component) {
                BlockPos pos = new BlockPos(key.pos().x(), key.pos().y(), key.pos().z());
                BlockEntity be = foundEntities.get(pos);
                if (be instanceof Tier1MachineBlockEntity machine) {
                    machine.applyPowerSolveResult(result);
                } else if (be instanceof CableConduitBlockEntity cable && cable.getMediumType() == MediumType.POWER) {
                    cable.updateDiagnostics(maxCurrent, cable.getCapacity(), cable.getLastLatencyMs(), result.lockoutReason());
                }
            }
        }
    }

    private static boolean isPowerBlockEntity(BlockEntity be) {
        if (be instanceof FeConverterBlockEntity || be instanceof Tier1MachineBlockEntity) {
            return true;
        }
        return be instanceof CableConduitBlockEntity cable && cable.getMediumType() == MediumType.POWER;
    }

    private static ZeroTickTopologyGraph.LayerKey toKey(BlockPos pos) {
        return new ZeroTickTopologyGraph.LayerKey(new NodePos(pos.getX(), pos.getY(), pos.getZ()), POWER_LAYER);
    }

    private static PowerNode adaptPowerNode(BlockPos pos, BlockEntity be) {
        if (be instanceof FeConverterBlockEntity conv) {
            return conv;
        }
        if (be instanceof Tier1MachineBlockEntity machine) {
            String id = machine.getLogic().getNodeId();
            double watts = machine.getMachineType().getBasePowerWatts();
            boolean enabled = machine.getLogic().isEnabled();
            return new PowerNode() {
                @Override
                public String getNodeId() {
                    return id;
                }

                @Override
                public PowerRole getRole() {
                    return PowerRole.CONSUMER;
                }

                @Override
                public PowerSpec getPowerSpec() {
                    return CORE_CABLE_SPEC;
                }

                @Override
                public FrequencyProfile getFrequencyProfile() {
                    return FrequencyProfile.STANDARD_50HZ;
                }

                @Override
                public double getActivePowerWatts() {
                    return watts;
                }

                @Override
                public double getActualFrequencyHz() {
                    return SysCoreConstants.NOMINAL_FREQUENCY_HZ;
                }

                @Override
                public boolean isEnabled() {
                    return enabled;
                }
            };
        }
        String id = "cable_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
        boolean enabled = !(be instanceof AbstractSysCoreBlockEntity sysBe) || sysBe.isEnabled();
        return new PowerNode() {
            @Override
            public String getNodeId() {
                return id;
            }

            @Override
            public PowerRole getRole() {
                return PowerRole.CONDUIT;
            }

            @Override
            public PowerSpec getPowerSpec() {
                return CORE_CABLE_SPEC;
            }

            @Override
            public FrequencyProfile getFrequencyProfile() {
                return FrequencyProfile.STANDARD_50HZ;
            }

            @Override
            public double getActivePowerWatts() {
                return 0.0;
            }

            @Override
            public double getActualFrequencyHz() {
                return SysCoreConstants.NOMINAL_FREQUENCY_HZ;
            }

            @Override
            public boolean isEnabled() {
                return enabled;
            }
        };
    }
}

