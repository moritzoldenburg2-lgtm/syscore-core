package de.mts.syscore.qol.clipboard.client;

import de.mts.syscore.qol.clipboard.ClipboardModule;
import de.mts.syscore.qol.clipboard.EngineersClipboardItem;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import de.mts.syscore.qol.clipboard.network.SyncClipboardPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Applies checklist edits optimistically on the client and forwards them to the server. */
public final class ClipboardClientActions {

    private ClipboardClientActions() {
    }

    public static ItemStack stackAt(int slot) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !SyncClipboardPayload.isValidSlot(slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        return stack.getItem() instanceof EngineersClipboardItem ? stack : ItemStack.EMPTY;
    }

    public static ClipboardData dataAt(int slot) {
        ItemStack stack = stackAt(slot);
        return stack.isEmpty() ? null : EngineersClipboardItem.dataOf(stack);
    }

    public static void apply(int slot, ClipboardData data) {
        ItemStack stack = stackAt(slot);
        if (stack.isEmpty()) {
            return;
        }
        ClipboardData clean = data.sanitized();
        stack.set(ClipboardModule.CLIPBOARD_DATA.get(), clean);
        ClientPacketDistributor.sendToServer(new SyncClipboardPayload(slot, clean));
    }

    public static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f));
    }
}
