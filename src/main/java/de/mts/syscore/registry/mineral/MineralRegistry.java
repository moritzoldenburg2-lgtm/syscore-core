package de.mts.syscore.registry.mineral;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModFluids;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DropExperienceBlock;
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
import java.util.Optional;

/**
 * NeoForge platform registry wiring all 24 {@link CompoundMineral} blocks, 26 raw/crystal/dust mineral items,
 * 4 {@link AuxiliaryItem}s, and 3 {@link AuxiliaryFluid}s into SysCore's DeferredRegisters.
 */
public final class MineralRegistry {

    public record AuxFluidEntry(
            AuxiliaryFluid spec,
            DeferredHolder<FluidType, FluidType> fluidType,
            DeferredHolder<Fluid, FlowingFluid> source,
            DeferredHolder<Fluid, FlowingFluid> flowing,
            DeferredBlock<LiquidBlock> liquidBlock,
            DeferredItem<BucketItem> bucketItem
    ) {
    }

    private static boolean initialized = false;

    private static final Map<CompoundMineral, DeferredBlock<DropExperienceBlock>> STONE_BLOCKS = new EnumMap<>(CompoundMineral.class);
    private static final Map<CompoundMineral, DeferredItem<BlockItem>> STONE_ITEMS = new EnumMap<>(CompoundMineral.class);
    private static final Map<CompoundMineral, DeferredBlock<DropExperienceBlock>> DEEPSLATE_BLOCKS = new EnumMap<>(CompoundMineral.class);
    private static final Map<CompoundMineral, DeferredItem<BlockItem>> DEEPSLATE_ITEMS = new EnumMap<>(CompoundMineral.class);

    private static final Map<CompoundMineral, DeferredItem<Item>> MINERAL_RAW_ITEMS = new EnumMap<>(CompoundMineral.class);
    private static final Map<CompoundMineral, DeferredItem<Item>> MINERAL_DUST_ITEMS = new EnumMap<>(CompoundMineral.class);

    private static final Map<AuxiliaryItem, DeferredItem<Item>> AUX_ITEMS = new EnumMap<>(AuxiliaryItem.class);
    private static final Map<AuxiliaryFluid, AuxFluidEntry> AUX_FLUIDS = new EnumMap<>(AuxiliaryFluid.class);

    private MineralRegistry() {
    }

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        registerCompoundMinerals();
        registerAuxiliaryItems();
        registerAuxiliaryFluids();
    }

    private static void registerCompoundMinerals() {
        for (CompoundMineral min : CompoundMineral.values()) {
            IntProvider xp = (min.minXp() == 0 && min.maxXp() == 0)
                    ? ConstantInt.of(0)
                    : UniformInt.of(min.minXp(), min.maxXp());

            if (min.hasStoneBlock()) {
                MapColor color = min.isEvaporite() ? MapColor.QUARTZ : MapColor.STONE;
                DeferredBlock<DropExperienceBlock> block = ModBlocks.BLOCKS.registerBlock(
                        min.stoneBlockId(),
                        props -> new DropExperienceBlock(xp, props),
                        props -> props.mapColor(color)
                                .strength(min.stoneHardness(), min.stoneResistance())
                                .sound(SoundType.STONE)
                                .requiresCorrectToolForDrops()
                );
                STONE_BLOCKS.put(min, block);
                STONE_ITEMS.put(min, ModItems.ITEMS.registerSimpleBlockItem(block));
            }

            if (min.hasDeepslateBlock()) {
                DeferredBlock<DropExperienceBlock> block = ModBlocks.BLOCKS.registerBlock(
                        min.deepslateBlockId(),
                        props -> new DropExperienceBlock(xp, props),
                        props -> props.mapColor(MapColor.DEEPSLATE)
                                .strength(min.deepslateHardness(), min.deepslateResistance())
                                .sound(SoundType.DEEPSLATE)
                                .requiresCorrectToolForDrops()
                );
                DEEPSLATE_BLOCKS.put(min, block);
                DEEPSLATE_ITEMS.put(min, ModItems.ITEMS.registerSimpleBlockItem(block));
            }

            if (min.hasDedicatedRawOrCrystalItem()) {
                MINERAL_RAW_ITEMS.put(min, ModItems.ITEMS.registerSimpleItem(min.rawOrCrystalItemId()));
            }
            if (min.hasDedicatedDustItem()) {
                MINERAL_DUST_ITEMS.put(min, ModItems.ITEMS.registerSimpleItem(min.dustItemId()));
            }
        }
    }

    private static void registerAuxiliaryItems() {
        for (AuxiliaryItem aux : AuxiliaryItem.values()) {
            AUX_ITEMS.put(aux, ModItems.ITEMS.registerSimpleItem(aux.id()));
        }
    }

    private static void registerAuxiliaryFluids() {
        for (AuxiliaryFluid af : AuxiliaryFluid.values()) {
            FluidType.Properties ftProps = FluidType.Properties.create()
                    .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + af.id())
                    .temperature(300)
                    .density(af.density())
                    .viscosity(af.viscosity())
                    .lightLevel(0)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);

            DeferredHolder<FluidType, FluidType> fluidType = ModFluids.FLUID_TYPES.register(
                    af.id(),
                    () -> new FluidType(ftProps)
            );

            final BaseFlowingFluid.Properties[] propsHolder = new BaseFlowingFluid.Properties[1];
            DeferredHolder<Fluid, FlowingFluid> source = ModFluids.FLUIDS.register(
                    af.id(),
                    () -> new BaseFlowingFluid.Source(propsHolder[0])
            );
            DeferredHolder<Fluid, FlowingFluid> flowing = ModFluids.FLUIDS.register(
                    af.flowingId(),
                    () -> new BaseFlowingFluid.Flowing(propsHolder[0])
            );

            DeferredBlock<LiquidBlock> liquidBlock = ModBlocks.BLOCKS.registerBlock(
                    af.blockId(),
                    p -> new LiquidBlock(source.get(), p),
                    p -> p.mapColor(MapColor.WATER)
                            .replaceable()
                            .noCollision()
                            .strength(100.0F)
                            .pushReaction(PushReaction.DESTROY)
                            .noLootTable()
                            .liquid()
                            .sound(SoundType.EMPTY)
            );

            DeferredItem<BucketItem> bucket = ModItems.ITEMS.registerItem(
                    af.bucketId(),
                    p -> new BucketItem(source.get(), p.stacksTo(1).craftRemainder(Items.BUCKET))
            );

            propsHolder[0] = new BaseFlowingFluid.Properties(fluidType, source, flowing)
                    .block(liquidBlock)
                    .bucket(bucket);

            AUX_FLUIDS.put(af, new AuxFluidEntry(af, fluidType, source, flowing, liquidBlock, bucket));
        }
    }

    public static Optional<DeferredItem<BlockItem>> getStoneItem(CompoundMineral min) {
        return Optional.ofNullable(STONE_ITEMS.get(min));
    }

    public static Optional<DeferredItem<BlockItem>> getDeepslateItem(CompoundMineral min) {
        return Optional.ofNullable(DEEPSLATE_ITEMS.get(min));
    }

    public static Optional<DeferredItem<Item>> getRawOrCrystalItem(CompoundMineral min) {
        return Optional.ofNullable(MINERAL_RAW_ITEMS.get(min));
    }

    public static Optional<DeferredItem<Item>> getDustItem(CompoundMineral min) {
        return Optional.ofNullable(MINERAL_DUST_ITEMS.get(min));
    }

    public static DeferredItem<Item> getAuxItem(AuxiliaryItem aux) {
        return AUX_ITEMS.get(aux);
    }

    public static AuxFluidEntry getAuxFluid(AuxiliaryFluid af) {
        return AUX_FLUIDS.get(af);
    }

    public static Map<AuxiliaryFluid, AuxFluidEntry> getAllAuxFluids() {
        return Collections.unmodifiableMap(AUX_FLUIDS);
    }
}
