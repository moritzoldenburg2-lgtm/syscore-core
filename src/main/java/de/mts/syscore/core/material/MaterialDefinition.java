package de.mts.syscore.core.material;

import java.util.LinkedHashSet;
import de.mts.syscore.api.MaterialForm;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable definition of a periodic element or industrial alloy/compound.
 */
public record MaterialDefinition(
        int atomicNumber,
        String id,
        String symbol,
        int colorHex,
        double meltingPointK,
        MaterialState standardState,
        Set<MaterialForm> forms,
        boolean activeByDefault
) {
    public MaterialDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(standardState, "standardState");
        forms = (forms == null || forms.isEmpty())
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(forms));
    }
}
