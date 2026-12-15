package de.mts.syscore.core.manual;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Ordered chapter in the data-driven SysCore manual.
 */
public record ManualChapter(
        String chapterId,
        String namespace,
        int sortOrder,
        String title,
        String category,
        List<ManualPage> pages
) {
    public ManualChapter {
        Objects.requireNonNull(chapterId, "chapterId");
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(category, "category");
        pages = pages == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(pages));
    }
}
