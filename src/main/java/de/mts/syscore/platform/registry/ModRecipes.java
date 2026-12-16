package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.recipe.SysCoreMachineRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the data-driven {@code syscore:machine_processing} {@link RecipeType} and {@link RecipeSerializer}.
 */
public final class ModRecipes {

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, SysCoreConstants.MOD_ID);

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<SysCoreMachineRecipe>> MACHINE_PROCESSING_TYPE =
            RECIPE_TYPES.register("machine_processing", () -> new RecipeType<>() {
                @Override
                public String toString() {
                    return SysCoreConstants.MOD_ID + ":machine_processing";
                }
            });

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SysCoreMachineRecipe>> MACHINE_PROCESSING_SERIALIZER =
            RECIPE_SERIALIZERS.register("machine_processing",
                    () -> new RecipeSerializer<>(SysCoreMachineRecipe.MAP_CODEC, SysCoreMachineRecipe.STREAM_CODEC));

    private ModRecipes() {
    }
}
