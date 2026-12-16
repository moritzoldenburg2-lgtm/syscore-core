package de.mts.syscore.qol.clipboard;

import de.mts.syscore.qol.clipboard.data.ClipboardData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Engineer's Clipboard: right-click opens the checklist, Shift+right-click on a block remembers it.
 */
public class EngineersClipboardItem extends Item {

    private static final int TEXT_PRIMARY = 0xF0F5FA;
    private static final int TEXT_SECONDARY = 0xA9B7CC;
    private static final int STATUS_OK = 0x36B34E;

    /** Client-only screen opener (set by the client subscriber; keeps client classes out of common code). */
    private static IntConsumer clientOpenHook = slot -> { };

    public EngineersClipboardItem(Item.Properties props) {
        super(props);
    }

    public static void setClientOpenHook(IntConsumer hook) {
        clientOpenHook = hook;
    }

    public static ClipboardData dataOf(ItemStack stack) {
        ClipboardData data = stack.get(ClipboardModule.CLIPBOARD_DATA.get());
        return data == null ? ClipboardData.EMPTY : data;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        int slot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().getSelectedSlot();
        if (level.isClientSide()) {
            clientOpenHook.accept(slot);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        Item item = level.getBlockState(pos).getBlock().asItem();
        if (item == Items.AIR) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        ClipboardData updated = dataOf(stack).withItemAdded(id, 1).sanitized();
        stack.set(ClipboardModule.CLIPBOARD_DATA.get(), updated);
        player.sendOverlayMessage(Component.translatable("message.syscore.clipboard.added",
                Component.translatable(item.getDescriptionId()), updated.targetOf(id)).withColor(TEXT_SECONDARY));
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.2f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        ClipboardData data = dataOf(stack);
        tooltip.accept(Component.literal(data.page().title()).withColor(TEXT_PRIMARY)
                .append(Component.translatable("tooltip.syscore.clipboard.entries", data.page().entries().size())
                        .withColor(TEXT_SECONDARY)));
        if (data.pinnedToHud()) {
            tooltip.accept(Component.translatable("tooltip.syscore.clipboard.hud_active").withColor(STATUS_OK));
        }
        tooltip.accept(Component.translatable("tooltip.syscore.clipboard.usage").withColor(TEXT_SECONDARY));
    }
}
