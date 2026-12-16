package de.mts.syscore.qol.clipboard;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.function.Supplier;

/**
 * Client config ({@code syscore-clipboard-client.toml}) for the Engineer's Clipboard overlays.
 */
public final class ClipboardConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLE_HUD_OVERLAY;
    public static final ModConfigSpec.BooleanValue ENABLE_INTERACTIVE_MENU_OVERLAY;
    public static final ModConfigSpec.IntValue HUD_OFFSET_X;
    public static final ModConfigSpec.IntValue HUD_OFFSET_Y;
    public static final ModConfigSpec.IntValue MAX_HUD_ENTRIES;
    public static final ModConfigSpec.BooleanValue SCAN_SHULKER_BOXES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("clipboard");
        ENABLE_HUD_OVERLAY = b.comment("Show the passive top-left checklist HUD in-world.")
                .define("enableHudOverlay", true);
        ENABLE_INTERACTIVE_MENU_OVERLAY = b.comment("Show the clickable top-left checklist overlay in container screens.")
                .define("enableInteractiveMenuOverlay", true);
        HUD_OFFSET_X = b.comment("Horizontal offset of the overlay (for other HUD mods).")
                .defineInRange("hudOffsetX", 0, -2000, 2000);
        HUD_OFFSET_Y = b.comment("Vertical offset of the overlay (for other HUD mods).")
                .defineInRange("hudOffsetY", 0, -2000, 2000);
        MAX_HUD_ENTRIES = b.comment("Maximum visible checklist rows in the overlay.")
                .defineInRange("maxHudEntries", 8, 3, 16);
        SCAN_SHULKER_BOXES = b.comment("Count items inside shulker boxes / containers in the player inventory.")
                .define("scanShulkerBoxes", true);
        b.pop();
        SPEC = b.build();
    }

    private ClipboardConfig() {
    }

    /** Safe read with default fallback before the config file is loaded. */
    public static <T> T get(Supplier<T> value, T fallback) {
        if (!SPEC.isLoaded()) {
            return fallback;
        }
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static boolean hudEnabled() {
        return get(ENABLE_HUD_OVERLAY, true);
    }

    public static boolean menuOverlayEnabled() {
        return get(ENABLE_INTERACTIVE_MENU_OVERLAY, true);
    }

    public static int offsetX() {
        return get(HUD_OFFSET_X, 0);
    }

    public static int offsetY() {
        return get(HUD_OFFSET_Y, 0);
    }

    public static int maxEntries() {
        return get(MAX_HUD_ENTRIES, 8);
    }

    public static boolean scanShulkers() {
        return get(SCAN_SHULKER_BOXES, true);
    }
}
