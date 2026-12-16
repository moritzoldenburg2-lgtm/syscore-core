package de.mts.syscore.core.cabling;

import java.util.Arrays;
import java.util.Objects;

/**
 * Discrete physical lane strand (`0..7`) inside a {@code syscore:cable_tray}.
 *
 * <p>Replaces aggregate media counters with per-lane topology state:
 * <ul>
 *     <li>{@code connectionMask}: 6-bit direction mask (`bit = 1 << dir3D`) for THIS strand alone.</li>
 *     <li>{@code neighborSlots}: length-6 array mapping each direction (`0..5`) to the paired target lane (`0..7`)
 *         in an adjacent {@code CableTray}, or {@code -1} when exiting to an external cable/machine (or unconnected).</li>
 *     <li>{@code hasMuffe}: permitted exclusively for {@link CableMedia#POWER_230V}; without a Muffe,
 *         {@code Integer.bitCount(connectionMask & 0x3F) <= 2} is strictly enforced.</li>
 * </ul>
 */
public record TrayStrand(
        CableMedia media,
        byte connectionMask,
        byte[] neighborSlots,
        boolean hasMuffe
) {

    public enum CableMedia {
        NONE,
        POWER_230V,
        DATA_COPPER
    }

    private static final byte[] NO_NEIGHBORS = {-1, -1, -1, -1, -1, -1};

    public static final TrayStrand EMPTY = new TrayStrand(CableMedia.NONE, (byte) 0, NO_NEIGHBORS, false);

    public TrayStrand {
        Objects.requireNonNull(media, "media");
        byte[] copy = new byte[6];
        Arrays.fill(copy, (byte) -1);
        if (media == CableMedia.NONE) {
            connectionMask = 0;
            hasMuffe = false;
        } else {
            connectionMask = (byte) (connectionMask & 0x3F);
            if (media != CableMedia.POWER_230V) {
                hasMuffe = false;
            }
            if (!hasMuffe && Integer.bitCount(connectionMask & 0x3F) > 2) {
                // Enforce strict point-to-point degree <= 2 invariant when no power splice Muffe is installed
                int trimmed = 0;
                int kept = 0;
                for (int d = 0; d < 6 && kept < 2; d++) {
                    if ((connectionMask & (1 << d)) != 0) {
                        trimmed |= (1 << d);
                        kept++;
                    }
                }
                connectionMask = (byte) trimmed;
            }
            if (neighborSlots != null) {
                for (int d = 0; d < Math.min(6, neighborSlots.length); d++) {
                    if ((connectionMask & (1 << d)) != 0 && neighborSlots[d] >= 0 && neighborSlots[d] < 8) {
                        copy[d] = neighborSlots[d];
                    }
                }
            }
        }
        neighborSlots = copy;
    }

    public static TrayStrand createIsolated(CableMedia media) {
        if (media == null || media == CableMedia.NONE) {
            return EMPTY;
        }
        return new TrayStrand(media, (byte) 0, NO_NEIGHBORS, false);
    }

    public boolean isEmpty() {
        return media == CableMedia.NONE;
    }

    public boolean isPower() {
        return media == CableMedia.POWER_230V;
    }

    public boolean isData() {
        return media == CableMedia.DATA_COPPER;
    }

    public int degree() {
        return Integer.bitCount(connectionMask & 0x3F);
    }

    public int maxDegree() {
        if (media == CableMedia.NONE) {
            return 0;
        }
        return (media == CableMedia.POWER_230V && hasMuffe) ? 6 : 2;
    }

    public boolean canAcceptNewConnection() {
        return !isEmpty() && degree() < maxDegree();
    }

    public boolean isConnected(int dir3D) {
        return dir3D >= 0 && dir3D < 6 && (connectionMask & (1 << dir3D)) != 0;
    }

    /**
     * Returns the paired lane index (`0..7`) in the neighbor tray along {@code dir3D},
     * or {@code -1} if exiting to an external cable/machine or unconnected.
     */
    public int neighborSlot(int dir3D) {
        return (dir3D >= 0 && dir3D < 6 && isConnected(dir3D)) ? neighborSlots[dir3D] : -1;
    }

    /**
     * True when this strand is connected along {@code dir3D} and exits the tray into a standalone cable or machine
     * (`neighborSlots[dir3D] == -1`), triggering a visual Transition Blackbox / Cable Gland on that face.
     */
    public boolean isExternalExit(int dir3D) {
        return isConnected(dir3D) && neighborSlots[dir3D] == -1;
    }

    public TrayStrand withConnection(int dir3D, int targetNeighborSlot) {
        if (isEmpty() || dir3D < 0 || dir3D >= 6) {
            return this;
        }
        if (!isConnected(dir3D) && !canAcceptNewConnection()) {
            return this;
        }
        byte nextMask = (byte) ((connectionMask | (1 << dir3D)) & 0x3F);
        byte[] nextNeighbors = Arrays.copyOf(neighborSlots, 6);
        nextNeighbors[dir3D] = (targetNeighborSlot >= 0 && targetNeighborSlot < 8) ? (byte) targetNeighborSlot : (byte) -1;
        return new TrayStrand(media, nextMask, nextNeighbors, hasMuffe);
    }

    public TrayStrand withoutConnection(int dir3D) {
        if (isEmpty() || dir3D < 0 || dir3D >= 6 || !isConnected(dir3D)) {
            return this;
        }
        byte nextMask = (byte) (connectionMask & ~(1 << dir3D) & 0x3F);
        byte[] nextNeighbors = Arrays.copyOf(neighborSlots, 6);
        nextNeighbors[dir3D] = -1;
        return new TrayStrand(media, nextMask, nextNeighbors, hasMuffe);
    }

    public TrayStrand withMuffe(boolean muffe) {
        if (media != CableMedia.POWER_230V) {
            return this;
        }
        return new TrayStrand(media, connectionMask, neighborSlots, muffe);
    }

    @Override
    public byte[] neighborSlots() {
        return Arrays.copyOf(neighborSlots, 6);
    }

    @Override
    public boolean equals(Object o) {
        return (this == o) || (o instanceof TrayStrand other
                && media == other.media
                && connectionMask == other.connectionMask
                && hasMuffe == other.hasMuffe
                && Arrays.equals(neighborSlots, other.neighborSlots));
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(media, connectionMask, hasMuffe);
        return 31 * result + Arrays.hashCode(neighborSlots);
    }
}
