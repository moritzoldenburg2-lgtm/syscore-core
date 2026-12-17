package de.mts.syscore.datagen;

import com.google.gson.JsonArray;
import de.mts.syscore.qol.clipboard.data.ClipboardLang;
import com.google.gson.JsonObject;
import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.registry.alloy.IndustrialAlloy;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementCategory;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import de.mts.syscore.registry.element.HazardFlag;
import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.element.SmeltingTier;
import de.mts.syscore.registry.mineral.AuxiliaryFluid;
import de.mts.syscore.registry.mineral.AuxiliaryItem;
import de.mts.syscore.registry.mineral.CompoundMineral;
import de.mts.syscore.registry.progression.MechanicalPartRegistry;
import de.mts.syscore.registry.progression.T0HandTool;
import de.mts.syscore.registry.rubber.PolymerFluid;
import de.mts.syscore.registry.rubber.PolymerItem;
import de.mts.syscore.registry.tool.SysCoreShears;
import de.mts.syscore.registry.tool.SysCoreToolKind;
import de.mts.syscore.registry.tool.SysCoreToolTier;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/**
 * Complete NeoForge {@code runData} generator suite for SysCore Core:
 * 1. Client Blockstates, Models & Item Definitions (zero flat runtime tinting on element items)
 * 2. Worldgen ConfiguredFeatures, PlacedFeatures & NeoForge BiomeModifiers (7 native + 14 compound/evaporite + boosts + rubber trees)
 * 3. Block Loot Tables (Silk Touch, Fortune Ore Drops, Dual-Pool Evaporite, Rubber Tree drops, Explosion Decay)
 * 4. Common {@code c:} Block/Item/Fluid Tags (with UK {@code aluminium} aliases, cross-mod ore aliases, T0 tools & hazard tags)
 * 5. Hardcore T0..T4 Progression, Rubber/Polymers, 7 Alloys, Mechanical/Electronic Parts & 51-Element Chains
 * 6. Complete Bilingual Localization ({@code en_us.json} & {@code de_de.json} with 100% key parity).
 */
public final class SysCoreDataGenerators {

    private static final List<String> NEW_SURVIVAL_CORE_BLOCKS = List.of(
            "power_cable_230v", "cable_tray",
            "basic_fluid_tank",
            "water_pump", "basic_network_switch",
            "coal_alternator_230v", "fe_ac_inverter",
            "wood_extractor",
            "arc_smelter", "fluid_caster", "electrolyzer",
            "chemical_reactor", "cryo_separator", "nuclear_cell"
    );

    private static final List<String> CORE_MACHINE_BLOCKS = List.of(
            "power_cable_230v", "copper_data_cable", "basic_fluid_pipe", "cable_tray",
            "basic_fluid_tank",
            "water_pump", "basic_network_switch",
            "coal_alternator_230v", "fe_ac_inverter",
            "crusher", "plate_bender", "wiremill", "electric_furnace", "assembler",
            "wood_extractor",
            "arc_smelter", "fluid_caster", "electrolyzer", "chemical_reactor", "cryo_separator", "nuclear_cell",
            "extended_workbench", "autocrafter"
    );

    private SysCoreDataGenerators() {
    }

    public static void onGatherClientData(GatherDataEvent.Client event) {
        PackOutput output = event.getGenerator().getPackOutput();
        event.addProvider(new ModelsAndBlockstatesProvider(output));
        event.addProvider(new WorldgenProvider(output));
        event.addProvider(new LootTablesProvider(output));
        event.addProvider(new TagsDataProvider(output));
        event.addProvider(new DataMapsProvider(output));
        event.addProvider(new AdvancementProvider(output));
        event.addProvider(new ElementRecipeProvider(output));
        event.addProvider(new LocalizationProvider(output));
    }

    // =========================================================================
    // 1. Blockstates, Models & Client Item Definitions
    // =========================================================================
    private static final class ModelsAndBlockstatesProvider implements DataProvider {
        private final Path root;

        ModelsAndBlockstatesProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> futures = new ArrayList<>();

            // Container items & 230V Power Splice Muffe
            futures.add(saveGeneratedItemModel(cache, "empty_ampoule"));
            futures.add(saveSimpleClientItem(cache, "empty_ampoule", "syscore:item/empty_ampoule"));
            futures.add(saveGasCanisterClientItem(cache));
            futures.add(saveGeneratedItemModel(cache, "power_splice_muffe"));
            futures.add(saveSimpleClientItem(cache, "power_splice_muffe", "syscore:item/power_splice_muffe"));

            // Rubber Tree Blocks + Treetap
            futures.addAll(savePillarBlockAssets(cache, "rubber_log", "syscore:block/rubber_log", "syscore:block/rubber_log_top"));
            futures.addAll(savePillarBlockAssets(cache, "stripped_rubber_log", "syscore:block/stripped_rubber_log", "syscore:block/stripped_rubber_log_top"));
            futures.addAll(savePillarBlockAssets(cache, "rubber_wood", "syscore:block/rubber_log", "syscore:block/rubber_log"));
            futures.addAll(saveResinLogAssets(cache));
            futures.addAll(saveCubeBlockAssets(cache, "rubber_planks"));
            futures.addAll(saveCubeBlockAssets(cache, "rubber_leaves"));
            futures.addAll(saveSaplingAssets(cache, "rubber_sapling"));
            futures.add(saveHandheldItemModel(cache, "treetap"));
            futures.add(saveSimpleClientItem(cache, "treetap", "syscore:item/treetap"));

            // 13 Tier-0 Hand Tools
            for (T0HandTool t0 : T0HandTool.values()) {
                futures.add(t0.handheldModel() ? saveHandheldItemModel(cache, t0.id()) : saveGeneratedItemModel(cache, t0.id()));
                futures.add(saveSimpleClientItem(cache, t0.id(), "syscore:item/" + t0.id()));
            }

            // 28 Polymer / Cable / Compound Items & 4 Polymer Fluids
            for (PolymerItem pi : PolymerItem.values()) {
                futures.add(saveGeneratedItemModel(cache, pi.id()));
                futures.add(saveSimpleClientItem(cache, pi.id(), "syscore:item/" + pi.id()));
            }
            for (PolymerFluid pf : PolymerFluid.values()) {
                futures.add(saveGeneratedItemModel(cache, pf.bucketId()));
                futures.add(saveSimpleClientItem(cache, pf.bucketId(), "syscore:item/" + pf.bucketId()));
                futures.addAll(saveLiquidBlockAssets(cache, pf.blockId()));
            }

            // 84 Mechanical, Electronic, Circuit & 4-Group Progression Parts
            for (String partId : MechanicalPartRegistry.getAllPartSpecs().keySet()) {
                futures.add(saveGeneratedItemModel(cache, partId));
                futures.add(saveSimpleClientItem(cache, partId, "syscore:item/" + partId));
            }

            // 7 Industrial Alloys (items, storage blocks, molten buckets & liquid blocks)
            for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
                for (ElementForm form : alloy.forms()) {
                    String regId = alloy.formatRegistryId(form);
                    switch (form.kind()) {
                        case BLOCK -> futures.addAll(saveCubeBlockAssets(cache, regId));
                        case ITEM -> {
                            futures.add(saveGeneratedItemModel(cache, regId));
                            futures.add(saveSimpleClientItem(cache, regId, "syscore:item/" + regId));
                        }
                        case FLUID -> {
                            String bucketId = regId + "_bucket";
                            futures.add(saveGeneratedItemModel(cache, bucketId));
                            futures.add(saveSimpleClientItem(cache, bucketId, "syscore:item/" + bucketId));
                            futures.addAll(saveLiquidBlockAssets(cache, regId + "_block"));
                        }
                        case GAS -> {
                        }
                    }
                }
            }

            // 30 Vanilla+ / Industrial-Precision tools (parent minecraft:item/handheld)
            for (SysCoreToolTier tier : SysCoreToolTier.values()) {
                for (SysCoreToolKind kind : SysCoreToolKind.values()) {
                    String toolId = kind.formatRegistryId(tier.id());
                    futures.add(saveHandheldItemModel(cache, toolId));
                    futures.add(saveSimpleClientItem(cache, toolId, "syscore:item/" + toolId));
                }
            }

            // Industrial shears (parent minecraft:item/generated, like vanilla shears)
            for (SysCoreShears shears : SysCoreShears.values()) {
                futures.add(saveGeneratedItemModel(cache, shears.id()));
                futures.add(saveSimpleClientItem(cache, shears.id(), "syscore:item/" + shears.id()));
            }

            // 12 Native Elemental Ore blocks
            for (OreMaterial ore : OreMaterial.values()) {
                if (ore.hasStoneOre()) {
                    futures.addAll(saveCubeBlockAssets(cache, ore.stoneBlockId()));
                }
                if (ore.hasDeepslateOre()) {
                    futures.addAll(saveCubeBlockAssets(cache, ore.deepslateBlockId()));
                }
            }

            // 24 Compound Mineral Ore & Evaporite Deposit blocks + 26 Raw/Crystal/Dust items
            for (CompoundMineral min : CompoundMineral.values()) {
                if (min.hasStoneBlock()) {
                    futures.addAll(saveCubeBlockAssets(cache, min.stoneBlockId()));
                }
                if (min.hasDeepslateBlock()) {
                    futures.addAll(saveCubeBlockAssets(cache, min.deepslateBlockId()));
                }
                if (min.hasDedicatedRawOrCrystalItem()) {
                    String rawId = min.rawOrCrystalItemId();
                    futures.add(saveGeneratedItemModel(cache, rawId));
                    futures.add(saveSimpleClientItem(cache, rawId, "syscore:item/" + rawId));
                }
                if (min.hasDedicatedDustItem()) {
                    String dustId = min.dustItemId();
                    futures.add(saveGeneratedItemModel(cache, dustId));
                    futures.add(saveSimpleClientItem(cache, dustId, "syscore:item/" + dustId));
                }
            }

            // 4 Auxiliary Items & 3 Auxiliary Process Fluids
            for (AuxiliaryItem aux : AuxiliaryItem.values()) {
                futures.add(saveGeneratedItemModel(cache, aux.id()));
                futures.add(saveSimpleClientItem(cache, aux.id(), "syscore:item/" + aux.id()));
            }
            for (AuxiliaryFluid af : AuxiliaryFluid.values()) {
                futures.add(saveGeneratedItemModel(cache, af.bucketId()));
                futures.add(saveSimpleClientItem(cache, af.bucketId(), "syscore:item/" + af.bucketId()));
                futures.addAll(saveLiquidBlockAssets(cache, af.blockId()));
            }

            // All 51 ChemicalElements
            for (ChemicalElement el : ChemicalElement.values()) {
                for (ElementForm form : el.registeredForms()) {
                    if (el.isVanillaOverride(form)) {
                        continue;
                    }
                    String regId = form.formatRegistryId(el.id());
                    switch (form.kind()) {
                        case BLOCK -> futures.addAll(saveCubeBlockAssets(cache, regId));
                        case ITEM -> {
                            futures.add(saveGeneratedItemModel(cache, regId));
                            futures.add(saveSimpleClientItem(cache, regId, "syscore:item/" + regId));
                        }
                        case FLUID -> {
                            String bucketId = regId + "_bucket";
                            futures.add(saveGeneratedItemModel(cache, bucketId));
                            futures.add(saveSimpleClientItem(cache, bucketId, "syscore:item/" + bucketId));
                            if (form != ElementForm.CRYO_LIQUID) {
                                futures.addAll(saveLiquidBlockAssets(cache, regId + "_block"));
                            }
                        }
                        case GAS -> {
                            // Gas fluids have no open-world block or standard bucket
                        }
                    }
                }
            }
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private List<CompletableFuture<?>> savePillarBlockAssets(CachedOutput cache, String blockId, String sideTex, String endTex) {
            JsonObject vertModel = new JsonObject();
            vertModel.addProperty("parent", "minecraft:block/cube_column");
            JsonObject vTex = new JsonObject();
            vTex.addProperty("end", endTex);
            vTex.addProperty("side", sideTex);
            vertModel.add("textures", vTex);

            JsonObject horizModel = new JsonObject();
            horizModel.addProperty("parent", "minecraft:block/cube_column_horizontal");
            JsonObject hTex = new JsonObject();
            hTex.addProperty("end", endTex);
            hTex.addProperty("side", sideTex);
            horizModel.add("textures", hTex);

            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            JsonObject vy = new JsonObject();
            vy.addProperty("model", "syscore:block/" + blockId);
            variants.add("axis=y", vy);

            JsonObject vz = new JsonObject();
            vz.addProperty("model", "syscore:block/" + blockId + "_horizontal");
            vz.addProperty("x", 90);
            variants.add("axis=z", vz);

            JsonObject vx = new JsonObject();
            vx.addProperty("model", "syscore:block/" + blockId + "_horizontal");
            vx.addProperty("x", 90);
            vx.addProperty("y", 90);
            variants.add("axis=x", vx);
            bs.add("variants", variants);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/" + blockId + ".json")),
                    DataProvider.saveStable(cache, vertModel, root.resolve("assets/syscore/models/block/" + blockId + ".json")),
                    DataProvider.saveStable(cache, horizModel, root.resolve("assets/syscore/models/block/" + blockId + "_horizontal.json")),
                    saveSimpleClientItem(cache, blockId, "syscore:block/" + blockId)
            );
        }

        private List<CompletableFuture<?>> saveResinLogAssets(CachedOutput cache) {
            JsonObject dryModel = new JsonObject();
            dryModel.addProperty("parent", "minecraft:block/orientable");
            JsonObject dryTex = new JsonObject();
            dryTex.addProperty("top", "syscore:block/rubber_log_top");
            dryTex.addProperty("front", "syscore:block/rubber_resin_log_dry");
            dryTex.addProperty("side", "syscore:block/rubber_log");
            dryModel.add("textures", dryTex);

            JsonObject wetModel = new JsonObject();
            wetModel.addProperty("parent", "minecraft:block/orientable");
            JsonObject wetTex = new JsonObject();
            wetTex.addProperty("top", "syscore:block/rubber_log_top");
            wetTex.addProperty("front", "syscore:block/rubber_resin_log_wet");
            wetTex.addProperty("side", "syscore:block/rubber_log");
            wetModel.add("textures", wetTex);

            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            String[] dirs = {"north", "east", "south", "west"};
            int[] rots = {0, 90, 180, 270};
            for (int i = 0; i < dirs.length; i++) {
                for (boolean wet : new boolean[]{false, true}) {
                    JsonObject v = new JsonObject();
                    v.addProperty("model", wet ? "syscore:block/rubber_resin_log_wet" : "syscore:block/rubber_resin_log_dry");
                    if (rots[i] != 0) {
                        v.addProperty("y", rots[i]);
                    }
                    variants.add("facing=" + dirs[i] + ",has_resin=" + wet, v);
                }
            }
            bs.add("variants", variants);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/rubber_resin_log.json")),
                    DataProvider.saveStable(cache, dryModel, root.resolve("assets/syscore/models/block/rubber_resin_log_dry.json")),
                    DataProvider.saveStable(cache, wetModel, root.resolve("assets/syscore/models/block/rubber_resin_log_wet.json")),
                    saveSimpleClientItem(cache, "rubber_resin_log", "syscore:block/rubber_resin_log_wet")
            );
        }

        private List<CompletableFuture<?>> saveSaplingAssets(CachedOutput cache, String saplingId) {
            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            for (int stage : new int[]{0, 1}) {
                JsonObject v = new JsonObject();
                v.addProperty("model", "syscore:block/" + saplingId);
                variants.add("stage=" + stage, v);
            }
            bs.add("variants", variants);

            JsonObject blockModel = new JsonObject();
            blockModel.addProperty("parent", "minecraft:block/cross");
            blockModel.addProperty("render_type", "minecraft:cutout");
            JsonObject tex = new JsonObject();
            tex.addProperty("cross", "syscore:block/" + saplingId);
            blockModel.add("textures", tex);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/" + saplingId + ".json")),
                    DataProvider.saveStable(cache, blockModel, root.resolve("assets/syscore/models/block/" + saplingId + ".json")),
                    saveGeneratedItemModel(cache, saplingId),
                    saveSimpleClientItem(cache, saplingId, "syscore:item/" + saplingId)
            );
        }

        private CompletableFuture<?> saveHandheldItemModel(CachedOutput cache, String itemId) {
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:item/handheld");
            JsonObject tex = new JsonObject();
            tex.addProperty("layer0", "syscore:item/" + itemId);
            model.add("textures", tex);
            return DataProvider.saveStable(cache, model, root.resolve("assets/syscore/models/item/" + itemId + ".json"));
        }

        private List<CompletableFuture<?>> saveCubeBlockAssets(CachedOutput cache, String blockId) {
            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            JsonObject def = new JsonObject();
            def.addProperty("model", "syscore:block/" + blockId);
            variants.add("", def);
            bs.add("variants", variants);

            boolean leaves = "rubber_leaves".equals(blockId);
            JsonObject blockModel = new JsonObject();
            // Leaves use the vanilla leaves parent (tintindex 0 on all faces) so the grayscale texture is biome-tinted.
            blockModel.addProperty("parent", leaves ? "minecraft:block/leaves" : "minecraft:block/cube_all");
            if (leaves) {
                blockModel.addProperty("render_type", "minecraft:cutout_mipped");
            }
            JsonObject tex = new JsonObject();
            tex.addProperty("all", "syscore:block/" + blockId);
            blockModel.add("textures", tex);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/" + blockId + ".json")),
                    DataProvider.saveStable(cache, blockModel, root.resolve("assets/syscore/models/block/" + blockId + ".json")),
                    leaves ? saveTintedLeavesClientItem(cache, blockId) : saveSimpleClientItem(cache, blockId, "syscore:block/" + blockId)
            );
        }

        /** Client item for grayscale leaves: constant foliage-green tint (vanilla oak value) so the inventory icon is not gray. */
        private CompletableFuture<?> saveTintedLeavesClientItem(CachedOutput cache, String blockId) {
            JsonObject model = new JsonObject();
            model.addProperty("type", "minecraft:model");
            model.addProperty("model", "syscore:block/" + blockId);
            JsonArray tints = new JsonArray();
            JsonObject tint = new JsonObject();
            tint.addProperty("type", "minecraft:constant");
            tint.addProperty("value", -12012264);
            tints.add(tint);
            model.add("tints", tints);
            JsonObject root2 = new JsonObject();
            root2.add("model", model);
            return DataProvider.saveStable(cache, root2, root.resolve("assets/syscore/items/" + blockId + ".json"));
        }

        private List<CompletableFuture<?>> saveLiquidBlockAssets(CachedOutput cache, String blockId) {
            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            JsonObject def = new JsonObject();
            def.addProperty("model", "syscore:block/" + blockId);
            variants.add("", def);
            bs.add("variants", variants);

            JsonObject model = new JsonObject();
            JsonObject tex = new JsonObject();
            tex.addProperty("particle", "minecraft:block/water_still");
            model.add("textures", tex);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/" + blockId + ".json")),
                    DataProvider.saveStable(cache, model, root.resolve("assets/syscore/models/block/" + blockId + ".json"))
            );
        }

        private CompletableFuture<?> saveGeneratedItemModel(CachedOutput cache, String itemId) {
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:item/generated");
            JsonObject tex = new JsonObject();
            tex.addProperty("layer0", "syscore:item/" + itemId);
            model.add("textures", tex);
            return DataProvider.saveStable(cache, model, root.resolve("assets/syscore/models/item/" + itemId + ".json"));
        }

        private CompletableFuture<?> saveSimpleClientItem(CachedOutput cache, String itemId, String modelRef) {
            JsonObject rootObj = new JsonObject();
            JsonObject m = new JsonObject();
            m.addProperty("type", "minecraft:model");
            m.addProperty("model", modelRef);
            rootObj.add("model", m);
            return DataProvider.saveStable(cache, rootObj, root.resolve("assets/syscore/items/" + itemId + ".json"));
        }

        private CompletableFuture<?> saveGasCanisterClientItem(CachedOutput cache) {
            JsonObject rootObj = new JsonObject();
            JsonObject m = new JsonObject();
            m.addProperty("type", "minecraft:model");
            m.addProperty("model", "syscore:item/filled_gas_cylinder");
            JsonArray tints = new JsonArray();
            JsonObject t0 = new JsonObject();
            t0.addProperty("type", "minecraft:constant");
            t0.addProperty("value", -1);
            JsonObject t1 = new JsonObject();
            t1.addProperty("type", "syscore:gas_canister_tint");
            tints.add(t0);
            tints.add(t1);
            m.add("tints", tints);
            rootObj.add("model", m);
            return DataProvider.saveStable(cache, rootObj, root.resolve("assets/syscore/items/gas_canister.json"));
        }

        @Override
        public String getName() {
            return "SysCore Blockstates & Models";
        }
    }

    // =========================================================================
    // 2. Worldgen (ConfiguredFeature, PlacedFeature, BiomeModifier)
    // =========================================================================
    private static final class WorldgenProvider implements DataProvider {
        private final Path root;

        WorldgenProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> futures = new ArrayList<>();
            Set<String> registeredModifierFeatures = new LinkedHashSet<>();

            // All 7 Native Elemental Ores -> individual per-ore Overworld & Boost BiomeModifiers gated by syscore:worldgen_enabled
            for (OreMaterial ore : OreMaterial.values()) {
                OreMaterial.WorldgenRule base = ore.baseWorldgen();
                futures.add(saveConfiguredOreFeature(cache, base.featureId(), ore, base.veinSize(), base.airDiscardChance()));
                futures.add(savePlacedOreFeature(cache, base.featureId(), base.countPerChunk(), base.distribution(), base.minY(), base.maxY()));
                String baseId = "syscore:" + base.featureId();
                registerUniqueModifierFeature(registeredModifierFeatures, baseId);
                futures.add(saveBaseOverworldBiomeModifier(cache, base.featureId(), ore.oreId()));

                for (OreMaterial.BiomeBoostRule boost : ore.biomeBoosts()) {
                    futures.add(saveConfiguredOreFeature(cache, boost.featureId(), ore, boost.veinSize(), boost.airDiscardChance()));
                    futures.add(savePlacedOreFeature(cache, boost.featureId(), boost.countPerChunk(), boost.distribution(), boost.minY(), boost.maxY()));
                    registerUniqueModifierFeature(registeredModifierFeatures, "syscore:" + boost.featureId());
                    emitBoostBiomeModifierAndTag(cache, futures, boost, ore.oreId());
                }
            }

            // Pillar 1: All 13 Compound Mineral Ores + 1 Evaporite Deposit + Biome Boosts gated by syscore:worldgen_enabled
            for (CompoundMineral min : CompoundMineral.values()) {
                OreMaterial.WorldgenRule base = min.baseWorldgen();
                futures.add(saveConfiguredCompoundFeature(cache, base.featureId(), min, base.veinSize(), base.airDiscardChance()));
                futures.add(savePlacedOreFeature(cache, base.featureId(), base.countPerChunk(), base.distribution(), base.minY(), base.maxY()));
                String baseId = "syscore:" + base.featureId();
                registerUniqueModifierFeature(registeredModifierFeatures, baseId);
                futures.add(saveBaseOverworldBiomeModifier(cache, base.featureId(), min.mineralId()));

                for (OreMaterial.BiomeBoostRule boost : min.biomeBoosts()) {
                    futures.add(saveConfiguredCompoundFeature(cache, boost.featureId(), min, boost.veinSize(), boost.airDiscardChance()));
                    futures.add(savePlacedOreFeature(cache, boost.featureId(), boost.countPerChunk(), boost.distribution(), boost.minY(), boost.maxY()));
                    registerUniqueModifierFeature(registeredModifierFeatures, "syscore:" + boost.featureId());
                    emitBoostBiomeModifierAndTag(cache, futures, boost, min.mineralId());
                }
            }

            // Rubber Tree Vegetal Decoration Worldgen (deduplicated biome tag + syscore:worldgen_enabled condition)
            registerUniqueModifierFeature(registeredModifierFeatures, "syscore:rubber_trees");
            emitRubberTreeWorldgen(cache, futures);

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private static JsonArray buildWorldgenCondition(String configKey) {
            JsonArray conds = new JsonArray();
            JsonObject c = new JsonObject();
            c.addProperty("type", "syscore:worldgen_enabled");
            c.addProperty("feature", configKey);
            conds.add(c);
            return conds;
        }

        private CompletableFuture<?> saveBaseOverworldBiomeModifier(CachedOutput cache, String featureId, String configKey) {
            JsonObject bm = new JsonObject();
            bm.add("neoforge:conditions", buildWorldgenCondition(configKey));
            bm.addProperty("type", "neoforge:add_features");
            bm.addProperty("biomes", "#minecraft:is_overworld");
            bm.addProperty("features", "syscore:" + featureId);
            bm.addProperty("step", "underground_ores");
            return DataProvider.saveStable(cache, bm,
                    root.resolve("data/syscore/neoforge/biome_modifier/add_" + featureId + ".json"));
        }

        private void emitRubberTreeWorldgen(CachedOutput cache, List<CompletableFuture<?>> futures) {
            JsonObject treeObj = new JsonObject();
            treeObj.addProperty("type", "minecraft:tree");
            JsonObject cfg = new JsonObject();
            cfg.addProperty("ignore_vines", true);
            cfg.addProperty("force_dirt", false);
            cfg.add("decorators", new JsonArray());

            // below_trunk_provider (required by MC 26.1.2 TreeConfiguration codec)
            JsonObject belowTrunk = new JsonObject();
            belowTrunk.addProperty("type", "minecraft:simple_state_provider");
            JsonObject dirtState = new JsonObject();
            dirtState.addProperty("Name", "minecraft:dirt");
            belowTrunk.add("state", dirtState);
            cfg.add("below_trunk_provider", belowTrunk);

            // trunk_provider: 75% rubber_log[axis=y] (weight 12), 25% rubber_resin_log[has_resin=true,facing=n/e/s/w] (weight 1 each = 4/16)
            JsonObject trunkProvider = new JsonObject();
            trunkProvider.addProperty("type", "minecraft:weighted_state_provider");
            JsonArray entries = new JsonArray();

            JsonObject logEntry = new JsonObject();
            logEntry.addProperty("weight", 12);
            JsonObject logData = new JsonObject();
            logData.addProperty("Name", "syscore:rubber_log");
            JsonObject logProps = new JsonObject();
            logProps.addProperty("axis", "y");
            logData.add("Properties", logProps);
            logEntry.add("data", logData);
            entries.add(logEntry);

            for (String facing : List.of("north", "east", "south", "west")) {
                JsonObject resinEntry = new JsonObject();
                resinEntry.addProperty("weight", 1);
                JsonObject resinData = new JsonObject();
                resinData.addProperty("Name", "syscore:rubber_resin_log");
                JsonObject resinProps = new JsonObject();
                resinProps.addProperty("facing", facing);
                resinProps.addProperty("has_resin", "true");
                resinData.add("Properties", resinProps);
                resinEntry.add("data", resinData);
                entries.add(resinEntry);
            }
            trunkProvider.add("entries", entries);
            cfg.add("trunk_provider", trunkProvider);

            JsonObject trunkPlacer = new JsonObject();
            trunkPlacer.addProperty("type", "minecraft:straight_trunk_placer");
            trunkPlacer.addProperty("base_height", 5);
            trunkPlacer.addProperty("height_rand_a", 2);
            trunkPlacer.addProperty("height_rand_b", 1);
            cfg.add("trunk_placer", trunkPlacer);

            JsonObject foliageProvider = new JsonObject();
            foliageProvider.addProperty("type", "minecraft:simple_state_provider");
            JsonObject leavesState = new JsonObject();
            leavesState.addProperty("Name", "syscore:rubber_leaves");
            JsonObject leavesProps = new JsonObject();
            leavesProps.addProperty("distance", "7");
            leavesProps.addProperty("persistent", "false");
            leavesProps.addProperty("waterlogged", "false");
            leavesState.add("Properties", leavesProps);
            foliageProvider.add("state", leavesState);
            cfg.add("foliage_provider", foliageProvider);

            JsonObject foliagePlacer = new JsonObject();
            foliagePlacer.addProperty("type", "minecraft:blob_foliage_placer");
            foliagePlacer.addProperty("radius", 2);
            foliagePlacer.addProperty("offset", 0);
            foliagePlacer.addProperty("height", 3);
            cfg.add("foliage_placer", foliagePlacer);

            JsonObject minSize = new JsonObject();
            minSize.addProperty("type", "minecraft:two_layers_feature_size");
            minSize.addProperty("limit", 1);
            minSize.addProperty("lower_size", 0);
            minSize.addProperty("upper_size", 1);
            cfg.add("minimum_size", minSize);

            treeObj.add("config", cfg);
            futures.add(DataProvider.saveStable(cache, treeObj,
                    root.resolve("data/syscore/worldgen/configured_feature/rubber_tree.json")));

            // PlacedFeature: syscore:rubber_trees
            JsonObject placed = new JsonObject();
            placed.addProperty("feature", "syscore:rubber_tree");
            JsonArray placement = new JsonArray();

            JsonObject rarity = new JsonObject();
            rarity.addProperty("type", "minecraft:rarity_filter");
            rarity.addProperty("chance", 4);
            placement.add(rarity);

            JsonObject inSq = new JsonObject();
            inSq.addProperty("type", "minecraft:in_square");
            placement.add(inSq);

            JsonObject waterDepth = new JsonObject();
            waterDepth.addProperty("type", "minecraft:surface_water_depth_filter");
            waterDepth.addProperty("max_water_depth", 0);
            placement.add(waterDepth);

            JsonObject hmap = new JsonObject();
            hmap.addProperty("type", "minecraft:heightmap");
            hmap.addProperty("heightmap", "OCEAN_FLOOR");
            placement.add(hmap);

            JsonObject survive = new JsonObject();
            survive.addProperty("type", "minecraft:block_predicate_filter");
            JsonObject pred = new JsonObject();
            pred.addProperty("type", "minecraft:would_survive");
            JsonObject sapState = new JsonObject();
            sapState.addProperty("Name", "syscore:rubber_sapling");
            JsonObject sapProps = new JsonObject();
            sapProps.addProperty("stage", "0");
            sapState.add("Properties", sapProps);
            pred.add("state", sapState);
            survive.add("predicate", pred);
            placement.add(survive);

            JsonObject biomeMod = new JsonObject();
            biomeMod.addProperty("type", "minecraft:biome");
            placement.add(biomeMod);

            placed.add("placement", placement);
            futures.add(DataProvider.saveStable(cache, placed,
                    root.resolve("data/syscore/worldgen/placed_feature/rubber_trees.json")));

            // Deduplicated biome tag #syscore:has_rubber_trees
            JsonObject biomeTag = new JsonObject();
            JsonArray biomeVals = new JsonArray();
            for (String b : List.of("#minecraft:is_forest", "#minecraft:is_jungle", "minecraft:mangrove_swamp", "minecraft:swamp")) {
                biomeVals.add(b);
            }
            biomeTag.add("values", biomeVals);
            futures.add(DataProvider.saveStable(cache, biomeTag,
                    root.resolve("data/syscore/tags/worldgen/biome/has_rubber_trees.json")));

            JsonObject bm = new JsonObject();
            bm.add("neoforge:conditions", buildWorldgenCondition("rubber_tree"));
            bm.addProperty("type", "neoforge:add_features");
            bm.addProperty("biomes", "#syscore:has_rubber_trees");
            bm.addProperty("features", "syscore:rubber_trees");
            bm.addProperty("step", "vegetal_decoration");
            futures.add(DataProvider.saveStable(cache, bm,
                    root.resolve("data/syscore/neoforge/biome_modifier/add_rubber_trees.json")));
        }

        private static void registerUniqueModifierFeature(Set<String> seen, String placedFeatureId) {
            if (!seen.add(placedFeatureId)) {
                throw new IllegalStateException("Duplicate PlacedFeature reference across BiomeModifiers (would cause FeatureSorter cycle): " + placedFeatureId);
            }
        }

        /**
         * Emits a deduplicated biome tag {@code #syscore:has_ore/<featureId>} and strictly ONE
         * {@code neoforge:add_features} modifier referencing that tag. This guarantees that even when
         * multiple selectors overlap on a Vanilla or modded biome (e.g. {@code #minecraft:is_mountain}
         * and {@code minecraft:meadow}), the {@code PlacedFeature} is injected at most once per biome.
         */
        private void emitBoostBiomeModifierAndTag(
                CachedOutput cache, List<CompletableFuture<?>> futures, OreMaterial.BiomeBoostRule boost, String configKey
        ) {
            Set<String> sortedSelectors = new TreeSet<>(boost.biomeSelectors());
            JsonArray tagValues = new JsonArray();
            sortedSelectors.forEach(tagValues::add);

            JsonObject biomeTag = new JsonObject();
            biomeTag.add("values", tagValues);
            futures.add(DataProvider.saveStable(cache, biomeTag,
                    root.resolve("data/syscore/tags/worldgen/biome/has_ore/" + boost.featureId() + ".json")));

            JsonObject bm = new JsonObject();
            bm.add("neoforge:conditions", buildWorldgenCondition(configKey));
            bm.addProperty("type", "neoforge:add_features");
            bm.addProperty("biomes", "#syscore:has_ore/" + boost.featureId());
            bm.addProperty("features", "syscore:" + boost.featureId());
            bm.addProperty("step", "underground_ores");
            futures.add(DataProvider.saveStable(cache, bm,
                    root.resolve("data/syscore/neoforge/biome_modifier/add_" + boost.featureId() + ".json")));
        }

        private CompletableFuture<?> saveConfiguredOreFeature(
                CachedOutput cache, String featureId, OreMaterial ore, int veinSize, float airDiscard
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "minecraft:ore");
            JsonObject cfg = new JsonObject();
            cfg.addProperty("discard_chance_on_air_exposure", airDiscard);
            cfg.addProperty("size", veinSize);

            JsonArray targets = new JsonArray();
            if (ore.hasStoneOre()) {
                targets.add(makeTarget("minecraft:stone_ore_replaceables", "syscore:" + ore.stoneBlockId()));
            }
            if (ore.hasDeepslateOre()) {
                targets.add(makeTarget("minecraft:deepslate_ore_replaceables", "syscore:" + ore.deepslateBlockId()));
            }
            cfg.add("targets", targets);
            obj.add("config", cfg);

            return DataProvider.saveStable(cache, obj,
                    root.resolve("data/syscore/worldgen/configured_feature/" + featureId + ".json"));
        }

        private CompletableFuture<?> saveConfiguredCompoundFeature(
                CachedOutput cache, String featureId, CompoundMineral min, int veinSize, float airDiscard
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "minecraft:ore");
            JsonObject cfg = new JsonObject();
            cfg.addProperty("discard_chance_on_air_exposure", airDiscard);
            cfg.addProperty("size", veinSize);

            JsonArray targets = new JsonArray();
            if (min.isEvaporite()) {
                String blockName = "syscore:" + min.stoneBlockId();
                targets.add(makeTarget("minecraft:stone_ore_replaceables", blockName));
                targets.add(makeBlockTarget("minecraft:sandstone", blockName));
                targets.add(makeBlockTarget("minecraft:red_sandstone", blockName));
                targets.add(makeBlockTarget("minecraft:gravel", blockName));
            } else {
                if (min.hasStoneBlock()) {
                    targets.add(makeTarget("minecraft:stone_ore_replaceables", "syscore:" + min.stoneBlockId()));
                }
                if (min.hasDeepslateBlock()) {
                    targets.add(makeTarget("minecraft:deepslate_ore_replaceables", "syscore:" + min.deepslateBlockId()));
                }
            }
            cfg.add("targets", targets);
            obj.add("config", cfg);

            return DataProvider.saveStable(cache, obj,
                    root.resolve("data/syscore/worldgen/configured_feature/" + featureId + ".json"));
        }

        private static JsonObject makeTarget(String tag, String blockName) {
            JsonObject t = new JsonObject();
            JsonObject target = new JsonObject();
            target.addProperty("predicate_type", "minecraft:tag_match");
            target.addProperty("tag", tag);
            t.add("target", target);
            JsonObject state = new JsonObject();
            state.addProperty("Name", blockName);
            t.add("state", state);
            return t;
        }

        private static JsonObject makeBlockTarget(String matchBlock, String blockName) {
            JsonObject t = new JsonObject();
            JsonObject target = new JsonObject();
            target.addProperty("predicate_type", "minecraft:block_match");
            target.addProperty("block", matchBlock);
            t.add("target", target);
            JsonObject state = new JsonObject();
            state.addProperty("Name", blockName);
            t.add("state", state);
            return t;
        }

        private CompletableFuture<?> savePlacedOreFeature(
                CachedOutput cache, String featureId, int count, String distribution, int minY, int maxY
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("feature", "syscore:" + featureId);
            JsonArray placement = new JsonArray();

            JsonObject c = new JsonObject();
            c.addProperty("type", "minecraft:count");
            c.addProperty("count", count);
            placement.add(c);

            JsonObject sq = new JsonObject();
            sq.addProperty("type", "minecraft:in_square");
            placement.add(sq);

            JsonObject hr = new JsonObject();
            hr.addProperty("type", "minecraft:height_range");
            JsonObject height = new JsonObject();
            height.addProperty("type", "minecraft:" + distribution);
            JsonObject minInc = new JsonObject();
            minInc.addProperty("absolute", minY);
            JsonObject maxInc = new JsonObject();
            maxInc.addProperty("absolute", maxY);
            height.add("min_inclusive", minInc);
            height.add("max_inclusive", maxInc);
            hr.add("height", height);
            placement.add(hr);

            JsonObject biome = new JsonObject();
            biome.addProperty("type", "minecraft:biome");
            placement.add(biome);

            obj.add("placement", placement);
            return DataProvider.saveStable(cache, obj,
                    root.resolve("data/syscore/worldgen/placed_feature/" + featureId + ".json"));
        }

        @Override
        public String getName() {
            return "SysCore Native, Compound Ore & Rubber Tree Worldgen";
        }
    }

    // =========================================================================
    // 3. Loot Tables (Silk Touch, Fortune, Dual-Pool Evaporite, Rubber Tree & Blocks)
    // =========================================================================
    private static final class LootTablesProvider implements DataProvider {
        private final Path root;

        LootTablesProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> futures = new ArrayList<>();

            for (OreMaterial ore : OreMaterial.values()) {
                String dropItemId = ElementRegistry.resolveItemId(ore.element(), ore.dropForm());
                if (ore.hasStoneOre()) {
                    futures.add(saveOreLootTable(cache, ore.stoneBlockId(), dropItemId, ore.minDropCount(), ore.maxDropCount()));
                }
                if (ore.hasDeepslateOre()) {
                    futures.add(saveOreLootTable(cache, ore.deepslateBlockId(), dropItemId, ore.minDropCount(), ore.maxDropCount()));
                }
            }

            // 13 Compound Mineral Ores + Dual-Pool Evaporite Deposit
            for (CompoundMineral min : CompoundMineral.values()) {
                if (min.isEvaporite()) {
                    futures.add(saveEvaporiteDualPoolLootTable(cache, min.stoneBlockId()));
                } else {
                    String dropItemId = min.fullRawOrCrystalId();
                    if (min.hasStoneBlock()) {
                        futures.add(saveOreLootTable(cache, min.stoneBlockId(), dropItemId, min.minDropCount(), min.maxDropCount()));
                    }
                    if (min.hasDeepslateBlock()) {
                        futures.add(saveOreLootTable(cache, min.deepslateBlockId(), dropItemId, min.minDropCount(), min.maxDropCount()));
                    }
                }
            }

            for (String newCoreBlock : NEW_SURVIVAL_CORE_BLOCKS) {
                futures.add(saveSelfDropLootTable(cache, newCoreBlock));
            }

            // Rubber Tree blocks
            for (String woodBlk : List.of("rubber_log", "stripped_rubber_log", "rubber_wood", "rubber_planks", "rubber_sapling")) {
                futures.add(saveSelfDropLootTable(cache, woodBlk));
            }
            futures.add(saveResinLogLootTable(cache));
            futures.add(saveRubberLeavesLootTable(cache));

            // 7 IndustrialAlloy storage blocks
            for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
                if (alloy.has(ElementForm.STORAGE_BLOCK)) {
                    futures.add(saveSelfDropLootTable(cache, alloy.formatRegistryId(ElementForm.STORAGE_BLOCK)));
                }
            }

            for (ChemicalElement el : ChemicalElement.values()) {
                for (ElementForm form : el.registeredForms()) {
                    if (!el.isVanillaOverride(form) && form.kind() == ElementForm.FormKind.BLOCK) {
                        String blockId = form.formatRegistryId(el.id());
                        futures.add(saveSelfDropLootTable(cache, blockId));
                    }
                }
            }

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private CompletableFuture<?> saveResinLogLootTable(CachedOutput cache) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");

            JsonObject silkChild = new JsonObject();
            silkChild.addProperty("type", "minecraft:item");
            silkChild.addProperty("name", "syscore:rubber_resin_log");
            JsonArray silkConds = new JsonArray();
            silkConds.add(buildSilkTouchCondition());
            silkChild.add("conditions", silkConds);

            JsonObject logChild = new JsonObject();
            logChild.addProperty("type", "minecraft:item");
            logChild.addProperty("name", "syscore:rubber_log");

            JsonObject alt = new JsonObject();
            alt.addProperty("type", "minecraft:alternatives");
            JsonArray children = new JsonArray();
            children.add(silkChild);
            children.add(logChild);
            alt.add("children", children);

            JsonObject pool1 = new JsonObject();
            pool1.addProperty("rolls", 1.0);
            pool1.addProperty("bonus_rolls", 0.0);
            JsonArray p1Conds = new JsonArray();
            JsonObject surv = new JsonObject();
            surv.addProperty("condition", "minecraft:survives_explosion");
            p1Conds.add(surv);
            pool1.add("conditions", p1Conds);
            JsonArray entries1 = new JsonArray();
            entries1.add(alt);
            pool1.add("entries", entries1);

            // Pool 2: bonus rubber_droplet when has_resin == true and not Silk Touch
            JsonObject pool2 = new JsonObject();
            pool2.addProperty("rolls", 1.0);
            pool2.addProperty("bonus_rolls", 0.0);
            JsonArray p2Conds = new JsonArray();
            JsonObject invSilk = new JsonObject();
            invSilk.addProperty("condition", "minecraft:inverted");
            invSilk.add("term", buildSilkTouchCondition());
            p2Conds.add(invSilk);
            JsonObject propCond = new JsonObject();
            propCond.addProperty("condition", "minecraft:block_state_property");
            propCond.addProperty("block", "syscore:rubber_resin_log");
            JsonObject props = new JsonObject();
            props.addProperty("has_resin", "true");
            propCond.add("properties", props);
            p2Conds.add(propCond);
            pool2.add("conditions", p2Conds);
            JsonArray entries2 = new JsonArray();
            JsonObject dropEntry = new JsonObject();
            dropEntry.addProperty("type", "minecraft:item");
            dropEntry.addProperty("name", "syscore:rubber_droplet");
            entries2.add(dropEntry);
            pool2.add("entries", entries2);

            JsonArray pools = new JsonArray();
            pools.add(pool1);
            pools.add(pool2);
            lt.add("pools", pools);
            lt.addProperty("random_sequence", "syscore:blocks/rubber_resin_log");
            return DataProvider.saveStable(cache, lt, root.resolve("data/syscore/loot_table/blocks/rubber_resin_log.json"));
        }

        private CompletableFuture<?> saveRubberLeavesLootTable(CachedOutput cache) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");

            JsonObject shearsCond = new JsonObject();
            shearsCond.addProperty("condition", "minecraft:match_tool");
            JsonObject pred = new JsonObject();
            pred.addProperty("items", "#c:tools/shear");
            shearsCond.add("predicate", pred);

            JsonObject anyOf = new JsonObject();
            anyOf.addProperty("condition", "minecraft:any_of");
            JsonArray terms = new JsonArray();
            terms.add(buildSilkTouchCondition());
            terms.add(shearsCond);
            anyOf.add("terms", terms);

            JsonObject selfLeaf = new JsonObject();
            selfLeaf.addProperty("type", "minecraft:item");
            selfLeaf.addProperty("name", "syscore:rubber_leaves");
            JsonArray leafConds = new JsonArray();
            leafConds.add(anyOf);
            selfLeaf.add("conditions", leafConds);

            JsonObject sapChild = new JsonObject();
            sapChild.addProperty("type", "minecraft:item");
            sapChild.addProperty("name", "syscore:rubber_sapling");
            JsonArray sapConds = new JsonArray();
            JsonObject surv = new JsonObject();
            surv.addProperty("condition", "minecraft:survives_explosion");
            sapConds.add(surv);
            JsonObject sapBonus = new JsonObject();
            sapBonus.addProperty("condition", "minecraft:table_bonus");
            sapBonus.addProperty("enchantment", "minecraft:fortune");
            JsonArray sapChances = new JsonArray();
            for (double c : new double[]{0.05, 0.0625, 0.083333336, 0.1}) {
                sapChances.add(c);
            }
            sapBonus.add("chances", sapChances);
            sapConds.add(sapBonus);
            sapChild.add("conditions", sapConds);

            JsonObject alt = new JsonObject();
            alt.addProperty("type", "minecraft:alternatives");
            JsonArray children = new JsonArray();
            children.add(selfLeaf);
            children.add(sapChild);
            alt.add("children", children);

            JsonObject pool1 = new JsonObject();
            pool1.addProperty("rolls", 1.0);
            pool1.addProperty("bonus_rolls", 0.0);
            JsonArray entries1 = new JsonArray();
            entries1.add(alt);
            pool1.add("entries", entries1);

            // Pool 2: 2% stick drop (1..2 sticks, Fortune-scaled) when not harvested with Shears or Silk Touch
            JsonObject pool2 = new JsonObject();
            pool2.addProperty("rolls", 1.0);
            pool2.addProperty("bonus_rolls", 0.0);
            JsonArray p2Conds = new JsonArray();
            JsonObject notLeafHarvest = new JsonObject();
            notLeafHarvest.addProperty("condition", "minecraft:inverted");
            notLeafHarvest.add("term", anyOf.deepCopy());
            p2Conds.add(notLeafHarvest);
            pool2.add("conditions", p2Conds);

            JsonObject stickEntry = new JsonObject();
            stickEntry.addProperty("type", "minecraft:item");
            stickEntry.addProperty("name", "minecraft:stick");
            JsonArray stickConds = new JsonArray();
            JsonObject stickBonus = new JsonObject();
            stickBonus.addProperty("condition", "minecraft:table_bonus");
            stickBonus.addProperty("enchantment", "minecraft:fortune");
            JsonArray stickChances = new JsonArray();
            for (double c : new double[]{0.02, 0.022222223, 0.025, 0.033333335, 0.1}) {
                stickChances.add(c);
            }
            stickBonus.add("chances", stickChances);
            stickConds.add(stickBonus);
            stickEntry.add("conditions", stickConds);

            JsonArray stickFuncs = new JsonArray();
            JsonObject setCount = new JsonObject();
            setCount.addProperty("function", "minecraft:set_count");
            setCount.addProperty("add", false);
            JsonObject count = new JsonObject();
            count.addProperty("type", "minecraft:uniform");
            count.addProperty("min", 1.0);
            count.addProperty("max", 2.0);
            setCount.add("count", count);
            stickFuncs.add(setCount);
            JsonObject decay = new JsonObject();
            decay.addProperty("function", "minecraft:explosion_decay");
            stickFuncs.add(decay);
            stickEntry.add("functions", stickFuncs);

            JsonArray entries2 = new JsonArray();
            entries2.add(stickEntry);
            pool2.add("entries", entries2);

            JsonArray pools = new JsonArray();
            pools.add(pool1);
            pools.add(pool2);
            lt.add("pools", pools);
            lt.addProperty("random_sequence", "syscore:blocks/rubber_leaves");
            return DataProvider.saveStable(cache, lt, root.resolve("data/syscore/loot_table/blocks/rubber_leaves.json"));
        }

        private static JsonObject buildSilkTouchCondition() {
            JsonObject matchTool = new JsonObject();
            matchTool.addProperty("condition", "minecraft:match_tool");
            JsonObject predicate = new JsonObject();
            JsonObject predicates = new JsonObject();
            JsonArray enchArr = new JsonArray();
            JsonObject silkEnch = new JsonObject();
            silkEnch.addProperty("enchantments", "minecraft:silk_touch");
            JsonObject levels = new JsonObject();
            levels.addProperty("min", 1);
            silkEnch.add("levels", levels);
            enchArr.add(silkEnch);
            predicates.add("minecraft:enchantments", enchArr);
            predicate.add("predicates", predicates);
            matchTool.add("predicate", predicate);
            return matchTool;
        }

        private static JsonObject buildFortuneOreDropChild(String dropItemId, int minCount, int maxCount) {
            JsonObject dropChild = new JsonObject();
            dropChild.addProperty("type", "minecraft:item");
            dropChild.addProperty("name", dropItemId);
            JsonArray funcs = new JsonArray();

            if (maxCount > 1) {
                JsonObject setCount = new JsonObject();
                setCount.addProperty("function", "minecraft:set_count");
                setCount.addProperty("add", false);
                JsonObject count = new JsonObject();
                count.addProperty("type", "minecraft:uniform");
                count.addProperty("min", (double) minCount);
                count.addProperty("max", (double) maxCount);
                setCount.add("count", count);
                funcs.add(setCount);
            }

            JsonObject fortune = new JsonObject();
            fortune.addProperty("function", "minecraft:apply_bonus");
            fortune.addProperty("enchantment", "minecraft:fortune");
            fortune.addProperty("formula", "minecraft:ore_drops");
            funcs.add(fortune);

            JsonObject decay = new JsonObject();
            decay.addProperty("function", "minecraft:explosion_decay");
            funcs.add(decay);
            dropChild.add("functions", funcs);
            return dropChild;
        }

        private CompletableFuture<?> saveOreLootTable(
                CachedOutput cache, String blockId, String dropItemId, int minCount, int maxCount
        ) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");

            JsonObject silkChild = new JsonObject();
            silkChild.addProperty("type", "minecraft:item");
            silkChild.addProperty("name", "syscore:" + blockId);
            JsonArray silkConds = new JsonArray();
            silkConds.add(buildSilkTouchCondition());
            silkChild.add("conditions", silkConds);

            JsonObject dropChild = buildFortuneOreDropChild(dropItemId, minCount, maxCount);

            JsonObject alt = new JsonObject();
            alt.addProperty("type", "minecraft:alternatives");
            JsonArray children = new JsonArray();
            children.add(silkChild);
            children.add(dropChild);
            alt.add("children", children);

            JsonObject pool = new JsonObject();
            pool.addProperty("rolls", 1.0);
            pool.addProperty("bonus_rolls", 0.0);
            JsonArray entries = new JsonArray();
            entries.add(alt);
            pool.add("entries", entries);

            JsonArray pools = new JsonArray();
            pools.add(pool);
            lt.add("pools", pools);
            lt.addProperty("random_sequence", "syscore:blocks/" + blockId);

            return DataProvider.saveStable(cache, lt,
                    root.resolve("data/syscore/loot_table/blocks/" + blockId + ".json"));
        }

        private CompletableFuture<?> saveEvaporiteDualPoolLootTable(CachedOutput cache, String blockId) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");

            // Pool 1: Silk Touch -> syscore:evaporite_deposit; otherwise 2-4x syscore:rock_salt (with Fortune)
            JsonObject silkChild = new JsonObject();
            silkChild.addProperty("type", "minecraft:item");
            silkChild.addProperty("name", "syscore:" + blockId);
            JsonArray silkConds = new JsonArray();
            silkConds.add(buildSilkTouchCondition());
            silkChild.add("conditions", silkConds);

            JsonObject alt = new JsonObject();
            alt.addProperty("type", "minecraft:alternatives");
            JsonArray children = new JsonArray();
            children.add(silkChild);
            children.add(buildFortuneOreDropChild("syscore:rock_salt", 2, 4));
            alt.add("children", children);

            JsonObject pool1 = new JsonObject();
            pool1.addProperty("rolls", 1.0);
            pool1.addProperty("bonus_rolls", 0.0);
            JsonArray entries1 = new JsonArray();
            entries1.add(alt);
            pool1.add("entries", entries1);

            // Pool 2 (Parallel): When NOT Silk Touch -> 1-2x syscore:borax_dust (with Fortune)
            JsonObject pool2 = new JsonObject();
            pool2.addProperty("rolls", 1.0);
            pool2.addProperty("bonus_rolls", 0.0);
            JsonArray pool2Conds = new JsonArray();
            JsonObject invertedSilk = new JsonObject();
            invertedSilk.addProperty("condition", "minecraft:inverted");
            invertedSilk.add("term", buildSilkTouchCondition());
            pool2Conds.add(invertedSilk);
            pool2.add("conditions", pool2Conds);
            JsonArray entries2 = new JsonArray();
            entries2.add(buildFortuneOreDropChild("syscore:borax_dust", 1, 2));
            pool2.add("entries", entries2);

            JsonArray pools = new JsonArray();
            pools.add(pool1);
            pools.add(pool2);
            lt.add("pools", pools);
            lt.addProperty("random_sequence", "syscore:blocks/" + blockId);

            return DataProvider.saveStable(cache, lt,
                    root.resolve("data/syscore/loot_table/blocks/" + blockId + ".json"));
        }

        private CompletableFuture<?> saveSelfDropLootTable(CachedOutput cache, String blockId) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");
            JsonObject pool = new JsonObject();
            pool.addProperty("rolls", 1.0);
            pool.addProperty("bonus_rolls", 0.0);
            JsonArray conds = new JsonArray();
            JsonObject surv = new JsonObject();
            surv.addProperty("condition", "minecraft:survives_explosion");
            conds.add(surv);
            pool.add("conditions", conds);
            JsonArray entries = new JsonArray();
            JsonObject entry = new JsonObject();
            entry.addProperty("type", "minecraft:item");
            entry.addProperty("name", "syscore:" + blockId);
            entries.add(entry);
            pool.add("entries", entries);
            JsonArray pools = new JsonArray();
            pools.add(pool);
            lt.add("pools", pools);
            lt.addProperty("random_sequence", "syscore:blocks/" + blockId);
            return DataProvider.saveStable(cache, lt,
                    root.resolve("data/syscore/loot_table/blocks/" + blockId + ".json"));
        }

        @Override
        public String getName() {
            return "SysCore Block Loot Tables";
        }
    }

    // =========================================================================
    // 4. Common c: Tags (Block, Item & Fluid), Mining Tags & Hazard Tags
    // =========================================================================
    private static final class TagsDataProvider implements DataProvider {
        private final Path root;

        TagsDataProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            Map<String, Set<String>> blockTags = new LinkedHashMap<>();
            Map<String, Set<String>> itemTags = new LinkedHashMap<>();
            Map<String, Set<String>> fluidTags = new LinkedHashMap<>();

            // Core 12 machine/conduit blocks in mineable/pickaxe & needs_stone_tool
            for (String b : CORE_MACHINE_BLOCKS) {
                addTag(blockTags, "minecraft:mineable/pickaxe", "syscore:" + b);
                addTag(blockTags, "minecraft:needs_stone_tool", "syscore:" + b);
            }

            // 12 Native Elemental Ores (Block + Item c:ores* & tool tiers)
            for (OreMaterial ore : OreMaterial.values()) {
                List<String> oreBlocks = new ArrayList<>();
                if (ore.hasStoneOre()) {
                    String id = "syscore:" + ore.stoneBlockId();
                    oreBlocks.add(id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores_in_ground/stone", id);
                }
                if (ore.hasDeepslateOre()) {
                    String id = "syscore:" + ore.deepslateBlockId();
                    oreBlocks.add(id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores_in_ground/deepslate", id);
                }
                String rateTag = ore.isMetallic() ? "c:ore_rates/singular" : "c:ore_rates/dense";
                for (String id : oreBlocks) {
                    addTag(blockTags, "minecraft:mineable/pickaxe", id);
                    addTag(blockTags, ore.toolTierTag(), id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores", id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores/" + ore.oreId(), id);
                    addBothBlockAndItem(blockTags, itemTags, rateTag, id);
                }
            }

            // 24 Compound Mineral Ores & Evaporite Deposit + Raw/Crystal/Dust items + Cross-Mod Aliases
            for (CompoundMineral min : CompoundMineral.values()) {
                List<String> minBlocks = new ArrayList<>();
                if (min.hasStoneBlock()) {
                    String id = "syscore:" + min.stoneBlockId();
                    minBlocks.add(id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores_in_ground/stone", id);
                }
                if (min.hasDeepslateBlock()) {
                    String id = "syscore:" + min.deepslateBlockId();
                    minBlocks.add(id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores_in_ground/deepslate", id);
                }
                String rateTag = min.depositKind() == CompoundMineral.DepositKind.RAW_ORE
                        ? "c:ore_rates/singular"
                        : "c:ore_rates/dense";
                for (String id : minBlocks) {
                    addTag(blockTags, "minecraft:mineable/pickaxe", id);
                    addTag(blockTags, min.toolTierTag(), id);
                    addBothBlockAndItem(blockTags, itemTags, "c:ores", id);
                    addBothBlockAndItem(blockTags, itemTags, rateTag, id);
                    for (String alias : min.oreTagAliases()) {
                        addBothBlockAndItem(blockTags, itemTags, "c:ores/" + alias, id);
                    }
                    if (min.isRadioactive()) {
                        addTag(itemTags, "syscore:radioactive", id);
                    }
                }
                if (min.hasDedicatedRawOrCrystalItem()) {
                    String rawId = min.fullRawOrCrystalId();
                    addTag(itemTags, "c:raw_materials", rawId);
                    addTag(itemTags, "c:raw_materials/" + min.mineralId(), rawId);
                    if (min.depositKind() == CompoundMineral.DepositKind.CRYSTAL_ORE) {
                        addTag(itemTags, "c:gems", rawId);
                        addTag(itemTags, "c:gems/" + min.mineralId(), rawId);
                    }
                    if (min.isRadioactive()) {
                        addTag(itemTags, "syscore:radioactive", rawId);
                    }
                }
                if (min.hasDedicatedDustItem()) {
                    String dustId = min.fullDustId();
                    addTag(itemTags, "c:dusts", dustId);
                    addTag(itemTags, "c:dusts/" + min.mineralId(), dustId);
                    if (min.isRadioactive()) {
                        addTag(itemTags, "syscore:radioactive", dustId);
                    }
                }
            }

            // 4 Auxiliary Items & 3 Auxiliary Process Fluids
            addTag(itemTags, "c:gems", AuxiliaryItem.ROCK_SALT.fullItemId());
            addTag(itemTags, "c:gems/salt", AuxiliaryItem.ROCK_SALT.fullItemId());
            addTag(itemTags, "c:gems/rock_salt", AuxiliaryItem.ROCK_SALT.fullItemId());
            addTag(itemTags, "c:dusts/salt", AuxiliaryItem.ROCK_SALT.fullItemId());

            addTag(itemTags, "c:dusts", AuxiliaryItem.BORAX_DUST.fullItemId());
            addTag(itemTags, "c:dusts/borax", AuxiliaryItem.BORAX_DUST.fullItemId());

            addTag(itemTags, "c:dusts", AuxiliaryItem.KELP_ASH.fullItemId());
            addTag(itemTags, "c:dusts/kelp_ash", AuxiliaryItem.KELP_ASH.fullItemId());

            addTag(itemTags, "c:pellets", AuxiliaryItem.DEPLETED_URANIUM_PELLET.fullItemId());
            addTag(itemTags, "c:pellets/depleted_uranium", AuxiliaryItem.DEPLETED_URANIUM_PELLET.fullItemId());
            addTag(itemTags, "syscore:radioactive", AuxiliaryItem.DEPLETED_URANIUM_PELLET.fullItemId());

            for (AuxiliaryFluid af : AuxiliaryFluid.values()) {
                String sourceId = af.fullFluidId();
                String bucketId = af.fullBucketId();
                addTag(fluidTags, "c:fluids", sourceId);
                addTag(fluidTags, "c:fluids/" + af.id(), sourceId);
                addTag(itemTags, "c:buckets", bucketId);
                addTag(itemTags, "c:buckets/" + af.id(), bucketId);
                if (af.corrosive()) {
                    addTag(fluidTags, "syscore:corrosive", sourceId);
                    addTag(itemTags, "syscore:corrosive", bucketId);
                }
            }

            // All 51 ChemicalElements: Block, Item, Fluid, UK aluminium aliases, and Hazard tags
            for (ChemicalElement el : ChemicalElement.values()) {
                String eid = el.id();
                boolean isAluminum = "aluminum".equals(eid);

                for (ElementForm form : el.allForms()) {
                    if (form.kind() == ElementForm.FormKind.BLOCK) {
                        String fullId = ElementRegistry.resolveItemId(el, form);
                        if (!el.isVanillaOverride(form)) {
                            addTag(blockTags, "minecraft:mineable/pickaxe", fullId);
                            String tierTag = (el == ChemicalElement.PLATINUM || el == ChemicalElement.OSMIUM
                                    || el.smeltingTier() == SmeltingTier.ARC_FURNACE)
                                    ? "minecraft:needs_diamond_tool"
                                    : (el.category() == ElementCategory.NONMETAL
                                    ? "minecraft:needs_stone_tool"
                                    : "minecraft:needs_iron_tool");
                            addTag(blockTags, tierTag, fullId);
                        }
                        String matSub = form.formatTagMaterialName(eid);
                        addBothBlockAndItem(blockTags, itemTags, "c:storage_blocks", fullId);
                        addBothBlockAndItem(blockTags, itemTags, "c:storage_blocks/" + matSub, fullId);
                        if (isAluminum) {
                            String ukSub = form == ElementForm.RAW_BLOCK ? "raw_aluminium" : "aluminium";
                            addBothBlockAndItem(blockTags, itemTags, "c:storage_blocks/" + ukSub, fullId);
                        }
                        attachItemHazardTags(itemTags, el, fullId);

                    } else if (form.kind() == ElementForm.FormKind.ITEM) {
                        String fullId = ElementRegistry.resolveItemId(el, form);
                        String group = form.tagGroup();
                        String matSub = form.formatTagMaterialName(eid);
                        addTag(itemTags, "c:" + group, fullId);
                        addTag(itemTags, "c:" + group + "/" + matSub, fullId);
                        if ("carbon".equals(eid) && !matSub.equals("carbon")) {
                            addTag(itemTags, "c:" + group + "/carbon", fullId);
                        }
                        if (isAluminum) {
                            addTag(itemTags, "c:" + group + "/aluminium", fullId);
                        }
                        attachItemHazardTags(itemTags, el, fullId);

                    } else if (form.kind() == ElementForm.FormKind.FLUID) {
                        String fluidName = form.formatRegistryId(eid);
                        String sourceId = "syscore:" + fluidName;
                        String bucketId = "syscore:" + fluidName + "_bucket";
                        addTag(fluidTags, "c:fluids/" + fluidName, sourceId);
                        addTag(fluidTags, "c:" + form.tagGroup(), sourceId);
                        addTag(fluidTags, "c:" + form.tagGroup() + "/" + eid, sourceId);
                        addTag(itemTags, "c:buckets", bucketId);
                        addTag(itemTags, "c:buckets/" + fluidName, bucketId);
                        if (isAluminum) {
                            addTag(fluidTags, "c:fluids/molten_aluminium", sourceId);
                            addTag(fluidTags, "c:" + form.tagGroup() + "/aluminium", sourceId);
                            addTag(itemTags, "c:buckets/molten_aluminium", bucketId);
                        }
                        if (form == ElementForm.CRYO_LIQUID) {
                            addTag(fluidTags, "syscore:cryogenic", sourceId);
                            addTag(itemTags, "syscore:cryogenic", bucketId);
                        }
                        attachFluidHazardTags(fluidTags, el, sourceId);
                        attachItemHazardTags(itemTags, el, bucketId);

                    } else if (form.kind() == ElementForm.FormKind.GAS) {
                        String gasName = form.formatRegistryId(eid);
                        String sourceId = "syscore:" + gasName;
                        addTag(fluidTags, "c:fluids/" + gasName, sourceId);
                        addTag(fluidTags, "c:gases", sourceId);
                        addTag(fluidTags, "c:gases/" + eid, sourceId);
                        attachFluidHazardTags(fluidTags, el, sourceId);
                    }
                }
            }

            // Rubber Tree Block & Item Tags
            for (String rLog : List.of("syscore:rubber_log", "syscore:rubber_resin_log", "syscore:stripped_rubber_log", "syscore:rubber_wood")) {
                addBothBlockAndItem(blockTags, itemTags, "syscore:rubber_logs", rLog);
                addTag(blockTags, "minecraft:mineable/axe", rLog);
            }
            addBothBlockAndItem(blockTags, itemTags, "minecraft:logs", "#syscore:rubber_logs");
            addBothBlockAndItem(blockTags, itemTags, "minecraft:logs_that_burn", "#syscore:rubber_logs");
            addBothBlockAndItem(blockTags, itemTags, "minecraft:planks", "syscore:rubber_planks");
            addTag(blockTags, "minecraft:mineable/axe", "syscore:rubber_planks");
            addBothBlockAndItem(blockTags, itemTags, "minecraft:leaves", "syscore:rubber_leaves");
            addTag(blockTags, "minecraft:mineable/hoe", "syscore:rubber_leaves");
            addBothBlockAndItem(blockTags, itemTags, "minecraft:saplings", "syscore:rubber_sapling");

            // Tier-0 Hand Tools & Wrench Tags
            addTag(itemTags, "c:tools", "syscore:wrench");
            addTag(itemTags, "c:tools/wrenches", "syscore:wrench");
            addTag(itemTags, "c:tools", "syscore:treetap");
            for (T0HandTool t0 : T0HandTool.values()) {
                addTag(itemTags, "c:tools", t0.fullItemId());
                addTag(itemTags, t0.toolTag(), t0.fullItemId());
            }

            // Polymer Items & Polymer Fluids
            for (PolymerItem pi : PolymerItem.values()) {
                for (String t : pi.itemTags()) {
                    addTag(itemTags, t, pi.fullItemId());
                }
            }
            for (PolymerFluid pf : PolymerFluid.values()) {
                addTag(fluidTags, "c:fluids", pf.fullFluidId());
                addTag(fluidTags, "c:fluids/" + pf.id(), pf.fullFluidId());
                addTag(itemTags, "c:buckets", pf.fullBucketId());
                addTag(itemTags, "c:buckets/" + pf.id(), pf.fullBucketId());
            }

            // 84 Mechanical, Electronic, Circuit & 4-Group Progression Parts
            for (MechanicalPartRegistry.PartSpec spec : MechanicalPartRegistry.getAllPartSpecs().values()) {
                for (String t : spec.itemTags()) {
                    addTag(itemTags, t, spec.fullItemId());
                }
            }

            // 7 Industrial Alloys (Blocks, Items, Molten Fluids & Buckets)
            for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
                String aid = alloy.id();
                for (ElementForm form : alloy.forms()) {
                    if (form.kind() == ElementForm.FormKind.BLOCK) {
                        String fullId = alloy.resolveItemId(form);
                        addTag(blockTags, "minecraft:mineable/pickaxe", fullId);
                        addTag(blockTags, alloy == IndustrialAlloy.OSMIRIDIUM
                                ? "minecraft:needs_diamond_tool"
                                : "minecraft:needs_iron_tool", fullId);
                        addBothBlockAndItem(blockTags, itemTags, "c:storage_blocks", fullId);
                        addBothBlockAndItem(blockTags, itemTags, "c:storage_blocks/" + aid, fullId);
                    } else if (form.kind() == ElementForm.FormKind.ITEM) {
                        String fullId = alloy.resolveItemId(form);
                        String group = form.tagGroup();
                        addTag(itemTags, "c:" + group, fullId);
                        addTag(itemTags, "c:" + group + "/" + aid, fullId);
                    } else if (form.kind() == ElementForm.FormKind.FLUID) {
                        String fluidName = "molten_" + aid;
                        String sourceId = alloy.resolveFluidId();
                        String bucketId = alloy.resolveItemId(ElementForm.MOLTEN);
                        addTag(fluidTags, "c:fluids", sourceId);
                        addTag(fluidTags, "c:fluids/" + fluidName, sourceId);
                        addTag(fluidTags, "c:molten_metals", sourceId);
                        addTag(fluidTags, "c:molten_metals/" + aid, sourceId);
                        addTag(itemTags, "c:buckets", bucketId);
                        addTag(itemTags, "c:buckets/" + fluidName, bucketId);
                    }
                }
            }

            List<CompletableFuture<?>> futures = new ArrayList<>();
            // Elemental tools, paxes & industrial shears: vanilla kind, common c:tools & enchantable tags
            for (SysCoreToolTier tier : SysCoreToolTier.values()) {
                for (SysCoreToolKind kind : SysCoreToolKind.values()) {
                    String toolRef = "syscore:" + kind.formatRegistryId(tier.id());
                    if (kind.vanillaKindTag() != null) {
                        addTag(itemTags, kind.vanillaKindTag(), toolRef);
                    }
                    addTag(itemTags, "c:tools", toolRef);
                    addTag(itemTags, "minecraft:enchantable/durability", toolRef);
                    addTag(itemTags, "minecraft:enchantable/vanishing", toolRef);
                    boolean melee = kind == SysCoreToolKind.SWORD || kind == SysCoreToolKind.AXE || kind == SysCoreToolKind.PAXE;
                    boolean miningTool = kind == SysCoreToolKind.PICKAXE || kind == SysCoreToolKind.PAXE;
                    if (melee) {
                        addTag(itemTags, "c:tools/melee_weapon", toolRef);
                        addTag(itemTags, "minecraft:enchantable/weapon", toolRef);
                        addTag(itemTags, "minecraft:enchantable/sharp_weapon", toolRef);
                    }
                    if (kind == SysCoreToolKind.SWORD) {
                        addTag(itemTags, "minecraft:enchantable/sword", toolRef);
                        addTag(itemTags, "minecraft:enchantable/fire_aspect", toolRef);
                    } else {
                        addTag(itemTags, "minecraft:enchantable/mining", toolRef);
                        addTag(itemTags, "minecraft:enchantable/mining_loot", toolRef);
                    }
                    if (miningTool) {
                        addTag(itemTags, "c:tools/mining_tool", toolRef);
                        addTag(itemTags, "minecraft:cluster_max_harvestables", toolRef);
                    }
                }
            }
            for (SysCoreShears shears : SysCoreShears.values()) {
                String ref = "syscore:" + shears.id();
                addTag(itemTags, "c:tools", ref);
                addTag(itemTags, "c:tools/shear", ref);
                addTag(itemTags, "minecraft:enchantable/mining", ref);
                addTag(itemTags, "minecraft:enchantable/durability", ref);
                addTag(itemTags, "minecraft:enchantable/vanishing", ref);
            }

            // Tool-tier block tags: Osmium endgame scaling & combined Paxe mineable tag
            blockTags.computeIfAbsent("syscore:needs_osmium_tool", k -> new LinkedHashSet<>());
            blockTags.computeIfAbsent("syscore:incorrect_for_osmium_tool", k -> new LinkedHashSet<>());
            // Vanilla incorrect_for_* tags do not inherit from each other -> add to every lower tier explicitly
            for (String lower : List.of("wooden", "stone", "copper", "gold", "iron", "diamond", "netherite")) {
                addTag(blockTags, "minecraft:incorrect_for_" + lower + "_tool", "#syscore:needs_osmium_tool");
            }
            addTag(blockTags, "syscore:mineable/paxe", "#minecraft:mineable/pickaxe");
            addTag(blockTags, "syscore:mineable/paxe", "#minecraft:mineable/axe");

            // Vanilla c: common helper tags (ensures standalone & headless DAG / catalog tag resolution)
            addTag(itemTags, "c:cobblestones", "minecraft:cobblestone");
            addTag(itemTags, "c:cobblestones", "minecraft:cobbled_deepslate");
            addTag(itemTags, "c:gems", "minecraft:lapis_lazuli");
            addTag(itemTags, "c:gems/lapis", "minecraft:lapis_lazuli");
            addTag(itemTags, "c:gems", "minecraft:quartz");
            addTag(itemTags, "c:gems/quartz", "minecraft:quartz");
            addTag(itemTags, "c:glass_blocks", "minecraft:glass");
            addTag(itemTags, "c:glass_panes", "minecraft:glass_pane");
            addTag(itemTags, "c:rods", "minecraft:stick");
            addTag(itemTags, "c:rods/wooden", "minecraft:stick");
            addTag(itemTags, "c:tools/shear", "minecraft:shears");
            addTag(fluidTags, "c:fluids", "minecraft:water");
            addTag(fluidTags, "c:fluids/water", "minecraft:water");

            // Curios soft-integration tag (passive when Curios is not installed)
            addTag(itemTags, "curios:head", "syscore:ar_goggles");

            saveTagGroup(cache, blockTags, "block", futures);
            saveTagGroup(cache, itemTags, "item", futures);
            saveTagGroup(cache, fluidTags, "fluid", futures);
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private static void attachItemHazardTags(Map<String, Set<String>> itemTags, ChemicalElement el, String itemId) {
            HazardFlag h = el.hazardFlag();
            if (h.isRadioactive()) addTag(itemTags, "syscore:radioactive", itemId);
            if (h == HazardFlag.WATER_REACTIVE) addTag(itemTags, "syscore:water_reactive", itemId);
            if (h == HazardFlag.CRYOGENIC) addTag(itemTags, "syscore:cryogenic", itemId);
            if (h == HazardFlag.MAGNETIC) addTag(itemTags, "syscore:magnetic", itemId);
        }

        private static void attachFluidHazardTags(Map<String, Set<String>> fluidTags, ChemicalElement el, String fluidId) {
            HazardFlag h = el.hazardFlag();
            if (h.isRadioactive()) addTag(fluidTags, "syscore:radioactive", fluidId);
            if (h == HazardFlag.WATER_REACTIVE) addTag(fluidTags, "syscore:water_reactive", fluidId);
            if (h == HazardFlag.CRYOGENIC) addTag(fluidTags, "syscore:cryogenic", fluidId);
        }

        private static void addBothBlockAndItem(
                Map<String, Set<String>> blockTags, Map<String, Set<String>> itemTags, String tagKey, String id
        ) {
            addTag(blockTags, tagKey, id);
            addTag(itemTags, tagKey, id);
        }

        private static void addTag(Map<String, Set<String>> map, String tagKey, String value) {
            map.computeIfAbsent(tagKey, k -> new LinkedHashSet<>()).add(value);
        }

        private void saveTagGroup(
                CachedOutput cache, Map<String, Set<String>> map, String registryFolder, List<CompletableFuture<?>> out
        ) {
            for (Map.Entry<String, Set<String>> e : map.entrySet()) {
                String[] parts = e.getKey().split(":", 2);
                JsonObject obj = new JsonObject();
                obj.addProperty("replace", false);
                JsonArray values = new JsonArray();
                e.getValue().forEach(values::add);
                obj.add("values", values);
                Path p = root.resolve("data/" + parts[0] + "/tags/" + registryFolder + "/" + parts[1] + ".json");
                out.add(DataProvider.saveStable(cache, obj, p));
            }
        }

        @Override
        public String getName() {
            return "SysCore Common & Hazard Tags";
        }
    }

    // =========================================================================
    // 5. Automated Element & Machine Processing Chain Recipe Provider
    // =========================================================================
    private static final class ElementRecipeProvider implements DataProvider {
        private final Path root;

        ElementRecipeProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> futures = new ArrayList<>();

            // 0. Hardcore / GregTech Progression Overhaul + Diabolical Tier-1 Addendum
            ProgressionRecipeEmitter.emitAll(cache, futures, new ProgressionRecipeEmitter.RecipeSink() {
                @Override
                public CompletableFuture<?> shaped(CachedOutput c, String name, List<String> pattern, Map<String, String> keys, String resultId, int count) {
                    return saveShaped(c, name, pattern, keys, resultId, count);
                }

                @Override
                public CompletableFuture<?> shapedConditional(
                        CachedOutput c, String name, List<String> pattern, Map<String, String> keys,
                        String resultId, int count, String conditionType
                ) {
                    return saveShapedConditional(c, name, pattern, keys, resultId, count, conditionType);
                }

                @Override
                public CompletableFuture<?> shapeless(CachedOutput c, String name, List<String> ingredients, String resultId, int count) {
                    return saveShapeless(c, name, ingredients, resultId, count);
                }

                @Override
                public CompletableFuture<?> cooking(CachedOutput c, String name, String type, String ingredient, String resultId, float xp, int ticks) {
                    return saveCooking(c, name, type, ingredient, resultId, xp, ticks);
                }

                @Override
                public CompletableFuture<?> machine(
                        CachedOutput c, String relPath, String machine,
                        List<JsonObject> itemIn, List<JsonObject> fluidIn,
                        List<JsonObject> itemOut, List<JsonObject> fluidOut,
                        int energyFe, int ticks
                ) {
                    return saveMachineRecipe(c, relPath, machine, itemIn, fluidIn, itemOut, fluidOut, energyFe, ticks);
                }

                @Override
                public JsonObject entry(String idOrTag, int amount) {
                    return ElementRecipeProvider.entry(idOrTag, amount);
                }
            });

            // 1. Native Elemental Ore Smelting & Blasting via #c:ores/<oreId> (Strictly FURNACE-tier only — BLAST_ONLY & ARC_FURNACE shortcuts closed!)
            for (OreMaterial ore : OreMaterial.values()) {
                String outId = ElementRegistry.resolveItemId(ore.element(), ore.smeltedForm());
                SmeltingTier tier = ore.element().smeltingTier();
                boolean allowFurnace = tier == SmeltingTier.FURNACE || !ore.isMetallic();
                boolean allowBlast = allowFurnace;
                String primaryOreBlock = ore.hasStoneOre() ? ore.stoneBlockId() : ore.deepslateBlockId();
                String oreTag = "#c:ores/" + ore.oreId();

                if (allowFurnace) {
                    futures.add(saveCooking(cache, "smelt_" + primaryOreBlock, "minecraft:smelting",
                            oreTag, outId, ore.smeltXp(), 200));
                }
                if (allowBlast) {
                    futures.add(saveCooking(cache, "blast_" + primaryOreBlock, "minecraft:blasting",
                            oreTag, outId, ore.smeltXp(), 100));
                }
                // Machine Rule 1a: Pulverizer 1x #c:ores/<oreId> -> 2x DUST (2000 FE, 100t)
                if (ore.element().has(ElementForm.DUST)) {
                    String dustId = ElementRegistry.resolveItemId(ore.element(), ElementForm.DUST);
                    futures.add(saveMachineRecipe(cache, "pulverizer/" + primaryOreBlock + "_to_dust", "pulverizer",
                            List.of(entry(oreTag, 1)), List.of(),
                            List.of(entry(dustId, 2)), List.of(), 2000, 100));
                }
            }

            // 2. Iterative 51-Element Compression, Vanilla Smelting/Blasting & All 19 Machine Rules (#c: tag inputs -> syscore:* outputs)
            for (ChemicalElement el : ChemicalElement.values()) {
                String eid = el.id();

                // Compression 3x3 <-> 1x9 (skip when both sides are Vanilla overrides)
                addCompressionPair(cache, futures, el, ElementForm.NUGGET, ElementForm.INGOT, eid + "_ingot_from_nuggets", eid + "_nuggets_from_ingot");
                addCompressionPair(cache, futures, el, ElementForm.INGOT, ElementForm.STORAGE_BLOCK, eid + "_block_from_ingots", eid + "_ingots_from_block");
                addCompressionPair(cache, futures, el, ElementForm.RAW, ElementForm.RAW_BLOCK, "raw_" + eid + "_block_from_raw", "raw_" + eid + "_from_block");
                if (el.has(ElementForm.CRYSTAL) && el.has(ElementForm.STORAGE_BLOCK)) {
                    String cName = ElementForm.CRYSTAL.formatRegistryId(eid);
                    addCompressionPair(cache, futures, el, ElementForm.CRYSTAL, ElementForm.STORAGE_BLOCK,
                            cName + "_block_from_" + cName, cName + "_from_block");
                }

                // Vanilla Smelting / Blasting for #c:raw_materials & #c:dusts -> INGOT (Strictly FURNACE tier only!)
                if (el.has(ElementForm.INGOT)) {
                    String ingotId = ElementRegistry.resolveItemId(el, ElementForm.INGOT);
                    SmeltingTier tier = el.smeltingTier();
                    float xp = OreMaterial.byElement(el).map(OreMaterial::smeltXp).orElse(0.7f);
                    boolean allowFurnace = tier == SmeltingTier.FURNACE;
                    boolean allowBlast = allowFurnace;

                    if (el.has(ElementForm.RAW) && !(el.isVanillaOverride(ElementForm.RAW) && el.isVanillaOverride(ElementForm.INGOT))) {
                        String rawTag = itemTag(el, ElementForm.RAW);
                        if (allowFurnace) {
                            futures.add(saveCooking(cache, "smelt_raw_" + eid, "minecraft:smelting", rawTag, ingotId, xp, 200));
                        }
                        if (allowBlast) {
                            futures.add(saveCooking(cache, "blast_raw_" + eid, "minecraft:blasting", rawTag, ingotId, xp, 100));
                        }
                    }
                    if (el.has(ElementForm.DUST)) {
                        String dustTag = itemTag(el, ElementForm.DUST);
                        if (allowFurnace) {
                            futures.add(saveCooking(cache, "smelt_" + eid + "_dust", "minecraft:smelting", dustTag, ingotId, xp, 200));
                        }
                        if (allowBlast) {
                            futures.add(saveCooking(cache, "blast_" + eid + "_dust", "minecraft:blasting", dustTag, ingotId, xp, 100));
                        }
                    }
                }

                // --- Data-Driven Machine Processing Matrix (19 Rules) ---
                // Rule 1b: Pulverizer (DUST + RAW): 3x #c:raw_materials/<eid> -> 4x DUST (2000 FE, 100t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.RAW)) {
                    futures.add(saveMachineRecipe(cache, "pulverizer/raw_" + eid + "_to_dust", "pulverizer",
                            List.of(entry(itemTag(el, ElementForm.RAW), 3)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.DUST), 4)), List.of(), 2000, 100));
                }

                // Rule 2: Pulverizer (DUST + INGOT/PLATE/CRYSTAL/PELLET)
                if (el.has(ElementForm.DUST)) {
                    String dustId = ElementRegistry.resolveItemId(el, ElementForm.DUST);
                    for (ElementForm srcForm : List.of(ElementForm.INGOT, ElementForm.PLATE, ElementForm.CRYSTAL)) {
                        if (el.has(srcForm)) {
                            futures.add(saveMachineRecipe(cache,
                                    "pulverizer/" + eid + "_" + srcForm.name().toLowerCase() + "_to_dust", "pulverizer",
                                    List.of(entry(itemTag(el, srcForm), 1)), List.of(),
                                    List.of(entry(dustId, 1)), List.of(), 1200, 60));
                        }
                    }
                    if (el.has(ElementForm.PELLET)) {
                        futures.add(saveMachineRecipe(cache,
                                "pulverizer/" + eid + "_pellet_to_dust", "pulverizer",
                                List.of(entry(itemTag(el, ElementForm.PELLET), 2)), List.of(),
                                List.of(entry(dustId, 1)), List.of(), 1200, 60));
                    }
                }

                // Rule 3: Induction Smelter / Arc (MOLTEN + INGOT/DUST): 1x -> 144 mB MOLTEN (energy scales with meltingPointK)
                if (el.has(ElementForm.MOLTEN)) {
                    String moltenId = ElementRegistry.resolveFluidId(el, ElementForm.MOLTEN);
                    String moltenTag = fluidOrGasTag(el, ElementForm.MOLTEN);
                    int meltFe = Math.max(1200, el.phaseTransitionK() * 2);
                    String smelterMachine = el.smeltingTier() == SmeltingTier.ARC_FURNACE ? "arc_furnace" : "induction_smelter";
                    for (ElementForm srcForm : List.of(ElementForm.INGOT, ElementForm.DUST)) {
                        if (el.has(srcForm)) {
                            futures.add(saveMachineRecipe(cache,
                                    smelterMachine + "/melt_" + eid + "_" + srcForm.name().toLowerCase(), smelterMachine,
                                    List.of(entry(itemTag(el, srcForm), 1)), List.of(),
                                    List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB)), meltFe, 80));
                        }
                    }

                    // Rule 4: Fluid Caster (#c:fluids/molten_* -> INGOT/PLATE 144 mB, ROD 72 mB, GEAR 576 mB; 800 FE, 40t)
                    if (el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_ingot", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.PLATE)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_plate", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.ROD)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_rod", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB / 2)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.GEAR)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_gear", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB * 4)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.GEAR), 1)), List.of(), 800, 40));
                    }
                    // Alkali / water-reactive elements without DUST (e.g. Lithium): cast PELLET (72 mB) & ELECTRODE (288 mB) under inert bath
                    if (!el.has(ElementForm.DUST) && el.has(ElementForm.PELLET)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_pellet", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB / 2)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PELLET), 1)), List.of(), 800, 40));
                    }
                    if (!el.has(ElementForm.DUST) && el.has(ElementForm.ELECTRODE)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_electrode", "fluid_caster",
                                List.of(), List.of(entry(moltenTag, FluidUnits.INGOT_MB * 2)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ELECTRODE), 1)), List.of(), 1200, 60));
                    }
                }

                // Direct Arc Furnace smelting for ARC_FURNACE metals (1x DUST + carbon_electrode -> 1x INGOT) when no PELLET form exists
                if (el.smeltingTier() == SmeltingTier.ARC_FURNACE
                        && el.has(ElementForm.DUST) && el.has(ElementForm.INGOT) && !el.has(ElementForm.PELLET)) {
                    futures.add(saveMachineRecipe(cache, "arc_furnace/smelt_" + eid + "_dust", "arc_furnace",
                            List.of(entry(itemTag(el, ElementForm.DUST), 1),
                                    entry("#c:electrodes/carbon", 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                            Math.max(4000, el.phaseTransitionK() * 2), 140));
                }

                // Rule 5: Rolling Mill (INGOT + PLATE): 1x #c:ingots/<eid> -> 1x PLATE (1600 FE, 80t)
                if (el.has(ElementForm.INGOT) && el.has(ElementForm.PLATE)) {
                    futures.add(saveMachineRecipe(cache, "rolling_mill/" + eid + "_plate", "rolling_mill",
                            List.of(entry(itemTag(el, ElementForm.INGOT), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(), 1600, 80));
                }

                // Rule 6: Rolling Mill (PLATE + FOIL): 1x #c:plates/<eid> -> 4x FOIL (1200 FE, 60t)
                if (el.has(ElementForm.PLATE) && el.has(ElementForm.FOIL)) {
                    futures.add(saveMachineRecipe(cache, "rolling_mill/" + eid + "_foil", "rolling_mill",
                            List.of(entry(itemTag(el, ElementForm.PLATE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.FOIL), 4)), List.of(), 1200, 60));
                }

                // Rule 7: Metal Former (INGOT + ROD): 1x #c:ingots/<eid> -> 2x ROD (1400 FE, 70t)
                if (el.has(ElementForm.INGOT) && el.has(ElementForm.ROD)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_rod", "metal_former",
                            List.of(entry(itemTag(el, ElementForm.INGOT), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 2)), List.of(), 1400, 70));
                } else if (!el.has(ElementForm.INGOT) && el.has(ElementForm.PLATE) && el.has(ElementForm.ROD)) {
                    // Nonmetal Carbon rod from Carbon plate
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_rod", "metal_former",
                            List.of(entry(itemTag(el, ElementForm.PLATE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 2)), List.of(), 1400, 70));
                }

                // Rule 8: Metal Former (#c:rods/<eid> -> 4x BOLT / 1x SPRING; 1000 FE, 50t)
                if (el.has(ElementForm.ROD) && el.has(ElementForm.BOLT)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_bolt", "metal_former",
                            List.of(entry(itemTag(el, ElementForm.ROD), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.BOLT), 4)), List.of(), 1000, 50));
                }
                if (el.has(ElementForm.ROD) && el.has(ElementForm.SPRING)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_spring", "metal_former",
                            List.of(entry(itemTag(el, ElementForm.ROD), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.SPRING), 1)), List.of(), 1000, 50));
                }

                // Rule 9: Assembler (4x #c:plates/<eid> + 1x #c:rods/<eid> -> 1x GEAR; 2400 FE, 100t)
                if (el.has(ElementForm.PLATE) && el.has(ElementForm.ROD) && el.has(ElementForm.GEAR)) {
                    futures.add(saveMachineRecipe(cache, "assembler/" + eid + "_gear", "assembler",
                            List.of(
                                    entry(itemTag(el, ElementForm.PLATE), 4),
                                    entry(itemTag(el, ElementForm.ROD), 1)
                            ), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.GEAR), 1)), List.of(), 2400, 100));
                }

                // Rule 10, 11, 12: Wiremill, Coiler, Weaving Press
                var wfOpt = el.wireForm();
                if (wfOpt.isPresent()) {
                    ElementForm wf = wfOpt.get();
                    String wireId = ElementRegistry.resolveItemId(el, wf);
                    String wireTag = itemTag(el, wf);
                    if (el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "wiremill/" + eid + "_wire", "wiremill",
                                List.of(entry(itemTag(el, ElementForm.INGOT), 1)), List.of(),
                                List.of(entry(wireId, 2)), List.of(), 1600, 80));
                    }
                    if (el.has(ElementForm.COIL)) {
                        futures.add(saveMachineRecipe(cache, "coiler/" + eid + "_coil", "coiler",
                                List.of(entry(wireTag, 8), entry("#c:rods/iron", 1)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.COIL), 1)), List.of(), 2000, 100));
                    }
                    if (el.has(ElementForm.MESH)) {
                        futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_mesh", "weaving_press",
                                List.of(entry(wireTag, 4)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.MESH), 1)), List.of(), 2000, 80));
                    }
                    if (el.has(ElementForm.CATALYST)) {
                        futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_catalyst_mesh", "weaving_press",
                                List.of(entry(wireTag, 4)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.CATALYST), 1)), List.of(), 2000, 80));
                    }
                } else if (el.has(ElementForm.MESH) && el.has(ElementForm.ROD)) {
                    // Iron mesh from 4x #c:rods/iron when element uses rods instead of power wire
                    futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_mesh", "weaving_press",
                            List.of(entry(itemTag(el, ElementForm.ROD), 4)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.MESH), 1)), List.of(), 2000, 80));
                }

                // Rule 13: Compactor / Sinter (1x DUST -> 2x PELLET; 1800 FE, 90t) + Refractory Sintering (2x PELLET -> 1x INGOT)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.PELLET)) {
                    String pelletId = ElementRegistry.resolveItemId(el, ElementForm.PELLET);
                    futures.add(saveMachineRecipe(cache, "compactor/" + eid + "_pellet", "compactor",
                            List.of(entry(itemTag(el, ElementForm.DUST), 1)), List.of(),
                            List.of(entry(pelletId, 2)), List.of(), 1800, 90));
                    if (el.smeltingTier() == SmeltingTier.ARC_FURNACE && el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "arc_furnace/sinter_" + eid + "_ingot", "arc_furnace",
                                List.of(entry(itemTag(el, ElementForm.PELLET), 2), entry("#c:electrodes/carbon", 1)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                                Math.max(4000, el.phaseTransitionK() * 2), 160));
                    }
                }

                // Rule 14: Compactor / Sinter (4x DUST -> 1x ELECTRODE; 3200 FE, 120t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.ELECTRODE)) {
                    futures.add(saveMachineRecipe(cache, "compactor/" + eid + "_electrode", "compactor",
                            List.of(entry(itemTag(el, ElementForm.DUST), 4)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ELECTRODE), 1)), List.of(), 3200, 120));
                }

                // Rule 15: Extruder (2x DUST -> 4x FIBER; 2400 FE, 100t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.FIBER)) {
                    futures.add(saveMachineRecipe(cache, "extruder/" + eid + "_fiber", "extruder",
                            List.of(entry(itemTag(el, ElementForm.DUST), 2)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.FIBER), 4)), List.of(), 2400, 100));
                }

                // Rule 16: Crystal Grower (576 mB MOLTEN -> 1x BOULE; 16000 FE, 400t)
                if (el.has(ElementForm.MOLTEN) && el.has(ElementForm.BOULE)) {
                    futures.add(saveMachineRecipe(cache, "crystal_grower/" + eid + "_boule", "crystal_grower",
                            List.of(), List.of(entry(fluidOrGasTag(el, ElementForm.MOLTEN), FluidUnits.INGOT_MB * 4)),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.BOULE), 1)), List.of(), 16000, 400));
                }

                // Rule 17: Precision Saw (1x BOULE -> 8x WAFER; 4000 FE, 160t)
                if (el.has(ElementForm.BOULE) && el.has(ElementForm.WAFER)) {
                    futures.add(saveMachineRecipe(cache, "precision_saw/" + eid + "_wafer", "precision_saw",
                            List.of(entry(itemTag(el, ElementForm.BOULE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.WAFER), 8)), List.of(), 4000, 160));
                }

                // Rule 18: Fluid Bottler (250 mB LIQUID_RT/MOLTEN + 1x empty_ampoule -> 1x AMPOULE; 600 FE, 30t)
                if (el.has(ElementForm.AMPOULE)) {
                    ElementForm srcFluidForm = el.has(ElementForm.LIQUID_RT) ? ElementForm.LIQUID_RT
                            : (el.has(ElementForm.MOLTEN) ? ElementForm.MOLTEN : null);
                    if (srcFluidForm != null) {
                        futures.add(saveMachineRecipe(cache, "fluid_bottler/" + eid + "_ampoule", "fluid_bottler",
                                List.of(entry("syscore:empty_ampoule", 1)),
                                List.of(entry(fluidOrGasTag(el, srcFluidForm), FluidUnits.AMPOULE_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.AMPOULE), 1)), List.of(), 600, 30));
                    }
                }

                // Rule 19: Cryo Condenser (1000 mB GAS <-> 100 mB CRYO_LIQUID; 4800 FE, 100t)
                if (el.has(ElementForm.GAS) && el.has(ElementForm.CRYO_LIQUID)) {
                    String gasFluid = ElementRegistry.resolveFluidId(el, ElementForm.GAS);
                    String cryoFluid = ElementRegistry.resolveFluidId(el, ElementForm.CRYO_LIQUID);
                    String gasTag = fluidOrGasTag(el, ElementForm.GAS);
                    String cryoTag = fluidOrGasTag(el, ElementForm.CRYO_LIQUID);
                    int cryoMb = FluidUnits.BUCKET_MB / FluidUnits.GAS_TO_CRYO_RATIO; // 100 mB
                    futures.add(saveMachineRecipe(cache, "cryo_condenser/condense_" + eid, "cryo_condenser",
                            List.of(), List.of(entry(gasTag, FluidUnits.BUCKET_MB)),
                            List.of(), List.of(entry(cryoFluid, cryoMb)), 4800, 100));
                    futures.add(saveMachineRecipe(cache, "cryo_condenser/evaporate_" + eid, "cryo_condenser",
                            List.of(), List.of(entry(cryoTag, cryoMb)),
                            List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)), 1200, 40));
                } else if (el.has(ElementForm.GAS) && !el.has(ElementForm.CRYO_LIQUID)) {
                    // Thermal vaporization for non-cryo elements with a vapor GAS form (Zn, Na, S, I, Hg, Br)
                    String gasFluid = ElementRegistry.resolveFluidId(el, ElementForm.GAS);
                    if (el.has(ElementForm.LIQUID_RT)) {
                        futures.add(saveMachineRecipe(cache, "thermal_extractor/vaporize_" + eid, "thermal_extractor",
                                List.of(), List.of(entry(fluidOrGasTag(el, ElementForm.LIQUID_RT), FluidUnits.AMPOULE_MB)),
                                List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)), 2000, 80));
                    } else if (el.has(ElementForm.MOLTEN)) {
                        futures.add(saveMachineRecipe(cache, "thermal_extractor/vaporize_" + eid, "thermal_extractor",
                                List.of(), List.of(entry(fluidOrGasTag(el, ElementForm.MOLTEN), FluidUnits.INGOT_MB)),
                                List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)), 2400, 100));
                    } else if (el.has(ElementForm.CRYSTAL)) {
                        futures.add(saveMachineRecipe(cache, "thermal_extractor/sublimate_" + eid, "thermal_extractor",
                                List.of(entry(itemTag(el, ElementForm.CRYSTAL), 1)), List.of(),
                                List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)), 1800, 80));
                    }
                }
            }

            // =====================================================================
            // 3. Element Sourcing & Refining System (All 4 Deterministic Pillars, #c: tag inputs)
            // =====================================================================

            // Auxiliary Central Acid Synthesis: 1x #c:dusts/sulfur + 500 mB #c:gases/oxygen + 1000 mB #c:fluids/water -> 1000 mB sulfuric_acid
            futures.add(saveMachineRecipe(cache, "chemical_reactor/sulfuric_acid_synthesis", "chemical_reactor",
                    List.of(entry("#c:dusts/sulfur", 1)),
                    List.of(entry("#c:gases/oxygen", 500), entry("#c:fluids/water", 1000)),
                    List.of(), List.of(entry("syscore:sulfuric_acid", 1000)), 2400, 100));

            // Carbon Plate compaction from Graphite Dust
            futures.add(saveMachineRecipe(cache, "compactor/carbon_plate_from_graphite_dust", "compactor",
                    List.of(entry("#c:dusts/graphite", 2)), List.of(),
                    List.of(entry("syscore:carbon_plate", 1)), List.of(), 1800, 80));

            // --- Pillar 2: Brine, Evaporation & Electrolysis Chain (H, O, Na, K, Cl, Li, Mg, Br, B, F) ---
            futures.add(saveMachineRecipe(cache, "evaporator/water_to_brine", "evaporator",
                    List.of(), List.of(entry("#c:fluids/water", 2000)),
                    List.of(), List.of(entry("syscore:brine", 500)), 1600, 160));
            futures.add(saveMachineRecipe(cache, "chemical_mixer/rock_salt_to_brine", "chemical_mixer",
                    List.of(entry("#c:gems/rock_salt", 2)), List.of(entry("#c:fluids/water", 1000)),
                    List.of(), List.of(entry("syscore:brine", 1000)), 800, 40));
            futures.add(saveMachineRecipe(cache, "evaporator/brine_to_concentrated_brine", "evaporator",
                    List.of(), List.of(entry("#c:fluids/brine", 2000)),
                    List.of(entry("syscore:rock_salt", 2)), List.of(entry("syscore:concentrated_brine", 500)), 2400, 200));
            futures.add(saveMachineRecipe(cache, "electrolyzer/water_electrolysis", "electrolyzer",
                    List.of(), List.of(entry("#c:fluids/water", 1000)),
                    List.of(), List.of(entry("syscore:hydrogen_gas", 1000), entry("syscore:oxygen_gas", 500)), 3200, 80));
            futures.add(saveMachineRecipe(cache, "electrolyzer/rock_salt_electrolysis", "electrolyzer",
                    List.of(entry("#c:gems/rock_salt", 4)), List.of(),
                    List.of(), List.of(
                            entry("syscore:molten_sodium", 500),
                            entry("syscore:molten_potassium", 250),
                            entry("syscore:chlorine_gas", 750)
                    ), 4800, 120));
            futures.add(saveMachineRecipe(cache, "electrolyzer/concentrated_brine_electrolysis", "electrolyzer",
                    List.of(), List.of(entry("#c:fluids/concentrated_brine", 1000)),
                    List.of(entry("syscore:magnesium_dust", 2)), List.of(
                            entry("syscore:molten_lithium", 250),
                            entry("syscore:liquid_bromine", 250),
                            entry("syscore:chlorine_gas", 250)
                    ), 6400, 160));
            futures.add(saveMachineRecipe(cache, "arc_furnace/boron_from_borax", "arc_furnace",
                    List.of(entry("#c:dusts/borax", 2), entry("#c:dusts/magnesium", 2)), List.of(),
                    List.of(entry("syscore:boron_dust", 2)), List.of(), 6000, 140));
            futures.add(saveMachineRecipe(cache, "chemical_reactor/fluorine_from_fluorite", "chemical_reactor",
                    List.of(entry("#c:gems/fluorite", 2)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(), List.of(entry("syscore:fluorine_gas", 500)), 4000, 100));

            // --- Pillar 3: Vanilla Extractions & 2-Tier Air Separation (Si, P, I, Al, Zr, N, O, Ar, He, Ne, Kr, Xe) ---
            futures.add(saveMachineRecipe(cache, "arc_furnace/quartz_carbothermic_silicon", "arc_furnace",
                    List.of(entry("#c:gems/quartz", 2), entry("#c:dusts/graphite", 1)), List.of(),
                    List.of(entry("syscore:silicon_dust", 2)), List.of(), 4800, 120));
            futures.add(saveMachineRecipe(cache, "electrolyzer/clay_early_aluminum", "electrolyzer",
                    List.of(entry("minecraft:clay_ball", 4)), List.of(),
                    List.of(entry("syscore:aluminum_dust", 1), entry("syscore:silicon_dust", 1)),
                    List.of(entry("syscore:oxygen_gas", 250)), 4000, 120));
            futures.add(saveMachineRecipe(cache, "arc_furnace/bone_meal_phosphorus", "arc_furnace",
                    List.of(entry("minecraft:bone_meal", 4), entry("#c:dusts/graphite", 1)), List.of(),
                    List.of(entry("syscore:phosphorus_dust", 2)), List.of(), 3600, 100));
            futures.add(saveMachineRecipe(cache, "pulverizer/dried_kelp_to_kelp_ash", "pulverizer",
                    List.of(entry("minecraft:dried_kelp", 4)), List.of(),
                    List.of(entry("syscore:kelp_ash", 1)), List.of(), 800, 40));
            futures.add(saveMachineRecipe(cache, "chemical_reactor/iodine_from_kelp_ash", "chemical_reactor",
                    List.of(entry("#c:dusts/kelp_ash", 4)), List.of(entry("#c:gases/chlorine", 250)),
                    List.of(entry("syscore:iodine", 2)), List.of(entry("syscore:molten_potassium", 125)), 2400, 80));
            futures.add(saveMachineRecipe(cache, "centrifuge/heavy_mineral_sand", "centrifuge",
                    List.of(entry("minecraft:sand", 8)), List.of(),
                    List.of(entry("syscore:zirconium_dust", 1), entry("syscore:silicon_dust", 2)), List.of(), 3200, 120));
            futures.add(saveMachineRecipe(cache, "centrifuge/heavy_mineral_red_sand", "centrifuge",
                    List.of(entry("minecraft:red_sand", 8)), List.of(),
                    List.of(entry("syscore:zirconium_dust", 1), entry("syscore:silicon_dust", 2)), List.of(), 3200, 120));

            // Tier 1 Air Collector / Cryo Separator (2000 FE, 80t) & Tier 2 Cryo Fractionator (16000 FE, 200t)
            List<JsonObject> tier1AirOutputs = List.of(
                    entry("syscore:nitrogen_gas", 780),
                    entry("syscore:oxygen_gas", 210),
                    entry("syscore:argon_gas", 10)
            );
            futures.add(saveMachineRecipe(cache, "air_collector/atmospheric_air_collection", "air_collector",
                    List.of(), List.of(), List.of(), tier1AirOutputs, 2000, 80));
            futures.add(saveMachineRecipe(cache, "air_separator/atmospheric_air_separation", "air_separator",
                    List.of(), List.of(), List.of(), tier1AirOutputs, 2000, 80));
            futures.add(saveMachineRecipe(cache, "cryo_fractionator/trace_noble_gas_fractionation", "cryo_fractionator",
                    List.of(), List.of(entry("#c:fluids/liquid_nitrogen", 1000), entry("#c:fluids/liquid_argon", 200)),
                    List.of(), List.of(
                            entry("syscore:neon_gas", 200),
                            entry("syscore:helium_gas", 100),
                            entry("syscore:krypton_gas", 50),
                            entry("syscore:xenon_gas", 25)
                    ), 16000, 200));

            // --- Pillar 4.A: Early-Game 1:1 Vanilla Smelting / Blasting Fallbacks (Sn, Pb, Zn via #c: tags) ---
            record EarlySmeltFallback(CompoundMineral mineral, String metalTagKey, String outIngot) {}
            for (EarlySmeltFallback fb : List.of(
                    new EarlySmeltFallback(CompoundMineral.CASSITERITE, "tin", "syscore:tin_ingot"),
                    new EarlySmeltFallback(CompoundMineral.GALENA, "lead", "syscore:lead_ingot"),
                    new EarlySmeltFallback(CompoundMineral.SPHALERITE, "zinc", "syscore:zinc_ingot")
            )) {
                CompoundMineral min = fb.mineral();
                String outIngot = fb.outIngot();
                Map<String, String> tagInputs = new LinkedHashMap<>();
                tagInputs.put(min.rawOrCrystalItemId(), "#c:raw_materials/" + min.mineralId());
                tagInputs.put(min.dustItemId(), "#c:dusts/" + min.mineralId());
                tagInputs.put(min.stoneBlockId(), "#c:ores/" + fb.metalTagKey());
                for (Map.Entry<String, String> src : tagInputs.entrySet()) {
                    futures.add(saveCooking(cache, "smelt_" + src.getKey(), "minecraft:smelting", src.getValue(), outIngot, 0.7f, 200));
                    futures.add(saveCooking(cache, "blast_" + src.getKey(), "minecraft:blasting", src.getValue(), outIngot, 0.7f, 100));
                }
            }

            // --- Pillar 4.B: Step 1 Pulverizer Crushing for all 13 Compound Ores (#c: tag inputs) ---
            for (CompoundMineral min : CompoundMineral.values()) {
                if (min.isEvaporite()) {
                    continue;
                }
                String dustId = min.fullDustId();
                String primaryMinBlock = min.hasStoneBlock() ? min.stoneBlockId() : min.deepslateBlockId();
                futures.add(saveMachineRecipe(cache, "pulverizer/" + primaryMinBlock + "_to_dust", "pulverizer",
                        List.of(entry("#c:ores/" + min.mineralId(), 1)), List.of(),
                        List.of(entry(dustId, 2)), List.of(), 2000, 100));

                if (min.depositKind() == CompoundMineral.DepositKind.CRYSTAL_ORE) {
                    futures.add(saveMachineRecipe(cache, "pulverizer/" + min.rawOrCrystalItemId() + "_to_dust", "pulverizer",
                            List.of(entry("#c:gems/" + min.mineralId(), 1)), List.of(),
                            List.of(entry(dustId, 1)), List.of(), 1200, 60));
                } else {
                    futures.add(saveMachineRecipe(cache, "pulverizer/" + min.rawOrCrystalItemId() + "_to_dust", "pulverizer",
                            List.of(entry("#c:raw_materials/" + min.mineralId(), 3)), List.of(),
                            List.of(entry(dustId, 4)), List.of(), 1800, 80));
                }
            }

            // --- Pillar 4.C: Step 2 Deterministic Compound Refining Batch Trees (#c: tag inputs) ---
            futures.add(saveMachineRecipe(cache, "electrolyzer/bauxite_hall_heroult", "electrolyzer",
                    List.of(entry("#c:dusts/bauxite", 4), entry("#c:dusts/graphite", 1)), List.of(),
                    List.of(
                            entry("syscore:aluminum_dust", 4),
                            entry("syscore:iron_dust", 1),
                            entry("syscore:titanium_dust", 1)
                    ), List.of(), 6400, 160));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/cassiterite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/cassiterite", 4), entry("#c:dusts/graphite", 1)), List.of(),
                    List.of(entry("syscore:tin_dust", 4), entry("syscore:iron_dust", 1)), List.of(), 3200, 100));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/galena_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/galena", 4)), List.of(entry("#c:gases/oxygen", 500)),
                    List.of(
                            entry("syscore:lead_dust", 4),
                            entry("syscore:silver_dust", 2),
                            entry("syscore:sulfur_dust", 2)
                    ), List.of(), 4000, 120));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/sphalerite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/sphalerite", 4)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(
                            entry("syscore:zinc_dust", 4),
                            entry("syscore:germanium_dust", 1),
                            entry("syscore:sulfur_dust", 2)
                    ), List.of(), 4800, 120));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/pentlandite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/pentlandite", 4)), List.of(entry("#c:gases/oxygen", 500)),
                    List.of(
                            entry("syscore:nickel_dust", 3),
                            entry("syscore:cobalt_dust", 2),
                            entry("syscore:iron_dust", 1),
                            entry("syscore:sulfur_dust", 2)
                    ), List.of(), 5600, 140));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/ilmenite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/ilmenite", 4)), List.of(entry("#c:gases/chlorine", 500)),
                    List.of(
                            entry("syscore:titanium_dust", 3),
                            entry("syscore:iron_dust", 2),
                            entry("syscore:manganese_dust", 1),
                            entry("syscore:zirconium_dust", 1)
                    ), List.of(), 6400, 160));
            futures.add(saveMachineRecipe(cache, "arc_furnace/chromite_reduction", "arc_furnace",
                    List.of(entry("#c:dusts/chromite", 4), entry("#c:dusts/graphite", 2)), List.of(),
                    List.of(
                            entry("syscore:chromium_dust", 3),
                            entry("syscore:iron_dust", 1),
                            entry("syscore:magnesium_dust", 2)
                    ), List.of(), 7200, 160));
            futures.add(saveMachineRecipe(cache, "thermal_extractor/cinnabar_roasting", "thermal_extractor",
                    List.of(entry("#c:gems/cinnabar", 2)), List.of(entry("#c:gases/oxygen", 250)),
                    List.of(entry("syscore:sulfur_dust", 2)), List.of(entry("syscore:liquid_mercury", 500)), 2400, 80));
            futures.add(saveMachineRecipe(cache, "thermal_extractor/cinnabar_dust_roasting", "thermal_extractor",
                    List.of(entry("#c:dusts/cinnabar", 2)), List.of(entry("#c:gases/oxygen", 250)),
                    List.of(entry("syscore:sulfur_dust", 2)), List.of(entry("syscore:liquid_mercury", 500)), 2400, 80));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/wolframite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/wolframite", 4)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(
                            entry("syscore:tungsten_dust", 3),
                            entry("syscore:manganese_dust", 2),
                            entry("syscore:molybdenum_dust", 1),
                            entry("syscore:iron_dust", 1)
                    ), List.of(), 9600, 200));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/coltan_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/coltan", 4)), List.of(entry("#c:gases/fluorine", 500)),
                    List.of(entry("syscore:niobium_dust", 2), entry("syscore:tantalum_dust", 2)), List.of(), 12000, 200));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/uraninite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/uraninite", 4)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(entry("syscore:uranium_dust", 4), entry("syscore:lead_dust", 1)),
                    List.of(entry("syscore:helium_gas", 250)), 8000, 180));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/monazite_refining", "chemical_refiner",
                    List.of(entry("#c:dusts/monazite", 4)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(
                            entry("syscore:neodymium_dust", 2),
                            entry("syscore:thorium_dust", 2),
                            entry("syscore:phosphorus_dust", 2)
                    ), List.of(entry("syscore:helium_gas", 125)), 9600, 180));

            // --- Pillar 4.D: PGM, Copper Flotation & Nuclear Breeding (Pd, Ir, Mo, Pu) ---
            futures.add(saveMachineRecipe(cache, "chemical_refiner/platinum_group_refining", "chemical_refiner",
                    List.of(entry("#c:raw_materials/platinum", 4)), List.of(entry("#c:gases/chlorine", 500)),
                    List.of(
                            entry("syscore:platinum_dust", 5),
                            entry("syscore:palladium_dust", 2),
                            entry("syscore:iridium_dust", 1)
                    ), List.of(), 12000, 200));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/osmium_iridium_refining", "chemical_refiner",
                    List.of(entry("#c:raw_materials/osmium", 4)), List.of(entry("#c:gases/oxygen", 500)),
                    List.of(entry("syscore:osmium_dust", 5), entry("syscore:iridium_dust", 2)), List.of(), 14000, 220));
            futures.add(saveMachineRecipe(cache, "chemical_refiner/copper_flotation", "chemical_refiner",
                    List.of(entry("#c:raw_materials/copper", 4)), List.of(entry("#c:fluids/sulfuric_acid", 250)),
                    List.of(
                            entry("syscore:copper_dust", 6),
                            entry("syscore:molybdenum_dust", 1),
                            entry("syscore:silver_dust", 1)
                    ), List.of(), 4800, 120));
            futures.add(saveMachineRecipe(cache, "breeder_reactor/uranium_irradiation", "breeder_reactor",
                    List.of(entry("#c:pellets/uranium", 4)), List.of(),
                    List.of(entry("syscore:depleted_uranium_pellet", 4)),
                    List.of(entry("syscore:helium_gas", 250)), 0, 400));
            futures.add(saveMachineRecipe(cache, "nuclear_reprocessor/plutonium_reprocessing", "nuclear_reprocessor",
                    List.of(entry("#c:pellets/depleted_uranium", 4)), List.of(entry("#c:fluids/sulfuric_acid", 500)),
                    List.of(
                            entry("syscore:plutonium_pellet", 1),
                            entry("syscore:uranium_pellet", 2),
                            entry("syscore:lead_dust", 1)
                    ), List.of(), 16000, 240));

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .thenCompose(v -> {
                        try {
                            de.mts.syscore.core.recipe.RecipeCatalogService catalog =
                                    de.mts.syscore.core.recipe.RecipeCatalogService.buildFromRecipeDirectory(
                                            Path.of("src/main/resources/data/syscore/recipe"),
                                            root.resolve("data/syscore/recipe")
                                    );
                            JsonObject parsed = com.google.gson.JsonParser.parseString(catalog.toJson()).getAsJsonObject();
                            return DataProvider.saveStable(cache, parsed, root.resolve("assets/syscore/recipe_catalog.json"));
                        } catch (java.io.IOException e) {
                            throw new RuntimeException("Failed to build SysCore recipe_catalog.json", e);
                        }
                    });
        }

        private static String itemTag(ChemicalElement el, ElementForm form) {
            return "#c:" + form.tagGroup() + "/" + form.formatTagMaterialName(el.id());
        }

        private static String fluidOrGasTag(ChemicalElement el, ElementForm form) {
            if (form == ElementForm.GAS) {
                return "#c:gases/" + el.id();
            }
            return "#c:fluids/" + form.formatRegistryId(el.id());
        }

        private void addCompressionPair(
                CachedOutput cache, List<CompletableFuture<?>> out,
                ChemicalElement el, ElementForm small, ElementForm large,
                String packRecipeName, String unpackRecipeName
        ) {
            if (!el.has(small) || !el.has(large)) {
                return;
            }
            if (el.isVanillaOverride(small) && el.isVanillaOverride(large)) {
                return;
            }
            String smallId = ElementRegistry.resolveItemId(el, small);
            String largeId = ElementRegistry.resolveItemId(el, large);
            out.add(saveShaped(cache, packRecipeName, List.of("###", "###", "###"), Map.of("#", itemTag(el, small)), largeId, 1));
            out.add(saveShapeless(cache, unpackRecipeName, List.of(itemTag(el, large)), smallId, 9));
        }

        private static JsonObject buildShapedJson(
                List<String> pattern, Map<String, String> keys, String resultId, int count
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "minecraft:crafting_shaped");
            obj.addProperty("category", "misc");
            JsonArray pat = new JsonArray();
            pattern.forEach(pat::add);
            obj.add("pattern", pat);
            JsonObject keyObj = new JsonObject();
            keys.forEach(keyObj::addProperty);
            obj.add("key", keyObj);
            JsonObject res = new JsonObject();
            res.addProperty("id", resultId);
            res.addProperty("count", count);
            obj.add("result", res);
            return obj;
        }

        private CompletableFuture<?> saveShaped(
                CachedOutput cache, String name, List<String> pattern, Map<String, String> keys, String resultId, int count
        ) {
            return DataProvider.saveStable(cache, buildShapedJson(pattern, keys, resultId, count),
                    root.resolve("data/syscore/recipe/" + name + ".json"));
        }

        private CompletableFuture<?> saveShapedConditional(
                CachedOutput cache, String name, List<String> pattern, Map<String, String> keys,
                String resultId, int count, String conditionType
        ) {
            JsonObject obj = buildShapedJson(pattern, keys, resultId, count);
            JsonArray conds = new JsonArray();
            JsonObject cond = new JsonObject();
            cond.addProperty("type", conditionType);
            conds.add(cond);
            obj.add("neoforge:conditions", conds);
            return DataProvider.saveStable(cache, obj, root.resolve("data/syscore/recipe/" + name + ".json"));
        }

        private CompletableFuture<?> saveShapeless(
                CachedOutput cache, String name, List<String> ingredients, String resultId, int count
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "minecraft:crafting_shapeless");
            obj.addProperty("category", "misc");
            JsonArray ing = new JsonArray();
            ingredients.forEach(ing::add);
            obj.add("ingredients", ing);
            JsonObject res = new JsonObject();
            res.addProperty("id", resultId);
            res.addProperty("count", count);
            obj.add("result", res);
            return DataProvider.saveStable(cache, obj, root.resolve("data/syscore/recipe/" + name + ".json"));
        }

        private CompletableFuture<?> saveCooking(
                CachedOutput cache, String name, String type, String ingredient, String resultId, float xp, int ticks
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", type);
            obj.addProperty("category", "misc");
            obj.addProperty("ingredient", ingredient);
            JsonObject res = new JsonObject();
            res.addProperty("id", resultId);
            obj.add("result", res);
            obj.addProperty("experience", xp);
            obj.addProperty("cookingtime", ticks);
            return DataProvider.saveStable(cache, obj, root.resolve("data/syscore/recipe/" + name + ".json"));
        }

        private CompletableFuture<?> saveMachineRecipe(
                CachedOutput cache, String relPath, String machine,
                List<JsonObject> itemIn, List<JsonObject> fluidIn,
                List<JsonObject> itemOut, List<JsonObject> fluidOut,
                int energyFe, int ticks
        ) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "syscore:machine_processing");
            obj.addProperty("machine", machine);
            if (!itemIn.isEmpty()) obj.add("item_inputs", toArray(itemIn));
            if (!fluidIn.isEmpty()) obj.add("fluid_inputs", toArray(fluidIn));
            if (!itemOut.isEmpty()) obj.add("item_outputs", toArray(itemOut));
            if (!fluidOut.isEmpty()) obj.add("fluid_outputs", toArray(fluidOut));
            obj.addProperty("energy_fe", energyFe);
            obj.addProperty("ticks", ticks);
            return DataProvider.saveStable(cache, obj, root.resolve("data/syscore/recipe/machine/" + relPath + ".json"));
        }

        private static JsonObject entry(String idOrTag, int amount) {
            JsonObject o = new JsonObject();
            if (idOrTag.startsWith("#")) {
                o.addProperty("tag", idOrTag.substring(1));
            } else {
                o.addProperty("id", idOrTag);
            }
            o.addProperty("amount", amount);
            return o;
        }

        private static JsonArray toArray(List<JsonObject> list) {
            JsonArray arr = new JsonArray();
            list.forEach(arr::add);
            return arr;
        }

        @Override
        public String getName() {
            return "SysCore Element & Machine Recipes";
        }
    }

    // =========================================================================
    // 5b. NeoForge Data Maps Provider (Furnace Fuels, Compostables & Strippables)
    // =========================================================================
    private static final class DataMapsProvider implements DataProvider {
        private final Path root;

        DataMapsProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            // 1. Furnace Fuels: rubber_logs (300t), rubber_planks (300t), rubber_sapling (100t)
            JsonObject fuelsRoot = new JsonObject();
            JsonObject fuelsValues = new JsonObject();
            fuelsValues.add("#syscore:rubber_logs", burnTimeObj(300));
            fuelsValues.add("syscore:rubber_planks", burnTimeObj(300));
            fuelsValues.add("syscore:rubber_sapling", burnTimeObj(100));
            fuelsRoot.add("values", fuelsValues);

            // 2. Compostables: rubber_leaves (0.3f), rubber_sapling (0.3f)
            JsonObject compRoot = new JsonObject();
            JsonObject compValues = new JsonObject();
            compValues.add("syscore:rubber_leaves", chanceObj(0.3f));
            compValues.add("syscore:rubber_sapling", chanceObj(0.3f));
            compRoot.add("values", compValues);

            // 3. Strippables: rubber_log / rubber_wood -> stripped_rubber_log
            JsonObject stripRoot = new JsonObject();
            JsonObject stripValues = new JsonObject();
            stripValues.add("syscore:rubber_log", strippedObj("syscore:stripped_rubber_log"));
            stripValues.add("syscore:rubber_wood", strippedObj("syscore:stripped_rubber_log"));
            stripRoot.add("values", stripValues);

            return CompletableFuture.allOf(
                    DataProvider.saveStable(cache, fuelsRoot, root.resolve("data/neoforge/data_maps/item/furnace_fuels.json")),
                    DataProvider.saveStable(cache, compRoot, root.resolve("data/neoforge/data_maps/item/compostables.json")),
                    DataProvider.saveStable(cache, stripRoot, root.resolve("data/neoforge/data_maps/block/strippables.json"))
            );
        }

        private static JsonObject burnTimeObj(int ticks) {
            JsonObject o = new JsonObject();
            o.addProperty("burn_time", ticks);
            return o;
        }

        private static JsonObject chanceObj(float chance) {
            JsonObject o = new JsonObject();
            o.addProperty("chance", chance);
            return o;
        }

        private static JsonObject strippedObj(String targetBlockId) {
            JsonObject o = new JsonObject();
            o.addProperty("stripped_block", targetBlockId);
            return o;
        }

        @Override
        public String getName() {
            return "SysCore NeoForge Data Maps";
        }
    }

    // =========================================================================
    // 5c. Tech-Tree Advancement Provider (15 Progression Milestones T0..T4)
    // =========================================================================
    private static final class AdvancementProvider implements DataProvider {
        private final Path root;

        private record AdvSpec(
                String id,
                String parent,
                List<String> triggerItems,
                String frame,
                String iconItem
        ) {
        }

        private static final List<AdvSpec> PROGRESSION_ADVANCEMENTS = List.of(
                new AdvSpec("root", null, List.of("syscore:wrench"), "task", "syscore:wrench"),
                new AdvSpec("rubber_tapping", "root", List.of("syscore:rubber_droplet"), "task", "syscore:rubber_droplet"),
                new AdvSpec("first_steel", "root", List.of("syscore:steel_ingot"), "task", "syscore:steel_ingot"),
                new AdvSpec("extended_workshop", "first_steel", List.of("syscore:extended_workbench"), "task", "syscore:extended_workbench"),
                new AdvSpec("first_power_230v", "extended_workshop", List.of("syscore:coal_alternator_230v"), "goal", "syscore:coal_alternator_230v"),
                new AdvSpec("latex_extraction", "rubber_tapping", List.of("syscore:wood_extractor"), "task", "syscore:wood_extractor"),
                new AdvSpec("t1a_machinery", "first_power_230v", List.of("syscore:crusher", "syscore:plate_bender", "syscore:wiremill"), "task", "syscore:crusher"),
                new AdvSpec("primitive_logic", "t1a_machinery", List.of("syscore:circuit_lv_primitive"), "task", "syscore:circuit_lv_primitive"),
                new AdvSpec("nether_precision", "primitive_logic", List.of("syscore:simple_processor"), "goal", "syscore:simple_processor"),
                new AdvSpec("industrial_assembly", "nether_precision", List.of("syscore:assembler"), "task", "syscore:assembler"),
                new AdvSpec("heavy_metallurgy", "industrial_assembly", List.of("syscore:arc_smelter", "syscore:chemical_reactor"), "goal", "syscore:arc_smelter"),
                new AdvSpec("silicon_age", "heavy_metallurgy", List.of("syscore:silicon_wafer"), "task", "syscore:silicon_wafer"),
                new AdvSpec("syscore_it_unlock", "silicon_age", List.of("syscore:autocrafter", "syscore:copper_data_cable"), "challenge", "syscore:autocrafter"),
                new AdvSpec("cryogenic_engineering", "syscore_it_unlock", List.of("syscore:cryo_separator", "syscore:circuit_hv"), "goal", "syscore:cryo_separator"),
                new AdvSpec("nuclear_endgame", "cryogenic_engineering", List.of("syscore:nuclear_cell", "syscore:plutonium_pellet"), "challenge", "syscore:nuclear_cell")
        );

        AdvancementProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> futures = new ArrayList<>();
            for (AdvSpec spec : PROGRESSION_ADVANCEMENTS) {
                futures.add(saveAdvancement(cache, spec));
            }
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private CompletableFuture<?> saveAdvancement(CachedOutput cache, AdvSpec spec) {
            JsonObject adv = new JsonObject();
            if (spec.parent() != null) {
                adv.addProperty("parent", "syscore:progression/" + spec.parent());
            }

            JsonObject display = new JsonObject();
            JsonObject icon = new JsonObject();
            icon.addProperty("id", spec.iconItem());
            display.add("icon", icon);

            JsonObject title = new JsonObject();
            title.addProperty("translate", "advancement.syscore." + spec.id() + ".title");
            display.add("title", title);

            JsonObject desc = new JsonObject();
            desc.addProperty("translate", "advancement.syscore." + spec.id() + ".description");
            display.add("description", desc);

            display.addProperty("frame", spec.frame());
            if (spec.parent() == null) {
                display.addProperty("background", "syscore:block/graphite_block");
                display.addProperty("show_toast", true);
                display.addProperty("announce_to_chat", false);
            } else {
                display.addProperty("show_toast", true);
                display.addProperty("announce_to_chat", true);
            }
            display.addProperty("hidden", false);
            adv.add("display", display);

            JsonObject criteria = new JsonObject();
            JsonArray requirements = new JsonArray();
            for (String itemId : spec.triggerItems()) {
                String shortName = itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;
                String critKey = "has_" + shortName;

                JsonObject crit = new JsonObject();
                crit.addProperty("trigger", "minecraft:inventory_changed");
                JsonObject conds = new JsonObject();
                JsonArray itemsArr = new JsonArray();
                JsonObject itemPred = new JsonObject();
                itemPred.addProperty("items", itemId);
                itemsArr.add(itemPred);
                conds.add("items", itemsArr);
                crit.add("conditions", conds);
                criteria.add(critKey, crit);

                JsonArray reqGroup = new JsonArray();
                reqGroup.add(critKey);
                requirements.add(reqGroup);
            }
            adv.add("criteria", criteria);
            adv.add("requirements", requirements);
            adv.addProperty("sends_telemetry_event", false);

            return DataProvider.saveStable(cache, adv,
                    root.resolve("data/syscore/advancement/progression/" + spec.id() + ".json"));
        }

        @Override
        public String getName() {
            return "SysCore Tech-Tree Advancements";
        }
    }

    // =========================================================================
    // 6. Bilingual Localization Provider (de_de.json & en_us.json)
    // =========================================================================
    private static final class LocalizationProvider implements DataProvider {
        private final Path root;

        LocalizationProvider(PackOutput output) {
            this.root = output.getOutputFolder();
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            Map<String, String> de = new LinkedHashMap<>();
            Map<String, String> en = new LinkedHashMap<>();

            // Core Creative Tabs, Blocks, Tools & UI strings
            put(de, en, "itemGroup.syscore.core", "SysCore Core & Elemente", "SysCore Core & Elements");
            put(de, en, "itemGroup.syscore.ores", "SysCore Erze & Mineralien", "SysCore Ores & Minerals");

            putBlock(de, en, "power_cable_230v", "Stromkabel 230V AC (32A)", "230V AC Power Cable (32A)");
            putBlock(de, en, "copper_data_cable", "Kupfer-Datenkabel (1 Gbit/s)", "Copper Data Cable (1 Gbps)");
            putBlock(de, en, "basic_fluid_pipe", "Basis-Fluidrohr", "Basic Fluid Pipe");
            putBlock(de, en, "cable_tray", "Elektro- & IT-Kabelkanal", "Electrical & IT Cable Tray");
            putBlock(de, en, "creative_power_source", "Kreativ-Stromquelle 230V (45–70 Hz)", "Creative Power Source 230V (45–70 Hz)");
            putBlock(de, en, "coal_alternator_230v", "Kohle-Generator 230V AC", "230V AC Coal Alternator");
            putBlock(de, en, "fe_ac_inverter", "Bidirektionaler FE/230V-AC-Inverter", "Bidirectional FE/230V AC Inverter");
            putBlock(de, en, "water_pump", "Passive Wasserpumpe", "Passive Water Pump");
            putBlock(de, en, "basic_network_switch", "4-Port Basis-Netzwerkswitch", "4-Port Basic Network Switch");
            putBlock(de, en, "basic_fluid_tank", "Basis-Fluid- & Gastank (16.000 mB)", "Basic Fluid & Gas Tank (16,000 mB)");
            putBlock(de, en, "crusher", "Brecher (Tier 1)", "Crusher (Tier 1)");
            putBlock(de, en, "plate_bender", "Plattenbieger (Tier 1)", "Plate Bender (Tier 1)");
            putBlock(de, en, "wiremill", "Drahtzieherei (Tier 1)", "Wiremill (Tier 1)");
            putBlock(de, en, "electric_furnace", "Elektroofen (Tier 1)", "Electric Furnace (Tier 1)");
            putBlock(de, en, "assembler", "Montageautomat (Tier 1)", "Assembler (Tier 1)");
            putBlock(de, en, "wood_extractor", "Holz- & Harzextraktor (Tier 1A)", "Wood & Resin Extractor (Tier 1A)");
            putBlock(de, en, "arc_smelter", "Lichtbogen- & Induktionsschmelze (Tier 1B)", "Arc & Induction Smelter (Tier 1B)");
            putBlock(de, en, "fluid_caster", "Gieß- & Abfüllanlage (Tier 1B)", "Fluid Caster & Bottler (Tier 1B)");
            putBlock(de, en, "electrolyzer", "Elektrolyseur & Verdampfer (Tier 1B)", "Electrolyzer & Evaporator (Tier 1B)");
            putBlock(de, en, "chemical_reactor", "Chemiereaktor & Raffinerie (Tier 1B)", "Chemical Reactor & Refiner (Tier 1B)");
            putBlock(de, en, "cryo_separator", "Kryo-Luftzerleger (Tier 3)", "Cryogenic Air Separator (Tier 3)");
            putBlock(de, en, "nuclear_cell", "Kernbrut- & Aufbereitungszelle (Tier 4)", "Nuclear Breeder & Reprocessing Cell (Tier 4)");
            putBlock(de, en, "extended_workbench", "Erweiterte Werkbank", "Extended Workbench");
            putBlock(de, en, "autocrafter", "Autocrafter (Tier 2)", "Autocrafter (Tier 2)");

            ClipboardLang.contribute((k, d, e) -> put(de, en, k, d, e));

            // 25 Vanilla+ / Industrial-Precision elemental tools
            for (SysCoreToolTier tier : SysCoreToolTier.values()) {
                for (SysCoreToolKind kind : SysCoreToolKind.values()) {
                    put(de, en, "item.syscore." + kind.formatRegistryId(tier.id()),
                            tier.prefixDe() + "-" + kind.nameDe(), tier.prefixEn() + " " + kind.nameEn());
                }
            }
            for (SysCoreShears shears : SysCoreShears.values()) {
                put(de, en, "item.syscore." + shears.id(), shears.nameDe(), shears.nameEn());
            }
            put(de, en, "tooltip.syscore.tool.undead_bonus", "+3 Schaden gegen Untote", "+3 damage against undead");
            put(de, en, "tooltip.syscore.tool.lightweight", "Leichtbau: Erhöhte Angriffsgeschwindigkeit", "Lightweight: increased attack speed");
            put(de, en, "tooltip.syscore.tool.heat_resistant", "Hitzebeständig", "Heat resistant");
            put(de, en, "tooltip.syscore.tool.paxe", "Spitzhacke & Axt kombiniert", "Pickaxe & axe combined");
            put(de, en, "tooltip.syscore.tool.industrial_shears", "Industrie-Klinge (Dispenser- & Automatisierungsfähig)",
                    "Industrial blade (dispenser & automation ready)");

            put(de, en, "item.syscore.wrench", "Industrie-Schraubenschlüssel", "Industrial Engineer's Wrench");
            put(de, en, "item.syscore.power_splice_muffe", "230V Abzweig-Muffe", "230V Power Splice Muffe");
            put(de, en, "tooltip.syscore.power_splice_muffe.desc", "Erlaubt T-Abzweige & Kreuzungen an 230V-Stromkabeln", "Unlocks T-branches & junctions on 230V power cables");
            put(de, en, "tooltip.syscore.power_splice_muffe.rule", "Exklusiv für 230V Strom (Datenkabel bleiben Punkt-zu-Punkt)", "230V Power only (Data cables remain strict point-to-point)");
            put(de, en, "tooltip.syscore.power_splice_muffe.usage", "Rechtsklick auf 230V-Stromkabel oder Trassen-Stromstrang", "Right-click on 230V Power Cable or Cable Tray power strand");
            put(de, en, "item.syscore.ar_goggles", "AR-Industriebrille", "AR Industrial Goggles");
            put(de, en, "item.syscore.syscore_manual", "SysCore Handbuch", "SysCore Manual");
            put(de, en, "item.syscore.network_tester", "Netz- & Kabeltester", "Network & Electrical Tester");
            put(de, en, "item.syscore.empty_ampoule", "Leere Glasampulle", "Empty Glass Ampoule");
            put(de, en, "item.syscore.gas_canister", "Leere Druckgasflasche", "Empty Gas Canister");
            put(de, en, "item.syscore.gas_canister.filled", "Druckgasflasche (%s)", "%s Gas Canister");
            put(de, en, "tooltip.syscore.gas_cylinder.empty", "Leerer Druckgastank", "Empty Pressurized Gas Tank");

            put(de, en, "hazard.syscore.water_reactive", "⚠ Wasserreaktiv (Alkalimetall)", "⚠ Water-Reactive (Alkali Metal)");
            put(de, en, "hazard.syscore.magnetic", "◈ Stark magnetisch", "◈ Strongly Magnetic");
            put(de, en, "hazard.syscore.radioactive", "☢ Radioaktiv", "☢ Radioactive");
            put(de, en, "hazard.syscore.radioactive_low", "☢ Schwach radioaktiv", "☢ Low Radioactivity");
            put(de, en, "hazard.syscore.radioactive_high", "☢ Hochradioaktiv", "☢ High Radioactivity");
            put(de, en, "hazard.syscore.cryogenic", "❄ Tiefkaltes Kryo-Medium", "❄ Cryogenic Medium");
            put(de, en, "hazard.syscore.corrosive", "☣ Ätzend (Säure)", "☣ Corrosive (Acid)");

            // Active Hazard Action-Bar Warnings (no emojis per Industrial Slate CI)
            put(de, en, "hazard.syscore.warn.water_reactive", "WARNUNG: Ungeschütztes Alkalimetall reagiert heftig mit Wasser! (Ampulle nutzen)",
                    "WARNING: Unsealed alkali metal reacting violently with water! (Use sealed ampoule)");
            put(de, en, "hazard.syscore.warn.radioactive", "WARNUNG: Radioaktive Strahlung im Inventar! (Mind. 2 Rüstungsteile oder Behälter nutzen)",
                    "WARNING: Radioactive exposure in inventory! (Equip >= 2 armor pieces or store in container)");
            put(de, en, "hazard.syscore.warn.corrosive", "WARNUNG: Ätzender Schwefelsäure-Kontakt!",
                    "WARNING: Corrosive sulfuric acid contact!");
            put(de, en, "hazard.syscore.warn.cryogenic", "WARNUNG: Extremes Kryo-Medium verursacht Erfrierungen!",
                    "WARNING: Extreme cryogenic medium causing frostbite!");

            // Lockout, State, Diagnostic & GUI strings
            put(de, en, "lockout.syscore.none", "Kein Fehler", "No Fault");
            put(de, en, "lockout.syscore.overcurrent", "Überstrom-Auslösung", "Overcurrent Trip");
            put(de, en, "lockout.syscore.voltage_mismatch", "Spannungsfehler", "Voltage Mismatch");
            put(de, en, "lockout.syscore.sync_mismatch", "Synchronisationsfehler", "Sync Mismatch");
            put(de, en, "lockout.syscore.freq_out_of_range", "Frequenz außerhalb Bereich", "Frequency Out of Range");
            put(de, en, "lockout.syscore.phase_imbalance", "Phasen-Schieflast", "Phase Imbalance");
            put(de, en, "lockout.syscore.cable_split_error", "Kabel-Abzweigfehler (Switch nötig)", "Cable Split Error (Switch Required)");
            put(de, en, "lockout.syscore.bandwidth_overload", "Bandbreiten-Überlast", "Bandwidth Overload");
            put(de, en, "lockout.syscore.switch_overload", "Switch-Backplane-Überlast", "Switch Backplane Overload");
            put(de, en, "lockout.syscore.thermal_overload", "Thermische Überlast", "Thermal Overload");
            put(de, en, "lockout.syscore.high_latency", "Latenz zu hoch", "High Latency");
            put(de, en, "lockout.syscore.manual_trip", "Manuell abgeschaltet", "Manual Trip");

            put(de, en, "state.syscore.idle", "Bereit", "Idle");
            put(de, en, "state.syscore.running", "In Betrieb", "Running");
            put(de, en, "state.syscore.lockout", "Gesperrt (Lockout)", "Lockout");
            put(de, en, "state.syscore.tripped", "Ausgelöst (Trip)", "Tripped");

            put(de, en, "ui.syscore.voltage", "Spannung", "Voltage");
            put(de, en, "ui.syscore.current", "Strom", "Current");
            put(de, en, "ui.syscore.frequency", "Frequenz", "Frequency");
            put(de, en, "ui.syscore.bandwidth", "Bandbreite", "Bandwidth");
            put(de, en, "ui.syscore.latency", "Latenz", "Latency");
            put(de, en, "ui.syscore.vlan", "VLAN", "VLAN");
            put(de, en, "ui.syscore.energy_buffer", "Energiespeicher (230V AC)", "Energy Buffer (230V AC)");
            put(de, en, "ui.syscore.alternator.generating", "Erzeugt 230V AC (50 Hz)", "Generating 230V AC (50 Hz)");
            put(de, en, "ui.syscore.alternator.no_fuel", "Kein Brennstoff", "No Fuel");
            put(de, en, "ui.syscore.inverter.mode_fe_to_ac", "FE -> 230V AC", "FE -> 230V AC");
            put(de, en, "ui.syscore.inverter.mode_ac_to_fe", "230V AC -> FE", "230V AC -> FE");
            put(de, en, "tooltip.syscore.fe_inverter.disabled", "Per Server-Config deaktiviert", "Disabled by Server Config");
            put(de, en, "ui.syscore.manual.prev", "Zurück", "Previous");
            put(de, en, "ui.syscore.manual.next", "Weiter", "Next");
            put(de, en, "ui.syscore.manual.click_for_recipe", "Klicken für Rezept & Verwendung", "Click for recipe & uses");

            put(de, en, "diagnostic.syscore.power_ok", "Stromnetz OK: %s V | %s A | %s Hz", "Power OK: %s V | %s A | %s Hz");
            put(de, en, "diagnostic.syscore.data_ok", "Datennetz OK: %s / %s Mbit/s | Latenz %s ms | VLAN %s", "Data OK: %s / %s Mbps | Latency %s ms | VLAN %s");
            put(de, en, "diagnostic.syscore.switch_ok", "Basis-Switch OK: %s/4 Ports | %s / %s Mbit/s | +1 ms Latenz", "Basic Switch OK: %s/4 Ports | %s / %s Mbps | +1 ms Latency");
            put(de, en, "diagnostic.syscore.water_pump_no_source", "Wasserpumpe inaktiv: Unendliche Wasserquelle darunter nötig", "Water Pump idle: Infinite water source required below");
            put(de, en, "diagnostic.syscore.water_pump_ok", "Wasserpumpe aktiv: %s mB/t | Puffer %s / %s mB", "Water Pump active: %s mB/t | Buffer %s / %s mB");
            put(de, en, "diagnostic.syscore.fluid_pipe_ok", "Fluidrohr OK: %s / %s mB/t Durchfluss", "Fluid Pipe OK: %s / %s mB/t Flow");
            put(de, en, "diagnostic.syscore.bandwidth_overload", "BANDBREITEN-ÜBERLAST: %s / %s Mbit/s — Geräte ausgeblendet!", "BANDWIDTH OVERLOAD: %s / %s Mbps — Downstream devices dropped!");
            put(de, en, "diagnostic.syscore.cable_split", "KABEL-ABZWEIGFEHLER: Datenkabel sind Punkt-zu-Punkt. Nutze einen Switch!", "CABLE SPLIT ERROR: Data cables are point-to-point. Use a Switch!");
            put(de, en, "diagnostic.syscore.tank_empty", "Tank leer: 0 / %s mB", "Tank Empty: 0 / %s mB");
            put(de, en, "diagnostic.syscore.tank_status", "Tank [%s]: %s / %s mB", "Tank [%s]: %s / %s mB");
            put(de, en, "diagnostic.syscore.cable_tray.empty", "Kabelkanal leer (Rechtsklick: einzeln | Shift+Rechtsklick A->B: Strang einziehen)", "Cable Tray empty (Right-click: single | Shift+Right-click A->B: pull strand)");
            put(de, en, "diagnostic.syscore.cable_tray.status", "Kabelkanal: %sx 230V Strom | %sx Daten (%s/%s isolierte Spuren)", "Cable Tray: %sx 230V Power | %sx Data (%s/%s isolated lanes)");
            put(de, en, "diagnostic.syscore.cable_tray.full", "Kabelkanal voll (max. 8 isolierte Leitungen)", "Cable Tray full (max 8 isolated strands)");
            put(de, en, "diagnostic.syscore.cable_tray.no_fluids", "Kabelkanal ist nur für Strom- & Datenkabel (Fluidrohre separat verlegen)", "Cable Tray accepts only Power & Data cables (route Fluid Pipes separately)");
            put(de, en, "diagnostic.syscore.cable_tray.pull_start", "Kabeleinzug Startpunkt A gesetzt [%s, %s, %s] — Shift+Rechtsklick auf Ziel-Trasse B", "Cable pull Start A set [%s, %s, %s] — Shift+Right-click Target Tray B");
            put(de, en, "diagnostic.syscore.cable_tray.pull_cancelled", "Kabeleinzug abgebrochen", "Cable pull cancelled");
            put(de, en, "diagnostic.syscore.cable_tray.pull_no_path", "Kein freier Trassenpfad zwischen Start A und Ziel B gefunden!", "No free cable tray path found between Start A and Target B!");
            put(de, en, "diagnostic.syscore.cable_tray.pull_not_enough", "Nicht genügend Kabel im Inventar (%sx benötigt)", "Not enough cables in inventory (%sx required)");
            put(de, en, "diagnostic.syscore.cable_tray.pull_done", "Isolierter Strang über %s Trassen eingezogen (Spur #%s)", "Pulled isolated strand across %s trays (Lane #%s)");
            put(de, en, "diagnostic.syscore.muffe.no_data", "Abzweig-Muffen sind nur für 230V-Stromkabel erlaubt (Datenkabel sind strikt Punkt-zu-Punkt)!", "Power Splice Muffes are restricted to 230V Power Cables (Data cables are strict point-to-point)!");
            put(de, en, "diagnostic.syscore.muffe.already_installed", "An diesem 230V-Stromkabel ist bereits eine Abzweig-Muffe installiert", "A Power Splice Muffe is already installed on this 230V cable");
            put(de, en, "diagnostic.syscore.muffe.installed_cable", "230V Abzweig-Muffe installiert — zusätzliche Abgänge freigeschaltet", "230V Power Splice Muffe installed — additional branches unlocked");
            put(de, en, "diagnostic.syscore.muffe.installed_tray", "230V Abzweig-Muffe auf Trassen-Spur #%s installiert", "230V Power Splice Muffe installed on tray lane #%s");
            put(de, en, "diagnostic.syscore.muffe.no_eligible_power_strand", "Kein freier 230V-Stromstrang ohne Muffe in diesem Kabelkanal", "No eligible 230V power strand without Muffe in this Cable Tray");
            put(de, en, "diagnostic.syscore.fluid_port_mode", "Fluid-/Gas-Anschluss [%s]: %s", "Fluid/Gas Port [%s]: %s");
            put(de, en, "diagnostic.syscore.wrench_lockout_reset", "Lockout / Sicherung zurückgesetzt!", "Lockout / Breaker Reset!");
            put(de, en, "diagnostic.syscore.wrench_side_connected", "Leitungsanschluss %s verbunden", "Conduit Side %s Connected");
            put(de, en, "diagnostic.syscore.wrench_side_disconnected", "Leitungsanschluss %s getrennt", "Conduit Side %s Disconnected");
            put(de, en, "diagnostic.syscore.wrench_rotated", "Ausrichtung: %s", "Facing: %s");

            put(de, en, "ui.syscore.tank.input", "Fluid-/Gas-Eingang", "Fluid / Gas Input");
            put(de, en, "ui.syscore.tank.output", "Fluid-/Gas-Ausgang", "Fluid / Gas Output");
            put(de, en, "ui.syscore.tank.click_container", "Mit Behälter/Gasflasche klicken zum Füllen/Entnehmen", "Click with bucket/canister to fill or drain");
            put(de, en, "ui.syscore.fluid_ports.title", "Fluid-Ports", "Fluid Ports");
            put(de, en, "ui.syscore.fluid_ports.button", "Fluid-/Gas-Seitenkanäle konfigurieren", "Configure Fluid / Gas Side Ports");
            put(de, en, "ui.syscore.fluid_side.auto", "Auto E/A", "Auto I/O");
            put(de, en, "ui.syscore.fluid_side.input", "Eingang", "Inputs");
            put(de, en, "ui.syscore.fluid_side.out1", "Ausgang 1", "Out 1");
            put(de, en, "ui.syscore.fluid_side.out2", "Ausgang 2", "Out 2");
            put(de, en, "ui.syscore.fluid_side.out3", "Ausgang 3", "Out 3");
            put(de, en, "ui.syscore.fluid_side.out4", "Ausgang 4", "Out 4");
            put(de, en, "ui.syscore.fluid_side.off", "Gesperrt", "Blocked");
            put(de, en, "ui.syscore.recipes.title", "SysCore Rezept- & Prozessbrowser", "SysCore Recipe & Process Browser");
            put(de, en, "ui.syscore.recipes.button", "Rezepte", "Recipes");
            put(de, en, "ui.syscore.recipes.tab_producing", "Gewinnung", "Production");
            put(de, en, "ui.syscore.recipes.tab_consuming", "Verwendung", "Uses");
            put(de, en, "ui.syscore.recipes.tab_machines", "Maschinen", "Machines");
            put(de, en, "ui.syscore.recipes.empty", "Keine Rezepte für diese Auswahl gefunden.", "No recipes found for this selection.");
            put(de, en, "ui.syscore.recipes.worldgen", "Weltgenerierung / Bergbau", "Worldgen / Mining");
            put(de, en, "ui.syscore.recipes.click_to_view", "Klicken für Maschinen-Rezepte", "Click to view machine recipes");
            put(de, en, "ui.syscore.recipes.drilldown_hint", "Linksklick: Gewinnung | Rechtsklick: Verwendung", "Left-Click: Production | Right-Click: Uses");

            put(de, en, "ui.syscore.ar.autobuild_hint", "Rechtsklick halten für Auto-Build", "Hold Right-Click to Auto-Build");
            put(de, en, "ui.syscore.workbench.save", "Sichern", "Save");
            put(de, en, "ui.syscore.workbench.adjacent_title", "Inventare", "Inventories");
            put(de, en, "ui.syscore.workbench.no_chest", "Keine N/O/S/W-Truhe", "No N/E/S/W Chest");
            put(de, en, "ui.syscore.workbench.presets_title", "Rezept-Presets", "Recipe Presets");
            put(de, en, "ui.syscore.workbench.click_save", "+ Sichern", "+ Save");
            put(de, en, "ui.syscore.workbench.preset_empty", "Leer", "Empty");
            put(de, en, "ui.syscore.workbench.preset_delete", "Rezept-Preset löschen", "Delete recipe preset");
            put(de, en, "ui.syscore.workbench.preset_header", "Rezept-Preset #%s", "Recipe Preset #%s");
            put(de, en, "ui.syscore.workbench.preset_save_hint", "Mit Rezept im 3x3-Gitter klicken oder 'Sichern' wählen.", "Click with items in 3x3 grid or arm 'Save' to store.");
            put(de, en, "ui.syscore.workbench.inputs_label", "Eingang (Rein):", "Inputs (In):");
            put(de, en, "ui.syscore.workbench.output_label", "Ausgang (Heraus):", "Output (Out):");
            put(de, en, "ui.syscore.workbench.no_recipe_output", "  (Kein gültiges Crafting-Ergebnis)", "  (No valid crafting output)");
            put(de, en, "ui.syscore.workbench.click_overwrite_hint", "Klicken zum Überschreiben mit aktuellem Rezept", "Click to overwrite with current recipe");
            put(de, en, "ui.syscore.workbench.click_load_hint", "Klicken zum Laden aus N/O/S/W-Truhen & Inventar", "Click to load from N/E/S/W chests & inventory");
            put(de, en, "ui.syscore.workbench.load_hint", "Preset rechts anklicken zum Speichern", "Click preset on right to store current grid");
            put(de, en, "ui.syscore.workbench.ready_hint", "3x3 bleibt erhalten | N/O/S/W-Truhen aktiv", "3x3 persisted | N/E/S/W chests linked");
            put(de, en, "ui.syscore.workbench.tool_slot.hammers", "Werkzeug-Slot: Schmiedehammer (#c:tools/hammers)", "Tool Slot: Forge Hammer (#c:tools/hammers)");
            put(de, en, "ui.syscore.workbench.tool_slot.wire_cutters", "Werkzeug-Slot: Drahtschneider (#c:tools/wire_cutters)", "Tool Slot: Wire Cutter (#c:tools/wire_cutters)");
            put(de, en, "ui.syscore.workbench.tool_slot.files", "Werkzeug-Slot: Metallfeile (#c:tools/files)", "Tool Slot: Metal File (#c:tools/files)");
            put(de, en, "ui.syscore.workbench.tool_slot.mortars", "Werkzeug-Slot: Mörser (#c:tools/mortars)", "Tool Slot: Mortar (#c:tools/mortars)");
            put(de, en, "ui.syscore.workbench.tool_slot.saws", "Werkzeug-Slot: Handsäge (#c:tools/saws)", "Tool Slot: Hand Saw (#c:tools/saws)");
            put(de, en, "ui.syscore.workbench.tool_slot.wrenches", "Werkzeug-Slot: Schraubenschlüssel (#c:tools/wrenches)", "Tool Slot: Wrench (#c:tools/wrenches)");
            put(de, en, "ui.syscore.workbench.tool_slot.screwdrivers", "Werkzeug-Slot: Schraubendreher (#c:tools/screwdrivers)", "Tool Slot: Screwdriver (#c:tools/screwdrivers)");
            put(de, en, "ui.syscore.workbench.tool_slot.hint", "Wird beim 3x3-Craften automatisch mitbenutzt (-1 Haltbarkeit)", "Automatically used during 3x3 crafting (-1 durability)");

            // Admin /syscore Command & Jade WAILA Overlay strings
            put(de, en, "command.syscore.stats", "SysCore Netze [%s]: %s Strom (230V) | %s Daten | %s Fluid | %s aktive Lockouts",
                    "SysCore Networks [%s]: %s Power (230V) | %s Data | %s Fluid | %s active Lockouts");
            put(de, en, "command.syscore.rebuild", "SysCore Netzwerke neu aufgebaut: %s Blöcke in geladenen Chunks synchronisiert.",
                    "SysCore networks rebuilt: %s blocks synchronized across loaded chunks.");
            put(de, en, "command.syscore.lockout_clear", "SysCore Lockouts zurückgesetzt: %s Blöcke im Radius von %s Blöcken entsperrt.",
                    "SysCore lockouts cleared: %s blocks reset within %s block radius.");

            put(de, en, "config.jade.plugin_syscore.power_230v", "SysCore 230V AC Stromnetz", "SysCore 230V AC Power Grid");
            put(de, en, "config.jade.plugin_syscore.data_network", "SysCore Datennetzwerk", "SysCore Data Network");
            put(de, en, "config.jade.plugin_syscore.cable_tray", "SysCore Kabelkanal", "SysCore Cable Tray");
            put(de, en, "config.jade.plugin_syscore.fluid_and_machine", "SysCore Fluide & Prozessfortschritt", "SysCore Fluids & Machine Progress");
            put(de, en, "jade.syscore.power_line", "230V Netz: %s V | %s A | %s Hz", "230V Grid: %s V | %s A | %s Hz");
            put(de, en, "jade.syscore.data_line", "Daten: %s / %s Mbit/s | %s ms | VLAN %s", "Data: %s / %s Mbps | %s ms | VLAN %s");
            put(de, en, "jade.syscore.tray_line", "Spuren: %s/8 (%sx 230V, %sx Daten, %sx Muffe)", "Lanes: %s/8 (%sx 230V, %sx Data, %sx Muffe)");
            put(de, en, "jade.syscore.progress_line", "Fortschritt: %s%%", "Progress: %s%%");

            // 15 Tech-Tree Progression Advancements (T0 .. T4)
            put(de, en, "advancement.syscore.root.title", "SysCore Industrie-Architektur", "SysCore Industrial Engineering");
            put(de, en, "advancement.syscore.root.description", "Fertige deinen ersten Industrie-Schraubenschlüssel für 230V-Netze und Maschinenbau.",
                    "Craft your first Industrial Engineer's Wrench for 230V grids and machine assembly.");
            put(de, en, "advancement.syscore.rubber_tapping.title", "Flüssiges Gold der Wälder", "Liquid Gold of the Forest");
            put(de, en, "advancement.syscore.rubber_tapping.description", "Zapfe mit dem Harz-Zapfhahn Rohharz-Tropfen aus einem Gummibaumstamm.",
                    "Tap sticky resin droplets from a Resin-Bearing Rubber Log using a Treetap.");
            put(de, en, "advancement.syscore.first_steel.title", "Karbonisierter Stahl", "Carbonized Steel");
            put(de, en, "advancement.syscore.first_steel.description", "Legiere Eisen- und Graphitstaub und brenne deinen ersten Stahlbarren im Schmelzofen.",
                    "Blend iron and graphite dust and blast your first Steel Ingot.");
            put(de, en, "advancement.syscore.extended_workshop.title", "Integrierte Werkstatt", "Integrated Workshop");
            put(de, en, "advancement.syscore.extended_workshop.description", "Baue die Erweiterte Werkbank mit 7-Slot-Werkzeugleiste, Truhen-Anbindung und Rezept-Presets.",
                    "Build the Extended Workbench with its 7-slot Tool Rack, chest link, and recipe presets.");
            put(de, en, "advancement.syscore.first_power_230v.title", "230 Volt / 50 Hertz", "230 Volts / 50 Hertz");
            put(de, en, "advancement.syscore.first_power_230v.description", "Nimm deinen ersten Kohle-Generator 230V AC (16A) für die frühe Elektrifizierung in Betrieb.",
                    "Commission your first 230V AC Coal Alternator (16A) to power Tier-1A industry.");
            put(de, en, "advancement.syscore.latex_extraction.title", "Industrielle Harzgewinnung", "Industrial Latex Extraction");
            put(de, en, "advancement.syscore.latex_extraction.description", "Baue den Holz- & Harzextraktor für kontinuierliche Rohlatex-Ausbeute.",
                    "Construct the Wood & Resin Extractor for high-yield raw latex production.");
            put(de, en, "advancement.syscore.t1a_machinery.title", "Mechanische Fertigungsstraße", "Mechanical Production Line");
            put(de, en, "advancement.syscore.t1a_machinery.description", "Errichte Brecher, Plattenbieger und Drahtzieherei für verlustfreie Metallumformung.",
                    "Deploy the Crusher, Plate Bender, and Wiremill for lossless metal processing.");
            put(de, en, "advancement.syscore.primitive_logic.title", "Röhren & Rotlegierung", "Vacuum Tubes & Red Alloy");
            put(de, en, "advancement.syscore.primitive_logic.description", "Bestücke deine erste Primitive LV-Logikplatine mit Elektronenröhre und Rotlegierungs-Bus.",
                    "Assemble your first Primitive LV Logic Board with vacuum tubes and red alloy buses.");
            put(de, en, "advancement.syscore.nether_precision.title", "Nether-Taktfrequenz", "Nether Clock Precision");
            put(de, en, "advancement.syscore.nether_precision.description", "Fertige einen Einfachen Prozessor mit Quarzoszillator und Glowstone-Lötpaste.",
                    "Fabricate a Simple Processor using a quartz oscillator and glowstone solder paste.");
            put(de, en, "advancement.syscore.industrial_assembly.title", "Präzisions-Endmontage", "Precision Assembly");
            put(de, en, "advancement.syscore.industrial_assembly.description", "Nimm den Montageautomaten mit Präzisionsgetrieben und LV-Steuerkonsole in Betrieb.",
                    "Build the Tier-1B Assembler with precision gearboxes and an LV control console.");
            put(de, en, "advancement.syscore.heavy_metallurgy.title", "Hochtemperatur & Elektrochemie", "High-Temp Metallurgy & Chemistry");
            put(de, en, "advancement.syscore.heavy_metallurgy.description", "Errichte Lichtbogenschmelze und Chemiereaktor aus verstärktem Obsidian-Stahl.",
                    "Construct the Arc Smelter and Chemical Reactor from reinforced obsidian-steel.");
            put(de, en, "advancement.syscore.silicon_age.title", "Das Halbleiter-Zeitalter", "The Semiconductor Age");
            put(de, en, "advancement.syscore.silicon_age.description", "Ziehe einen Silizium-Monokristall und säge deinen ersten hochreinen Silizium-Wafer.",
                    "Grow a silicon monocrystal boule and slice your first semiconductor Silicon Wafer.");
            put(de, en, "advancement.syscore.syscore_it_unlock.title", "Vernetzte Fabrik (SysCore IT)", "Networked Factory (SysCore IT)");
            put(de, en, "advancement.syscore.syscore_it_unlock.description", "Verbinde Kupfer-Datenkabel (1 Gbit/s) mit deinem ersten vollautomatischen Autocrafter.",
                    "Deploy 1 Gbps Copper Data Cables alongside your first automated Autocrafter.");
            put(de, en, "advancement.syscore.cryogenic_engineering.title", "Tiefkälte-Verfahrenstechnik", "Cryogenic Engineering");
            put(de, en, "advancement.syscore.cryogenic_engineering.description", "Baue den Kryo-Luftzerleger und HV-Schaltkreise für Edelgase und Flüssighelium.",
                    "Build the Cryogenic Air Separator and HV Circuits to harvest noble gases.");
            put(de, en, "advancement.syscore.nuclear_endgame.title", "Transurane & Kernbrut", "Transuranic Endgame");
            put(de, en, "advancement.syscore.nuclear_endgame.description", "Erbrüte und separiere dein erstes Plutonium-Pellet in der Kernbrutzelle.",
                    "Breed and reprocess your first Plutonium Pellet inside the Nuclear Breeder Cell.");
            put(de, en, "ui.syscore.autocrafter.on", "AUTO", "AUTO");
            put(de, en, "ui.syscore.autocrafter.off", "AUS", "OFF");
            put(de, en, "ui.syscore.autocrafter.zone_pattern", "1. Vorlage", "1. Pattern");
            put(de, en, "ui.syscore.autocrafter.zone_input", "2. Lager", "2. Input");
            put(de, en, "ui.syscore.autocrafter.zone_output", "3. Out", "3. Out");
            put(de, en, "ui.syscore.autocrafter.preview_valid", "Ergebnis dieser Vorlage:", "Pattern Result:");
            put(de, en, "ui.syscore.autocrafter.preview_invalid", "Ungültiges Crafting-Rezept", "Invalid Crafting Recipe");
            put(de, en, "ui.syscore.autocrafter.preview_empty", "Vorlage links einlegen (1x1–3x3)", "Place recipe pattern on left (1x1–3x3)");
            put(de, en, "ui.syscore.autocrafter.clear_pattern", "Vorlage leeren", "Clear recipe pattern");
            put(de, en, "ui.syscore.autocrafter.help_title", "Autocrafter Kurzanleitung:", "Autocrafter Quick Guide:");
            put(de, en, "ui.syscore.autocrafter.help_step1", "1. Vorlage: Rezeptmuster festlegen (wird nicht verbraucht)", "1. Pattern: Set recipe template (never consumed)");
            put(de, en, "ui.syscore.autocrafter.help_step2", "2. Lager: Rohstoffe einfüllen (Shift-Klick / Trichter)", "2. Input: Insert raw materials (Shift-Click / Hopper)");
            put(de, en, "ui.syscore.autocrafter.help_step3", "3. Out: Fertige Produkte entnehmen & AUTO schalten", "3. Out: Collect crafted items & toggle AUTO");

            put(de, en, "ui.syscore.periodic_table.title", "SysCore Periodensystem (118 Elemente)", "SysCore Periodic Table (118 Elements)");
            put(de, en, "ui.syscore.periodic_table.button", "Periodensystem", "Periodic Table");
            put(de, en, "ui.syscore.periodic_table.hint", "Maus über ein Element bewegen für Z, Schmelzpunkt, Zustand & Formen", "Hover any element for Z, melting point, state & unlocked forms");
            put(de, en, "ui.syscore.periodic_table.close", "Schließen", "Close");
            put(de, en, "ui.syscore.periodic_table.click_hint", "Klicken für Element-Details & Varianten", "Click to inspect element & variants");
            put(de, en, "ui.syscore.periodic_table.melting_point", "Schmelzpunkt:", "Melting Point:");
            put(de, en, "ui.syscore.periodic_table.state", "Zustand:", "State:");
            put(de, en, "ui.syscore.periodic_table.status_active", "[Aktiv]", "[Active]");
            put(de, en, "ui.syscore.periodic_table.status_addon", "[Add-on]", "[Add-on]");
            put(de, en, "ui.syscore.periodic_table.variants_header", "Varianten (Items / Flüssigkeiten / Gase):", "Variants (Items / Fluids / Gases):");
            put(de, en, "ui.syscore.periodic_table.count_items", "Items", "Items");
            put(de, en, "ui.syscore.periodic_table.count_fluids", "Flüssig", "Fluids");
            put(de, en, "ui.syscore.periodic_table.count_gases", "Gas", "Gases");
            put(de, en, "ui.syscore.periodic_table.cat_item", "Kategorie: Festes Item", "Category: Solid Item");
            put(de, en, "ui.syscore.periodic_table.cat_fluid", "Kategorie: Flüssigkeit", "Category: Liquid / Fluid");
            put(de, en, "ui.syscore.periodic_table.cat_gas", "Kategorie: Gas", "Category: Gas");
            put(de, en, "ui.syscore.periodic_table.variant_unlocked", "Freigeschaltet in SysCore Core", "Unlocked in SysCore Core");
            put(de, en, "ui.syscore.periodic_table.variant_vanilla", "Vanilla Minecraft", "Vanilla Minecraft");
            put(de, en, "ui.syscore.periodic_table.variant_medium", "Prozessmedium (Fluid-/Gasnetz)", "Process Medium (Fluid/Gas Network)");
            put(de, en, "ui.syscore.periodic_table.variant_addon", "Vorgemerkt für SysCore Add-ons", "Reserved for SysCore Add-ons");

            put(de, en, "ui.syscore.state.solid", "Fest", "Solid");
            put(de, en, "ui.syscore.state.liquid", "Flüssig", "Liquid");
            put(de, en, "ui.syscore.state.gas", "Gasförmig", "Gaseous");

            put(de, en, "ui.syscore.form.short.ore", "Erz", "Ore");
            put(de, en, "ui.syscore.form.short.dust", "Stb", "Dst");
            put(de, en, "ui.syscore.form.short.ingot", "Bar", "Ing");
            put(de, en, "ui.syscore.form.short.plate", "Plt", "Plt");
            put(de, en, "ui.syscore.form.short.wire", "Drt", "Wir");
            put(de, en, "ui.syscore.form.short.wafer", "Waf", "Waf");
            put(de, en, "ui.syscore.form.short.fluid", "Flü", "Fld");
            put(de, en, "ui.syscore.form.short.gas", "Gas", "Gas");

            put(de, en, "ui.syscore.form.full.ore", "Rohmaterial / Erz", "Raw Ore");
            put(de, en, "ui.syscore.form.full.dust", "Staub", "Dust");
            put(de, en, "ui.syscore.form.full.ingot", "Barren", "Ingot");
            put(de, en, "ui.syscore.form.full.plate", "Platte", "Plate");
            put(de, en, "ui.syscore.form.full.wire", "Draht", "Wire");
            put(de, en, "ui.syscore.form.full.wafer", "Halbleiter-Wafer", "Semiconductor Wafer");
            put(de, en, "ui.syscore.form.full.fluid", "Flüssige Phase", "Liquid Phase");
            put(de, en, "ui.syscore.form.full.gas", "Gasförmige Phase", "Gaseous Phase");

            // All 118 IUPAC Element & Alloy Names
            Map<String, String[]> elementNames = build118ElementNames();
            for (MaterialDefinition mat : MaterialRegistry.getInstance().getAllMaterials()) {
                String[] pair = elementNames.getOrDefault(mat.id(), new String[]{capitalize(mat.id()), capitalize(mat.id())});
                put(de, en, "material.syscore." + mat.id(), pair[0], pair[1]);
            }

            // 12 Native Elemental Ores (Block + BlockItem keys)
            Map<String, String[]> oreNames = Map.of(
                    "silver", new String[]{"Silber", "Silver"},
                    "bismuth", new String[]{"Bismut", "Bismuth"},
                    "antimony", new String[]{"Antimon", "Antimony"},
                    "platinum", new String[]{"Platin", "Platinum"},
                    "osmium", new String[]{"Osmium", "Osmium"},
                    "graphite", new String[]{"Graphit", "Graphite"},
                    "sulfur", new String[]{"Schwefel", "Sulfur"}
            );
            for (OreMaterial ore : OreMaterial.values()) {
                String[] names = oreNames.get(ore.oreId());
                if (ore.hasStoneOre()) {
                    putBlock(de, en, ore.stoneBlockId(), names[0] + "erz", names[1] + " Ore");
                }
                if (ore.hasDeepslateOre()) {
                    putBlock(de, en, ore.deepslateBlockId(), "Tiefenschiefer-" + names[0] + "erz", "Deepslate " + names[1] + " Ore");
                }
            }

            // 14 Compound Mineral Deposits + 26 Raw/Crystal/Dust Items
            Map<String, String[]> mineralNames = new LinkedHashMap<>();
            mineralNames.put("bauxite", new String[]{"Bauxit", "Bauxite"});
            mineralNames.put("cassiterite", new String[]{"Kassiterit", "Cassiterite"});
            mineralNames.put("galena", new String[]{"Galenit", "Galena"});
            mineralNames.put("sphalerite", new String[]{"Sphalerit", "Sphalerite"});
            mineralNames.put("pentlandite", new String[]{"Pentlandit", "Pentlandite"});
            mineralNames.put("ilmenite", new String[]{"Ilmenit", "Ilmenite"});
            mineralNames.put("chromite", new String[]{"Chromit", "Chromite"});
            mineralNames.put("cinnabar", new String[]{"Zinnober", "Cinnabar"});
            mineralNames.put("fluorite", new String[]{"Fluorit", "Fluorite"});
            mineralNames.put("monazite", new String[]{"Monazit", "Monazite"});
            mineralNames.put("wolframite", new String[]{"Wolframit", "Wolframite"});
            mineralNames.put("coltan", new String[]{"Coltan", "Coltan"});
            mineralNames.put("uraninite", new String[]{"Uraninit", "Uraninite"});

            for (CompoundMineral min : CompoundMineral.values()) {
                if (min.isEvaporite()) {
                    putBlock(de, en, min.stoneBlockId(), "Evaporit-Salzlagerstätte", "Evaporite Salt Deposit");
                    continue;
                }
                String[] mNames = mineralNames.get(min.mineralId());
                String deMin = mNames[0];
                String enMin = mNames[1];
                if (min.hasStoneBlock()) {
                    putBlock(de, en, min.stoneBlockId(), deMin + "erz", enMin + " Ore");
                }
                if (min.hasDeepslateBlock()) {
                    putBlock(de, en, min.deepslateBlockId(), "Tiefenschiefer-" + deMin + "erz", "Deepslate " + enMin + " Ore");
                }
                if (min.depositKind() == CompoundMineral.DepositKind.CRYSTAL_ORE) {
                    put(de, en, "item.syscore." + min.rawOrCrystalItemId(), deMin + "kristall", enMin + " Crystal");
                } else {
                    put(de, en, "item.syscore." + min.rawOrCrystalItemId(), "Roh" + deMin.toLowerCase(), "Raw " + enMin);
                }
                put(de, en, "item.syscore." + min.dustItemId(), deMin + "staub", enMin + " Dust");
            }

            // 4 Auxiliary Items & 3 Auxiliary Process Fluids
            put(de, en, "item.syscore.rock_salt", "Steinsalzkristall", "Rock Salt Crystal");
            put(de, en, "item.syscore.borax_dust", "Boraxpulver", "Borax Powder");
            put(de, en, "item.syscore.kelp_ash", "Seetang-Asche", "Kelp Ash");
            put(de, en, "item.syscore.depleted_uranium_pellet", "Abgebranntes Uran-Pellet", "Depleted Uranium Pellet");

            put(de, en, "fluid.syscore.brine", "Gesättigte Sole", "Saturated Brine");
            put(de, en, "block.syscore.brine_block", "Gesättigte Sole", "Saturated Brine");
            put(de, en, "item.syscore.brine_bucket", "Eimer mit gesättigter Sole", "Saturated Brine Bucket");

            put(de, en, "fluid.syscore.concentrated_brine", "Konzentrierte Mutterlauge", "Concentrated Bittern Brine");
            put(de, en, "block.syscore.concentrated_brine_block", "Konzentrierte Mutterlauge", "Concentrated Bittern Brine");
            put(de, en, "item.syscore.concentrated_brine_bucket", "Eimer mit konzentrierter Mutterlauge", "Concentrated Brine Bucket");

            put(de, en, "fluid.syscore.sulfuric_acid", "Schwefelsäure", "Sulfuric Acid");
            put(de, en, "block.syscore.sulfuric_acid_block", "Schwefelsäure", "Sulfuric Acid");
            put(de, en, "item.syscore.sulfuric_acid_bucket", "Schwefelsäure-Eimer", "Sulfuric Acid Bucket");

            // All 51 ChemicalElements: Blocks, Items, Fluids, Buckets & Gases
            for (ChemicalElement el : ChemicalElement.values()) {
                String eid = el.id();
                String[] baseNames = elementNames.get(eid);
                String deEl = baseNames[0];
                String enEl = baseNames[1];

                for (ElementForm form : el.registeredForms()) {
                    if (el.isVanillaOverride(form)) {
                        continue;
                    }
                    String regId = form.formatRegistryId(eid);
                    switch (form) {
                        case RAW -> put(de, en, "item.syscore." + regId, "Roh" + deEl.toLowerCase(), "Raw " + enEl);
                        case INGOT -> put(de, en, "item.syscore." + regId, deEl + "barren", enEl + " Ingot");
                        case NUGGET -> put(de, en, "item.syscore." + regId, deEl + "klumpen", enEl + " Nugget");
                        case DUST -> {
                            if ("carbon".equals(eid)) put(de, en, "item.syscore." + regId, "Graphitstaub", "Graphite Dust");
                            else put(de, en, "item.syscore." + regId, deEl + "staub", enEl + " Dust");
                        }
                        case CRYSTAL -> {
                            if ("carbon".equals(eid)) put(de, en, "item.syscore." + regId, "Graphit", "Graphite");
                            else put(de, en, "item.syscore." + regId, deEl, enEl);
                        }
                        case STORAGE_BLOCK -> {
                            if ("carbon".equals(eid)) putBlock(de, en, regId, "Graphitblock", "Block of Graphite");
                            else putBlock(de, en, regId, deEl + "block", "Block of " + enEl);
                        }
                        case RAW_BLOCK -> putBlock(de, en, regId, "Roh" + deEl.toLowerCase() + "block", "Block of Raw " + enEl);
                        case PLATE -> put(de, en, "item.syscore." + regId, deEl + "platte", enEl + " Plate");
                        case FOIL -> put(de, en, "item.syscore." + regId, deEl + "folie", enEl + " Foil");
                        case ROD -> put(de, en, "item.syscore." + regId, deEl + "stab", enEl + " Rod");
                        case GEAR -> put(de, en, "item.syscore." + regId, deEl + "zahnrad", enEl + " Gear");
                        case BOLT -> put(de, en, "item.syscore." + regId, deEl + "bolzen", enEl + " Bolt");
                        case SPRING -> put(de, en, "item.syscore." + regId, deEl + "feder", enEl + " Spring");
                        case WIRE, SPECIAL_WIRE -> put(de, en, "item.syscore." + regId, deEl + "draht", enEl + " Wire");
                        case COIL -> put(de, en, "item.syscore." + regId, deEl + "spule", enEl + " Coil");
                        case MESH -> put(de, en, "item.syscore." + regId, deEl + "gitter", enEl + " Mesh");
                        case BOULE -> put(de, en, "item.syscore." + regId, deEl + "-Monokristall (Boule)", enEl + " Monocrystal Boule");
                        case WAFER -> put(de, en, "item.syscore." + regId, deEl + "-Wafer", enEl + " Wafer");
                        case ELECTRODE -> put(de, en, "item.syscore." + regId, deEl + "elektrode", enEl + " Electrode");
                        case CATALYST -> put(de, en, "item.syscore." + regId, deEl + "-Katalysatornetz", enEl + " Catalyst Mesh");
                        case PELLET -> put(de, en, "item.syscore." + regId, deEl + "-Pellet", enEl + " Pellet");
                        case FIBER -> put(de, en, "item.syscore." + regId, deEl + "faser", enEl + " Fiber");
                        case AMPOULE -> put(de, en, "item.syscore." + regId, deEl + "-Ampulle", enEl + " Ampoule");
                        case MOLTEN -> {
                            put(de, en, "fluid.syscore." + regId, "Geschmolzenes " + deEl, "Molten " + enEl);
                            put(de, en, "block.syscore." + regId + "_block", "Geschmolzenes " + deEl, "Molten " + enEl);
                            put(de, en, "item.syscore." + regId + "_bucket", "Eimer mit geschmolzenem " + deEl, "Molten " + enEl + " Bucket");
                        }
                        case LIQUID_RT -> {
                            put(de, en, "fluid.syscore." + regId, "Flüssiges " + deEl, "Liquid " + enEl);
                            put(de, en, "block.syscore." + regId + "_block", "Flüssiges " + deEl, "Liquid " + enEl);
                            put(de, en, "item.syscore." + regId + "_bucket", "Eimer mit " + deEl, enEl + " Bucket");
                        }
                        case CRYO_LIQUID -> {
                            put(de, en, "fluid.syscore." + regId, "Kryo-Flüssig-" + deEl, "Cryogenic Liquid " + enEl);
                            put(de, en, "item.syscore." + regId + "_bucket", "Kryo-Behälter (" + deEl + ")", "Cryogenic " + enEl + " Bucket");
                        }
                        case GAS -> put(de, en, "fluid.syscore." + regId, deEl + "gas", enEl + " Gas");
                    }
                }
            }

            // Rubber Tree Blocks & Treetap
            putBlock(de, en, "rubber_log", "Gummibaumstamm", "Rubber Tree Log");
            putBlock(de, en, "rubber_resin_log", "Harzführender Gummibaumstamm", "Resin-Bearing Rubber Log");
            putBlock(de, en, "stripped_rubber_log", "Entrindeter Gummibaumstamm", "Stripped Rubber Log");
            putBlock(de, en, "rubber_wood", "Gummibaumholz", "Rubber Wood");
            putBlock(de, en, "rubber_planks", "Gummibaumbretter", "Rubber Wood Planks");
            putBlock(de, en, "rubber_leaves", "Gummibaumlaub", "Rubber Tree Leaves");
            putBlock(de, en, "rubber_sapling", "Gummibaumsetzling", "Rubber Tree Sapling");
            put(de, en, "item.syscore.treetap", "Harz-Zapfhahn", "Resin Treetap");

            // 13 Tier-0 Crafting Hand Tools
            for (T0HandTool t0 : T0HandTool.values()) {
                put(de, en, "item.syscore." + t0.id(), t0.nameDe(), t0.nameEn());
            }

            // 28 Polymer / Insulated Cable / Compound Items & 4 Polymer Fluids
            for (PolymerItem pi : PolymerItem.values()) {
                put(de, en, "item.syscore." + pi.id(), pi.nameDe(), pi.nameEn());
            }
            for (PolymerFluid pf : PolymerFluid.values()) {
                put(de, en, "fluid.syscore." + pf.id(), pf.nameDe(), pf.nameEn());
                put(de, en, "block.syscore." + pf.blockId(), pf.nameDe(), pf.nameEn());
                put(de, en, "item.syscore." + pf.bucketId(), pf.nameDe() + "-Eimer", pf.nameEn() + " Bucket");
            }

            // 84 Mechanical, Electronic, Circuit & 4-Group Progression Parts
            for (MechanicalPartRegistry.PartSpec spec : MechanicalPartRegistry.getAllPartSpecs().values()) {
                put(de, en, "item.syscore." + spec.id(), spec.nameDe(), spec.nameEn());
            }

            // 7 Industrial Alloys (All Forms + Molten Fluids & Buckets)
            for (IndustrialAlloy alloy : IndustrialAlloy.values()) {
                String deAl = alloy.nameDe();
                String enAl = alloy.nameEn();
                for (ElementForm form : alloy.forms()) {
                    String regId = alloy.formatRegistryId(form);
                    switch (form) {
                        case INGOT -> put(de, en, "item.syscore." + regId, deAl + "barren", enAl + " Ingot");
                        case NUGGET -> put(de, en, "item.syscore." + regId, deAl + "klumpen", enAl + " Nugget");
                        case DUST -> put(de, en, "item.syscore." + regId, deAl + "staub", enAl + " Dust");
                        case STORAGE_BLOCK -> putBlock(de, en, regId, deAl + "block", "Block of " + enAl);
                        case PLATE -> put(de, en, "item.syscore." + regId, deAl + "platte", enAl + " Plate");
                        case FOIL -> put(de, en, "item.syscore." + regId, deAl + "folie", enAl + " Foil");
                        case ROD -> put(de, en, "item.syscore." + regId, deAl + "stab", enAl + " Rod");
                        case GEAR -> put(de, en, "item.syscore." + regId, deAl + "zahnrad", enAl + " Gear");
                        case BOLT -> put(de, en, "item.syscore." + regId, deAl + "bolzen", enAl + " Bolt");
                        case SPRING -> put(de, en, "item.syscore." + regId, deAl + "feder", enAl + " Spring");
                        case WIRE, SPECIAL_WIRE -> put(de, en, "item.syscore." + regId, deAl + "draht", enAl + " Wire");
                        case COIL -> put(de, en, "item.syscore." + regId, deAl + "spule", enAl + " Coil");
                        case MOLTEN -> {
                            put(de, en, "fluid.syscore." + regId, "Geschmolzenes " + deAl, "Molten " + enAl);
                            put(de, en, "block.syscore." + regId + "_block", "Geschmolzenes " + deAl, "Molten " + enAl);
                            put(de, en, "item.syscore." + regId + "_bucket", "Eimer mit geschmolzenem " + deAl, "Molten " + enAl + " Bucket");
                        }
                        default -> {
                        }
                    }
                }
            }

            JsonObject deJson = toJson(de);
            JsonObject enJson = toJson(en);
            return CompletableFuture.allOf(
                    DataProvider.saveStable(cache, deJson, root.resolve("assets/syscore/lang/de_de.json")),
                    DataProvider.saveStable(cache, enJson, root.resolve("assets/syscore/lang/en_us.json"))
            );
        }

        private static void putBlock(Map<String, String> de, Map<String, String> en, String id, String deVal, String enVal) {
            put(de, en, "block.syscore." + id, deVal, enVal);
            put(de, en, "item.syscore." + id, deVal, enVal);
        }

        private static void put(Map<String, String> de, Map<String, String> en, String key, String deVal, String enVal) {
            de.put(key, deVal);
            en.put(key, enVal);
        }

        private static JsonObject toJson(Map<String, String> map) {
            JsonObject o = new JsonObject();
            map.forEach(o::addProperty);
            return o;
        }

        private static String capitalize(String s) {
            return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        private static Map<String, String[]> build118ElementNames() {
            Map<String, String[]> m = new LinkedHashMap<>();
            String[][] table = {
                    {"hydrogen", "Wasserstoff", "Hydrogen"}, {"helium", "Helium", "Helium"},
                    {"lithium", "Lithium", "Lithium"}, {"beryllium", "Beryllium", "Beryllium"},
                    {"boron", "Bor", "Boron"}, {"carbon", "Kohlenstoff", "Carbon"},
                    {"nitrogen", "Stickstoff", "Nitrogen"}, {"oxygen", "Sauerstoff", "Oxygen"},
                    {"fluorine", "Fluor", "Fluorine"}, {"neon", "Neon", "Neon"},
                    {"sodium", "Natrium", "Sodium"}, {"magnesium", "Magnesium", "Magnesium"},
                    {"aluminum", "Aluminium", "Aluminum"}, {"silicon", "Silizium", "Silicon"},
                    {"phosphorus", "Phosphor", "Phosphorus"}, {"sulfur", "Schwefel", "Sulfur"},
                    {"chlorine", "Chlor", "Chlorine"}, {"argon", "Argon", "Argon"},
                    {"potassium", "Kalium", "Potassium"}, {"calcium", "Calcium", "Calcium"},
                    {"scandium", "Scandium", "Scandium"}, {"titanium", "Titan", "Titanium"},
                    {"vanadium", "Vanadium", "Vanadium"}, {"chromium", "Chrom", "Chromium"},
                    {"manganese", "Mangan", "Manganese"}, {"iron", "Eisen", "Iron"},
                    {"cobalt", "Cobalt", "Cobalt"}, {"nickel", "Nickel", "Nickel"},
                    {"copper", "Kupfer", "Copper"}, {"zinc", "Zink", "Zinc"},
                    {"gallium", "Gallium", "Gallium"}, {"germanium", "Germanium", "Germanium"},
                    {"arsenic", "Arsen", "Arsenic"}, {"selenium", "Selen", "Selenium"},
                    {"bromine", "Brom", "Bromine"}, {"krypton", "Krypton", "Krypton"},
                    {"rubidium", "Rubidium", "Rubidium"}, {"strontium", "Strontium", "Strontium"},
                    {"yttrium", "Yttrium", "Yttrium"}, {"zirconium", "Zirconium", "Zirconium"},
                    {"niobium", "Niob", "Niobium"}, {"molybdenum", "Molybdän", "Molybdenum"},
                    {"technetium", "Technetium", "Technetium"}, {"ruthenium", "Ruthenium", "Ruthenium"},
                    {"rhodium", "Rhodium", "Rhodium"}, {"palladium", "Palladium", "Palladium"},
                    {"silver", "Silber", "Silver"}, {"cadmium", "Cadmium", "Cadmium"},
                    {"indium", "Indium", "Indium"}, {"tin", "Zinn", "Tin"},
                    {"antimony", "Antimon", "Antimony"}, {"tellurium", "Tellur", "Tellurium"},
                    {"iodine", "Iod", "Iodine"}, {"xenon", "Xenon", "Xenon"},
                    {"cesium", "Cäsium", "Cesium"}, {"barium", "Barium", "Barium"},
                    {"lanthanum", "Lanthan", "Lanthanum"}, {"cerium", "Cer", "Cerium"},
                    {"praseodymium", "Praseodym", "Praseodymium"}, {"neodymium", "Neodym", "Neodymium"},
                    {"promethium", "Promethium", "Promethium"}, {"samarium", "Samarium", "Samarium"},
                    {"europium", "Europium", "Europium"}, {"gadolinium", "Gadolinium", "Gadolinium"},
                    {"terbium", "Terbium", "Terbium"}, {"dysprosium", "Dysprosium", "Dysprosium"},
                    {"holmium", "Holmium", "Holmium"}, {"erbium", "Erbium", "Erbium"},
                    {"thulium", "Thulium", "Thulium"}, {"ytterbium", "Ytterbium", "Ytterbium"},
                    {"lutetium", "Lutetium", "Lutetium"}, {"hafnium", "Hafnium", "Hafnium"},
                    {"tantalum", "Tantal", "Tantalum"}, {"tungsten", "Wolfram", "Tungsten"},
                    {"rhenium", "Rhenium", "Rhenium"}, {"osmium", "Osmium", "Osmium"},
                    {"iridium", "Iridium", "Iridium"}, {"platinum", "Platin", "Platinum"},
                    {"gold", "Gold", "Gold"}, {"mercury", "Quecksilber", "Mercury"},
                    {"thallium", "Thallium", "Thallium"}, {"lead", "Blei", "Lead"},
                    {"bismuth", "Bismut", "Bismuth"}, {"polonium", "Polonium", "Polonium"},
                    {"astatine", "Astat", "Astatine"}, {"radon", "Radon", "Radon"},
                    {"francium", "Francium", "Francium"}, {"radium", "Radium", "Radium"},
                    {"actinium", "Actinium", "Actinium"}, {"thorium", "Thorium", "Thorium"},
                    {"protactinium", "Protactinium", "Protactinium"}, {"uranium", "Uran", "Uranium"},
                    {"neptunium", "Neptunium", "Neptunium"}, {"plutonium", "Plutonium", "Plutonium"},
                    {"americium", "Americium", "Americium"}, {"curium", "Curium", "Curium"},
                    {"berkelium", "Berkelium", "Berkelium"}, {"californium", "Californium", "Californium"},
                    {"einsteinium", "Einsteinium", "Einsteinium"}, {"fermium", "Fermium", "Fermium"},
                    {"mendelevium", "Mendelevium", "Mendelevium"}, {"nobelium", "Nobelium", "Nobelium"},
                    {"lawrencium", "Lawrencium", "Lawrencium"}, {"rutherfordium", "Rutherfordium", "Rutherfordium"},
                    {"dubnium", "Dubnium", "Dubnium"}, {"seaborgium", "Seaborgium", "Seaborgium"},
                    {"bohrium", "Bohrium", "Bohrium"}, {"hassium", "Hassium", "Hassium"},
                    {"meitnerium", "Meitnerium", "Meitnerium"}, {"darmstadtium", "Darmstadtium", "Darmstadtium"},
                    {"roentgenium", "Roentgenium", "Roentgenium"}, {"copernicium", "Copernicium", "Copernicium"},
                    {"nihonium", "Nihonium", "Nihonium"}, {"flerovium", "Flerovium", "Flerovium"},
                    {"moscovium", "Moscovium", "Moscovium"}, {"livermorium", "Livermorium", "Livermorium"},
                    {"tennessine", "Tenness", "Tennessine"}, {"oganesson", "Oganesson", "Oganesson"},
                    {"steel", "Stahl", "Steel"}, {"bronze", "Bronze", "Bronze"},
                    {"brass", "Messing", "Brass"}, {"cupronickel", "Kupfernickel", "Cupronickel"},
                    {"soldering_alloy", "Lötlegierung", "Soldering Alloy"},
                    {"osmiridium", "Osmiridium", "Osmiridium"},
                    {"red_alloy", "Rotlegierung", "Red Alloy"}
            };
            for (String[] row : table) {
                m.put(row[0], new String[]{row[1], row[2]});
            }
            return m;
        }

        @Override
        public String getName() {
            return "SysCore Bilingual Localization";
        }
    }
}
