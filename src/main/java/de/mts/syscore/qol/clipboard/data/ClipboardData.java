package de.mts.syscore.qol.clipboard.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable Engineer's Clipboard state stored as {@code syscore:clipboard_data} item component.
 */
public record ClipboardData(int activePage, boolean pinnedToHud, boolean overlayCollapsed, boolean hideCompleted,
                            List<ClipboardPage> pages) {

    public static final ClipboardData EMPTY = new ClipboardData(0, true, false, false, List.of(ClipboardPage.empty(1)));

    public static final Codec<ClipboardData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("active_page", 0).forGetter(ClipboardData::activePage),
            Codec.BOOL.optionalFieldOf("pinned_to_hud", true).forGetter(ClipboardData::pinnedToHud),
            Codec.BOOL.optionalFieldOf("overlay_collapsed", false).forGetter(ClipboardData::overlayCollapsed),
            Codec.BOOL.optionalFieldOf("hide_completed", false).forGetter(ClipboardData::hideCompleted),
            ClipboardPage.CODEC.listOf().optionalFieldOf("pages", List.of(ClipboardPage.empty(1))).forGetter(ClipboardData::pages)
    ).apply(i, ClipboardData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClipboardData> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public ClipboardData {
        pages = List.copyOf(pages);
    }

    public ClipboardPage page() {
        if (pages.isEmpty()) {
            return ClipboardPage.empty(1);
        }
        return pages.get(Math.max(0, Math.min(activePage, pages.size() - 1)));
    }

    public int safeActivePage() {
        return Math.max(0, Math.min(activePage, pages.size() - 1));
    }

    public ClipboardData withActivePage(int index) {
        return new ClipboardData(Math.floorMod(index, Math.max(1, pages.size())), pinnedToHud, overlayCollapsed, hideCompleted, pages);
    }

    public ClipboardData withPinned(boolean value) {
        return new ClipboardData(activePage, value, overlayCollapsed, hideCompleted, pages);
    }

    public ClipboardData withCollapsed(boolean value) {
        return new ClipboardData(activePage, pinnedToHud, value, hideCompleted, pages);
    }

    public ClipboardData withHideCompleted(boolean value) {
        return new ClipboardData(activePage, pinnedToHud, overlayCollapsed, value, pages);
    }

    public ClipboardData withPage(ClipboardPage page) {
        List<ClipboardPage> list = new ArrayList<>(pages);
        if (list.isEmpty()) {
            list.add(page);
        } else {
            list.set(safeActivePage(), page);
        }
        return new ClipboardData(activePage, pinnedToHud, overlayCollapsed, hideCompleted, list);
    }

    public ClipboardData withNewPage() {
        if (pages.size() >= ClipboardLimits.MAX_PAGES) {
            return this;
        }
        List<ClipboardPage> list = new ArrayList<>(pages);
        list.add(ClipboardPage.empty(list.size() + 1));
        return new ClipboardData(list.size() - 1, pinnedToHud, overlayCollapsed, hideCompleted, list);
    }

    /** Adds an item to the active page, or increments its target by {@code amount} if already listed. */
    public ClipboardData withItemAdded(Identifier itemId, int amount) {
        ClipboardPage page = page();
        List<ClipboardEntry> entries = page.entries();
        for (int i = 0; i < entries.size(); i++) {
            ClipboardEntry e = entries.get(i);
            if (e.isItem() && e.itemId().filter(itemId::equals).isPresent()) {
                return withPage(page.withEntry(i, e.withTarget(e.targetCount() + amount)));
            }
        }
        return withPage(page.withAppended(ClipboardEntry.item(itemId, amount)));
    }

    /** Current target count of an item on the active page (0 if absent). */
    public int targetOf(Identifier itemId) {
        for (ClipboardEntry e : page().entries()) {
            if (e.isItem() && e.itemId().filter(itemId::equals).isPresent()) {
                return e.targetCount();
            }
        }
        return 0;
    }

    /** Enforces all hard limits (pages, entries, title/text length, target range). */
    public ClipboardData sanitized() {
        List<ClipboardPage> clean = new ArrayList<>();
        for (ClipboardPage p : pages) {
            if (clean.size() >= ClipboardLimits.MAX_PAGES) {
                break;
            }
            if (p != null) {
                clean.add(p.sanitized(clean.size() + 1));
            }
        }
        if (clean.isEmpty()) {
            clean.add(ClipboardPage.empty(1));
        }
        int active = Math.max(0, Math.min(activePage, clean.size() - 1));
        return new ClipboardData(active, pinnedToHud, overlayCollapsed, hideCompleted, clean);
    }
}
