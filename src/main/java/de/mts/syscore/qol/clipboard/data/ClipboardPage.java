package de.mts.syscore.qol.clipboard.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * One checklist project page (max 32 entries, title max 24 chars).
 */
public record ClipboardPage(String title, List<ClipboardEntry> entries) {

    public static final Codec<ClipboardPage> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("title", "Projekt 1").forGetter(ClipboardPage::title),
            ClipboardEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(ClipboardPage::entries)
    ).apply(i, ClipboardPage::new));

    public ClipboardPage {
        entries = List.copyOf(entries);
    }

    public static ClipboardPage empty(int number) {
        return new ClipboardPage("Projekt " + number, List.of());
    }

    public ClipboardPage withTitle(String newTitle) {
        return new ClipboardPage(ClipboardLimits.clip(newTitle, ClipboardLimits.MAX_TITLE), entries);
    }

    public ClipboardPage withEntries(List<ClipboardEntry> newEntries) {
        return new ClipboardPage(title, newEntries);
    }

    public ClipboardPage withEntry(int index, ClipboardEntry entry) {
        List<ClipboardEntry> list = new ArrayList<>(entries);
        list.set(index, entry);
        return withEntries(list);
    }

    public ClipboardPage withoutEntry(int index) {
        List<ClipboardEntry> list = new ArrayList<>(entries);
        list.remove(index);
        return withEntries(list);
    }

    public ClipboardPage withAppended(ClipboardEntry entry) {
        if (entries.size() >= ClipboardLimits.MAX_ENTRIES) {
            return this;
        }
        List<ClipboardEntry> list = new ArrayList<>(entries);
        list.add(entry);
        return withEntries(list);
    }

    ClipboardPage sanitized(int number) {
        String t = ClipboardLimits.clip(title, ClipboardLimits.MAX_TITLE);
        if (t.isBlank()) {
            t = "Projekt " + number;
        }
        List<ClipboardEntry> clean = new ArrayList<>();
        for (ClipboardEntry e : entries) {
            if (clean.size() >= ClipboardLimits.MAX_ENTRIES) {
                break;
            }
            ClipboardEntry s = e == null ? null : e.sanitized();
            if (s != null) {
                clean.add(s);
            }
        }
        return new ClipboardPage(t, clean);
    }
}
