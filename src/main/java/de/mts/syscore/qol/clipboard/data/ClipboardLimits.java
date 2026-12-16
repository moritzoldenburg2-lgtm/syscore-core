package de.mts.syscore.qol.clipboard.data;

/**
 * Hard server-side limits for clipboard data (packet-abuse protection).
 */
public final class ClipboardLimits {

    public static final int MAX_PAGES = 5;
    public static final int MAX_ENTRIES = 32;
    public static final int MAX_TITLE = 24;
    public static final int MAX_TEXT = 64;
    public static final int MIN_TARGET = 1;
    public static final int MAX_TARGET = 99999;

    private ClipboardLimits() {
    }

    public static int clampTarget(int value) {
        return Math.max(MIN_TARGET, Math.min(MAX_TARGET, value));
    }

    public static String clip(String value, int max) {
        if (value == null) {
            return "";
        }
        String stripped = value.replaceAll("\\p{Cntrl}", "");
        return stripped.length() > max ? stripped.substring(0, max) : stripped;
    }
}
