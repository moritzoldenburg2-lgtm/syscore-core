package de.mts.syscore.registry.alloy;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModFluids;
import de.mts.syscore.platform.registry.ModItems;
import de.mts.syscore.registry.element.ElementForm;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * NeoForge platform registry wiring all 7 {@link IndustrialAlloy}s (items, storage blocks, and molten fluids/buckets)
 * into SysCore's DeferredRegisters.
 */
public final class AlloyRegistry {

    public record AlloyFluidEntry(
            IndustrialAlloy alloy,
            String fluidId,
            DeferredHolder<FluidType, FluidType> fluidType,
            DeferredHolder<Fluid, FlowingFluid> source,
            DeferredHolder<Fluid, FlowingFluid> flowing,
            DeferredBlock<LiquidBlock> liquidBlock,
            DeferredItem<BucketItem> bucketItem
    ) {
    }

    private static boolean initialized = false;

    private static final Map<IndustrialAlloy, DeferredBlock<Block>> STORAGE_BLOCKS = new EnumMap<>(IndustrialAlloy.class);
    private static final Map<IndustrialAlloy, DeferredItem<BlockItem>> STORAGE_BLOCK_ITEMS = new EnumMap<>(IndustrialAlloy.class);
    private static final Map<IndustrialAlloy, Map<ElementForm, DeferredItem<Item>>> ALLOY_ITEMS = new EnumMap<>(IndustrialAlloy.class);
    private static final Map<IndustrialAlloy, AlloyFluidEntry> ALLOY_FLUIDS = new EnumMap<>(IndustrialAlloy.class);

    private AlloyRegistry() {
    }

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
            for (ElementForm form : alloy.forms()) {
                switch (form.kind()) {
                    case BLOCK -> registerStorageBlock(alloy, form);
                    case ITEM -> registerAlloyItem(alloy, form);
                    case FLUID -> registerMoltenFluid(alloy);
                    case GAS -> {
                    }
                }
            }
        }
    }

    private static void registerStorageBlock(IndustrialAlloy alloy, ElementForm form) {
        String blockId = alloy.formatRegistryId(form);
        float hardness = alloy == IndustrialAlloy.OSMIRIDIUM ? 9.5f : 5.0f;
        float resistance = alloy == IndustrialAlloy.OSMIRIDIUM ? 14.0f : 6.0f;
        DeferredBlock<Block> block = ModBlocks.BLOCKS.registerSimpleBlock(
                blockId,
                p -> p.mapColor(MapColor.METAL)
                        .strength(hardness, resistance)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
        );
        DeferredItem<BlockItem> blockItem = ModItems.ITEMS.registerSimpleBlockItem(block);
        STORAGE_BLOCKS.put(alloy, block);
        STORAGE_BLOCK_ITEMS.put(alloy, blockItem);
    }

    private static void registerAlloyItem(IndustrialAlloy alloy, ElementForm form) {
        String itemId = alloy.formatRegistryId(form);
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(itemId);
        ALLOY_ITEMS.computeIfAbsent(alloy, k -> new EnumMap<>(ElementForm.class)).put(form, item);
    }

    private static void registerMoltenFluid(IndustrialAlloy alloy) {
        String fluidId = "molten_" + alloy.id();
        String flowingId = "flowing_" + fluidId;

        FluidType.Properties ftProps = FluidType.Properties.create()
                .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + fluidId)
                .temperature(alloy.meltingPointK())
                .density(3200)
                .viscosity(4000)
                .lightLevel(12)
                .canSwim(false)
                .canDrown(true)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA);

        DeferredHolder<FluidType, FluidType> fluidType = ModFluids.FLUID_TYPES.register(
                fluidId,
                () -> new FluidType(ftProps)
        );

        final BaseFlowingFluid.Properties[] propsHolder = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, FlowingFluid> source = ModFluids.FLUIDS.register(
                fluidId,
                () -> new BaseFlowingFluid.Source(propsHolder[0])
        );
        DeferredHolder<Fluid, FlowingFluid> flowing = ModFluids.FLUIDS.register(
                flowingId,
                () -> new BaseFlowingFluid.Flowing(propsHolder[0])
        );

        DeferredBlock<LiquidBlock> liquidBlock = ModBlocks.BLOCKS.registerBlock(
                fluidId + "_block",
                p -> new LiquidBlock(source.get(), p),
                p -> p.mapColor(MapColor.FIRE)
                        .replaceable()
                        .noCollision()
                        .strength(100.0F)
                        .lightLevel(s -> 12)
                        .pushReaction(PushReaction.DESTROY)
                        .noLootTable()
                        .liquid()
                        .sound(SoundType.EMPTY)
        );

        DeferredItem<BucketItem> bucket = ModItems.ITEMS.registerItem(
                fluidId + "_bucket",
                p -> new BucketItem(source.get(), p.stacksTo(1).craftRemainder(Items.BUCKET))
        );

        propsHolder[0] = new BaseFlowingFluid.Properties(fluidType, source, flowing)
                .tickRate(20)
                .levelDecreasePerBlock(2)
                .slopeFindDistance(2)
                .block(liquidBlock)
                .bucket(bucket);

        ALLOY_FLUIDS.put(alloy, new AlloyFluidEntry(alloy, fluidId, fluidType, source, flowing, liquidBlock, bucket));
    }

    public static ItemLike getItem(IndustrialAlloy alloy, ElementForm form) {
        Objects.requireNonNull(alloy, "alloy");
        Objects.requireNonNull(form, "form");
        if (form == ElementForm.STORAGE_BLOCK) {
            return STORAGE_BLOCK_ITEMS.get(alloy).get();
        }
        if (form == ElementForm.MOLTEN) {
            return ALLOY_FLUIDS.get(alloy).bucketItem().get();
        }
        return ALLOY_ITEMS.get(alloy).get(form).get();
    }

    public static Map<IndustrialAlloy, AlloyFluidEntry> getAllAlloyFluids() {
        return Collections.unmodifiableMap(ALLOY_FLUIDS);
    }
}
