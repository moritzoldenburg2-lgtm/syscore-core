package de.mts.syscore.core.cabling;

import de.mts.syscore.core.cabling.TrayStrand.CableMedia;
import de.mts.syscore.core.power.VoltageTier;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure-Java 8-lane Electrical & IT Cable Tray container backed by discrete {@link TrayStrand} records (`0..7`).
 * Each lane maintains its own 6-bit direction mask, paired neighbor tray slot indices (`0..7` or `-1` external),
 * and optional 230V Power Splice Muffe flag, guaranteeing full electrical and point-to-point data isolation.
 */
public final class CableBundleNode {

    public static final int MAX_SLOTS = 8;
    public static final int KIND_EMPTY = 0;
    public static final int KIND_POWER = 1;
    public static final int KIND_DATA = 2;

    private static final float[] TRAY_LANE_OFFSET = {-3.75f, -1.25f, 1.25f, 3.75f, -3.75f, -1.25f, 1.25f, 3.75f};
    private static final float[] TRAY_LAYER_Y = {3.25f, 3.25f, 3.25f, 3.25f, 6.25f, 6.25f, 6.25f, 6.25f};

    private final TrayStrand[] strands;
    private final VoltageTier[] powerTiers;
    private final DataCableType[] dataTypes;

    public CableBundleNode() {
        this.strands = new TrayStrand[MAX_SLOTS];
        this.powerTiers = new VoltageTier[MAX_SLOTS];
        this.dataTypes = new DataCableType[MAX_SLOTS];
        Arrays.fill(this.strands, TrayStrand.EMPTY);
    }

    public CableBundleNode copy() {
        CableBundleNode c = new CableBundleNode();
        for (int i = 0; i < MAX_SLOTS; i++) {
            c.strands[i] = this.strands[i];
            c.powerTiers[i] = this.powerTiers[i];
            c.dataTypes[i] = this.dataTypes[i];
        }
        return c;
    }

    public TrayStrand getStrand(int slot) {
        return (slot >= 0 && slot < MAX_SLOTS) ? strands[slot] : TrayStrand.EMPTY;
    }

    public void setStrand(int slot, TrayStrand strand) {
        if (slot < 0 || slot >= MAX_SLOTS) {
            return;
        }
        TrayStrand s = strand == null ? TrayStrand.EMPTY : strand;
        strands[slot] = s;
        if (s.isEmpty()) {
            powerTiers[slot] = null;
            dataTypes[slot] = null;
        } else if (s.isPower() && powerTiers[slot] == null) {
            powerTiers[slot] = VoltageTier.AC_230V;
            dataTypes[slot] = null;
        } else if (s.isData() && dataTypes[slot] == null) {
            dataTypes[slot] = DataCableType.CAT_5E;
            powerTiers[slot] = null;
        }
    }

    public void clearAll() {
        Arrays.fill(strands, TrayStrand.EMPTY);
        Arrays.fill(powerTiers, null);
        Arrays.fill(dataTypes, null);
    }

    public boolean isEmpty() {
        for (TrayStrand s : strands) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public int occupiedCount() {
        int c = 0;
        for (TrayStrand s : strands) {
            if (!s.isEmpty()) {
                c++;
            }
        }
        return c;
    }

    public int countPowerStrands() {
        int c = 0;
        for (TrayStrand s : strands) {
            if (s.isPower()) {
                c++;
            }
        }
        return c;
    }

    public int countDataStrands() {
        int c = 0;
        for (TrayStrand s : strands) {
            if (s.isData()) {
                c++;
            }
        }
        return c;
    }

    public int countMuffeStrands() {
        int c = 0;
        for (TrayStrand s : strands) {
            if (s.isPower() && s.hasMuffe()) {
                c++;
            }
        }
        return c;
    }

    public int firstFreeSlot() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (strands[i].isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public int preferredFreeSlot(int preferredSlot) {
        if (preferredSlot >= 0 && preferredSlot < MAX_SLOTS && strands[preferredSlot].isEmpty()) {
            return preferredSlot;
        }
        return firstFreeSlot();
    }

    public boolean hasExclusiveHvPower() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (strands[i].isPower() && powerTiers[i] != null && !powerTiers[i].allowsDataBundling()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasAnyPower() {
        return countPowerStrands() > 0;
    }

    public VoltageTier highestPowerTier() {
        VoltageTier best = null;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (strands[i].isPower()) {
                VoltageTier t = powerTiers[i] != null ? powerTiers[i] : VoltageTier.AC_230V;
                if (best == null || t.nominalVolts() > best.nominalVolts()) {
                    best = t;
                }
            }
        }
        return best;
    }

    public boolean canAddMedia(CableMedia media) {
        if (media == null || media == CableMedia.NONE) {
            return false;
        }
        return media == CableMedia.POWER_230V
                ? canAddPower(VoltageTier.AC_230V)
                : canAddData(DataCableType.CAT_5E);
    }

    public boolean canAddPower(VoltageTier tier) {
        if (tier == null || occupiedCount() >= MAX_SLOTS || hasExclusiveHvPower()) {
            return false;
        }
        if (!tier.allowsDataBundling()) {
            return isEmpty();
        }
        return true;
    }

    public boolean canAddData(DataCableType type) {
        if (type == null || occupiedCount() >= MAX_SLOTS || hasExclusiveHvPower()) {
            return false;
        }
        if (type.lane() == CableLane.DIRECT_BUS) {
            return isEmpty();
        }
        return true;
    }

    public int addPower(VoltageTier tier) {
        if (!canAddPower(tier)) {
            return -1;
        }
        int slot = firstFreeSlot();
        if (slot >= 0) {
            strands[slot] = TrayStrand.createIsolated(CableMedia.POWER_230V);
            powerTiers[slot] = tier;
            dataTypes[slot] = null;
        }
        return slot;
    }

    public int addData(DataCableType type, int channel, int colorMode) {
        if (!canAddData(type)) {
            return -1;
        }
        int slot = firstFreeSlot();
        if (slot >= 0) {
            strands[slot] = TrayStrand.createIsolated(CableMedia.DATA_COPPER);
            dataTypes[slot] = type;
            powerTiers[slot] = null;
        }
        return slot;
    }

    public int addStrandAt(int slot, TrayStrand strand) {
        if (slot < 0 || slot >= MAX_SLOTS || !strands[slot].isEmpty() || strand == null || strand.isEmpty()) {
            return -1;
        }
        if (!canAddMedia(strand.media())) {
            return -1;
        }
        setStrand(slot, strand);
        return slot;
    }

    /**
     * Removes and returns the last occupied strand index (`MAX_SLOTS - 1 .. 0`), or `-1` if empty.
     */
    public int findLastOccupiedSlot() {
        for (int i = MAX_SLOTS - 1; i >= 0; i--) {
            if (!strands[i].isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public static float laneLateralOffsetPx(int slot) {
        return TRAY_LANE_OFFSET[Math.clamp(slot, 0, MAX_SLOTS - 1)];
    }

    public static float laneCenterYPx(int slot) {
        return TRAY_LAYER_Y[Math.clamp(slot, 0, MAX_SLOTS - 1)];
    }

    @Override
    public boolean equals(Object obj) {
        return (this == obj) || (obj instanceof CableBundleNode other
                && Arrays.equals(this.strands, other.strands));
    }

    @Override
    public int hashCode() {
        return Objects.hash((Object[]) strands);
    }
}
