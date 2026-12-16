package de.mts.syscore.registry.tool;

import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Data-driven registry for all 25 SysCore Vanilla+ / Industrial-Precision handheld tools
 * (5 {@link SysCoreToolTier}s x 5 {@link SysCoreToolKind}s).
 */
public final class ToolRegistry {

    private static boolean initialized = false;
    private static final Map<SysCoreToolTier, Map<SysCoreToolKind, DeferredItem<Item>>> TOOLS =
            new EnumMap<>(SysCoreToolTier.class);

    private ToolRegistry() {
    }

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        for (SysCoreToolTier tier : SysCoreToolTier.values()) {
            Map<SysCoreToolKind, DeferredItem<Item>> byKind = new EnumMap<>(SysCoreToolKind.class);
            for (SysCoreToolKind kind : SysCoreToolKind.values()) {
                String regId = kind.formatRegistryId(tier.id());
                DeferredItem<Item> item = ModItems.ITEMS.registerItem(regId, props -> kind.createItem(tier, props));
                byKind.put(kind, item);
            }
            TOOLS.put(tier, Collections.unmodifiableMap(byKind));
        }
    }

    public static DeferredItem<Item> getTool(SysCoreToolTier tier, SysCoreToolKind kind) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(kind, "kind");
        Map<SysCoreToolKind, DeferredItem<Item>> byKind = TOOLS.get(tier);
        if (byKind == null || !byKind.containsKey(kind)) {
            throw new IllegalStateException("ToolRegistry not bootstrapped or missing " + tier + " / " + kind);
        }
        return byKind.get(kind);
    }

    public static Map<SysCoreToolTier, Map<SysCoreToolKind, DeferredItem<Item>>> getAllTools() {
        return Collections.unmodifiableMap(TOOLS);
    }
}
