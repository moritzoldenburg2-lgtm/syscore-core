package de.mts.syscore.registry.tool;

import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Data-driven registry for all SysCore Vanilla+ / Industrial-Precision tools:
 * 5 {@link SysCoreToolTier}s x 6 {@link SysCoreToolKind}s (sword, pickaxe, axe, shovel, hoe, paxe)
 * plus the 2 {@link SysCoreShears industrial shears}.
 */
public final class ToolRegistry {

    private static boolean initialized = false;
    private static final Map<SysCoreToolTier, Map<SysCoreToolKind, DeferredItem<Item>>> TOOLS =
            new EnumMap<>(SysCoreToolTier.class);
    private static final Map<SysCoreShears, DeferredItem<Item>> SHEARS = new EnumMap<>(SysCoreShears.class);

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
        for (SysCoreShears shears : SysCoreShears.values()) {
            SHEARS.put(shears, ModItems.ITEMS.registerItem(shears.id(), shears::createItem));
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

    public static DeferredItem<Item> getShears(SysCoreShears shears) {
        DeferredItem<Item> item = SHEARS.get(Objects.requireNonNull(shears, "shears"));
        if (item == null) {
            throw new IllegalStateException("ToolRegistry not bootstrapped or missing " + shears);
        }
        return item;
    }

    public static Map<SysCoreToolTier, Map<SysCoreToolKind, DeferredItem<Item>>> getAllTools() {
        return Collections.unmodifiableMap(TOOLS);
    }

    public static Map<SysCoreShears, DeferredItem<Item>> getAllShears() {
        return Collections.unmodifiableMap(SHEARS);
    }

    /** Silver sword, axe and paxe deal {@code +3} damage against {@code #minecraft:undead}. */
    public static boolean isSilverUndeadWeapon(Item item) {
        if (!initialized) {
            return false;
        }
        Map<SysCoreToolKind, DeferredItem<Item>> silver = TOOLS.get(SysCoreToolTier.SILVER);
        return item == silver.get(SysCoreToolKind.SWORD).get()
                || item == silver.get(SysCoreToolKind.AXE).get()
                || item == silver.get(SysCoreToolKind.PAXE).get();
    }
}
