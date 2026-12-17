package de.mts.syscore.api.tool;

import de.mts.syscore.api.ApiStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Everything a block needs to answer a tool interaction. */
@ApiStatus.Stable
public record ToolContext(Level level, BlockPos pos, Direction side, Player player, ItemStack tool, ToolAction action) {
}
