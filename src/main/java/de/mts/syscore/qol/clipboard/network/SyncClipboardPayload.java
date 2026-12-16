package de.mts.syscore.qol.clipboard.network;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.qol.clipboard.ClipboardModule;
import de.mts.syscore.qol.clipboard.data.ClipboardData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S sync of the clipboard component for a given player-inventory slot
 * ({@code 0..35} hotbar + main inventory, {@code 40} offhand).
 */
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID)
public record SyncClipboardPayload(int inventorySlot, ClipboardData data) implements CustomPacketPayload {

    public static final Type<SyncClipboardPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "sync_clipboard"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncClipboardPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncClipboardPayload::inventorySlot,
            ClipboardData.STREAM_CODEC, SyncClipboardPayload::data,
            SyncClipboardPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, SyncClipboardPayload::handleServer);
    }

    /** Validates slot range and item type, sanitises limits and writes the component. */
    public static boolean isValidSlot(int slot) {
        return (slot >= 0 && slot < Inventory.INVENTORY_SIZE) || slot == Inventory.SLOT_OFFHAND;
    }

    private static void handleServer(SyncClipboardPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            int slot = payload.inventorySlot();
            if (player == null || !isValidSlot(slot) || slot >= player.getInventory().getContainerSize()) {
                return;
            }
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.is(ClipboardModule.ENGINEERS_CLIPBOARD.get())) {
                return;
            }
            stack.set(ClipboardModule.CLIPBOARD_DATA.get(), payload.data().sanitized());
            player.getInventory().setChanged();
        });
    }
}
