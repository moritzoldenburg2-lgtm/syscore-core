package de.mts.syscore.registry.element;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.item.CryoBucketItem;
import de.mts.syscore.platform.item.ElementItem;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModFluids;
import de.mts.syscore.platform.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Fully data-driven central registry wiring all 7 Native Elemental Ores ({@link OreMaterial})
 * and all 51 technical elements ({@link ChemicalElement}) into NeoForge's Block, Item, FluidType, and Fluid registries.
 * Strictly honors {@link ChemicalElement#vanillaOverrides()} so zero duplicate Vanilla items/blocks are created.
 */
public final class ElementRegistry {

    /**
     * Configuration switch per Section 2.B: while a dedicated multiblock Arc Furnace block is not yet required in-world,
     * refractory native ores (such as {@code raw_osmium -> osmium_ingot}) also allow {@code BLAST_ONLY} smelting fallback.
     */
    public static boolean requireArcFurnaceForRefractories = true;

    public record FluidEntry(
            ChemicalElement element,
            ElementForm form,
            String fluidId,
            DeferredHolder<FluidType, FluidType> fluidType,
            DeferredHolder<Fluid, FlowingFluid> source,
            DeferredHolder<Fluid, FlowingFluid> flowing,
            DeferredBlock<LiquidBlock> liquidBlock,
            DeferredItem<? extends Item> bucketItem
    ) {
    }

    private static boolean initialized = false;

    // Native Ore blocks & items
    private static final Map<OreMaterial, DeferredBlock<DropExperienceBlock>> STONE_ORE_BLOCKS = new EnumMap<>(OreMaterial.class);
    private static final Map<OreMaterial, DeferredItem<BlockItem>> STONE_ORE_ITEMS = new EnumMap<>(OreMaterial.class);
    private static final Map<OreMaterial, DeferredBlock<DropExperienceBlock>> DEEPSLATE_ORE_BLOCKS = new EnumMap<>(OreMaterial.class);
    private static final Map<OreMaterial, DeferredItem<BlockItem>> DEEPSLATE_ORE_ITEMS = new EnumMap<>(OreMaterial.class);

    // Element blocks (STORAGE_BLOCK & RAW_BLOCK)
    private static final Map<ChemicalElement, Map<ElementForm, DeferredBlock<Block>>> ELEMENT_BLOCKS = new EnumMap<>(ChemicalElement.class);
    private static final Map<ChemicalElement, Map<ElementForm, DeferredItem<BlockItem>>> ELEMENT_BLOCK_ITEMS = new EnumMap<>(ChemicalElement.class);

    // Element solid/specialty items
    private static final Map<ChemicalElement, Map<ElementForm, DeferredItem<ElementItem>>> ELEMENT_ITEMS = new EnumMap<>(ChemicalElement.class);

    // Element fluids & gases
    private static final Map<ChemicalElement, Map<ElementForm, FluidEntry>> ELEMENT_FLUIDS = new EnumMap<>(ChemicalElement.class);
    private static final Map<String, FluidEntry> FLUIDS_BY_ID = new LinkedHashMap<>();

    private ElementRegistry() {
    }

    /**
     * Populates {@link ModBlocks#BLOCKS}, {@link ModItems#ITEMS}, {@link ModFluids#FLUID_TYPES}, and {@link ModFluids#FLUIDS}.
     * Idempotent and safe to call from {@link ModBlocks} / {@link ModItems} static initialization.
     */
    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        initialized = true;

        registerNativeOres();
        registerAllElements();
        de.mts.syscore.registry.mineral.MineralRegistry.bootstrap();
        de.mts.syscore.registry.rubber.RubberRegistry.bootstrap();
        de.mts.syscore.registry.alloy.AlloyRegistry.bootstrap();
        de.mts.syscore.registry.progression.MechanicalPartRegistry.bootstrap();
    }

    private static void registerNativeOres() {
        for (OreMaterial ore : OreMaterial.values()) {
            IntProvider xpProvider = (ore.minXp() == 0 && ore.maxXp() == 0)
                    ? ConstantInt.of(0)
                    : UniformInt.of(ore.minXp(), ore.maxXp());

            if (ore.hasStoneOre()) {
                String stoneId = ore.stoneBlockId();
                DeferredBlock<DropExperienceBlock> block = ModBlocks.BLOCKS.registerBlock(
                        stoneId,
                        props -> new DropExperienceBlock(xpProvider, props),
                        props -> props.mapColor(MapColor.STONE)
                                .strength(ore.stoneHardness(), ore.stoneResistance())
                                .sound(SoundType.STONE)
                                .requiresCorrectToolForDrops()
                );
                STONE_ORE_BLOCKS.put(ore, block);
                STONE_ORE_ITEMS.put(ore, ModItems.ITEMS.registerSimpleBlockItem(block));
            }

            if (ore.hasDeepslateOre()) {
                String deepId = ore.deepslateBlockId();
                DeferredBlock<DropExperienceBlock> block = ModBlocks.BLOCKS.registerBlock(
                        deepId,
                        props -> new DropExperienceBlock(xpProvider, props),
                        props -> props.mapColor(MapColor.DEEPSLATE)
                                .strength(ore.deepslateHardness(), ore.deepslateResistance())
                                .sound(SoundType.DEEPSLATE)
                                .requiresCorrectToolForDrops()
                );
                DEEPSLATE_ORE_BLOCKS.put(ore, block);
                DEEPSLATE_ORE_ITEMS.put(ore, ModItems.ITEMS.registerSimpleBlockItem(block));
            }
        }
    }

    private static void registerAllElements() {
        for (ChemicalElement el : ChemicalElement.values()) {
            for (ElementForm form : el.registeredForms()) {
                if (el.isVanillaOverride(form)) {
                    continue;
                }
                switch (form.kind()) {
                    case BLOCK -> registerElementBlock(el, form);
                    case ITEM -> registerElementItem(el, form);
                    case FLUID -> registerElementFluid(el, form);
                    case GAS -> registerElementGas(el, form);
                }
            }
        }
    }

    private static void registerElementBlock(ChemicalElement el, ElementForm form) {
        String blockId = form.formatRegistryId(el.id());
        float hardness = el == ChemicalElement.OSMIUM ? 9.0f : 5.0f;
        float resistance = el == ChemicalElement.OSMIUM ? 12.0f : 6.0f;
        SoundType sound = (el.category() == ElementCategory.NONMETAL || form == ElementForm.RAW_BLOCK)
                ? SoundType.STONE
                : SoundType.METAL;

        DeferredBlock<Block> block = ModBlocks.BLOCKS.registerSimpleBlock(
                blockId,
                props -> props.mapColor(MapColor.METAL)
                        .strength(hardness, resistance)
                        .sound(sound)
                        .requiresCorrectToolForDrops()
        );
        DeferredItem<BlockItem> blockItem = ModItems.ITEMS.registerSimpleBlockItem(block);

        ELEMENT_BLOCKS.computeIfAbsent(el, k -> new EnumMap<>(ElementForm.class)).put(form, block);
        ELEMENT_BLOCK_ITEMS.computeIfAbsent(el, k -> new EnumMap<>(ElementForm.class)).put(form, blockItem);
    }

    private static void registerElementItem(ChemicalElement el, ElementForm form) {
        String itemId = form.formatRegistryId(el.id());
        DeferredItem<ElementItem> item = ModItems.ITEMS.registerItem(
                itemId,
                props -> {
                    Item.Properties p = form == ElementForm.AMPOULE
                            ? props.stacksTo(16).craftRemainder(ModItems.EMPTY_AMPOULE.get())
                            : props;
                    return new ElementItem(p, el, form);
                }
        );
        ELEMENT_ITEMS.computeIfAbsent(el, k -> new EnumMap<>(ElementForm.class)).put(form, item);
    }

    private static void registerElementFluid(ChemicalElement el, ElementForm form) {
        String fluidId = form.formatRegistryId(el.id()); // molten_<id> or liquid_<id>
        String flowingId = "flowing_" + fluidId;

        FluidType.Properties ftProps = switch (form) {
            case MOLTEN -> FluidType.Properties.create()
                    .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + fluidId)
                    .temperature(el.phaseTransitionK())
                    .density(3000)
                    .viscosity(4000)
                    .lightLevel(12)
                    .canSwim(false)
                    .canDrown(true)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA);
            case LIQUID_RT -> FluidType.Properties.create()
                    .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + fluidId)
                    .temperature(300)
                    .density(el == ChemicalElement.MERCURY ? 13500 : 3100)
                    .viscosity(1200)
                    .lightLevel(0)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
            case CRYO_LIQUID -> FluidType.Properties.create()
                    .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + fluidId)
                    .temperature(el.phaseTransitionK())
                    .density(800)
                    .viscosity(600)
                    .lightLevel(0)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.FIRE_EXTINGUISH);
            default -> throw new IllegalArgumentException("Unexpected fluid form: " + form);
        };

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

        BaseFlowingFluid.Properties fluidProps = new BaseFlowingFluid.Properties(fluidType, source, flowing);
        if (form == ElementForm.MOLTEN) {
            fluidProps.tickRate(20).levelDecreasePerBlock(2).slopeFindDistance(2);
        }

        DeferredBlock<LiquidBlock> liquidBlock = null;
        DeferredItem<? extends Item> bucketItem;

        if (form == ElementForm.CRYO_LIQUID) {
            // Insulated Cryo Transfer Bucket without open-world LiquidBlock
            bucketItem = ModItems.ITEMS.registerItem(
                    fluidId + "_bucket",
                    p -> new CryoBucketItem(p, el, source)
            );
            fluidProps.bucket(bucketItem);
        } else {
            // MOLTEN & LIQUID_RT register both LiquidBlock and standard BucketItem
            int light = form == ElementForm.MOLTEN ? 12 : 0;
            liquidBlock = ModBlocks.BLOCKS.registerBlock(
                    fluidId + "_block",
                    p -> new LiquidBlock(source.get(), p),
                    p -> p.mapColor(form == ElementForm.MOLTEN ? MapColor.FIRE : MapColor.METAL)
                            .replaceable()
                            .noCollision()
                            .strength(100.0F)
                            .lightLevel(s -> light)
                            .pushReaction(PushReaction.DESTROY)
                            .noLootTable()
                            .liquid()
                            .sound(SoundType.EMPTY)
            );
            bucketItem = ModItems.ITEMS.registerItem(
                    fluidId + "_bucket",
                    p -> new BucketItem(source.get(), p.stacksTo(1).craftRemainder(Items.BUCKET))
            );
            fluidProps.block(liquidBlock).bucket(bucketItem);
        }

        propsHolder[0] = fluidProps;

        FluidEntry entry = new FluidEntry(el, form, fluidId, fluidType, source, flowing, liquidBlock, bucketItem);
        ELEMENT_FLUIDS.computeIfAbsent(el, k -> new EnumMap<>(ElementForm.class)).put(form, entry);
        FLUIDS_BY_ID.put(fluidId, entry);
    }

    private static void registerElementGas(ChemicalElement el, ElementForm form) {
        String gasId = form.formatRegistryId(el.id()); // <id>_gas
        String flowingId = "flowing_" + gasId;

        FluidType.Properties gasTypeProps = FluidType.Properties.create()
                .descriptionId("fluid." + SysCoreConstants.MOD_ID + "." + gasId)
                .temperature(300)
                .density(-1000) // Mandatory negative density for gaseous buoyancy
                .viscosity(200)
                .lightLevel(0)
                .canExtinguish(false)
                .canSwim(false)
                .canDrown(false);

        DeferredHolder<FluidType, FluidType> fluidType = ModFluids.FLUID_TYPES.register(
                gasId,
                () -> new FluidType(gasTypeProps)
        );

        final BaseFlowingFluid.Properties[] propsHolder = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, FlowingFluid> source = ModFluids.FLUIDS.register(
                gasId,
                () -> new BaseFlowingFluid.Source(propsHolder[0])
        );
        DeferredHolder<Fluid, FlowingFluid> flowing = ModFluids.FLUIDS.register(
                flowingId,
                () -> new BaseFlowingFluid.Flowing(propsHolder[0])
        );

        // Strictly NO LiquidBlock and NO standard BucketItem for gases!
        propsHolder[0] = new BaseFlowingFluid.Properties(fluidType, source, flowing);

        FluidEntry entry = new FluidEntry(el, form, gasId, fluidType, source, flowing, null, null);
        ELEMENT_FLUIDS.computeIfAbsent(el, k -> new EnumMap<>(ElementForm.class)).put(form, entry);
        FLUIDS_BY_ID.put(gasId, entry);
    }

    /**
     * Returns the NeoForge {@code Map<ElementForm, Supplier<ItemLike>>} Vanilla override suppliers for an element.
     */
    public static Map<ElementForm, Supplier<ItemLike>> getVanillaOverrides(ChemicalElement element) {
        if (element.vanillaOverrideIds().isEmpty()) {
            return Collections.emptyMap();
        }
        Map<ElementForm, Supplier<ItemLike>> out = new EnumMap<>(ElementForm.class);
        element.vanillaOverrideIds().forEach((form, id) ->
                out.put(form, () -> BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id))));
        return Collections.unmodifiableMap(out);
    }

    /**
     * Transparently resolves either the Vanilla override item/block or the SysCore-registered item/block.
     */
    public static ItemLike getItem(ChemicalElement element, ElementForm form) {
        Objects.requireNonNull(element, "element");
        Objects.requireNonNull(form, "form");

        String vanillaId = element.vanillaOverrideIds().get(form);
        if (vanillaId != null) {
            return BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(vanillaId));
        }
        if (form.kind() == ElementForm.FormKind.BLOCK) {
            Map<ElementForm, DeferredItem<BlockItem>> blockItems = ELEMENT_BLOCK_ITEMS.get(element);
            if (blockItems != null && blockItems.containsKey(form)) {
                return blockItems.get(form).get();
            }
        } else if (form.kind() == ElementForm.FormKind.ITEM) {
            Map<ElementForm, DeferredItem<ElementItem>> items = ELEMENT_ITEMS.get(element);
            if (items != null && items.containsKey(form)) {
                return items.get(form).get();
            }
        } else if (form.kind() == ElementForm.FormKind.FLUID) {
            FluidEntry fe = getFluidEntry(element, form).orElse(null);
            if (fe != null && fe.bucketItem() != null) {
                return fe.bucketItem().get();
            }
        }
        throw new IllegalArgumentException("Element " + element.id() + " does not provide an ItemLike for form " + form);
    }

    public static String resolveItemId(ChemicalElement element, ElementForm form) {
        return element.resolveItemId(form);
    }

    public static String resolveFluidId(ChemicalElement element, ElementForm form) {
        return element.resolveFluidId(form);
    }

    public static Optional<DeferredBlock<DropExperienceBlock>> getStoneOreBlock(OreMaterial ore) {
        return Optional.ofNullable(STONE_ORE_BLOCKS.get(ore));
    }

    public static Optional<DeferredItem<BlockItem>> getStoneOreItem(OreMaterial ore) {
        return Optional.ofNullable(STONE_ORE_ITEMS.get(ore));
    }

    public static Optional<DeferredBlock<DropExperienceBlock>> getDeepslateOreBlock(OreMaterial ore) {
        return Optional.ofNullable(DEEPSLATE_ORE_BLOCKS.get(ore));
    }

    public static Optional<DeferredItem<BlockItem>> getDeepslateOreItem(OreMaterial ore) {
        return Optional.ofNullable(DEEPSLATE_ORE_ITEMS.get(ore));
    }

    public static Optional<DeferredBlock<Block>> getElementBlock(ChemicalElement el, ElementForm form) {
        Map<ElementForm, DeferredBlock<Block>> map = ELEMENT_BLOCKS.get(el);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(form));
    }

    public static Optional<DeferredItem<BlockItem>> getElementBlockItem(ChemicalElement el, ElementForm form) {
        Map<ElementForm, DeferredItem<BlockItem>> map = ELEMENT_BLOCK_ITEMS.get(el);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(form));
    }

    public static Optional<DeferredItem<ElementItem>> getElementItem(ChemicalElement el, ElementForm form) {
        Map<ElementForm, DeferredItem<ElementItem>> map = ELEMENT_ITEMS.get(el);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(form));
    }

    public static Optional<FluidEntry> getFluidEntry(ChemicalElement el, ElementForm form) {
        Map<ElementForm, FluidEntry> map = ELEMENT_FLUIDS.get(el);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(form));
    }

    public static Map<String, FluidEntry> getAllFluidEntries() {
        return Collections.unmodifiableMap(FLUIDS_BY_ID);
    }

    public static Optional<ChemicalElement> findElementForGasFluid(Fluid fluid) {
        for (FluidEntry entry : FLUIDS_BY_ID.values()) {
            if (entry.form() == ElementForm.GAS
                    && (entry.source().get() == fluid || entry.flowing().get() == fluid)) {
                return Optional.of(entry.element());
            }
        }
        return Optional.empty();
    }
}
