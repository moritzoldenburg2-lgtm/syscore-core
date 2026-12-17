package de.mts.syscore.platform.blockentity;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.api.ControlEndpoint;
import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.api.MediumType;
import de.mts.syscore.api.TelemetryNode;
import de.mts.syscore.core.cabling.CableBundleNode;
import de.mts.syscore.core.cabling.TrayStrand;
import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.data.TrafficClass;
import de.mts.syscore.core.power.FrequencyProfile;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.api.power.PowerSpec;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.block.CableTrayBlock;
import de.mts.syscore.api.platform.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;

/**
 * BlockEntity for {@link CableTrayBlock} ({@code Kabelkanal}) backed by 8 discrete {@link TrayStrand} lanes.
 *
 * <p>Guarantees:
 * <ul>
 *     <li>Placing an empty neighbor tray opens only the tray housing wall and NEVER creates ghost cable branches.</li>
 *     <li>Up to 8 parallel Data or Power cables traverse the same tray in isolated lanes (`0..7`) without merging.</li>
 *     <li>Attaching 1 external cable branches at most 1 eligible open/muffe strand (with `-1` external exit marker).</li>
 * </ul>
 */
public class CableTrayBlockEntity extends AbstractSysCoreBlockEntity
        implements SysCoreCapabilities.PowerNetworkListener, SysCoreCapabilities.DataNetworkListener {

    private static final int MAX_PULL_BFS_TRAYS = 256;
    private static final PowerSpec SINGLE_STRAND_POWER_SPEC = SysCoreConstants.CORE_VOLTAGE_TIER.toPowerSpec();

    private final CableBundleNode bundle = new CableBundleNode();
    /** Item id of the registered power cable per lane (null = default 230 V cable). */
    private final String[] cableItemIds = new String[CableBundleNode.MAX_SLOTS];
    private int disconnectedSidesMask = 0;

    private double lastVoltageV = 0.0;
    private double lastCurrentA = 0.0;
    private double lastFrequencyHz = SysCoreConstants.NOMINAL_FREQUENCY_HZ;
    private double lastDataLoadMbps = 0.0;
    private double lastDataCapacityMbps = SysCoreConstants.CORE_DATA_BANDWIDTH_MBPS;

    public record RemovedStrandItems(ItemStack cableStack, ItemStack muffeStack) {
        public boolean isEmpty() {
            return cableStack.isEmpty();
        }
    }

    public CableTrayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public void setCableItem(int slot, @Nullable net.minecraft.resources.Identifier itemId) {
        if (slot >= 0 && slot < cableItemIds.length) {
            cableItemIds[slot] = itemId == null ? null : itemId.toString();
            setChanged();
            syncToClients();
        }
    }

    /** Item stack dropped for the power strand in {@code slot} (registered cable or default 230 V cable). */
    public ItemStack cableDrop(int slot, int count) {
        String id = slot >= 0 && slot < cableItemIds.length ? cableItemIds[slot] : null;
        if (id != null) {
            net.minecraft.resources.Identifier rl = net.minecraft.resources.Identifier.tryParse(id);
            if (rl != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl)) {
                return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(rl), count);
            }
        }
        return new ItemStack(ModItems.POWER_CABLE_230V.get(), count);
    }

    /** Jacket colour of the registered cable in {@code slot}; 0 for the default cable. */
    public int cableRgb(int slot) {
        String id = slot >= 0 && slot < cableItemIds.length ? cableItemIds[slot] : null;
        if (id == null) {
            return 0;
        }
        net.minecraft.resources.Identifier rl = net.minecraft.resources.Identifier.tryParse(id);
        return rl == null ? 0 : de.mts.syscore.api.conduit.CableTrayRegistry.getPowerCable(rl)
                .map(de.mts.syscore.api.conduit.PowerCableSpec::renderColorRgb).orElse(0);
    }

    public CableBundleNode getBundle() {
        return bundle;
    }

    public TrayStrand getStrand(int slot) {
        return bundle.getStrand(slot);
    }

    public int countPowerStrands() {
        return bundle.countPowerStrands();
    }

    public int countDataStrands() {
        return bundle.countDataStrands();
    }

    /**
     * Installs a Power Splice Muffe on the first {@link CableMedia#POWER_230V} strand without one.
     *
     * @return slot index (`0..7`) where installed, or `-1` if no eligible power strand exists
     */
    public int installPowerMuffeOnFirstEligibleStrand() {
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.isPower() && !s.hasMuffe()) {
                bundle.setStrand(slot, s.withMuffe(true));
                notifyStrandsChanged();
                return slot;
            }
        }
        return -1;
    }

    /**
     * Finds an existing strand of {@code media} that exits externally (`neighborSlot == -1`) on {@code side}.
     */
    public int findExternalExitSlot(CableMedia media, Direction side) {
        int d = side.get3DDataValue();
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.media() == media && s.isExternalExit(d)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Finds at most ONE eligible strand of {@code media} in this tray that can accept a new external cable connection
     * on {@code side} (only if no strand of {@code media} already exits externally on {@code side}, or if an open
     * `degree <= 1` / `hasMuffe` strand is available when a new external cable requests pairing).
     * Never hijacks closed `degree == 2` pass-through strands!
     */
    public int findBindableStrandForExternalCable(CableMedia media, Direction side) {
        if (isSideDisconnected(side) || findExternalExitSlot(media, side) >= 0) {
            return -1;
        }
        int d = side.get3DDataValue();
        // First priority: an open-ended strand (degree <= 1) not already connected on side
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.media() == media && !s.isConnected(d) && s.degree() <= 1) {
                return slot;
            }
        }
        // Second priority: a POWER_230V strand with an installed Power Splice Muffe
        if (media == CableMedia.POWER_230V) {
            for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                TrayStrand s = bundle.getStrand(slot);
                if (s.isPower() && s.hasMuffe() && !s.isConnected(d) && s.canAcceptNewConnection()) {
                    return slot;
                }
            }
        }
        return -1;
    }

    public boolean bindStrandToExternalSide(int slot, Direction side) {
        TrayStrand s = bundle.getStrand(slot);
        int d = side.get3DDataValue();
        if (s.isEmpty() || isSideDisconnected(side) || (!s.isConnected(d) && !s.canAcceptNewConnection())) {
            return false;
        }
        bundle.setStrand(slot, s.withConnection(d, -1));
        setChanged();
        syncToClients();
        return true;
    }

    public void unlinkExternalExitOnSide(CableMedia media, Direction side) {
        int d = side.get3DDataValue();
        boolean changed = false;
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.media() == media && s.isExternalExit(d)) {
                bundle.setStrand(slot, s.withoutConnection(d));
                changed = true;
            }
        }
        if (changed) {
            setChanged();
            syncToClients();
        }
    }

    public void unlinkPairedTraySlot(Direction side, int neighborRemovedSlot) {
        int d = side.get3DDataValue();
        boolean changed = false;
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.isConnected(d) && s.neighborSlot(d) == neighborRemovedSlot) {
                bundle.setStrand(slot, s.withoutConnection(d));
                changed = true;
            }
        }
        if (changed) {
            setChanged();
            syncToClients();
        }
    }

    /**
     * Mode 2 (Single-Block Placement): Places 1 strand of {@code media} into this tray and auto-pairs 1:1
     * ONLY with unambiguous open ends (`degree <= 1` or Power Muffe) in adjacent blocks, enforcing `degree <= 2`
     * and loop prevention. Never creates branches into empty neighbor trays!
     *
     * @return allocated slot (`0..7`), or `-1` if tray is full
     */
    public int placeSingleStrand(CableMedia media, @Nullable Direction clickedFace) {
        if (!bundle.canAddMedia(media) || level == null) {
            return -1;
        }
        MediumType medium = media == CableMedia.POWER_230V ? MediumType.POWER : MediumType.DATA;

        List<Direction> dirOrder = new ArrayList<>(6);
        if (clickedFace != null) {
            dirOrder.add(clickedFace.getOpposite());
            if (clickedFace != clickedFace.getOpposite()) {
                dirOrder.add(clickedFace);
            }
        }
        for (Direction d : Direction.values()) {
            if (!dirOrder.contains(d)) {
                dirOrder.add(d);
            }
        }

        // Discover candidate 1:1 open ends on neighbors first so we can match their lane index for laser-straight lines!
        record CandidateLink(Direction dir, int neighborTraySlot, @Nullable CableTrayBlockEntity nbTray,
                             @Nullable CableConduitBlockEntity nbCable) {
        }
        List<CandidateLink> candidates = new ArrayList<>(2);
        int preferredSlot = -1;

        for (Direction dir : dirOrder) {
            if (candidates.size() >= 2 || isSideDisconnected(dir)) {
                continue;
            }
            BlockPos nbPos = worldPosition.relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            Direction opp = dir.getOpposite();
            BlockEntity nbBe = level.getBlockEntity(nbPos);

            if (nbBe instanceof CableTrayBlockEntity nbTray && !nbTray.isSideDisconnected(opp)) {
                int openSlot = nbTray.findSingleUnambiguousOpenStrandForTrayNeighbor(media, opp, preferredSlot);
                if (openSlot >= 0) {
                    if (candidates.size() == 1 && level instanceof ServerLevel serverLevel) {
                        CandidateLink first = candidates.get(0);
                        BlockPos firstPos = worldPosition.relative(first.dir());
                        if (WorldNetworkBridge.areTwoNodesAlreadyConnected(
                                serverLevel, firstPos, first.neighborTraySlot(), nbPos, openSlot, medium)) {
                            continue; // Refuse closing a loop!
                        }
                    }
                    candidates.add(new CandidateLink(dir, openSlot, nbTray, null));
                    if (preferredSlot < 0 && bundle.getStrand(openSlot).isEmpty()) {
                        preferredSlot = openSlot;
                    }
                }
            } else if (nbBe instanceof CableConduitBlockEntity nbCable
                    && nbCable.getMediumType() == medium
                    && !nbCable.isSideDisconnected(opp)
                    && nbCable.canAcceptNewConnection()
                    && findExternalExitSlot(media, dir) < 0) {
                if (candidates.size() == 1 && level instanceof ServerLevel serverLevel) {
                    CandidateLink first = candidates.get(0);
                    BlockPos firstPos = worldPosition.relative(first.dir());
                    if (WorldNetworkBridge.areTwoNodesAlreadyConnected(
                            serverLevel, firstPos, first.neighborTraySlot(), nbPos, -1, medium)) {
                        continue; // Refuse closing a loop!
                    }
                }
                candidates.add(new CandidateLink(dir, -1, null, nbCable));
            } else if (!(level.getBlockState(nbPos).getBlock() instanceof CableTrayBlock)
                    && !(level.getBlockState(nbPos).getBlock() instanceof CableConduitBlock)
                    && findExternalExitSlot(media, dir) < 0
                    && hasExternalEndpoint(level, nbPos, opp, medium)) {
                candidates.add(new CandidateLink(dir, -1, null, null));
            }
        }

        int mySlot = bundle.preferredFreeSlot(preferredSlot);
        if (mySlot < 0) {
            return -1;
        }
        TrayStrand strand = TrayStrand.createIsolated(media);
        for (CandidateLink link : candidates) {
            int d = link.dir().get3DDataValue();
            int opp = link.dir().getOpposite().get3DDataValue();
            if (link.nbTray() != null) {
                strand = strand.withConnection(d, link.neighborTraySlot());
                TrayStrand nbS = link.nbTray().getStrand(link.neighborTraySlot()).withConnection(opp, mySlot);
                link.nbTray().bundle.setStrand(link.neighborTraySlot(), nbS);
                link.nbTray().setChanged();
                link.nbTray().syncToClients();
            } else if (link.nbCable() != null) {
                strand = strand.withConnection(d, -1);
                link.nbCable().setConnectionBitInternal(link.dir().getOpposite(), true);
            } else {
                strand = strand.withConnection(d, -1);
            }
        }

        bundle.setStrand(mySlot, strand);
        notifyStrandsChanged();
        return mySlot;
    }

    private int findSingleUnambiguousOpenStrandForTrayNeighbor(CableMedia media, Direction sideTowardNew, int preferredSlot) {
        int d = sideTowardNew.get3DDataValue();
        if (preferredSlot >= 0 && preferredSlot < CableBundleNode.MAX_SLOTS) {
            TrayStrand pref = bundle.getStrand(preferredSlot);
            if (pref.media() == media && !pref.isConnected(d) && (pref.degree() <= 1 || pref.hasMuffe())) {
                return preferredSlot;
            }
        }
        int found = -1;
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.media() == media && !s.isConnected(d) && s.degree() <= 1) {
                if (found >= 0) {
                    // Multiple open strands exist -> prefer the lowest free-matching lane deterministically only if unambiguous, else first open
                    return found;
                }
                found = slot;
            }
        }
        if (found >= 0) {
            return found;
        }
        if (media == CableMedia.POWER_230V) {
            for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                TrayStrand s = bundle.getStrand(slot);
                if (s.isPower() && s.hasMuffe() && !s.isConnected(d) && s.canAcceptNewConnection()) {
                    return slot;
                }
            }
        }
        return -1;
    }

    /**
     * Mode 1 (Point-to-Point BFS Cable Pulling): Finds the shortest path of connected {@link CableTrayBlockEntity}
     * blocks from {@code startPos} to {@code endPos} where every block has at least 1 free lane for {@code media}.
     */
    public static List<BlockPos> findShortestTrayPullPath(Level level, BlockPos startPos, BlockPos endPos, CableMedia media) {
        if (level == null || startPos == null || endPos == null) {
            return List.of();
        }
        if (!(level.getBlockEntity(startPos) instanceof CableTrayBlockEntity startTray)
                || !startTray.getBundle().canAddMedia(media)) {
            return List.of();
        }
        if (startPos.equals(endPos)) {
            return List.of(startPos.immutable());
        }

        Queue<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, BlockPos> parent = new LinkedHashMap<>();
        queue.add(startPos.immutable());
        parent.put(startPos.immutable(), startPos.immutable());

        while (!queue.isEmpty() && parent.size() < MAX_PULL_BFS_TRAYS) {
            BlockPos cur = queue.poll();
            if (!(level.getBlockEntity(cur) instanceof CableTrayBlockEntity curTray)) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                if (curTray.isSideDisconnected(dir)) {
                    continue;
                }
                BlockPos next = cur.relative(dir);
                if (parent.containsKey(next) || !level.isLoaded(next)) {
                    continue;
                }
                if (!(level.getBlockEntity(next) instanceof CableTrayBlockEntity nextTray)
                        || nextTray.isSideDisconnected(dir.getOpposite())
                        || !nextTray.getBundle().canAddMedia(media)) {
                    continue;
                }
                BlockPos imm = next.immutable();
                parent.put(imm, cur);
                if (imm.equals(endPos)) {
                    List<BlockPos> path = new ArrayList<>();
                    BlockPos step = imm;
                    while (!step.equals(startPos)) {
                        path.add(step);
                        step = parent.get(step);
                    }
                    path.add(startPos.immutable());
                    Collections.reverse(path);
                    return path;
                }
                queue.add(imm);
            }
        }
        return List.of();
    }

    /**
     * Commits an isolated point-to-point strand along {@code path} (`[P_0 .. P_{n-1}]`), selecting a consistent
     * physical lane index whenever available and optionally binding `P_0` / `P_{n-1}` 1:1 to an adjacent open
     * external cable or machine endpoint.
     *
     * @return primary lane index (`0..7`) allocated at `P_0`, or `-1` on failure
     */
    public static int commitPulledStrandPath(
            Level level,
            List<BlockPos> path,
            CableMedia media,
            @Nullable Direction startHitFace,
            @Nullable Direction endHitFace
    ) {
        if (level == null || path.isEmpty()) {
            return -1;
        }
        List<CableTrayBlockEntity> trays = new ArrayList<>(path.size());
        for (BlockPos p : path) {
            if (!(level.getBlockEntity(p) instanceof CableTrayBlockEntity t) || !t.getBundle().canAddMedia(media)) {
                return -1;
            }
            trays.add(t);
        }

        // Choose the lane index (0..7) that is free in the highest number of trays along the path for visual straightness!
        int bestPreferredLane = 0;
        int bestFreeScore = -1;
        for (int lane = 0; lane < CableBundleNode.MAX_SLOTS; lane++) {
            int score = 0;
            for (CableTrayBlockEntity t : trays) {
                if (t.getStrand(lane).isEmpty()) {
                    score++;
                }
            }
            if (score > bestFreeScore) {
                bestFreeScore = score;
                bestPreferredLane = lane;
            }
        }

        int[] allocatedSlots = new int[trays.size()];
        TrayStrand[] builtStrands = new TrayStrand[trays.size()];
        for (int i = 0; i < trays.size(); i++) {
            int slot = trays.get(i).getBundle().preferredFreeSlot(bestPreferredLane);
            if (slot < 0) {
                return -1;
            }
            allocatedSlots[i] = slot;
            builtStrands[i] = TrayStrand.createIsolated(media);
        }

        for (int i = 0; i + 1 < trays.size(); i++) {
            Direction dir = directionBetween(path.get(i), path.get(i + 1));
            if (dir == null) {
                return -1;
            }
            builtStrands[i] = builtStrands[i].withConnection(dir.get3DDataValue(), allocatedSlots[i + 1]);
            builtStrands[i + 1] = builtStrands[i + 1].withConnection(dir.getOpposite().get3DDataValue(), allocatedSlots[i]);
        }

        // Write strands into all trays first so external endpoint checks see the occupied slots
        for (int i = 0; i < trays.size(); i++) {
            trays.get(i).getBundle().setStrand(allocatedSlots[i], builtStrands[i]);
        }

        // Bind open external cable/machine at start (P_0) and end (P_{n-1}) if an open external endpoint sits there
        tryBindEndpointToExternal(level, trays.get(0), allocatedSlots[0], media, startHitFace);
        if (trays.size() > 1) {
            tryBindEndpointToExternal(level, trays.get(trays.size() - 1), allocatedSlots[trays.size() - 1], media, endHitFace);
        }

        for (CableTrayBlockEntity t : trays) {
            t.setChanged();
            t.syncToClients();
        }
        if (level instanceof ServerLevel serverLevel) {
            for (BlockPos p : path) {
                WorldNetworkBridge.recomputeAround(serverLevel, p);
            }
        }
        return allocatedSlots[0];
    }

    private static void tryBindEndpointToExternal(
            Level level,
            CableTrayBlockEntity tray,
            int slot,
            CableMedia media,
            @Nullable Direction hitFace
    ) {
        TrayStrand s = tray.getStrand(slot);
        if (!s.canAcceptNewConnection()) {
            return;
        }
        MediumType medium = media == CableMedia.POWER_230V ? MediumType.POWER : MediumType.DATA;
        List<Direction> dirs = new ArrayList<>(6);
        if (hitFace != null) {
            dirs.add(hitFace);
            dirs.add(hitFace.getOpposite());
        }
        for (Direction d : Direction.values()) {
            if (!dirs.contains(d)) {
                dirs.add(d);
            }
        }
        for (Direction dir : dirs) {
            if (tray.isSideDisconnected(dir) || s.isConnected(dir.get3DDataValue()) || tray.findExternalExitSlot(media, dir) >= 0) {
                continue;
            }
            BlockPos nbPos = tray.getBlockPos().relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            Direction opp = dir.getOpposite();
            BlockEntity nbBe = level.getBlockEntity(nbPos);
            if (nbBe instanceof CableConduitBlockEntity nbCable
                    && nbCable.getMediumType() == medium
                    && !nbCable.isSideDisconnected(opp)
                    && nbCable.canAcceptNewConnection()) {
                tray.bundle.setStrand(slot, s.withConnection(dir.get3DDataValue(), -1));
                nbCable.setConnectionBitInternal(opp, true);
                return;
            }
            BlockState nbState = level.getBlockState(nbPos);
            if (!(nbState.getBlock() instanceof CableTrayBlock)
                    && !(nbState.getBlock() instanceof CableConduitBlock)
                    && hasExternalEndpoint(level, nbPos, opp, medium)) {
                tray.bundle.setStrand(slot, s.withConnection(dir.get3DDataValue(), -1));
                return;
            }
        }
    }

    private static @Nullable Direction directionBetween(BlockPos from, BlockPos to) {
        for (Direction d : Direction.values()) {
            if (from.relative(d).equals(to)) {
                return d;
            }
        }
        return null;
    }

    private static boolean hasExternalEndpoint(Level level, BlockPos nbPos, Direction opp, MediumType medium) {
        if (medium == MediumType.POWER) {
            return level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, opp) != null
                    || level.getCapability(SysCoreCapabilities.POWER_NODE, nbPos, null) != null;
        }
        return level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, opp) != null
                || level.getCapability(SysCoreCapabilities.DATA_NODE, nbPos, null) != null;
    }

    public RemovedStrandItems removeLastStrandWithItems() {
        int slot = bundle.findLastOccupiedSlot();
        if (slot < 0) {
            return new RemovedStrandItems(ItemStack.EMPTY, ItemStack.EMPTY);
        }
        TrayStrand removed = bundle.getStrand(slot);
        unlinkStrandFromAllNeighbors(slot, removed);
        bundle.setStrand(slot, TrayStrand.EMPTY);
        ItemStack powerDrop = removed.isPower() ? cableDrop(slot, 1) : ItemStack.EMPTY;
        cableItemIds[slot] = null;
        notifyStrandsChanged();

        ItemStack cable = removed.isPower()
                ? powerDrop
                : new ItemStack(ModItems.COPPER_DATA_CABLE.get());
        ItemStack muffe = removed.hasMuffe()
                ? new ItemStack(ModItems.POWER_SPLICE_MUFFE.get())
                : ItemStack.EMPTY;
        return new RemovedStrandItems(cable, muffe);
    }

    private void unlinkStrandFromAllNeighbors(int mySlot, TrayStrand strand) {
        if (level == null || strand.isEmpty()) {
            return;
        }
        MediumType medium = strand.isPower() ? MediumType.POWER : MediumType.DATA;
        for (Direction dir : Direction.values()) {
            int d = dir.get3DDataValue();
            if (!strand.isConnected(d)) {
                continue;
            }
            BlockPos nbPos = worldPosition.relative(dir);
            if (!level.isLoaded(nbPos)) {
                continue;
            }
            Direction opp = dir.getOpposite();
            int nbSlot = strand.neighborSlot(d);
            BlockEntity nbBe = level.getBlockEntity(nbPos);
            if (nbSlot >= 0 && nbBe instanceof CableTrayBlockEntity nbTray) {
                nbTray.unlinkPairedTraySlot(opp, mySlot);
            } else if (nbSlot == -1 && nbBe instanceof CableConduitBlockEntity nbCable && nbCable.getMediumType() == medium) {
                nbCable.setConnectionBitInternal(opp, false);
            }
        }
    }

    /**
     * Prunes ONLY broken links whose target neighbor block/strand was removed or wrench-disconnected.
     * NEVER creates new connections into empty trays or adjacent cables!
     */
    public void pruneBrokenStrandLinks() {
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean changed = false;
        for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
            TrayStrand s = bundle.getStrand(slot);
            if (s.isEmpty()) {
                continue;
            }
            MediumType medium = s.isPower() ? MediumType.POWER : MediumType.DATA;
            TrayStrand cur = s;
            for (Direction dir : Direction.values()) {
                int d = dir.get3DDataValue();
                if (!cur.isConnected(d)) {
                    continue;
                }
                if (isSideDisconnected(dir)) {
                    cur = cur.withoutConnection(d);
                    continue;
                }
                BlockPos nbPos = worldPosition.relative(dir);
                if (!level.isLoaded(nbPos)) {
                    continue;
                }
                Direction opp = dir.getOpposite();
                int opp3D = opp.get3DDataValue();
                int nbSlot = cur.neighborSlot(d);
                BlockEntity nbBe = level.getBlockEntity(nbPos);
                if (nbSlot >= 0) {
                    if (!(nbBe instanceof CableTrayBlockEntity nbTray)
                            || nbTray.isSideDisconnected(opp)
                            || nbTray.getStrand(nbSlot).media() != cur.media()
                            || !nbTray.getStrand(nbSlot).isConnected(opp3D)
                            || nbTray.getStrand(nbSlot).neighborSlot(opp3D) != slot) {
                        cur = cur.withoutConnection(d);
                    }
                } else {
                    if (nbBe instanceof CableConduitBlockEntity nbCable) {
                        if (nbCable.getMediumType() != medium || nbCable.isSideDisconnected(opp) || !nbCable.isConnected(opp)) {
                            cur = cur.withoutConnection(d);
                        }
                    } else {
                        BlockState nbState = level.getBlockState(nbPos);
                        if (nbState.getBlock() instanceof CableTrayBlock
                                || nbState.getBlock() instanceof CableConduitBlock
                                || !hasExternalEndpoint(level, nbPos, opp, medium)) {
                            cur = cur.withoutConnection(d);
                        }
                    }
                }
            }
            if (!cur.equals(s)) {
                bundle.setStrand(slot, cur);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
            syncToClients();
        }
    }

    private void notifyStrandsChanged() {
        pruneBrokenStrandLinks();
        setChanged();
        syncToClients();
        if (level != null && !level.isClientSide()) {
            BlockState current = getBlockState();
            if (current.getBlock() instanceof CableTrayBlock trayBlock) {
                BlockState refreshed = trayBlock.computeConnections(current, level, worldPosition);
                if (refreshed != current) {
                    level.setBlock(worldPosition, refreshed, Block.UPDATE_ALL);
                } else {
                    level.updateNeighborsAt(worldPosition, trayBlock);
                }
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
            }
        }
    }

    public boolean isSideDisconnected(@Nullable Direction side) {
        if (side == null) {
            return false;
        }
        return (disconnectedSidesMask & (1 << side.get3DDataValue())) != 0;
    }

    public boolean toggleSideConnection(Direction side) {
        int bit = 1 << side.get3DDataValue();
        boolean nowDisconnected = (disconnectedSidesMask & bit) == 0;
        if (nowDisconnected) {
            disconnectedSidesMask |= bit;
            if (level != null && !level.isClientSide()) {
                int d = side.get3DDataValue();
                Direction opp = side.getOpposite();
                BlockPos nbPos = worldPosition.relative(side);
                BlockEntity nbBe = level.getBlockEntity(nbPos);
                for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                    TrayStrand s = bundle.getStrand(slot);
                    if (!s.isConnected(d)) {
                        continue;
                    }
                    int nbSlot = s.neighborSlot(d);
                    bundle.setStrand(slot, s.withoutConnection(d));
                    if (nbSlot >= 0 && nbBe instanceof CableTrayBlockEntity nbTray) {
                        nbTray.unlinkPairedTraySlot(opp, slot);
                    } else if (nbSlot == -1 && nbBe instanceof CableConduitBlockEntity nbCable) {
                        nbCable.setConnectionBitInternal(opp, false);
                    }
                }
            }
        } else {
            disconnectedSidesMask &= ~bit;
        }
        pruneBrokenStrandLinks();
        setChanged();
        syncToClients();
        if (level != null && !level.isClientSide()) {
            BlockState current = getBlockState();
            if (current.getBlock() instanceof CableTrayBlock trayBlock) {
                level.setBlock(worldPosition, trayBlock.computeConnections(current, level, worldPosition), Block.UPDATE_ALL);
            }
            BlockPos neighborPos = worldPosition.relative(side);
            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof CableTrayBlock nbTray) {
                level.setBlock(neighborPos, nbTray.computeConnections(neighborState, level, neighborPos), Block.UPDATE_ALL);
            } else if (neighborState.getBlock() instanceof CableConduitBlock nbConduit) {
                level.setBlock(neighborPos, nbConduit.computeConnections(neighborState, level, neighborPos), Block.UPDATE_ALL);
            }
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, worldPosition);
                WorldNetworkBridge.recomputeAround(serverLevel, neighborPos);
            }
        }
        return !nowDisconnected;
    }

    public @Nullable PowerNode getStrandPowerNode(int slot) {
        TrayStrand s = bundle.getStrand(slot);
        if (!s.isPower()) {
            return null;
        }
        return new PowerNode() {
            @Override
            public String getNodeId() {
                return "cable_tray_power_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ() + "_lane_" + slot;
            }

            @Override
            public PowerRole getRole() {
                return PowerRole.CONDUIT;
            }

            @Override
            public PowerSpec getPowerSpec() {
                return SINGLE_STRAND_POWER_SPEC;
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
                return lastFrequencyHz;
            }

            @Override
            public boolean isEnabled() {
                return enabled;
            }
        };
    }

    public @Nullable DataDeviceNode getStrandDataNode(int slot) {
        TrayStrand s = bundle.getStrand(slot);
        if (!s.isData()) {
            return null;
        }
        return new DataDeviceNode() {
            @Override
            public String getNodeId() {
                return "cable_tray_data_" + worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ() + "_lane_" + slot;
            }

            @Override
            public DataRole getRole() {
                return DataRole.CABLE;
            }

            @Override
            public int getVlanId() {
                return 0;
            }

            @Override
            public double getRequiredBandwidthMbps() {
                return 0.0;
            }

            @Override
            public TrafficClass getTrafficClass() {
                return TrafficClass.TELEMETRY;
            }

            @Override
            public double getMaxAllowedLatencyMs() {
                return 100.0;
            }

            @Override
            public Optional<TelemetryNode> asTelemetry() {
                return Optional.empty();
            }

            @Override
            public Optional<ControlEndpoint> asControl() {
                return Optional.empty();
            }
        };
    }

    public @Nullable PowerNode getPowerNode(@Nullable Direction side) {
        if (isSideDisconnected(side)) {
            return null;
        }
        if (side == null) {
            for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
                if (bundle.getStrand(i).isPower()) {
                    return getStrandPowerNode(i);
                }
            }
            return null;
        }
        int exitSlot = findExternalExitSlot(CableMedia.POWER_230V, side);
        return exitSlot >= 0 ? getStrandPowerNode(exitSlot) : null;
    }

    public @Nullable DataDeviceNode getDataNode(@Nullable Direction side) {
        if (isSideDisconnected(side)) {
            return null;
        }
        if (side == null) {
            for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
                if (bundle.getStrand(i).isData()) {
                    return getStrandDataNode(i);
                }
            }
            return null;
        }
        int exitSlot = findExternalExitSlot(CableMedia.DATA_COPPER, side);
        return exitSlot >= 0 ? getStrandDataNode(exitSlot) : null;
    }

    @Override
    public void applyPowerSolveResult(PowerSolveResult result) {
        this.lastVoltageV = result.busVoltageV();
        this.lastCurrentA = Math.max(result.ampsL1(), Math.max(result.ampsL2(), result.ampsL3()));
        this.lastFrequencyHz = result.busFrequencyHz();
        if (result.lockoutReason() != LockoutReason.NONE) {
            this.lockoutReason = result.lockoutReason();
            this.machineState = result.lockoutReason() == LockoutReason.OVERCURRENT ? MachineState.TRIPPED : MachineState.LOCKOUT;
        } else if (this.lockoutReason == LockoutReason.NONE) {
            this.machineState = lastVoltageV >= SysCoreConstants.CORE_MIN_OPERATING_VOLTAGE_V ? MachineState.RUNNING : MachineState.IDLE;
        }
        setChanged();
    }

    @Override
    public void applyDataSolveResult(DataSolveResult result, double localEdgeLoadMbps, double localEdgeCapacityMbps, double localLatencyMs) {
        this.lastDataLoadMbps = localEdgeLoadMbps;
        this.lastDataCapacityMbps = localEdgeCapacityMbps;
        setChanged();
    }

    public double getLastVoltageV() {
        return lastVoltageV;
    }

    public double getLastCurrentA() {
        return lastCurrentA;
    }

    public double getLastDataLoadMbps() {
        return lastDataLoadMbps;
    }

    public double getLastDataCapacityMbps() {
        return lastDataCapacityMbps;
    }

    public Component buildStatusMessage() {
        int p = countPowerStrands();
        int d = countDataStrands();
        int total = p + d;
        if (total == 0) {
            return Component.translatable("diagnostic.syscore.cable_tray.empty");
        }
        return Component.translatable(
                "diagnostic.syscore.cable_tray.status",
                String.valueOf(p),
                String.valueOf(d),
                String.valueOf(total),
                String.valueOf(CableBundleNode.MAX_SLOTS)
        );
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            int p = countPowerStrands();
            int d = countDataStrands();
            int m = bundle.countMuffeStrands();
            for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                TrayStrand s = bundle.getStrand(slot);
                if (!s.isEmpty()) {
                    unlinkStrandFromAllNeighbors(slot, s);
                }
            }
            for (int slot = 0; slot < CableBundleNode.MAX_SLOTS; slot++) {
                if (bundle.getStrand(slot).isPower()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), cableDrop(slot, 1));
                }
            }
            if (d > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.COPPER_DATA_CABLE.get(), d));
            }
            if (m > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.POWER_SPLICE_MUFFE.get(), m));
            }
            bundle.clearAll();
        }
        super.preRemoveSideEffects(pos, state);
    }

    private static int packNeighborSlots(TrayStrand s) {
        int packed = 0;
        for (int d = 0; d < 6; d++) {
            int ns = s.neighborSlot(d);
            int nib = (ns >= 0 && ns < 8) ? ns : 0xF;
            packed |= (nib << (d * 4));
        }
        return packed;
    }

    private static byte[] unpackNeighborSlots(int packed) {
        byte[] arr = new byte[6];
        for (int d = 0; d < 6; d++) {
            int nib = (packed >>> (d * 4)) & 0xF;
            arr[d] = (nib < 8) ? (byte) nib : (byte) -1;
        }
        return arr;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("DisconnectedSides", disconnectedSidesMask);
        for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
            TrayStrand s = bundle.getStrand(i);
            output.putString("StrandMedia_" + i, s.media().name());
            output.putInt("StrandMask_" + i, s.connectionMask() & 0x3F);
            output.putInt("StrandNb_" + i, packNeighborSlots(s));
            output.putBoolean("StrandMuffe_" + i, s.hasMuffe());
            if (cableItemIds[i] != null) {
                output.putString("StrandCable_" + i, cableItemIds[i]);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.disconnectedSidesMask = input.getIntOr("DisconnectedSides", 0) & 0x3F;
        for (int i = 0; i < CableBundleNode.MAX_SLOTS; i++) {
            String cableStr = input.getStringOr("StrandCable_" + i, "");
            cableItemIds[i] = cableStr.isEmpty() ? null : cableStr;
            String mediaStr = input.getStringOr("StrandMedia_" + i, "");
            if (!mediaStr.isEmpty()) {
                CableMedia media;
                try {
                    media = CableMedia.valueOf(mediaStr);
                } catch (IllegalArgumentException e) {
                    media = CableMedia.NONE;
                }
                if (media == CableMedia.NONE) {
                    bundle.setStrand(i, TrayStrand.EMPTY);
                } else {
                    byte mask = (byte) (input.getIntOr("StrandMask_" + i, 0) & 0x3F);
                    byte[] nb = unpackNeighborSlots(input.getIntOr("StrandNb_" + i, 0xFFFFFF));
                    boolean muffe = input.getBooleanOr("StrandMuffe_" + i, false);
                    bundle.setStrand(i, new TrayStrand(media, mask, nb, muffe));
                }
            } else {
                // Legacy world fallback: migrate kind without ghost branch masks
                int legacyWord = input.getIntOr("Strand_" + i, 0);
                int kind = legacyWord & 0x3;
                if (kind == CableBundleNode.KIND_POWER) {
                    bundle.setStrand(i, TrayStrand.createIsolated(CableMedia.POWER_230V));
                } else if (kind == CableBundleNode.KIND_DATA) {
                    bundle.setStrand(i, TrayStrand.createIsolated(CableMedia.DATA_COPPER));
                } else {
                    bundle.setStrand(i, TrayStrand.EMPTY);
                }
            }
        }
    }
}
