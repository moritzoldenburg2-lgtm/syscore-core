package de.mts.syscore.platform.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.mts.syscore.platform.registry.ModRecipes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;

/**
 * Data-driven custom NeoForge {@link Recipe} for all SysCore industrial processing machines
 * (Pulverizer, Induction/Arc Smelter, Fluid Caster, Rolling Mill, Metal Former, Assembler, Wiremill,
 * Coiler, Weaving Press, Compactor/Sinter, Extruder, Crystal Grower, Precision Saw, Fluid Bottler,
 * Cryo Condenser, and Air Separator).
 */
public record SysCoreMachineRecipe(
        String machine,
        List<CountedEntry> itemInputs,
        List<CountedEntry> fluidInputs,
        List<CountedEntry> itemOutputs,
        List<CountedEntry> fluidOutputs,
        int energyFe,
        int ticks
) implements Recipe<RecipeInput> {

    public record CountedEntry(String id, int amount) {
        public static final Codec<CountedEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("id").forGetter(CountedEntry::id),
                Codec.INT.fieldOf("amount").forGetter(CountedEntry::amount)
        ).apply(inst, CountedEntry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, CountedEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, CountedEntry::id,
                ByteBufCodecs.VAR_INT, CountedEntry::amount,
                CountedEntry::new
        );
    }

    public static final MapCodec<SysCoreMachineRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.fieldOf("machine").forGetter(SysCoreMachineRecipe::machine),
            CountedEntry.CODEC.listOf().optionalFieldOf("item_inputs", List.of()).forGetter(SysCoreMachineRecipe::itemInputs),
            CountedEntry.CODEC.listOf().optionalFieldOf("fluid_inputs", List.of()).forGetter(SysCoreMachineRecipe::fluidInputs),
            CountedEntry.CODEC.listOf().optionalFieldOf("item_outputs", List.of()).forGetter(SysCoreMachineRecipe::itemOutputs),
            CountedEntry.CODEC.listOf().optionalFieldOf("fluid_outputs", List.of()).forGetter(SysCoreMachineRecipe::fluidOutputs),
            Codec.INT.fieldOf("energy_fe").forGetter(SysCoreMachineRecipe::energyFe),
            Codec.INT.fieldOf("ticks").forGetter(SysCoreMachineRecipe::ticks)
    ).apply(inst, SysCoreMachineRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SysCoreMachineRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SysCoreMachineRecipe::machine,
            CountedEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SysCoreMachineRecipe::itemInputs,
            CountedEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SysCoreMachineRecipe::fluidInputs,
            CountedEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SysCoreMachineRecipe::itemOutputs,
            CountedEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SysCoreMachineRecipe::fluidOutputs,
            ByteBufCodecs.VAR_INT, SysCoreMachineRecipe::energyFe,
            ByteBufCodecs.VAR_INT, SysCoreMachineRecipe::ticks,
            SysCoreMachineRecipe::new
    );

    public SysCoreMachineRecipe {
        Objects.requireNonNull(machine, "machine");
        itemInputs = List.copyOf(itemInputs);
        fluidInputs = List.copyOf(fluidInputs);
        itemOutputs = List.copyOf(itemOutputs);
        fluidOutputs = List.copyOf(fluidOutputs);
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return machine;
    }

    @Override
    public RecipeSerializer<? extends Recipe<RecipeInput>> getSerializer() {
        return ModRecipes.MACHINE_PROCESSING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<RecipeInput>> getType() {
        return ModRecipes.MACHINE_PROCESSING_TYPE.get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}
