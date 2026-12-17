package de.mts.syscore.registry.rubber;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModFluids;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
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
import java.util.Optional;

/**
 * Central NeoForge platform registry for the Rubber Tree blocks, {@link TreetapItem},
 * 4 {@link PolymerFluid}s, and 28 {@link PolymerItem}s.
 */
public final class RubberRegistry {

    public static final ResourceKey<ConfiguredFeature<?, ?>> RUBBER_TREE_FEATURE = ResourceKey.create(
            Registries.CONFIGURED_FEATURE,
            Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "rubber_tree")
    );

    public static final TreeGrower RUBBER_TREE_GROWER = new TreeGrower(
            SysCoreConstants.MOD_ID + ":rubber",
            Optional.empty(),
            Optional.of(RUBBER_TREE_FEATURE),
            Optional.empty()
    );

    public record PolymerFluidEntry(
            PolymerFluid spec,
            DeferredHolder<FluidType, FluidType> fluidType,
            DeferredHolder<Fluid, FlowingFluid> source,
            DeferredHolder<Fluid, FlowingFluid> flowing,
            DeferredBlock<LiquidBlock> liquidBlock,
            DeferredItem<BucketItem> bucketItem
    ) {
    }

    private static boolean initialized = false;

    public static DeferredBlock<RotatedPillarBlock> STRIPPED_RUBBER_LOG;
    public static DeferredItem<BlockItem> STRIPPED_RUBBER_LOG_ITEM;

    public static DeferredBlock<RubberLogBlock> RUBBER_LOG;
    public static DeferredItem<BlockItem> RUBBER_LOG_ITEM;

    public static DeferredBlock<RubberResinLogBlock> RUBBER_RESIN_LOG;
    public static DeferredItem<BlockItem> RUBBER_RESIN_LOG_ITEM;

    public static DeferredBlock<RubberLogBlock> RUBBER_WOOD;
    public static DeferredItem<BlockItem> RUBBER_WOOD_ITEM;

    public static DeferredBlock<Block> RUBBER_PLANKS;
    public static DeferredItem<BlockItem> RUBBER_PLANKS_ITEM;

    public static DeferredBlock<TintedParticleLeavesBlock> RUBBER_LEAVES;
    public static DeferredItem<BlockItem> RUBBER_LEAVES_ITEM;

    public static DeferredBlock<SaplingBlock> RUBBER_SAPLING;
    public static DeferredItem<BlockItem> RUBBER_SAPLING_ITEM;

    public static DeferredItem<TreetapItem> TREETAP;

    private static final Map<PolymerItem, DeferredItem<Item>> POLYMER_ITEMS = new EnumMap<>(PolymerItem.class);
    private static final Map<PolymerFluid, PolymerFluidEntry> POLYMER_FLUIDS = new EnumMap<>(PolymerFluid.class);

    private RubberRegistry() {
    }

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        registerRubberTreeBlocks();
        TREETAP = ModItems.ITEMS.registerItem("treetap", TreetapItem::new);
        registerPolymerItems();
        registerPolymerFluids();
    }

    private static void registerRubberTreeBlocks() {
        STRIPPED_RUBBER_LOG = ModBlocks.BLOCKS.registerBlock(
                "stripped_rubber_log",
                RotatedPillarBlock::new,
                p -> p.mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).ignitedByLava()
        );
        STRIPPED_RUBBER_LOG_ITEM = ModItems.ITEMS.registerSimpleBlockItem(STRIPPED_RUBBER_LOG);

        RUBBER_LOG = ModBlocks.BLOCKS.registerBlock(
                "rubber_log",
                p -> new RubberLogBlock(p, STRIPPED_RUBBER_LOG),
                p -> p.mapColor(MapColor.PODZOL).strength(2.0f).sound(SoundType.WOOD).ignitedByLava()
        );
        RUBBER_LOG_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_LOG);

        RUBBER_RESIN_LOG = ModBlocks.BLOCKS.registerBlock(
                "rubber_resin_log",
                p -> new RubberResinLogBlock(p, STRIPPED_RUBBER_LOG),
                p -> p.mapColor(MapColor.PODZOL).strength(2.0f).sound(SoundType.WOOD).ignitedByLava()
        );
        RUBBER_RESIN_LOG_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_RESIN_LOG);

        RUBBER_WOOD = ModBlocks.BLOCKS.registerBlock(
                "rubber_wood",
                p -> new RubberLogBlock(p, STRIPPED_RUBBER_LOG),
                p -> p.mapColor(MapColor.PODZOL).strength(2.0f).sound(SoundType.WOOD).ignitedByLava()
        );
        RUBBER_WOOD_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_WOOD);

        RUBBER_PLANKS = ModBlocks.BLOCKS.registerSimpleBlock(
                "rubber_planks",
                p -> p.mapColor(MapColor.SAND).strength(2.0f, 3.0f).sound(SoundType.WOOD).ignitedByLava()
        );
        RUBBER_PLANKS_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_PLANKS);

        RUBBER_LEAVES = ModBlocks.BLOCKS.registerBlock(
                "rubber_leaves",
                p -> new TintedParticleLeavesBlock(0.01f, p),
                p -> p.mapColor(MapColor.PLANT)
                        .strength(0.2f)
                        .randomTicks()
                        .sound(SoundType.GRASS)
                        .noOcclusion()
                        .isValidSpawn((s, l, pos, t) -> false)
                        .isSuffocating((s, l, pos) -> false)
                        .isViewBlocking((s, l, pos) -> false)
                        .ignitedByLava()
                        .pushReaction(PushReaction.DESTROY)
        );
        RUBBER_LEAVES_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_LEAVES);

        RUBBER_SAPLING = ModBlocks.BLOCKS.registerBlock(
                "rubber_sapling",
                p -> new SaplingBlock(RUBBER_TREE_GROWER, p),
                p -> p.mapColor(MapColor.PLANT)
                        .noCollision()
                        .randomTicks()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY)
        );
        RUBBER_SAPLING_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RUBBER_SAPLING);
    }

    private static void registerPolymerItems() {
        for (PolymerItem pi : PolymerItem.values()) {
            POLYMER_ITEMS.put(pi, ModItems.ITEMS.registerSimpleItem(pi.id()));
        }
    }

    private static void registerPolymerFluids() {
        for (PolymerFluid pf : PolymerFluid.values()) {
            FluidType.Properties ftProps = FluidType.Properties.create()
                    .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + pf.id())
                    .temperature(pf.temperatureK())
                    .density(pf.density())
                    .viscosity(pf.viscosity())
                    .lightLevel(pf.molten() ? 4 : 0)
                    .sound(SoundActions.BUCKET_FILL, pf.molten() ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, pf.molten() ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY);

            DeferredHolder<FluidType, FluidType> fluidType = ModFluids.FLUID_TYPES.register(
                    pf.id(),
                    () -> new FluidType(ftProps)
            );

            final BaseFlowingFluid.Properties[] propsHolder = new BaseFlowingFluid.Properties[1];
            DeferredHolder<Fluid, FlowingFluid> source = ModFluids.FLUIDS.register(
                    pf.id(),
                    () -> new BaseFlowingFluid.Source(propsHolder[0])
            );
            DeferredHolder<Fluid, FlowingFluid> flowing = ModFluids.FLUIDS.register(
                    pf.flowingId(),
                    () -> new BaseFlowingFluid.Flowing(propsHolder[0])
            );

            DeferredBlock<LiquidBlock> liquidBlock = ModBlocks.BLOCKS.registerBlock(
                    pf.blockId(),
                    p -> new LiquidBlock(source.get(), p),
                    p -> p.mapColor(pf.molten() ? MapColor.COLOR_BLACK : MapColor.QUARTZ)
                            .replaceable()
                            .noCollision()
                            .strength(100.0F)
                            .pushReaction(PushReaction.DESTROY)
                            .noLootTable()
                            .liquid()
                            .sound(SoundType.EMPTY)
            );

            DeferredItem<BucketItem> bucket = ModItems.ITEMS.registerItem(
                    pf.bucketId(),
                    p -> new BucketItem(source.get(), p.stacksTo(1).craftRemainder(Items.BUCKET))
            );

            BaseFlowingFluid.Properties fluidProps = new BaseFlowingFluid.Properties(fluidType, source, flowing)
                    .block(liquidBlock)
                    .bucket(bucket);
            if (pf.molten()) {
                fluidProps.tickRate(20).levelDecreasePerBlock(2).slopeFindDistance(2);
            }
            propsHolder[0] = fluidProps;

            POLYMER_FLUIDS.put(pf, new PolymerFluidEntry(pf, fluidType, source, flowing, liquidBlock, bucket));
        }
    }

    public static DeferredItem<Item> getPolymerItem(PolymerItem item) {
        return POLYMER_ITEMS.get(item);
    }

    public static PolymerFluidEntry getPolymerFluid(PolymerFluid fluid) {
        return POLYMER_FLUIDS.get(fluid);
    }

    public static Map<PolymerFluid, PolymerFluidEntry> getAllPolymerFluids() {
        return Collections.unmodifiableMap(POLYMER_FLUIDS);
    }
}
