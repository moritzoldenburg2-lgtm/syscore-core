package de.mts.syscore.core.manual;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Single illustrated tutorial page inside a bilingual SysCore in-game manual chapter.
 * Pure Java — zero Minecraft or NeoForge imports.
 */
public record ManualPage(
        String title,
        String body,
        Optional<String> iconItemId,
        Optional<String> recipeId,
        List<ShowcaseCard> cards
) {

    /**
     * Interactive item/machine showcase card rendered inside a manual page (clicking opens its recipes/uses).
     */
    public record ShowcaseCard(String itemId, String label, String subtitle) {
        public ShowcaseCard {
            Objects.requireNonNull(itemId, "itemId");
            Objects.requireNonNull(label, "label");
            subtitle = subtitle == null ? "" : subtitle;
        }
    }

    public ManualPage(String title, String body, Optional<String> iconItemId, Optional<String> recipeId) {
        this(title, body, iconItemId, recipeId, List.of());
    }

    public ManualPage {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(body, "body");
        iconItemId = iconItemId == null ? Optional.empty() : iconItemId;
        recipeId = recipeId == null ? Optional.empty() : recipeId;
        cards = cards == null ? List.of() : List.copyOf(cards);
    }
}
