package de.mts.syscore.core.power;

/**
 * Bit-packed 32-bit cabinet slot state for switchgear columns (ported from Syscore-unfinished-).
 */
public final class PackedCabinetSlot {

    private static final int MODULE_CODE_MASK = 0x3F;
    private static final int OFFSET_MASK = 0x7 << 6;
    private static final int CLOSED_BIT = 1 << 9;
    private static final int TRIPPED_BIT = 1 << 10;
    private static final int ARC_DAMAGED_BIT = 1 << 11;
    private static final int DELAY_MASK = 0xF << 12;
    private static final int SUB_MODE_MASK = 0x7 << 16;
    private static final int PARAM_MASK = 0xFF << 19;

    private PackedCabinetSlot() {
    }

    public static boolean isEmpty(int word) {
        return (word & MODULE_CODE_MASK) == 0;
    }

    public static boolean isAnchor(int word) {
        return !isEmpty(word) && offsetFromAnchorHe(word) == 0;
    }

    public static int packAnchor(CabinetModuleSpec spec, boolean closed, int delayTicks, int subMode, int paramByte) {
        int code = spec.ordinal() + 1;
        int word = code & MODULE_CODE_MASK;
        word &= ~OFFSET_MASK;
        if (closed) word |= CLOSED_BIT;
        word |= (delayTicks & 0xF) << 12;
        word |= (subMode & 0x7) << 16;
        word |= (paramByte & 0xFF) << 19;
        return word;
    }

    public static int packContinuation(CabinetModuleSpec spec, int offsetHe) {
        int code = spec.ordinal() + 1;
        int word = code & MODULE_CODE_MASK;
        word |= (Math.max(1, offsetHe) & 0x7) << 6;
        return word;
    }

    public static CabinetModuleSpec spec(int word) {
        int code = word & MODULE_CODE_MASK;
        CabinetModuleSpec[] vals = CabinetModuleSpec.values();
        if (code <= 0 || code > vals.length) return null;
        return vals[code - 1];
    }

    public static int offsetFromAnchorHe(int word) { return (word & OFFSET_MASK) >> 6; }
    public static boolean isClosed(int word) { return (word & CLOSED_BIT) != 0; }
    public static boolean isTripped(int word) { return (word & TRIPPED_BIT) != 0; }
    public static boolean isArcDamaged(int word) { return (word & ARC_DAMAGED_BIT) != 0; }
    public static boolean isConducting(int word) { return isClosed(word) && !isTripped(word) && !isArcDamaged(word); }
    public static int delayTicks(int word) { return (word & DELAY_MASK) >> 12; }
    public static int subMode(int word) { return (word & SUB_MODE_MASK) >> 16; }
    public static int paramByte(int word) { return (word & PARAM_MASK) >> 19; }

    public static int withClosed(int word, boolean closed) {
        return closed ? (word | CLOSED_BIT) : (word & ~CLOSED_BIT);
    }

    public static int withTripped(int word, boolean tripped) {
        return tripped ? (word | TRIPPED_BIT) : (word & ~TRIPPED_BIT);
    }

    public static int withArcDamaged(int word, boolean arcDamaged) {
        return arcDamaged ? (word | ARC_DAMAGED_BIT) : (word & ~ARC_DAMAGED_BIT);
    }

    public static int withDelayTicks(int word, int delay) {
        return (word & ~DELAY_MASK) | ((delay & 0xF) << 12);
    }

    public static int withSubMode(int word, int subMode) {
        return (word & ~SUB_MODE_MASK) | ((subMode & 0x7) << 16);
    }

    public static int withParamByte(int word, int param) {
        return (word & ~PARAM_MASK) | ((param & 0xFF) << 19);
    }
}
