package de.mts.syscore.platform.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.network.WorldNetworkBridge.NetworkStats;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Permission-level 2 ({@link Commands#LEVEL_GAMEMASTERS}) administrative diagnostics and maintenance command:
 * <ul>
 *     <li>{@code /syscore network stats}</li>
 *     <li>{@code /syscore network rebuild}</li>
 *     <li>{@code /syscore lockout clear <radius>}</li>
 * </ul>
 */
public final class SysCoreCommand {

    private static final int COLOR_ACCENT_GLOW = 0x79BAFF;
    private static final int COLOR_STATUS_OK = 0x36B34E;

    private SysCoreCommand() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("syscore")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("network")
                        .then(Commands.literal("stats")
                                .executes(ctx -> executeStats(ctx.getSource())))
                        .then(Commands.literal("rebuild")
                                .executes(ctx -> executeRebuild(ctx.getSource()))))
                .then(Commands.literal("lockout")
                        .then(Commands.literal("clear")
                                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 256))
                                        .executes(ctx -> executeLockoutClear(
                                                ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "radius")))))));
    }

    private static int executeStats(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        NetworkStats stats = WorldNetworkBridge.computeNetworkStats(level);
        String dimId = level.dimension().identifier().toString();
        source.sendSuccess(() -> Component.translatable(
                "command.syscore.stats",
                dimId,
                String.valueOf(stats.powerNetworks()),
                String.valueOf(stats.dataNetworks()),
                String.valueOf(stats.fluidNetworks()),
                String.valueOf(stats.activeLockouts())
        ).withStyle(Style.EMPTY.withColor(COLOR_ACCENT_GLOW)), false);
        return stats.powerNetworks() + stats.dataNetworks() + stats.fluidNetworks();
    }

    private static int executeRebuild(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int synced = WorldNetworkBridge.rebuildLoadedNetworks(level);
        source.sendSuccess(() -> Component.translatable(
                "command.syscore.rebuild",
                String.valueOf(synced)
        ).withStyle(Style.EMPTY.withColor(COLOR_STATUS_OK)), true);
        return synced;
    }

    private static int executeLockoutClear(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        BlockPos center = BlockPos.containing(source.getPosition());
        int cleared = WorldNetworkBridge.clearLockoutsInRadius(level, center, radius);
        source.sendSuccess(() -> Component.translatable(
                "command.syscore.lockout_clear",
                String.valueOf(cleared),
                String.valueOf(radius)
        ).withStyle(Style.EMPTY.withColor(COLOR_STATUS_OK)), true);
        return cleared;
    }
}
