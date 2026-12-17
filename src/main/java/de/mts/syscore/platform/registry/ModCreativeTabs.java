package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.platform.item.GasCanisterItem;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementCategory;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import de.mts.syscore.registry.element.OreMaterial;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Cleanly structured CreativeModeTabs:
 * 1. {@link #SYSCORE_ORES}: Native Elemental Ores grouped strictly as
 *    Ores (Stone + Deepslate) -> Raw Materials -> Ingots/Crystals -> Nuggets -> Dusts -> Storage & Raw Blocks.
 * 2. {@link #SYSCORE_CORE}: Core machines/tools/containers + all 51 technical elements sorted by
 *    Category & Atomic Number Z (Element -> Forms), with zero duplicate Vanilla items.
 */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SysCoreConstants.MOD_ID);

    private static final List<ElementForm> DISPLAY_FORM_ORDER = List.of(
            ElementForm.RAW,
            ElementForm.CRYSTAL,
            ElementForm.INGOT,
            ElementForm.NUGGET,
            ElementForm.DUST,
            ElementForm.STORAGE_BLOCK,
            ElementForm.RAW_BLOCK,
            ElementForm.PLATE,
            ElementForm.FOIL,
            ElementForm.ROD,
            ElementForm.GEAR,
            ElementForm.BOLT,
            ElementForm.SPRING,
            ElementForm.WIRE,
            ElementForm.SPECIAL_WIRE,
            ElementForm.COIL,
            ElementForm.MESH,
            ElementForm.BOULE,
            ElementForm.WAFER,
            ElementForm.ELECTRODE,
            ElementForm.CATALYST,
            ElementForm.PELLET,
            ElementForm.FIBER,
            ElementForm.AMPOULE,
            ElementForm.MOLTEN,
            ElementForm.LIQUID_RT,
            ElementForm.CRYO_LIQUID,
            ElementForm.GAS
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SYSCORE_CORE =
            CREATIVE_TABS.register("syscore_core", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.syscore.core"))
                    .icon(() -> new ItemStack(ModItems.AR_GOGGLES.get()))
                    .displayItems((params, output) -> {
                        // 1. Core Conduits, Cable Tray, Power/Fluid Infrastructure, Tier-1 Machines, Tools & Containers
                        output.accept(ModItems.POWER_CABLE_230V.get());
                        output.accept(ModItems.COPPER_DATA_CABLE.get());
                        output.accept(ModItems.BASIC_FLUID_PIPE.get());
                        output.accept(ModItems.CABLE_TRAY.get());
                        output.accept(ModItems.POWER_SPLICE_MUFFE.get());
                        output.accept(ModItems.CREATIVE_POWER_SOURCE.get());
                        output.accept(ModItems.COAL_ALTERNATOR_230V.get());
                        output.accept(ModItems.FE_AC_INVERTER.get());
                        output.accept(ModItems.WATER_PUMP.get());
                        output.accept(ModItems.BASIC_NETWORK_SWITCH.get());
                        output.accept(ModItems.BASIC_FLUID_TANK.get());
                        output.accept(ModItems.CRUSHER.get());
                        output.accept(ModItems.PLATE_BENDER.get());
                        output.accept(ModItems.WIREMILL.get());
                        output.accept(ModItems.ELECTRIC_FURNACE.get());
                        output.accept(ModItems.ASSEMBLER.get());
                        output.accept(ModItems.ARC_SMELTER.get());
                        output.accept(ModItems.FLUID_CASTER.get());
                        output.accept(ModItems.ELECTROLYZER.get());
                        output.accept(ModItems.CHEMICAL_REACTOR.get());
                        output.accept(ModItems.CRYO_SEPARATOR.get());
                        output.accept(ModItems.NUCLEAR_CELL.get());
                        output.accept(ModItems.WOOD_EXTRACTOR.get());
                        output.accept(ModItems.EXTENDED_WORKBENCH.get());
                        output.accept(ModItems.AUTOCRAFTER.get());
                        output.accept(ModItems.WRENCH.get());
                        output.accept(ModItems.AR_GOGGLES.get());
                        output.accept(ModItems.SYSCORE_MANUAL.get());
                        output.accept(ModItems.NETWORK_TESTER.get());
                        output.accept(ModItems.EMPTY_AMPOULE.get());
                        output.accept(ModItems.GAS_CANISTER.get());

                        // 1a. Tier-0 Crafting Hand Tools & Rubber Tree Bootstrap
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.TREETAP.get());
                        for (de.mts.syscore.registry.progression.T0HandTool t0 : de.mts.syscore.registry.progression.T0HandTool.values()) {
                            output.accept(de.mts.syscore.registry.progression.MechanicalPartRegistry.getT0Tool(t0).get());
                        }
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_LOG_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_RESIN_LOG_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.STRIPPED_RUBBER_LOG_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_WOOD_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_PLANKS_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_LEAVES_ITEM.get());
                        output.accept(de.mts.syscore.registry.rubber.RubberRegistry.RUBBER_SAPLING_ITEM.get());

                        // 1b. Elemental Tools (Silver -> Cobalt -> Titanium -> Tungsten -> Osmium; sword, pickaxe, axe, shovel, hoe, paxe)
                        for (de.mts.syscore.registry.tool.SysCoreToolTier tier : de.mts.syscore.registry.tool.SysCoreToolTier.values()) {
                            for (de.mts.syscore.registry.tool.SysCoreToolKind kind : de.mts.syscore.registry.tool.SysCoreToolKind.values()) {
                                output.accept(de.mts.syscore.registry.tool.ToolRegistry.getTool(tier, kind).get());
                            }
                        }
                        // 1c. Industrial Shears (Titanium -> Tungsten)
                        for (de.mts.syscore.registry.tool.SysCoreShears shears : de.mts.syscore.registry.tool.SysCoreShears.values()) {
                            output.accept(de.mts.syscore.registry.tool.ToolRegistry.getShears(shears).get());
                        }

                        // 1d. Polymer Chain, Insulated Cables, Vanilla Dusts, Process Compounds & Polymer Fluid Buckets
                        for (de.mts.syscore.registry.rubber.PolymerItem pi : de.mts.syscore.registry.rubber.PolymerItem.values()) {
                            output.accept(de.mts.syscore.registry.rubber.RubberRegistry.getPolymerItem(pi).get());
                        }
                        for (de.mts.syscore.registry.rubber.PolymerFluid pf : de.mts.syscore.registry.rubber.PolymerFluid.values()) {
                            output.accept(de.mts.syscore.registry.rubber.RubberRegistry.getPolymerFluid(pf).bucketItem().get());
                        }

                        // 1e. Mechanical Parts, Gearboxes, Tiered Sub-Components, Circuits & 4-Group Process Cores
                        for (String partId : de.mts.syscore.registry.progression.MechanicalPartRegistry.getAllPartSpecs().keySet()) {
                            output.accept(de.mts.syscore.registry.progression.MechanicalPartRegistry.getPartItem(partId).get());
                        }

                        // 1f. 7 Industrial Alloys (Bronze, Brass, Steel, Soldering Alloy, Cupronickel, Osmiridium, Red Alloy)
                        for (de.mts.syscore.registry.alloy.IndustrialAlloy alloy : de.mts.syscore.registry.alloy.IndustrialAlloy.values()) {
                            for (ElementForm form : DISPLAY_FORM_ORDER) {
                                if (alloy.has(form)) {
                                    output.accept(de.mts.syscore.registry.alloy.AlloyRegistry.getItem(alloy, form));
                                }
                            }
                        }

                        // Auxiliary Non-Elemental Items & Process Fluid Buckets
                        for (de.mts.syscore.registry.mineral.AuxiliaryItem aux : de.mts.syscore.registry.mineral.AuxiliaryItem.values()) {
                            output.accept(de.mts.syscore.registry.mineral.MineralRegistry.getAuxItem(aux).get());
                        }
                        for (de.mts.syscore.registry.mineral.AuxiliaryFluid af : de.mts.syscore.registry.mineral.AuxiliaryFluid.values()) {
                            output.accept(de.mts.syscore.registry.mineral.MineralRegistry.getAuxFluid(af).bucketItem().get());
                        }

                        // 2. All 51 Elements sorted by ElementCategory then Atomic Number Z (Element -> Forms, zero Vanilla duplicates)
                        List<ChemicalElement> sorted = Arrays.stream(ChemicalElement.values())
                                .sorted(Comparator.comparing(ChemicalElement::category)
                                        .thenComparingInt(ChemicalElement::atomicNumber))
                                .toList();

                        for (ChemicalElement el : sorted) {
                            for (ElementForm form : DISPLAY_FORM_ORDER) {
                                if (!el.registeredForms().contains(form) || el.isVanillaOverride(form)) {
                                    continue;
                                }
                                if (form == ElementForm.GAS) {
                                    ElementRegistry.getFluidEntry(el, ElementForm.GAS).ifPresent(fe ->
                                            output.accept(GasCanisterItem.createFilled(
                                                    ModItems.GAS_CANISTER.get(),
                                                    fe.source().get(),
                                                    FluidUnits.BUCKET_MB
                                            )));
                                } else {
                                    output.accept(ElementRegistry.getItem(el, form));
                                }
                            }
                        }
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SYSCORE_ORES =
            CREATIVE_TABS.register("syscore_ores", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.syscore.ores"))
                    .icon(() -> ElementRegistry.getStoneOreItem(OreMaterial.SILVER)
                            .map(di -> new ItemStack(di.get()))
                            .orElseGet(() -> new ItemStack(ModItems.CRUSHER.get())))
                    .displayItems((params, output) -> {
                        // 1. All 12 Native Ore Blocks + 24 Compound Ore / Evaporite Deposit Blocks (Stone -> Deepslate)
                        for (OreMaterial ore : OreMaterial.values()) {
                            ElementRegistry.getStoneOreItem(ore).ifPresent(output::accept);
                            ElementRegistry.getDeepslateOreItem(ore).ifPresent(output::accept);
                        }
                        for (de.mts.syscore.registry.mineral.CompoundMineral min : de.mts.syscore.registry.mineral.CompoundMineral.values()) {
                            de.mts.syscore.registry.mineral.MineralRegistry.getStoneItem(min).ifPresent(output::accept);
                            de.mts.syscore.registry.mineral.MineralRegistry.getDeepslateItem(min).ifPresent(output::accept);
                        }
                        // 2. Raw Materials & Mineral Crystals
                        for (OreMaterial ore : OreMaterial.values()) {
                            if (ore.element().registeredForms().contains(ElementForm.RAW)) {
                                output.accept(ElementRegistry.getItem(ore.element(), ElementForm.RAW));
                            }
                        }
                        for (de.mts.syscore.registry.mineral.CompoundMineral min : de.mts.syscore.registry.mineral.CompoundMineral.values()) {
                            de.mts.syscore.registry.mineral.MineralRegistry.getRawOrCrystalItem(min).ifPresent(output::accept);
                        }
                        output.accept(de.mts.syscore.registry.mineral.MineralRegistry.getAuxItem(
                                de.mts.syscore.registry.mineral.AuxiliaryItem.ROCK_SALT).get());
                        // 3. Ingots & Crystals (silver_ingot .. osmium_ingot, graphite, sulfur)
                        for (OreMaterial ore : OreMaterial.values()) {
                            ChemicalElement el = ore.element();
                            if (el.registeredForms().contains(ElementForm.INGOT)) {
                                output.accept(ElementRegistry.getItem(el, ElementForm.INGOT));
                            }
                            if (el.registeredForms().contains(ElementForm.CRYSTAL)) {
                                output.accept(ElementRegistry.getItem(el, ElementForm.CRYSTAL));
                            }
                        }
                        // 4. Nuggets
                        for (OreMaterial ore : OreMaterial.values()) {
                            if (ore.element().registeredForms().contains(ElementForm.NUGGET)) {
                                output.accept(ElementRegistry.getItem(ore.element(), ElementForm.NUGGET));
                            }
                        }
                        // 5. Dusts (Native + Compound Minerals + Borax)
                        for (OreMaterial ore : OreMaterial.values()) {
                            if (ore.element().registeredForms().contains(ElementForm.DUST)) {
                                output.accept(ElementRegistry.getItem(ore.element(), ElementForm.DUST));
                            }
                        }
                        for (de.mts.syscore.registry.mineral.CompoundMineral min : de.mts.syscore.registry.mineral.CompoundMineral.values()) {
                            de.mts.syscore.registry.mineral.MineralRegistry.getDustItem(min).ifPresent(output::accept);
                        }
                        output.accept(de.mts.syscore.registry.mineral.MineralRegistry.getAuxItem(
                                de.mts.syscore.registry.mineral.AuxiliaryItem.BORAX_DUST).get());
                        // 6. Storage Blocks & Raw Storage Blocks
                        for (OreMaterial ore : OreMaterial.values()) {
                            ChemicalElement el = ore.element();
                            if (el.registeredForms().contains(ElementForm.STORAGE_BLOCK)) {
                                output.accept(ElementRegistry.getItem(el, ElementForm.STORAGE_BLOCK));
                            }
                            if (el.registeredForms().contains(ElementForm.RAW_BLOCK)) {
                                output.accept(ElementRegistry.getItem(el, ElementForm.RAW_BLOCK));
                            }
                        }
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
