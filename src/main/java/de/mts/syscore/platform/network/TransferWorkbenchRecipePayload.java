package de.mts.syscore.platform.network;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.menu.ExtendedWorkbenchMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Client-to-Server packet transferring a JEI 3x3 crafting recipe into {@link ExtendedWorkbenchMenu}
 * (populates from adjacent N/E/S/W chests + player inventory while leaving T0 tools already parked in the Tool Rack untouched).
 */
public record TransferWorkbenchRecipePayload(Identifier recipeId) implements CustomPacketPayload {

    public static final Type<TransferWorkbenchRecipePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "transfer_workbench_recipe")
    );

    public static final StreamCodec<ByteBuf, TransferWorkbenchRecipePayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, TransferWorkbenchRecipePayload::recipeId,
            TransferWorkbenchRecipePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(TransferWorkbenchRecipePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.containerMenu instanceof ExtendedWorkbenchMenu menu)) {
                return;
            }
            if (!(player.level() instanceof ServerLevel serverLevel)) {
                return;
            }
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, payload.recipeId());
            Optional<RecipeHolder<?>> optHolder = serverLevel.recipeAccess().byKey(key);
            if (optHolder.isEmpty() || !(optHolder.get().value() instanceof CraftingRecipe craftingRecipe)) {
                return;
            }
            List<Optional<Ingredient>> grid = build3x3Ingredients(craftingRecipe);
            menu.applyJeiRecipeTransfer(player, grid);
        });
    }

    public static List<Optional<Ingredient>> build3x3Ingredients(CraftingRecipe recipe) {
        List<Optional<Ingredient>> grid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            grid.add(Optional.empty());
        }
        if (recipe instanceof ShapedRecipe shaped) {
            int w = shaped.getWidth();
            int h = shaped.getHeight();
            List<Optional<Ingredient>> raw = shaped.getIngredients();
            for (int r = 0; r < Math.min(3, h); r++) {
                for (int c = 0; c < Math.min(3, w); c++) {
                    int srcIdx = r * w + c;
                    if (srcIdx < raw.size()) {
                        grid.set(r * 3 + c, raw.get(srcIdx));
                    }
                }
            }
        } else {
            List<Ingredient> list = recipe.placementInfo().ingredients();
            for (int i = 0; i < Math.min(9, list.size()); i++) {
                grid.set(i, Optional.of(list.get(i)));
            }
        }
        return grid;
    }
}
