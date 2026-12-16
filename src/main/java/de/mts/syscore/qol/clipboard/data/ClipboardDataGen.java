package de.mts.syscore.qol.clipboard.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import de.mts.syscore.SysCoreConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** Datagen for the clipboard item: model, client item definition and crafting recipe. */
@EventBusSubscriber(modid = SysCoreConstants.MOD_ID)
public final class ClipboardDataGen {

    private static final String ID = "engineers_clipboard";

    private ClipboardDataGen() {
    }

    @SubscribeEvent
    public static void onGatherClientData(GatherDataEvent.Client event) {
        event.addProvider(new Provider(event.getGenerator().getPackOutput()));
    }

    private static final class Provider implements DataProvider {
        private final Path root;

        Provider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            String ns = SysCoreConstants.MOD_ID;

            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:item/generated");
            JsonObject textures = new JsonObject();
            textures.addProperty("layer0", ns + ":item/" + ID);
            model.add("textures", textures);

            JsonObject itemDef = new JsonObject();
            JsonObject inner = new JsonObject();
            inner.addProperty("type", "minecraft:model");
            inner.addProperty("model", ns + ":item/" + ID);
            itemDef.add("model", inner);

            JsonObject recipe = new JsonObject();
            recipe.addProperty("type", "minecraft:crafting_shaped");
            recipe.addProperty("category", "misc");
            JsonObject key = new JsonObject();
            key.addProperty("I", "minecraft:iron_ingot");
            key.addProperty("P", "minecraft:paper");
            key.addProperty("D", "#c:dyes/black");
            key.addProperty("S", "#minecraft:wooden_slabs");
            recipe.add("key", key);
            JsonArray pattern = new JsonArray();
            pattern.add(" I ");
            pattern.add("DPD");
            pattern.add(" S ");
            recipe.add("pattern", pattern);
            JsonObject result = new JsonObject();
            result.addProperty("count", 1);
            result.addProperty("id", ns + ":" + ID);
            recipe.add("result", result);

            return CompletableFuture.allOf(
                    DataProvider.saveStable(cache, model, root.resolve("assets/" + ns + "/models/item/" + ID + ".json")),
                    DataProvider.saveStable(cache, itemDef, root.resolve("assets/" + ns + "/items/" + ID + ".json")),
                    DataProvider.saveStable(cache, recipe, root.resolve("data/" + ns + "/recipe/" + ID + ".json")));
        }

        @Override
        public String getName() {
            return "SysCore Engineer's Clipboard";
        }
    }
}
