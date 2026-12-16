package de.mts.syscore.core.cabling;

import de.mts.syscore.core.power.VoltageTier;

import java.util.Arrays;

/**
 * Pure-Java multi-strand Electrical & IT Cable Tray node storing up to {@link #MAX_SLOTS} bit-packed
 * power and data strands inside a single {@code syscore:cable_tray} (Kabelkanal) block.
 * Strictly reserved for Electrical & IT cables (fluid pipes always run separately).
 */
public final class CableBundleNode {

    public static final int MAX_SLOTS = 8;
    public static final int KIND_EMPTY = 0;
    public static final int KIND_POWER = 1;
    public static final int KIND_DATA = 2;

    // 8 organized U-channel tray lanes (2 layers x 4 horizontal lanes inside the [2..14]/16 tray bed!)
    private static final float[] TRAY_LANE_OFFSET = {-3.75f, -1.25f, 1.25f, 3.75f, -3.75f, -1.25f, 1.25f, 3.75f};
    private static final float[] TRAY_LAYER_Y = {3.25f, 3.25f, 3.25f, 3.25f, 6.25f, 6.25f, 6.25f, 6.25f};

    private final int[] slots;

    public CableBundleNode() {
        this.slots = new int[MAX_SLOTS];
    }

    public CableBundleNode(int[] rawSlots) {
        this.slots = new int[MAX_SLOTS];
        if (rawSlots != null) {
            System.arraycopy(rawSlots, 0, this.slots, 0, Math.min(MAX_SLOTS, rawSlots.length));
        }
    }

    public CableBundleNode copy() { return new CableBundleNode(this.slots); }
    public int[] toIntArray() { return Arrays.copyOf(this.slots, MAX_SLOTS); }
    public int getSlotWord(int slot) { return (slot >= 0 && slot < MAX_SLOTS) ? slots[slot] : 0; }
    public void setSlotWord(int slot, int word) { if (slot >= 0 && slot < MAX_SLOTS) slots[slot] = word; }

    public boolean isEmpty() {
        for (int w : slots) {
            if (strandKind(w) != KIND_EMPTY) return false;
        }
        return true;
    }

    public int occupiedCount() {
        int c = 0;
        for (int w : slots) {
            if (strandKind(w) != KIND_EMPTY) c++;
        }
        return c;
    }

    public int countPowerStrands() {
        int c = 0;
        for (int w : slots) {
            if (strandKind(w) == KIND_POWER) c++;
        }
        return c;
    }

    public int countDataStrands() {
        int c = 0;
        for (int w : slots) {
            if (strandKind(w) == KIND_DATA) c++;
        }
        return c;
    }

    public boolean hasExclusiveHvPower() {
        for (int w : slots) {
            if (strandKind(w) == KIND_POWER) {
                VoltageTier t = strandPowerTier(w);
                if (t != null && !t.allowsDataBundling()) return true;
            }
        }
        return false;
    }

    public boolean hasAnyPower() {
        return countPowerStrands() > 0;
    }

    public VoltageTier highestPowerTier() {
        VoltageTier best = null;
        for (int w : slots) {
            if (strandKind(w) == KIND_POWER) {
                VoltageTier t = strandPowerTier(w);
                if (t != null && (best == null || t.nominalVolts() > best.nominalVolts())) best = t;
            }
        }
        return best;
    }

    public boolean canAddPower(VoltageTier tier) {
        if (tier == null || occupiedCount() >= MAX_SLOTS || hasExclusiveHvPower()) return false;
        if (!tier.allowsDataBundling()) return isEmpty();
        return true;
    }

    public boolean canAddData(DataCableType type) {
        if (type == null || occupiedCount() >= MAX_SLOTS || hasExclusiveHvPower()) return false;
        if (type.lane() == CableLane.DIRECT_BUS) return isEmpty();
        return true;
    }

    public int addPower(VoltageTier tier) {
        if (!canAddPower(tier)) return -1;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slots[i] == 0) {
                slots[i] = packPower(tier, 0, 0);
                return i;
            }
        }
        return -1;
    }

    public int addData(DataCableType type, int channel, int colorMode) {
        if (!canAddData(type)) return -1;
        int effCh = (type.lane() == CableLane.DIRECT_BUS) ? 0 : (channel & 15);
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slots[i] == 0) {
                slots[i] = packData(type, effCh, colorMode, 0, 0);
                return i;
            }
        }
        return -1;
    }

    /**
     * Removes and returns the last occupied strand word (LIFO), or 0 if empty.
     */
    public int removeLastStrand() {
        for (int i = MAX_SLOTS - 1; i >= 0; i--) {
            if (strandKind(slots[i]) != KIND_EMPTY) {
                int removed = slots[i];
                slots[i] = 0;
                return removed;
            }
        }
        return 0;
    }

    public static float laneLateralOffsetPx(int slot) {
        return TRAY_LANE_OFFSET[Math.clamp(slot, 0, MAX_SLOTS - 1)];
    }

    public static float laneCenterYPx(int slot) {
        return TRAY_LAYER_Y[Math.clamp(slot, 0, MAX_SLOTS - 1)];
    }

    public static int packPower(VoltageTier tier, int connMask, int loadByte) {
        if (tier == null) return 0;
        int l5 = (Math.max(0, Math.min(255, loadByte)) * 31 + 127) / 255;
        return KIND_POWER | ((tier.ordinal() & 0xF) << 2)
                | ((connMask & 0x3F) << 15) | ((l5 & 0x1F) << 27);
    }

    public static int packData(DataCableType type, int channel, int colorMode, int connMask, int loadByte) {
        if (type == null) return 0;
        int effCh = (type.lane() == CableLane.DIRECT_BUS) ? 0 : (channel & 0xF);
        int effCol = (type.lane() == CableLane.DIRECT_BUS) ? 0 : Math.max(0, Math.min(16, colorMode));
        int l5 = (Math.max(0, Math.min(255, loadByte)) * 31 + 127) / 255;
        return KIND_DATA | ((type.ordinal() & 0xF) << 2) | (effCh << 6) | (effCol << 10)
                | ((connMask & 0x3F) << 15) | ((l5 & 0x1F) << 27);
    }

    public static int strandKind(int word) { return word & 0x3; }

    public static VoltageTier strandPowerTier(int word) {
        if (strandKind(word) != KIND_POWER) return null;
        VoltageTier[] vals = VoltageTier.values();
        int ord = (word >>> 2) & 0xF;
        return (ord >= 0 && ord < vals.length) ? vals[ord] : null;
    }

    public static DataCableType strandDataType(int word) {
        return strandKind(word) == KIND_DATA ? DataCableType.fromOrdinal((word >>> 2) & 0xF) : null;
    }

    public static int strandChannel(int word) { return (word >>> 6) & 0xF; }
    public static int strandColorMode(int word) { return (word >>> 10) & 0x1F; }
    public static int strandConnMask(int word) { return (word >>> 15) & 0x3F; }
    public static int strandLoadByte(int word) { return (((word >>> 27) & 0x1F) * 255 + 15) / 31; }

    public static int withConnMask(int word, int mask) {
        return (word & ~(0x3F << 15)) | ((mask & 0x3F) << 15);
    }

    public static int withLoadByte(int word, int loadByte) {
        int l5 = (Math.max(0, Math.min(255, loadByte)) * 31 + 127) / 255;
        return (word & ~(0x1F << 27)) | ((l5 & 0x1F) << 27);
    }

    @Override
    public boolean equals(Object obj) {
        return (this == obj) || (obj instanceof CableBundleNode other && Arrays.equals(this.slots, other.slots));
    }

    @Override
    public int hashCode() { return Arrays.hashCode(this.slots); }
}
