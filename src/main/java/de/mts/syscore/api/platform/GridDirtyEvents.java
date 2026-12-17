package de.mts.syscore.api.platform;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.DirtyIndex;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Marks the zero-tick grid topology dirty whenever a block is placed or broken. */
@ApiStatus.Internal
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID)
public final class GridDirtyEvents {

    private GridDirtyEvents() {
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level) {
            DirtyIndex.markDirty(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof Level level) {
            DirtyIndex.markDirty(level, event.getPos());
        }
    }
}
