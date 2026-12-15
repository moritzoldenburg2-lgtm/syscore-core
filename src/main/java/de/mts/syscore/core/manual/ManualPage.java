package de.mts.syscore.core.manual;

import java.util.Objects;
import java.util.Optional;

/**
 * Single page inside a bilingual SysCore in-game manual chapter.
 */
public record ManualPage(
        String title,
        String body,
        Optional<String> iconItemId,
        Optional<String> recipeId
) {
    public ManualPage {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(body, "body");
        iconItemId = iconItemId == null ? Optional.empty() : iconItemId;
        recipeId = recipeId == null ? Optional.empty() : recipeId;
    }
}
