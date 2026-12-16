package de.mts.syscore.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.material.MaterialDefinition;
import de.mts.syscore.core.material.MaterialRegistry;
import de.mts.syscore.registry.element.ChemicalElement;
import de.mts.syscore.registry.element.ElementCategory;
import de.mts.syscore.registry.element.ElementForm;
import de.mts.syscore.registry.element.ElementRegistry;
import de.mts.syscore.registry.element.FluidUnits;
import de.mts.syscore.registry.element.HazardFlag;
import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.element.SmeltingTier;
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
import java.util.concurrent.CompletableFuture;

/**
 * Complete NeoForge {@code runData} generator suite for SysCore Core:
 * 1. Client Blockstates, Models & Item Definitions (zero flat runtime tinting on element items)
 * 2. Worldgen ConfiguredFeatures, PlacedFeatures & NeoForge BiomeModifiers (7 base + 5 biome boosts)
 * 3. Block Loot Tables (Silk Touch, Fortune Ore Drops, Uniform Multi-Drops, Explosion Decay)
 * 4. Common {@code c:} Block/Item/Fluid Tags (with UK {@code aluminium} aliases & hazard tags)
 * 5. Element Compression, Smelting/Blasting & All 19 Data-Driven Machine Processing Chains
 * 6. Complete Bilingual Localization ({@code en_us.json} & {@code de_de.json} with 100% key parity).
 */
public final class SysCoreDataGenerators {

    private static final List<String> CORE_MACHINE_BLOCKS = List.of(
            "universal_cable_400v", "copper_data_cable", "basic_fluid_pipe",
            "basic_network_switch", "fe_converter",
            "crusher", "plate_bender", "wiremill", "electric_furnace", "assembler",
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

            // Container items: empty_ampoule (pre-baked JAPPA PNG) & gas_canister (2-layer reusable DataComponent window)
            futures.add(saveGeneratedItemModel(cache, "empty_ampoule"));
            futures.add(saveSimpleClientItem(cache, "empty_ampoule", "syscore:item/empty_ampoule"));
            futures.add(saveGasCanisterClientItem(cache));

            // 12 Native Elemental Ore blocks
            for (OreMaterial ore : OreMaterial.values()) {
                if (ore.hasStoneOre()) {
                    futures.addAll(saveCubeBlockAssets(cache, ore.stoneBlockId()));
                }
                if (ore.hasDeepslateOre()) {
                    futures.addAll(saveCubeBlockAssets(cache, ore.deepslateBlockId()));
                }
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

        private List<CompletableFuture<?>> saveCubeBlockAssets(CachedOutput cache, String blockId) {
            JsonObject bs = new JsonObject();
            JsonObject variants = new JsonObject();
            JsonObject def = new JsonObject();
            def.addProperty("model", "syscore:block/" + blockId);
            variants.add("", def);
            bs.add("variants", variants);

            JsonObject blockModel = new JsonObject();
            blockModel.addProperty("parent", "minecraft:block/cube_all");
            JsonObject tex = new JsonObject();
            tex.addProperty("all", "syscore:block/" + blockId);
            blockModel.add("textures", tex);

            return List.of(
                    DataProvider.saveStable(cache, bs, root.resolve("assets/syscore/blockstates/" + blockId + ".json")),
                    DataProvider.saveStable(cache, blockModel, root.resolve("assets/syscore/models/block/" + blockId + ".json")),
                    saveSimpleClientItem(cache, blockId, "syscore:block/" + blockId)
            );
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
            JsonArray overworldFeatures = new JsonArray();

            for (OreMaterial ore : OreMaterial.values()) {
                OreMaterial.WorldgenRule base = ore.baseWorldgen();
                futures.add(saveConfiguredOreFeature(cache, base.featureId(), ore, base.veinSize(), base.airDiscardChance()));
                futures.add(savePlacedOreFeature(cache, base.featureId(), base.countPerChunk(), base.distribution(), base.minY(), base.maxY()));
                overworldFeatures.add("syscore:" + base.featureId());

                for (OreMaterial.BiomeBoostRule boost : ore.biomeBoosts()) {
                    futures.add(saveConfiguredOreFeature(cache, boost.featureId(), ore, boost.veinSize(), boost.airDiscardChance()));
                    futures.add(savePlacedOreFeature(cache, boost.featureId(), boost.countPerChunk(), boost.distribution(), boost.minY(), boost.maxY()));

                    // Split #tag selectors vs direct biome IDs so every HolderSet JSON is 100% valid
                    List<String> tagSelectors = boost.biomeSelectors().stream().filter(s -> s.startsWith("#")).toList();
                    List<String> directBiomes = boost.biomeSelectors().stream().filter(s -> !s.startsWith("#")).toList();

                    int tagIdx = 0;
                    for (String tagSel : tagSelectors) {
                        String suffix = tagSelectors.size() > 1 ? "_tag" + (++tagIdx) : (directBiomes.isEmpty() ? "" : "_tag");
                        JsonObject bm = new JsonObject();
                        bm.addProperty("type", "neoforge:add_features");
                        bm.addProperty("biomes", tagSel);
                        bm.addProperty("features", "syscore:" + boost.featureId());
                        bm.addProperty("step", "underground_ores");
                        futures.add(DataProvider.saveStable(cache, bm,
                                root.resolve("data/syscore/neoforge/biome_modifier/add_" + boost.featureId() + suffix + ".json")));
                    }

                    if (!directBiomes.isEmpty()) {
                        String suffix = tagSelectors.isEmpty() ? "" : "_biomes";
                        JsonObject bm = new JsonObject();
                        bm.addProperty("type", "neoforge:add_features");
                        if (directBiomes.size() == 1) {
                            bm.addProperty("biomes", directBiomes.get(0));
                        } else {
                            JsonArray arr = new JsonArray();
                            directBiomes.forEach(arr::add);
                            bm.add("biomes", arr);
                        }
                        bm.addProperty("features", "syscore:" + boost.featureId());
                        bm.addProperty("step", "underground_ores");
                        futures.add(DataProvider.saveStable(cache, bm,
                                root.resolve("data/syscore/neoforge/biome_modifier/add_" + boost.featureId() + suffix + ".json")));
                    }
                }
            }

            // Master Overworld BiomeModifier for all 7 Native Elemental Ores
            JsonObject overworldBm = new JsonObject();
            overworldBm.addProperty("type", "neoforge:add_features");
            overworldBm.addProperty("biomes", "#minecraft:is_overworld");
            overworldBm.add("features", overworldFeatures);
            overworldBm.addProperty("step", "underground_ores");
            futures.add(DataProvider.saveStable(cache, overworldBm,
                    root.resolve("data/syscore/neoforge/biome_modifier/add_native_overworld_ores.json")));

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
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
            return "SysCore Native Ore Worldgen";
        }
    }

    // =========================================================================
    // 3. Loot Tables (Silk Touch, Fortune, Multi-Drop & Storage Blocks)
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

        private CompletableFuture<?> saveOreLootTable(
                CachedOutput cache, String blockId, String dropItemId, int minCount, int maxCount
        ) {
            JsonObject lt = new JsonObject();
            lt.addProperty("type", "minecraft:block");

            JsonObject silkChild = new JsonObject();
            silkChild.addProperty("type", "minecraft:item");
            silkChild.addProperty("name", "syscore:" + blockId);
            JsonArray silkConds = new JsonArray();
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
            silkConds.add(matchTool);
            silkChild.add("conditions", silkConds);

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

            List<CompletableFuture<?>> futures = new ArrayList<>();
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

            // Container crafting recipes
            futures.add(saveShaped(cache, "gas_canister", List.of(" C ", "IGI", "III"),
                    Map.of("C", "minecraft:copper_ingot", "I", "minecraft:iron_ingot", "G", "minecraft:glass_pane"),
                    "syscore:gas_canister", 2));
            futures.add(saveShaped(cache, "empty_ampoule", List.of(" G ", "G G", " G "),
                    Map.of("G", "minecraft:glass_pane"), "syscore:empty_ampoule", 4));

            // 1. Native Elemental Ore Smelting & Blasting
            for (OreMaterial ore : OreMaterial.values()) {
                String outId = ElementRegistry.resolveItemId(ore.element(), ore.smeltedForm());
                SmeltingTier tier = ore.element().smeltingTier();
                boolean allowFurnace = tier == SmeltingTier.FURNACE || !ore.isMetallic();
                boolean allowBlast = allowFurnace
                        || tier == SmeltingTier.BLAST_ONLY
                        || (tier == SmeltingTier.ARC_FURNACE && !ElementRegistry.requireArcFurnaceForRefractories);

                List<String> oreInputs = new ArrayList<>();
                if (ore.hasStoneOre()) oreInputs.add(ore.stoneBlockId());
                if (ore.hasDeepslateOre()) oreInputs.add(ore.deepslateBlockId());

                for (String oreBlock : oreInputs) {
                    if (allowFurnace) {
                        futures.add(saveCooking(cache, "smelt_" + oreBlock, "minecraft:smelting",
                                "syscore:" + oreBlock, outId, ore.smeltXp(), 200));
                    }
                    if (allowBlast) {
                        int blastTicks = allowFurnace ? 100 : 200;
                        futures.add(saveCooking(cache, "blast_" + oreBlock, "minecraft:blasting",
                                "syscore:" + oreBlock, outId, ore.smeltXp(), blastTicks));
                    }
                    // Machine Rule 1a: Pulverizer 1x ORE -> 2x DUST (2000 FE, 100t)
                    if (ore.element().has(ElementForm.DUST)) {
                        String dustId = ElementRegistry.resolveItemId(ore.element(), ElementForm.DUST);
                        futures.add(saveMachineRecipe(cache, "pulverizer/" + oreBlock + "_to_dust", "pulverizer",
                                List.of(entry("syscore:" + oreBlock, 1)), List.of(),
                                List.of(entry(dustId, 2)), List.of(), 2000, 100));
                    }
                }
            }

            // 2. Iterative 51-Element Compression, Vanilla Smelting/Blasting & All 19 Machine Rules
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

                // Vanilla Smelting / Blasting for RAW & DUST -> INGOT
                if (el.has(ElementForm.INGOT)) {
                    String ingotId = ElementRegistry.resolveItemId(el, ElementForm.INGOT);
                    SmeltingTier tier = el.smeltingTier();
                    float xp = OreMaterial.byElement(el).map(OreMaterial::smeltXp).orElse(0.7f);
                    boolean allowFurnace = tier == SmeltingTier.FURNACE;
                    boolean allowBlast = allowFurnace
                            || tier == SmeltingTier.BLAST_ONLY
                            || (tier == SmeltingTier.ARC_FURNACE
                                && !ElementRegistry.requireArcFurnaceForRefractories
                                && OreMaterial.byElement(el).isPresent());
                    int blastTicks = allowFurnace ? 100 : 200;

                    if (el.has(ElementForm.RAW) && !(el.isVanillaOverride(ElementForm.RAW) && el.isVanillaOverride(ElementForm.INGOT))) {
                        String rawId = ElementRegistry.resolveItemId(el, ElementForm.RAW);
                        if (allowFurnace) {
                            futures.add(saveCooking(cache, "smelt_raw_" + eid, "minecraft:smelting", rawId, ingotId, xp, 200));
                        }
                        if (allowBlast) {
                            futures.add(saveCooking(cache, "blast_raw_" + eid, "minecraft:blasting", rawId, ingotId, xp, blastTicks));
                        }
                    }
                    if (el.has(ElementForm.DUST)) {
                        String dustId = ElementRegistry.resolveItemId(el, ElementForm.DUST);
                        if (allowFurnace) {
                            futures.add(saveCooking(cache, "smelt_" + eid + "_dust", "minecraft:smelting", dustId, ingotId, xp, 200));
                        }
                        if (allowBlast) {
                            futures.add(saveCooking(cache, "blast_" + eid + "_dust", "minecraft:blasting", dustId, ingotId, xp, blastTicks));
                        }
                    }
                }

                // --- Data-Driven Machine Processing Matrix (19 Rules) ---
                // Rule 1b: Pulverizer (DUST + RAW): 3x RAW -> 4x DUST (2000 FE, 100t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.RAW)) {
                    futures.add(saveMachineRecipe(cache, "pulverizer/raw_" + eid + "_to_dust", "pulverizer",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.RAW), 3)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.DUST), 4)), List.of(), 2000, 100));
                }

                // Rule 2: Pulverizer (DUST + INGOT/PLATE/CRYSTAL): 1x -> 1x DUST (1200 FE, 60t)
                if (el.has(ElementForm.DUST)) {
                    String dustId = ElementRegistry.resolveItemId(el, ElementForm.DUST);
                    for (ElementForm srcForm : List.of(ElementForm.INGOT, ElementForm.PLATE, ElementForm.CRYSTAL)) {
                        if (el.has(srcForm)) {
                            futures.add(saveMachineRecipe(cache,
                                    "pulverizer/" + eid + "_" + srcForm.name().toLowerCase() + "_to_dust", "pulverizer",
                                    List.of(entry(ElementRegistry.resolveItemId(el, srcForm), 1)), List.of(),
                                    List.of(entry(dustId, 1)), List.of(), 1200, 60));
                        }
                    }
                }

                // Rule 3: Induction Smelter / Arc (MOLTEN + INGOT/DUST): 1x -> 144 mB MOLTEN (energy scales with meltingPointK)
                if (el.has(ElementForm.MOLTEN)) {
                    String moltenId = ElementRegistry.resolveFluidId(el, ElementForm.MOLTEN);
                    int meltFe = Math.max(1200, el.phaseTransitionK() * 2);
                    String smelterMachine = el.smeltingTier() == SmeltingTier.ARC_FURNACE ? "arc_furnace" : "induction_smelter";
                    for (ElementForm srcForm : List.of(ElementForm.INGOT, ElementForm.DUST)) {
                        if (el.has(srcForm)) {
                            futures.add(saveMachineRecipe(cache,
                                    smelterMachine + "/melt_" + eid + "_" + srcForm.name().toLowerCase(), smelterMachine,
                                    List.of(entry(ElementRegistry.resolveItemId(el, srcForm), 1)), List.of(),
                                    List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB)), meltFe, 80));
                        }
                    }

                    // Rule 4: Fluid Caster (MOLTEN -> INGOT/PLATE 144 mB, ROD 72 mB, GEAR 576 mB; 800 FE, 40t)
                    if (el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_ingot", "fluid_caster",
                                List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.PLATE)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_plate", "fluid_caster",
                                List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.ROD)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_rod", "fluid_caster",
                                List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB / 2)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 1)), List.of(), 800, 40));
                    }
                    if (el.has(ElementForm.GEAR)) {
                        futures.add(saveMachineRecipe(cache, "fluid_caster/cast_" + eid + "_gear", "fluid_caster",
                                List.of(), List.of(entry(moltenId, FluidUnits.INGOT_MB * 4)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.GEAR), 1)), List.of(), 800, 40));
                    }
                }

                // Rule 5: Rolling Mill (INGOT + PLATE): 1x INGOT -> 1x PLATE (1600 FE, 80t)
                if (el.has(ElementForm.INGOT) && el.has(ElementForm.PLATE)) {
                    futures.add(saveMachineRecipe(cache, "rolling_mill/" + eid + "_plate", "rolling_mill",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(), 1600, 80));
                }

                // Rule 6: Rolling Mill (PLATE + FOIL): 1x PLATE -> 4x FOIL (1200 FE, 60t)
                if (el.has(ElementForm.PLATE) && el.has(ElementForm.FOIL)) {
                    futures.add(saveMachineRecipe(cache, "rolling_mill/" + eid + "_foil", "rolling_mill",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.FOIL), 4)), List.of(), 1200, 60));
                }

                // Rule 7: Metal Former (INGOT + ROD): 1x INGOT -> 2x ROD (1400 FE, 70t)
                if (el.has(ElementForm.INGOT) && el.has(ElementForm.ROD)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_rod", "metal_former",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 2)), List.of(), 1400, 70));
                } else if (!el.has(ElementForm.INGOT) && el.has(ElementForm.PLATE) && el.has(ElementForm.ROD)) {
                    // Nonmetal Carbon rod from Carbon plate
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_rod", "metal_former",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 2)), List.of(), 1400, 70));
                }

                // Rule 8: Metal Former (ROD -> 4x BOLT / 1x SPRING; 1000 FE, 50t)
                if (el.has(ElementForm.ROD) && el.has(ElementForm.BOLT)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_bolt", "metal_former",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.BOLT), 4)), List.of(), 1000, 50));
                }
                if (el.has(ElementForm.ROD) && el.has(ElementForm.SPRING)) {
                    futures.add(saveMachineRecipe(cache, "metal_former/" + eid + "_spring", "metal_former",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.SPRING), 1)), List.of(), 1000, 50));
                }

                // Rule 9: Assembler (4x PLATE + 1x ROD -> 1x GEAR; 2400 FE, 100t)
                if (el.has(ElementForm.PLATE) && el.has(ElementForm.ROD) && el.has(ElementForm.GEAR)) {
                    futures.add(saveMachineRecipe(cache, "assembler/" + eid + "_gear", "assembler",
                            List.of(
                                    entry(ElementRegistry.resolveItemId(el, ElementForm.PLATE), 4),
                                    entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 1)
                            ), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.GEAR), 1)), List.of(), 2400, 100));
                }

                // Rule 10, 11, 12: Wiremill, Coiler, Weaving Press
                var wfOpt = el.wireForm();
                if (wfOpt.isPresent()) {
                    ElementForm wf = wfOpt.get();
                    String wireId = ElementRegistry.resolveItemId(el, wf);
                    if (el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "wiremill/" + eid + "_wire", "wiremill",
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                                List.of(entry(wireId, 2)), List.of(), 1600, 80));
                    }
                    if (el.has(ElementForm.COIL)) {
                        futures.add(saveMachineRecipe(cache, "coiler/" + eid + "_coil", "coiler",
                                List.of(entry(wireId, 8), entry("syscore:iron_rod", 1)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.COIL), 1)), List.of(), 2000, 100));
                    }
                    if (el.has(ElementForm.MESH)) {
                        futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_mesh", "weaving_press",
                                List.of(entry(wireId, 4)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.MESH), 1)), List.of(), 2000, 80));
                    }
                    if (el.has(ElementForm.CATALYST)) {
                        futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_catalyst_mesh", "weaving_press",
                                List.of(entry(wireId, 4)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.CATALYST), 1)), List.of(), 2000, 80));
                    }
                } else if (el.has(ElementForm.MESH) && el.has(ElementForm.ROD)) {
                    // Iron mesh from 4x iron_rod when element uses rods instead of power wire
                    futures.add(saveMachineRecipe(cache, "weaving_press/" + eid + "_mesh", "weaving_press",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ROD), 4)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.MESH), 1)), List.of(), 2000, 80));
                }

                // Rule 13: Compactor / Sinter (1x DUST -> 2x PELLET; 1800 FE, 90t) + Refractory Sintering (2x PELLET -> 1x INGOT)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.PELLET)) {
                    String pelletId = ElementRegistry.resolveItemId(el, ElementForm.PELLET);
                    futures.add(saveMachineRecipe(cache, "compactor/" + eid + "_pellet", "compactor",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.DUST), 1)), List.of(),
                            List.of(entry(pelletId, 2)), List.of(), 1800, 90));
                    if (el.smeltingTier() == SmeltingTier.ARC_FURNACE && el.has(ElementForm.INGOT)) {
                        futures.add(saveMachineRecipe(cache, "arc_furnace/sinter_" + eid + "_ingot", "arc_furnace",
                                List.of(entry(pelletId, 2), entry("syscore:carbon_electrode", 1)), List.of(),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.INGOT), 1)), List.of(),
                                Math.max(4000, el.phaseTransitionK() * 2), 160));
                    }
                }

                // Rule 14: Compactor / Sinter (4x DUST -> 1x ELECTRODE; 3200 FE, 120t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.ELECTRODE)) {
                    futures.add(saveMachineRecipe(cache, "compactor/" + eid + "_electrode", "compactor",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.DUST), 4)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.ELECTRODE), 1)), List.of(), 3200, 120));
                }

                // Rule 15: Extruder (2x DUST -> 4x FIBER; 2400 FE, 100t)
                if (el.has(ElementForm.DUST) && el.has(ElementForm.FIBER)) {
                    futures.add(saveMachineRecipe(cache, "extruder/" + eid + "_fiber", "extruder",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.DUST), 2)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.FIBER), 4)), List.of(), 2400, 100));
                }

                // Rule 16: Crystal Grower (576 mB MOLTEN -> 1x BOULE; 16000 FE, 400t)
                if (el.has(ElementForm.MOLTEN) && el.has(ElementForm.BOULE)) {
                    futures.add(saveMachineRecipe(cache, "crystal_grower/" + eid + "_boule", "crystal_grower",
                            List.of(), List.of(entry(ElementRegistry.resolveFluidId(el, ElementForm.MOLTEN), FluidUnits.INGOT_MB * 4)),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.BOULE), 1)), List.of(), 16000, 400));
                }

                // Rule 17: Precision Saw (1x BOULE -> 8x WAFER; 4000 FE, 160t)
                if (el.has(ElementForm.BOULE) && el.has(ElementForm.WAFER)) {
                    futures.add(saveMachineRecipe(cache, "precision_saw/" + eid + "_wafer", "precision_saw",
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.BOULE), 1)), List.of(),
                            List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.WAFER), 8)), List.of(), 4000, 160));
                }

                // Rule 18: Fluid Bottler (250 mB LIQUID_RT/MOLTEN + 1x empty_ampoule -> 1x AMPOULE; 600 FE, 30t)
                if (el.has(ElementForm.AMPOULE)) {
                    ElementForm srcFluidForm = el.has(ElementForm.LIQUID_RT) ? ElementForm.LIQUID_RT
                            : (el.has(ElementForm.MOLTEN) ? ElementForm.MOLTEN : null);
                    if (srcFluidForm != null) {
                        futures.add(saveMachineRecipe(cache, "fluid_bottler/" + eid + "_ampoule", "fluid_bottler",
                                List.of(entry("syscore:empty_ampoule", 1)),
                                List.of(entry(ElementRegistry.resolveFluidId(el, srcFluidForm), FluidUnits.AMPOULE_MB)),
                                List.of(entry(ElementRegistry.resolveItemId(el, ElementForm.AMPOULE), 1)), List.of(), 600, 30));
                    }
                }

                // Rule 19: Cryo Condenser (1000 mB GAS <-> 100 mB CRYO_LIQUID; 4800 FE, 100t)
                if (el.has(ElementForm.GAS) && el.has(ElementForm.CRYO_LIQUID)) {
                    String gasFluid = ElementRegistry.resolveFluidId(el, ElementForm.GAS);
                    String cryoFluid = ElementRegistry.resolveFluidId(el, ElementForm.CRYO_LIQUID);
                    int cryoMb = FluidUnits.BUCKET_MB / FluidUnits.GAS_TO_CRYO_RATIO; // 100 mB
                    futures.add(saveMachineRecipe(cache, "cryo_condenser/condense_" + eid, "cryo_condenser",
                            List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)),
                            List.of(), List.of(entry(cryoFluid, cryoMb)), 4800, 100));
                    futures.add(saveMachineRecipe(cache, "cryo_condenser/evaporate_" + eid, "cryo_condenser",
                            List.of(), List.of(entry(cryoFluid, cryoMb)),
                            List.of(), List.of(entry(gasFluid, FluidUnits.BUCKET_MB)), 1200, 40));
                }
            }

            // 3. Starter Reference Processing Chains (Section 4.3)
            // Silicon Semiconductor Chain: minecraft:quartz + syscore:graphite_dust -> syscore:silicon_dust
            futures.add(saveMachineRecipe(cache, "arc_furnace/quartz_carbothermic_silicon", "arc_furnace",
                    List.of(entry("minecraft:quartz", 2), entry("syscore:graphite_dust", 1)), List.of(),
                    List.of(entry("syscore:silicon_dust", 2)), List.of(), 3200, 120));

            // Carbon Plate compaction from Graphite Dust
            futures.add(saveMachineRecipe(cache, "compactor/carbon_plate_from_graphite_dust", "compactor",
                    List.of(entry("syscore:graphite_dust", 2)), List.of(),
                    List.of(entry("syscore:carbon_plate", 1)), List.of(), 1800, 80));

            // Air Separation Starter Chain: 780 mB N2 + 210 mB O2 + 10 mB Ar (+ Tier-2 trace noble gas distillation)
            futures.add(saveMachineRecipe(cache, "air_separator/atmospheric_air_separation", "air_separator",
                    List.of(), List.of(),
                    List.of(), List.of(
                            entry("syscore:nitrogen_gas", 780),
                            entry("syscore:oxygen_gas", 210),
                            entry("syscore:argon_gas", 10)
                    ), 3600, 100));
            futures.add(saveMachineRecipe(cache, "air_separator/noble_gas_trace_distillation", "air_separator",
                    List.of(), List.of(entry("syscore:liquid_argon", 100)),
                    List.of(), List.of(
                            entry("syscore:neon_gas", 180),
                            entry("syscore:helium_gas", 50),
                            entry("syscore:krypton_gas", 15),
                            entry("syscore:xenon_gas", 5)
                    ), 6400, 160));

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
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
            out.add(saveShaped(cache, packRecipeName, List.of("###", "###", "###"), Map.of("#", smallId), largeId, 1));
            out.add(saveShapeless(cache, unpackRecipeName, List.of(largeId), smallId, 9));
        }

        private CompletableFuture<?> saveShaped(
                CachedOutput cache, String name, List<String> pattern, Map<String, String> keys, String resultId, int count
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

        private static JsonObject entry(String id, int amount) {
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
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
            put(de, en, "itemGroup.syscore.ores", "SysCore Gediegene Erze", "SysCore Native Ores");

            put(de, en, "block.syscore.universal_cable_400v", "Universalkabel 400V (3-Phasen)", "Universal Cable 400V (3-Phase)");
            put(de, en, "block.syscore.copper_data_cable", "Kupfer-Datenkabel (1 Gbit/s)", "Copper Data Cable (1 Gbps)");
            put(de, en, "block.syscore.basic_fluid_pipe", "Basis-Fluidrohr", "Basic Fluid Pipe");
            put(de, en, "block.syscore.basic_network_switch", "Basis-Netzwerkswitch (6-Port)", "Basic Network Switch (6-Port)");
            put(de, en, "block.syscore.fe_converter", "FE-zu-400V-Umrichter", "FE-to-400V Converter");
            put(de, en, "block.syscore.crusher", "Brecher (Tier 1)", "Crusher (Tier 1)");
            put(de, en, "block.syscore.plate_bender", "Plattenbieger (Tier 1)", "Plate Bender (Tier 1)");
            put(de, en, "block.syscore.wiremill", "Drahtzieherei (Tier 1)", "Wiremill (Tier 1)");
            put(de, en, "block.syscore.electric_furnace", "Elektroofen (Tier 1)", "Electric Furnace (Tier 1)");
            put(de, en, "block.syscore.assembler", "Montageautomat (Tier 1)", "Assembler (Tier 1)");
            put(de, en, "block.syscore.extended_workbench", "Erweiterte Werkbank", "Extended Workbench");
            put(de, en, "block.syscore.autocrafter", "Autocrafter", "Autocrafter");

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
            put(de, en, "ui.syscore.manual.prev", "Zurück", "Previous");
            put(de, en, "ui.syscore.manual.next", "Weiter", "Next");

            put(de, en, "diagnostic.syscore.power_ok", "Stromnetz OK: %s V | %s A | %s Hz", "Power OK: %s V | %s A | %s Hz");
            put(de, en, "diagnostic.syscore.data_ok", "Datennetz OK: %s / %s Mbit/s | Latenz %s ms | VLAN %s", "Data OK: %s / %s Mbps | Latency %s ms | VLAN %s");
            put(de, en, "diagnostic.syscore.bandwidth_overload", "BANDBREITEN-ÜBERLAST: %s / %s Mbit/s — Geräte ausgeblendet!", "BANDWIDTH OVERLOAD: %s / %s Mbps — Downstream devices dropped!");
            put(de, en, "diagnostic.syscore.cable_split", "KABEL-ABZWEIGFEHLER: Datenkabel sind Punkt-zu-Punkt. Nutze einen Switch!", "CABLE SPLIT ERROR: Data cables are point-to-point. Use a Switch!");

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
            put(de, en, "ui.syscore.autocrafter.on", "AUTO", "AUTO");
            put(de, en, "ui.syscore.autocrafter.off", "AUS", "OFF");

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
                    {"brass", "Messing", "Brass"}, {"cupronickel", "Kupfernickel", "Cupronickel"}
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
