package de.mts.syscore.platform.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.mts.syscore.platform.registry.ModRecipes;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Data-driven custom NeoForge {@link Recipe} for all SysCore industrial processing machines.
 * <p>
 * Phase 2.1 Interoperability: {@code item_inputs} and {@code fluid_inputs} accept either a concrete
 * {@code "id": "syscore:..."} or a common tag {@code "tag": "c:..."} (e.g. {@code c:ingots/copper},
 * {@code c:dusts/tin}, {@code c:fluids/water}, {@code c:gases/oxygen}), allowing seamless modpack
 * cross-compatibility with Create, Mekanism, AE2, Immersive Engineering, and AllTheOres while keeping
 * {@code item_outputs} and {@code fluid_outputs} concrete {@code syscore:*} IDs.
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

    public record CountedEntry(String id, String tag, int amount) {

        public CountedEntry {
            id = id == null ? "" : id.trim();
            tag = tag == null ? "" : tag.trim();
            if (id.startsWith("#")) {
                tag = id.substring(1);
                id = "";
            }
            if (tag.startsWith("#")) {
                tag = tag.substring(1);
            }
        }

        public CountedEntry(String idOrHashTag, int amount) {
            this(
                    idOrHashTag != null && idOrHashTag.startsWith("#") ? "" : (idOrHashTag == null ? "" : idOrHashTag),
                    idOrHashTag != null && idOrHashTag.startsWith("#") ? idOrHashTag.substring(1) : "",
                    amount
            );
        }

        public static CountedEntry ofTag(String tag, int amount) {
            String clean = tag.startsWith("#") ? tag.substring(1) : tag;
            return new CountedEntry("", clean, amount);
        }

        public boolean isTag() {
            return !tag.isEmpty();
        }

        public String token() {
            return isTag() ? ("#" + tag) : id;
        }

        public boolean matchesItem(Item item) {
            if (item == Items.AIR) {
                return false;
            }
            if (isTag()) {
                Identifier parsed = Identifier.tryParse(tag);
                if (parsed == null) {
                    return false;
                }
                TagKey<Item> key = TagKey.create(Registries.ITEM, parsed);
                return BuiltInRegistries.ITEM.wrapAsHolder(item).is(key);
            }
            return BuiltInRegistries.ITEM.getKey(item).toString().equals(id);
        }

        public boolean matchesFluid(Fluid fluid) {
            if (fluid == Fluids.EMPTY) {
                return false;
            }
            if (isTag()) {
                Identifier parsed = Identifier.tryParse(tag);
                if (parsed == null) {
                    return false;
                }
                TagKey<Fluid> key = TagKey.create(Registries.FLUID, parsed);
                return BuiltInRegistries.FLUID.wrapAsHolder(fluid).is(key);
            }
            return BuiltInRegistries.FLUID.getKey(fluid).toString().equals(id);
        }

        public List<ItemStack> resolveDisplayItemStacks() {
            if (isTag()) {
                Identifier parsed = Identifier.tryParse(tag);
                if (parsed == null) {
                    return List.of();
                }
                TagKey<Item> key = TagKey.create(Registries.ITEM, parsed);
                Optional<HolderSet.Named<Item>> named = BuiltInRegistries.ITEM.get(key);
                if (named.isPresent()) {
                    List<ItemStack> stacks = new ArrayList<>();
                    for (Holder<Item> holder : named.get()) {
                        if (holder.value() != Items.AIR) {
                            stacks.add(new ItemStack(holder.value(), Math.max(1, amount)));
                        }
                    }
                    if (!stacks.isEmpty()) {
                        return stacks;
                    }
                }
                return List.of();
            }
            Identifier parsed = Identifier.tryParse(id);
            if (parsed == null) {
                return List.of();
            }
            Item item = BuiltInRegistries.ITEM.getValue(parsed);
            return item == Items.AIR ? List.of() : List.of(new ItemStack(item, Math.max(1, amount)));
        }

        public List<FluidStack> resolveDisplayFluidStacks() {
            if (isTag()) {
                Identifier parsed = Identifier.tryParse(tag);
                if (parsed == null) {
                    return List.of();
                }
                TagKey<Fluid> key = TagKey.create(Registries.FLUID, parsed);
                Optional<HolderSet.Named<Fluid>> named = BuiltInRegistries.FLUID.get(key);
                if (named.isPresent()) {
                    List<FluidStack> stacks = new ArrayList<>();
                    for (Holder<Fluid> holder : named.get()) {
                        Fluid f = holder.value();
                        if (f != Fluids.EMPTY && !BuiltInRegistries.FLUID.getKey(f).getPath().startsWith("flowing_")) {
                            stacks.add(new FluidStack(f, Math.max(1, amount)));
                        }
                    }
                    if (!stacks.isEmpty()) {
                        return stacks;
                    }
                }
                return List.of();
            }
            Identifier parsed = Identifier.tryParse(id);
            if (parsed == null) {
                return List.of();
            }
            Fluid fluid = BuiltInRegistries.FLUID.getValue(parsed);
            return fluid == Fluids.EMPTY ? List.of() : List.of(new FluidStack(fluid, Math.max(1, amount)));
        }

        public static final Codec<CountedEntry> CODEC = RecordCodecBuilder.<CountedEntry>create(inst -> inst.group(
                Codec.STRING.optionalFieldOf("id", "").forGetter(CountedEntry::id),
                Codec.STRING.optionalFieldOf("tag", "").forGetter(CountedEntry::tag),
                Codec.INT.fieldOf("amount").forGetter(CountedEntry::amount)
        ).apply(inst, CountedEntry::new)).validate(entry ->
                (entry.id().isEmpty() && entry.tag().isEmpty())
                        ? DataResult.error(() -> "CountedEntry requires either non-empty 'id' or 'tag'")
                        : DataResult.success(entry)
        );

        public static final StreamCodec<RegistryFriendlyByteBuf, CountedEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, CountedEntry::id,
                ByteBufCodecs.STRING_UTF8, CountedEntry::tag,
                ByteBufCodecs.VAR_INT, CountedEntry::amount,
                CountedEntry::new
        );
    }

    /**
     * Simulates greedy slot matching across {@code [slotStart .. slotStart + slotCount)} for tag- or ID-based item inputs.
     */
    public static boolean satisfiesItemHandler(List<CountedEntry> reqs, ItemStacksResourceHandler inv, int slotStart, int slotCount) {
        if (reqs.isEmpty()) {
            return true;
        }
        int[] simAmt = new int[slotCount];
        for (int i = 0; i < slotCount; i++) {
            ItemResource res = inv.getResource(slotStart + i);
            simAmt[i] = res.isEmpty() ? 0 : inv.getAmountAsInt(slotStart + i);
        }
        for (CountedEntry req : reqs) {
            int rem = req.amount();
            for (int i = 0; i < slotCount && rem > 0; i++) {
                if (simAmt[i] > 0) {
                    ItemResource res = inv.getResource(slotStart + i);
                    if (!res.isEmpty() && req.matchesItem(res.getItem())) {
                        int take = Math.min(simAmt[i], rem);
                        simAmt[i] -= take;
                        rem -= take;
                    }
                }
            }
            if (rem > 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Simulates greedy tank matching across {@code [0 .. tankCount)} for tag- or ID-based fluid/gas inputs.
     */
    public static boolean satisfiesFluidHandler(List<CountedEntry> reqs, FluidStacksResourceHandler tanks, int tankCount) {
        if (reqs.isEmpty()) {
            return true;
        }
        int[] simAmt = new int[tankCount];
        for (int i = 0; i < tankCount; i++) {
            FluidResource res = tanks.getResource(i);
            simAmt[i] = res.isEmpty() ? 0 : tanks.getAmountAsInt(i);
        }
        for (CountedEntry req : reqs) {
            int rem = req.amount();
            for (int i = 0; i < tankCount && rem > 0; i++) {
                if (simAmt[i] > 0) {
                    FluidResource res = tanks.getResource(i);
                    if (!res.isEmpty() && req.matchesFluid(res.getFluid())) {
                        int take = Math.min(simAmt[i], rem);
                        simAmt[i] -= take;
                        rem -= take;
                    }
                }
            }
            if (rem > 0) {
                return false;
            }
        }
        return true;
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
