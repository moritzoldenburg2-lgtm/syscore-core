package de.mts.syscore.qol.clipboard.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.Optional;

/**
 * One checklist line: either a tracked material ({@link EntryType#ITEM}) or a free-text task ({@link EntryType#TEXT}).
 *
 * @param type        entry kind
 * @param itemId      item registry id (only for {@link EntryType#ITEM})
 * @param targetCount 1..99999 for items, 0 for text tasks
 * @param text        task description (max 64 chars) for text entries, "" for items
 * @param checked     manual tick (text) or manual override (item)
 */
public record ClipboardEntry(EntryType type, Optional<Identifier> itemId, int targetCount, String text, boolean checked) {

    public enum EntryType {
        ITEM, TEXT;

        public static final Codec<EntryType> CODEC = Codec.STRING.xmap(
                s -> "text".equalsIgnoreCase(s) ? TEXT : ITEM,
                t -> t.name().toLowerCase(Locale.ROOT)
        );
    }

    public static final Codec<ClipboardEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            EntryType.CODEC.fieldOf("type").forGetter(ClipboardEntry::type),
            Identifier.CODEC.optionalFieldOf("item").forGetter(ClipboardEntry::itemId),
            Codec.INT.optionalFieldOf("target", 0).forGetter(ClipboardEntry::targetCount),
            Codec.STRING.optionalFieldOf("text", "").forGetter(ClipboardEntry::text),
            Codec.BOOL.optionalFieldOf("checked", false).forGetter(ClipboardEntry::checked)
    ).apply(i, ClipboardEntry::new));

    public static ClipboardEntry item(Identifier id, int count) {
        return new ClipboardEntry(EntryType.ITEM, Optional.of(id), ClipboardLimits.clampTarget(count), "", false);
    }

    public static ClipboardEntry text(String text) {
        return new ClipboardEntry(EntryType.TEXT, Optional.empty(), 0, ClipboardLimits.clip(text, ClipboardLimits.MAX_TEXT), false);
    }

    public boolean isItem() {
        return type == EntryType.ITEM;
    }

    public ClipboardEntry withChecked(boolean value) {
        return new ClipboardEntry(type, itemId, targetCount, text, value);
    }

    public ClipboardEntry withTarget(int value) {
        return isItem() ? new ClipboardEntry(type, itemId, ClipboardLimits.clampTarget(value), text, checked) : this;
    }

    /** Completion rule: text = checked; item = checked or owned >= target. */
    public boolean isDone(int ownedCount) {
        return checked || (isItem() && ownedCount >= targetCount);
    }

    /** Server-side sanitising; returns {@code null} for invalid entries. */
    public ClipboardEntry sanitized() {
        if (isItem()) {
            return itemId.map(id -> new ClipboardEntry(EntryType.ITEM, Optional.of(id), ClipboardLimits.clampTarget(targetCount), "", checked))
                    .orElse(null);
        }
        String t = ClipboardLimits.clip(text, ClipboardLimits.MAX_TEXT);
        return t.isBlank() ? null : new ClipboardEntry(EntryType.TEXT, Optional.empty(), 0, t, checked);
    }
}
