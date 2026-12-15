package de.mts.syscore.platform.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * In-game bilingual SysCore Manual item that opens the client manual screen on right-click.
 */
public class SysCoreManualItem extends Item {

    private static volatile Consumer<Player> clientOpenHook = player -> {
    };

    public SysCoreManualItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void setClientOpenHook(Consumer<Player> hook) {
        clientOpenHook = hook != null ? hook : player -> {
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            clientOpenHook.accept(player);
        }
        return InteractionResult.SUCCESS;
    }
}
