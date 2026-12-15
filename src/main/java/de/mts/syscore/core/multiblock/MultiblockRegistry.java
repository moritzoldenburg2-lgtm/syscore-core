package de.mts.syscore.core.multiblock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Central registry of multiblock patterns shared by core and add-ons for AR Vision and Auto-Build.
 */
public class MultiblockRegistry {

    private static final MultiblockRegistry INSTANCE = new MultiblockRegistry();

    private final Map<String, MultiblockPattern> patterns = new LinkedHashMap<>();

    public static MultiblockRegistry getInstance() {
        return INSTANCE;
    }

    public void register(MultiblockPattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        patterns.put(pattern.getPatternId(), pattern);
    }

    public Optional<MultiblockPattern> getPattern(String patternId) {
        return Optional.ofNullable(patterns.get(patternId));
    }

    public List<MultiblockPattern> getAllPatterns() {
        return Collections.unmodifiableList(new ArrayList<>(patterns.values()));
    }

    public void clear() {
        patterns.clear();
    }
}
