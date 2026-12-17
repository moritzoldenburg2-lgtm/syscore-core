package de.mts.syscore.core.recipe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.mts.syscore.core.machine.ProcessMachineType;
import de.mts.syscore.core.machine.Tier1MachineType;
import de.mts.syscore.registry.element.OreMaterial;
import de.mts.syscore.registry.mineral.CompoundMineral;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Pure-Java (zero Minecraft/NeoForge imports) unified recipe & sourcing catalog powering:
 * <ul>
 *     <li>The Dedicated-Server-safe In-Game {@code SysCoreRecipeBrowserScreen} (via {@code assets/syscore/recipe_catalog.json})</li>
 *     <li>{@code SysCoreJeiBridge} and {@code SysCoreEmiBridge} across all 11 SysCore Tier-1 & Process workstations</li>
 *     <li>Headless JUnit reachability and UI verification tests</li>
 * </ul>
 */
public final class RecipeCatalogService {

    public static final String CATALOG_RESOURCE_PATH = "/assets/syscore/recipe_catalog.json";

    public static final List<String> ALL_SYSCORE_WORKSTATIONS = List.of(
            "syscore:crusher",
            "syscore:plate_bender",
            "syscore:wiremill",
            "syscore:electric_furnace",
            "syscore:assembler",
            "syscore:wood_extractor",
            "syscore:arc_smelter",
            "syscore:fluid_caster",
            "syscore:electrolyzer",
            "syscore:chemical_reactor",
            "syscore:cryo_separator",
            "syscore:nuclear_cell"
    );

    public record StackEntry(String id, String tag, int amount) {
        public StackEntry {
            Objects.requireNonNull(id, "id");
            tag = tag == null ? "" : tag;
        }

        public StackEntry(String id, int amount) {
            this(id, "", amount);
        }
    }

    public record CatalogEntry(
            String recipeId,
            String kind,
            String workstationId,
            String subProcessId,
            List<StackEntry> itemInputs,
            List<StackEntry> fluidInputs,
            List<StackEntry> itemOutputs,
            List<StackEntry> fluidOutputs,
            int energyFe,
            int ticks
    ) {
        public CatalogEntry {
            Objects.requireNonNull(recipeId, "recipeId");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(workstationId, "workstationId");
            Objects.requireNonNull(subProcessId, "subProcessId");
            itemInputs = List.copyOf(itemInputs);
            fluidInputs = List.copyOf(fluidInputs);
            itemOutputs = List.copyOf(itemOutputs);
            fluidOutputs = List.copyOf(fluidOutputs);
        }
    }

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static volatile RecipeCatalogService defaultInstance;

    private final List<CatalogEntry> allEntries;
    private final Map<String, List<CatalogEntry>> producingIndex = new LinkedHashMap<>();
    private final Map<String, List<CatalogEntry>> consumingIndex = new LinkedHashMap<>();
    private final Map<String, List<CatalogEntry>> workstationIndex = new LinkedHashMap<>();

    public RecipeCatalogService(List<CatalogEntry> entries) {
        List<CatalogEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(CatalogEntry::workstationId).thenComparing(CatalogEntry::recipeId));
        this.allEntries = Collections.unmodifiableList(sorted);

        for (CatalogEntry entry : this.allEntries) {
            workstationIndex.computeIfAbsent(normalizeWorkstation(entry.workstationId()), k -> new ArrayList<>()).add(entry);

            Set<String> producedIds = new LinkedHashSet<>();
            for (StackEntry out : entry.itemOutputs()) {
                for (String key : expandLookupKeys(out.id())) {
                    if (producedIds.add(key)) {
                        producingIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
                    }
                }
            }
            for (StackEntry out : entry.fluidOutputs()) {
                for (String key : expandLookupKeys(out.id())) {
                    if (producedIds.add(key)) {
                        producingIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
                    }
                }
            }

            Set<String> consumedIds = new LinkedHashSet<>();
            for (StackEntry in : entry.itemInputs()) {
                for (String key : expandLookupKeys(in.id())) {
                    if (consumedIds.add(key)) {
                        consumingIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
                    }
                }
            }
            for (StackEntry in : entry.fluidInputs()) {
                for (String key : expandLookupKeys(in.id())) {
                    if (consumedIds.add(key)) {
                        consumingIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
                    }
                }
            }
        }
    }

    /**
     * Expands bucket/fluid alias keys so clicking {@code syscore:molten_silver_bucket} or {@code syscore:molten_silver}
     * finds both bucket and fluid machine recipes seamlessly.
     */
    private static List<String> expandLookupKeys(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return List.of();
        }
        String norm = rawId.contains(":") ? rawId : ("syscore:" + rawId);
        List<String> keys = new ArrayList<>(3);
        keys.add(norm);
        if (norm.endsWith("_bucket") && norm.startsWith("syscore:")) {
            keys.add(norm.substring(0, norm.length() - "_bucket".length()));
        } else if (norm.startsWith("syscore:") && (norm.contains("molten_") || norm.contains("liquid_")
                || norm.contains("brine") || norm.contains("acid") || norm.contains("raw_latex"))) {
            keys.add(norm + "_bucket");
        } else if ("minecraft:water".equals(norm)) {
            keys.add("minecraft:water_bucket");
        } else if ("minecraft:water_bucket".equals(norm)) {
            keys.add("minecraft:water");
        }
        return keys;
    }

    public static String normalizeWorkstation(String id) {
        if (id == null || id.isBlank()) {
            return "syscore:unknown";
        }
        if (id.contains(":")) {
            String path = id.substring(id.indexOf(':') + 1);
            String mapped = resolveCanonicalWorkstationForSubMachine(path);
            return mapped != null ? mapped : id;
        }
        String mapped = resolveCanonicalWorkstationForSubMachine(id);
        return mapped != null ? mapped : ("syscore:" + id);
    }

    public static String resolveCanonicalWorkstationForSubMachine(String machineId) {
        Optional<Tier1MachineType> t1 = Tier1MachineType.forRecipeMachine(machineId);
        if (t1.isPresent()) {
            return "syscore:" + t1.get().getId();
        }
        Optional<ProcessMachineType> pm = ProcessMachineType.forRecipeMachine(machineId);
        if (pm.isPresent()) {
            return "syscore:" + pm.get().getId();
        }
        return null;
    }

    public static RecipeCatalogService getDefault() {
        RecipeCatalogService cached = defaultInstance;
        if (cached != null) {
            return cached;
        }
        synchronized (RecipeCatalogService.class) {
            if (defaultInstance != null) {
                return defaultInstance;
            }
            // 1. Try loading pre-built recipe_catalog.json from classpath / generated resources
            try (InputStream in = RecipeCatalogService.class.getResourceAsStream(CATALOG_RESOURCE_PATH)) {
                if (in != null) {
                    defaultInstance = fromJsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    return defaultInstance;
                }
            } catch (IOException ignored) {
            }
            Path genCatalog = Path.of("src/generated/resources/assets/syscore/recipe_catalog.json");
            if (Files.exists(genCatalog)) {
                try (Reader reader = Files.newBufferedReader(genCatalog, StandardCharsets.UTF_8)) {
                    defaultInstance = fromJsonReader(reader);
                    return defaultInstance;
                } catch (IOException ignored) {
                }
            }
            // 2. Fallback: build directly from src/generated/resources/data/syscore/recipe
            Path genRecipes = Path.of("src/generated/resources/data/syscore/recipe");
            if (Files.exists(genRecipes)) {
                try {
                    defaultInstance = buildFromRecipeDirectory(genRecipes);
                    return defaultInstance;
                } catch (IOException ignored) {
                }
            }
            defaultInstance = new RecipeCatalogService(buildWorldgenEntries());
            return defaultInstance;
        }
    }

    public static synchronized void setDefault(RecipeCatalogService service) {
        defaultInstance = Objects.requireNonNull(service, "service");
    }

    public List<CatalogEntry> getAllEntries() {
        return allEntries;
    }

    public List<CatalogEntry> findProducing(String resourceId) {
        if (resourceId == null || resourceId.isBlank()) {
            return List.of();
        }
        String norm = resourceId.contains(":") ? resourceId : ("syscore:" + resourceId);
        return Collections.unmodifiableList(producingIndex.getOrDefault(norm, List.of()));
    }

    public List<CatalogEntry> findConsuming(String resourceId) {
        if (resourceId == null || resourceId.isBlank()) {
            return List.of();
        }
        String norm = resourceId.contains(":") ? resourceId : ("syscore:" + resourceId);
        return Collections.unmodifiableList(consumingIndex.getOrDefault(norm, List.of()));
    }

    public List<CatalogEntry> findForWorkstation(String workstationOrMachineId) {
        return Collections.unmodifiableList(workstationIndex.getOrDefault(normalizeWorkstation(workstationOrMachineId), List.of()));
    }

    public List<CatalogEntry> search(String query) {
        if (query == null || query.isBlank()) {
            return allEntries;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<CatalogEntry> out = new ArrayList<>();
        for (CatalogEntry e : allEntries) {
            if (e.recipeId().toLowerCase(Locale.ROOT).contains(q)
                    || e.workstationId().toLowerCase(Locale.ROOT).contains(q)
                    || e.subProcessId().toLowerCase(Locale.ROOT).contains(q)
                    || matchesStacks(e.itemOutputs(), q)
                    || matchesStacks(e.fluidOutputs(), q)
                    || matchesStacks(e.itemInputs(), q)
                    || matchesStacks(e.fluidInputs(), q)) {
                out.add(e);
            }
        }
        return out;
    }

    private static boolean matchesStacks(List<StackEntry> stacks, String q) {
        for (StackEntry s : stacks) {
            if (s.id().toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    public String toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        JsonArray arr = new JsonArray();
        for (CatalogEntry e : allEntries) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", e.recipeId());
            obj.addProperty("kind", e.kind());
            obj.addProperty("workstation", e.workstationId());
            obj.addProperty("sub_process", e.subProcessId());
            if (!e.itemInputs().isEmpty()) obj.add("item_inputs", serializeStacks(e.itemInputs()));
            if (!e.fluidInputs().isEmpty()) obj.add("fluid_inputs", serializeStacks(e.fluidInputs()));
            if (!e.itemOutputs().isEmpty()) obj.add("item_outputs", serializeStacks(e.itemOutputs()));
            if (!e.fluidOutputs().isEmpty()) obj.add("fluid_outputs", serializeStacks(e.fluidOutputs()));
            if (e.energyFe() > 0) obj.addProperty("energy_fe", e.energyFe());
            if (e.ticks() > 0) obj.addProperty("ticks", e.ticks());
            arr.add(obj);
        }
        root.add("entries", arr);
        return GSON.toJson(root);
    }

    public static RecipeCatalogService fromJsonReader(Reader reader) {
        JsonObject root = GSON.fromJson(reader, JsonObject.class);
        if (root == null || !root.has("entries")) {
            return new RecipeCatalogService(List.of());
        }
        List<CatalogEntry> entries = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("entries")) {
            JsonObject o = el.getAsJsonObject();
            entries.add(new CatalogEntry(
                    o.get("id").getAsString(),
                    o.get("kind").getAsString(),
                    o.get("workstation").getAsString(),
                    o.has("sub_process") ? o.get("sub_process").getAsString() : o.get("kind").getAsString(),
                    parseStacks(o.getAsJsonArray("item_inputs")),
                    parseStacks(o.getAsJsonArray("fluid_inputs")),
                    parseStacks(o.getAsJsonArray("item_outputs")),
                    parseStacks(o.getAsJsonArray("fluid_outputs")),
                    o.has("energy_fe") ? o.get("energy_fe").getAsInt() : 0,
                    o.has("ticks") ? o.get("ticks").getAsInt() : 0
            ));
        }
        return new RecipeCatalogService(entries);
    }

    private static JsonArray serializeStacks(List<StackEntry> list) {
        JsonArray arr = new JsonArray();
        for (StackEntry s : list) {
            JsonObject o = new JsonObject();
            o.addProperty("id", s.id());
            if (!s.tag().isEmpty()) {
                o.addProperty("tag", s.tag());
            }
            o.addProperty("amount", s.amount());
            arr.add(o);
        }
        return arr;
    }

    private static List<StackEntry> parseStacks(JsonArray arr) {
        if (arr == null || arr.isEmpty()) {
            return List.of();
        }
        List<StackEntry> out = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String tagVal = o.has("tag") && !o.get("tag").getAsString().isBlank()
                    ? o.get("tag").getAsString().trim()
                    : "";
            if (tagVal.startsWith("#")) {
                tagVal = tagVal.substring(1);
            }
            String rawId;
            if (o.has("id") && !o.get("id").getAsString().isBlank()) {
                String idStr = o.get("id").getAsString().trim();
                if (idStr.startsWith("#") && tagVal.isEmpty()) {
                    tagVal = idStr.substring(1);
                }
                rawId = resolveTagOrItemPreview(idStr);
            } else if (!tagVal.isEmpty()) {
                rawId = resolveTagOrItemPreview("#" + tagVal);
            } else {
                continue;
            }
            out.add(new StackEntry(rawId, tagVal, o.get("amount").getAsInt()));
        }
        return out;
    }

    /**
     * Scans all recipe JSON files under {@code data/syscore/recipe} and combines them with deterministic
     * Worldgen Ore & Deposit entries so every single one of the 51 elements has complete end-to-end provenance.
     */
    public static RecipeCatalogService buildFromRecipeDirectory(Path... recipeRoots) throws IOException {
        List<CatalogEntry> entries = new ArrayList<>(buildWorldgenEntries());
        Set<String> seenIds = new LinkedHashSet<>();
        for (Path recipeRoot : recipeRoots) {
            if (recipeRoot == null || !Files.exists(recipeRoot)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(recipeRoot)) {
                List<Path> files = walk.filter(p -> p.toString().endsWith(".json")).sorted().toList();
                for (Path file : files) {
                    String rel = recipeRoot.relativize(file).toString().replace('\\', '/');
                    String recId = "syscore:" + rel.substring(0, rel.length() - ".json".length());
                    if (!seenIds.add(recId)) {
                        continue;
                    }
                    JsonObject json = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
                    CatalogEntry parsed = parseDatagenRecipeJson(recId, json);
                    if (parsed != null) {
                        entries.add(parsed);
                    }
                }
            }
        }
        return new RecipeCatalogService(entries);
    }

    private static CatalogEntry parseDatagenRecipeJson(String recipeId, JsonObject json) {
        if (json == null || !json.has("type")) {
            return null;
        }
        String type = json.get("type").getAsString();
        if ("syscore:machine_processing".equals(type)) {
            String subMachine = json.get("machine").getAsString();
            String workstation = normalizeWorkstation(subMachine);
            return new CatalogEntry(
                    recipeId,
                    "MACHINE",
                    workstation,
                    subMachine,
                    parseStacks(json.getAsJsonArray("item_inputs")),
                    parseStacks(json.getAsJsonArray("fluid_inputs")),
                    parseStacks(json.getAsJsonArray("item_outputs")),
                    parseStacks(json.getAsJsonArray("fluid_outputs")),
                    json.has("energy_fe") ? json.get("energy_fe").getAsInt() : 0,
                    json.has("ticks") ? json.get("ticks").getAsInt() : 0
            );
        }
        if ("minecraft:smelting".equals(type) || "minecraft:blasting".equals(type)) {
            boolean blast = "minecraft:blasting".equals(type);
            List<StackEntry> in = extractSingleIngredient(json.get("ingredient"), 1);
            StackEntry out = extractResultStack(json.get("result"));
            if (in.isEmpty() || out == null) {
                return null;
            }
            int ticks = json.has("cookingtime") ? json.get("cookingtime").getAsInt() : (blast ? 100 : 200);
            return new CatalogEntry(
                    recipeId,
                    blast ? "BLASTING" : "SMELTING",
                    blast ? "minecraft:blast_furnace" : "minecraft:furnace",
                    blast ? "blasting" : "smelting",
                    in,
                    List.of(),
                    List.of(out),
                    List.of(),
                    0,
                    ticks
            );
        }
        if ("minecraft:crafting_shaped".equals(type)) {
            StackEntry out = extractResultStack(json.get("result"));
            if (out == null || !json.has("pattern") || !json.has("key")) {
                return null;
            }
            Map<Character, String> keyMap = new LinkedHashMap<>();
            JsonObject keyObj = json.getAsJsonObject("key");
            for (String k : keyObj.keySet()) {
                if (!k.isEmpty()) {
                    List<StackEntry> parsed = extractSingleIngredient(keyObj.get(k), 1);
                    if (!parsed.isEmpty()) {
                        keyMap.put(k.charAt(0), parsed.getFirst().id());
                    }
                }
            }
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (JsonElement rowEl : json.getAsJsonArray("pattern")) {
                String row = rowEl.getAsString();
                for (int i = 0; i < row.length(); i++) {
                    String itemId = keyMap.get(row.charAt(i));
                    if (itemId != null) {
                        counts.merge(itemId, 1, Integer::sum);
                    }
                }
            }
            List<StackEntry> inputs = counts.entrySet().stream()
                    .map(e -> new StackEntry(e.getKey(), e.getValue()))
                    .toList();
            return new CatalogEntry(
                    recipeId,
                    "CRAFTING",
                    "syscore:extended_workbench",
                    "crafting_shaped",
                    inputs,
                    List.of(),
                    List.of(out),
                    List.of(),
                    0,
                    0
            );
        }
        if ("minecraft:crafting_shapeless".equals(type)) {
            StackEntry out = extractResultStack(json.get("result"));
            if (out == null || !json.has("ingredients")) {
                return null;
            }
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (JsonElement ingEl : json.getAsJsonArray("ingredients")) {
                for (StackEntry s : extractSingleIngredient(ingEl, 1)) {
                    counts.merge(s.id(), s.amount(), Integer::sum);
                }
            }
            List<StackEntry> inputs = counts.entrySet().stream()
                    .map(e -> new StackEntry(e.getKey(), e.getValue()))
                    .toList();
            return new CatalogEntry(
                    recipeId,
                    "CRAFTING",
                    "syscore:extended_workbench",
                    "crafting_shapeless",
                    inputs,
                    List.of(),
                    List.of(out),
                    List.of(),
                    0,
                    0
            );
        }
        return null;
    }

    private static List<StackEntry> extractSingleIngredient(JsonElement el, int count) {
        if (el == null) {
            return List.of();
        }
        if (el.isJsonPrimitive()) {
            String raw = el.getAsString();
            String tag = raw.startsWith("#") ? raw.substring(1) : "";
            return List.of(new StackEntry(resolveTagOrItemPreview(raw), tag, count));
        }
        if (el.isJsonArray() && !el.getAsJsonArray().isEmpty()) {
            return extractSingleIngredient(el.getAsJsonArray().get(0), count);
        }
        if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            if (obj.has("item")) {
                return List.of(new StackEntry(obj.get("item").getAsString(), "", count));
            }
            if (obj.has("tag")) {
                String tag = obj.get("tag").getAsString();
                return List.of(new StackEntry(resolveTagOrItemPreview("#" + tag), tag, count));
            }
        }
        return List.of();
    }

    public static String resolveTagOrItemPreview(String raw) {
        if (raw == null || !raw.startsWith("#")) {
            return raw;
        }
        String tag = raw.substring(1);
        if (tag.equals("minecraft:planks")) return "syscore:rubber_planks";
        if (tag.equals("minecraft:logs") || tag.equals("minecraft:logs_that_burn")) return "minecraft:oak_log";
        if (tag.equals("syscore:rubber_logs")) return "syscore:rubber_log";
        if (tag.equals("c:cobblestones") || tag.equals("c:stones")) return "minecraft:cobblestone";
        if (tag.equals("c:glass_blocks")) return "minecraft:glass";
        if (tag.equals("c:glass_panes")) return "minecraft:glass_pane";
        if (tag.equals("c:rods/wooden")) return "minecraft:stick";
        if (tag.equals("c:tools/hammers")) return "syscore:iron_forge_hammer";
        if (tag.equals("c:tools/wire_cutters")) return "syscore:iron_wire_cutter";
        if (tag.equals("c:tools/files")) return "syscore:iron_metal_file";
        if (tag.equals("c:tools/mortars")) return "syscore:iron_mortar";
        if (tag.equals("c:tools/wrenches")) return "syscore:wrench";
        if (tag.equals("c:tools/screwdrivers")) return "syscore:iron_screwdriver";
        if (tag.equals("c:tools/saws")) return "syscore:iron_hand_saw";
        if (tag.equals("c:tools/shear")) return "syscore:titanium_shears";
        if (tag.equals("c:ingots/iron")) return "minecraft:iron_ingot";
        if (tag.equals("c:ingots/copper")) return "minecraft:copper_ingot";
        if (tag.equals("c:ingots/gold")) return "minecraft:gold_ingot";
        if (tag.equals("c:nuggets/iron")) return "minecraft:iron_nugget";
        if (tag.equals("c:nuggets/gold")) return "minecraft:gold_nugget";
        if (tag.equals("c:raw_materials/iron")) return "minecraft:raw_iron";
        if (tag.equals("c:raw_materials/copper")) return "minecraft:raw_copper";
        if (tag.equals("c:raw_materials/gold")) return "minecraft:raw_gold";
        if (tag.equals("c:raw_materials/graphite") || tag.equals("c:raw_materials/carbon")) return "syscore:graphite";
        if (tag.equals("c:raw_materials/sulfur")) return "syscore:sulfur";
        if (tag.startsWith("c:raw_materials/")) return "syscore:raw_" + tag.substring("c:raw_materials/".length());
        if (tag.equals("c:gems/quartz")) return "minecraft:quartz";
        if (tag.equals("c:gems/lapis")) return "minecraft:lapis_lazuli";
        if (tag.equals("c:gems/diamond")) return "minecraft:diamond";
        if (tag.equals("c:gems/emerald")) return "minecraft:emerald";
        if (tag.equals("c:gems/fluorite")) return "syscore:fluorite_crystal";
        if (tag.equals("c:gems/cinnabar")) return "syscore:cinnabar_crystal";
        if (tag.equals("c:gems/salt") || tag.equals("c:gems/rock_salt")) return "syscore:rock_salt";
        if (tag.startsWith("c:gems/")) return "syscore:" + tag.substring("c:gems/".length());
        if (tag.startsWith("c:ores/")) {
            String oreMat = tag.substring("c:ores/".length());
            if (Set.of("iron", "copper", "gold", "coal", "redstone", "lapis", "diamond", "emerald").contains(oreMat)) {
                return "minecraft:" + oreMat + "_ore";
            }
            if ("quartz".equals(oreMat)) return "minecraft:nether_quartz_ore";
            if ("tin".equals(oreMat)) return "syscore:cassiterite_ore";
            if ("lead".equals(oreMat)) return "syscore:galena_ore";
            if ("zinc".equals(oreMat)) return "syscore:sphalerite_ore";
            if ("aluminum".equals(oreMat) || "aluminium".equals(oreMat)) return "syscore:bauxite_ore";
            if ("nickel".equals(oreMat) || "cobalt".equals(oreMat)) return "syscore:pentlandite_ore";
            if ("titanium".equals(oreMat)) return "syscore:ilmenite_ore";
            if ("chromium".equals(oreMat)) return "syscore:chromite_ore";
            if ("mercury".equals(oreMat)) return "syscore:cinnabar_ore";
            if ("thorium".equals(oreMat)) return "syscore:monazite_ore";
            if ("tungsten".equals(oreMat) || "wolframite".equals(oreMat)) return "syscore:deepslate_wolframite_ore";
            if ("niobium".equals(oreMat) || "tantalum".equals(oreMat) || "coltan".equals(oreMat)) return "syscore:deepslate_coltan_ore";
            if ("uranium".equals(oreMat) || "uraninite".equals(oreMat)) return "syscore:deepslate_uraninite_ore";
            if ("osmium".equals(oreMat)) return "syscore:deepslate_osmium_ore";
            return "syscore:" + oreMat + "_ore";
        }
        if (tag.startsWith("c:storage_blocks/")) {
            String mat = tag.substring("c:storage_blocks/".length());
            if (mat.startsWith("raw_")) {
                String rm = mat.substring(4);
                if (Set.of("iron", "copper", "gold").contains(rm)) return "minecraft:raw_" + rm + "_block";
                return "syscore:" + mat + "_block";
            }
            if (Set.of("iron", "copper", "gold", "coal", "redstone", "lapis", "diamond", "emerald", "quartz").contains(mat)) {
                return "minecraft:" + mat + "_block";
            }
            return "syscore:" + mat + "_block";
        }
        if (tag.equals("c:dusts/carbon")) return "syscore:graphite_dust";
        if (tag.equals("c:dusts/kelp_ash")) return "syscore:kelp_ash";
        if (tag.equals("c:dusts/salt")) return "syscore:rock_salt";
        if (tag.equals("c:dusts/ender_pearl")) return "syscore:ender_dust";
        if (tag.equals("c:rods/carbon")) return "syscore:carbon_rod";
        if (tag.startsWith("c:circuits/")) return "syscore:circuit_" + tag.substring("c:circuits/".length());
        if (tag.startsWith("c:reinforced_plates/")) return "syscore:reinforced_" + tag.substring("c:reinforced_plates/".length()) + "_plate";
        if (tag.startsWith("c:plates/")) return "syscore:" + tag.substring("c:plates/".length()) + "_plate";
        if (tag.startsWith("c:foils/")) return "syscore:" + tag.substring("c:foils/".length()) + "_foil";
        if (tag.startsWith("c:ingots/")) return "syscore:" + tag.substring("c:ingots/".length()) + "_ingot";
        if (tag.startsWith("c:nuggets/")) return "syscore:" + tag.substring("c:nuggets/".length()) + "_nugget";
        if (tag.startsWith("c:wires/")) return "syscore:" + tag.substring("c:wires/".length()) + "_wire";
        if (tag.startsWith("c:dusts/")) return "syscore:" + tag.substring("c:dusts/".length()) + "_dust";
        if (tag.startsWith("c:rods/")) return "syscore:" + tag.substring("c:rods/".length()) + "_rod";
        if (tag.startsWith("c:gears/")) return "syscore:" + tag.substring("c:gears/".length()) + "_gear";
        if (tag.startsWith("c:small_gears/")) return "syscore:" + tag.substring("c:small_gears/".length()) + "_small_gear";
        if (tag.startsWith("c:bolts/")) return "syscore:" + tag.substring("c:bolts/".length()) + "_bolt";
        if (tag.startsWith("c:screws/")) return "syscore:" + tag.substring("c:screws/".length()) + "_screw";
        if (tag.startsWith("c:coils/")) return "syscore:" + tag.substring("c:coils/".length()) + "_coil";
        if (tag.startsWith("c:springs/")) return "syscore:" + tag.substring("c:springs/".length()) + "_spring";
        if (tag.startsWith("c:pellets/")) return "syscore:" + tag.substring("c:pellets/".length()) + "_pellet";
        if (tag.startsWith("c:electrodes/")) return "syscore:" + tag.substring("c:electrodes/".length()) + "_electrode";
        if (tag.startsWith("c:boules/")) return "syscore:" + tag.substring("c:boules/".length()) + "_boule";
        if (tag.startsWith("c:wafers/")) return "syscore:" + tag.substring("c:wafers/".length()) + "_wafer";
        if (tag.startsWith("c:meshes/")) return "syscore:" + tag.substring("c:meshes/".length()) + "_mesh";
        if (tag.startsWith("c:catalysts/")) return "syscore:" + tag.substring("c:catalysts/".length()) + "_catalyst_mesh";
        if (tag.startsWith("c:fibers/")) return "syscore:" + tag.substring("c:fibers/".length()) + "_fiber";
        if (tag.startsWith("c:ampoules/")) return "syscore:" + tag.substring("c:ampoules/".length()) + "_ampoule";
        if (tag.equals("c:fluids/water")) return "minecraft:water";
        if (tag.equals("c:fluids/lava")) return "minecraft:lava";
        if (tag.startsWith("c:fluids/")) return "syscore:" + tag.substring("c:fluids/".length());
        if (tag.startsWith("c:gases/")) {
            String g = tag.substring("c:gases/".length());
            return g.endsWith("_gas") ? ("syscore:" + g) : ("syscore:" + g + "_gas");
        }
        return "minecraft:iron_ingot";
    }

    private static StackEntry extractResultStack(JsonElement el) {
        if (el == null) {
            return null;
        }
        if (el.isJsonPrimitive()) {
            return new StackEntry(el.getAsString(), 1);
        }
        if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            String id = o.has("id") ? o.get("id").getAsString() : (o.has("item") ? o.get("item").getAsString() : null);
            int cnt = o.has("count") ? o.get("count").getAsInt() : 1;
            return id != null ? new StackEntry(id, cnt) : null;
        }
        return null;
    }

    private static List<CatalogEntry> buildWorldgenEntries() {
        List<CatalogEntry> list = new ArrayList<>();
        // Rubber Tree Botanical Bootstrap
        list.add(new CatalogEntry(
                "syscore:worldgen/rubber_tree",
                "WORLDGEN",
                "syscore:worldgen",
                "botany",
                List.of(new StackEntry("syscore:rubber_resin_log", 1), new StackEntry("syscore:treetap", 1)),
                List.of(),
                List.of(
                        new StackEntry("syscore:rubber_droplet", 2),
                        new StackEntry("syscore:rubber_log", 1),
                        new StackEntry("syscore:rubber_sapling", 1)
                ),
                List.of(),
                0,
                0
        ));
        // 7 Native Elemental Ores
        for (OreMaterial ore : OreMaterial.values()) {
            String oreBlock = ore.hasStoneOre() ? ("syscore:" + ore.stoneBlockId()) : ("syscore:" + ore.deepslateBlockId());
            String dropId = "syscore:" + ore.dropForm().formatRegistryId(ore.element().id());
            if ("graphite".equals(ore.oreId())) dropId = "syscore:graphite";
            if ("sulfur".equals(ore.oreId())) dropId = "syscore:sulfur";
            list.add(new CatalogEntry(
                    "syscore:worldgen/" + ore.oreId(),
                    "WORLDGEN",
                    "syscore:worldgen",
                    "mining",
                    List.of(new StackEntry(oreBlock, 1)),
                    List.of(),
                    List.of(new StackEntry(dropId, ore.maxDropCount())),
                    List.of(),
                    0,
                    0
            ));
        }
        // 13 Compound Ores + 1 Evaporite Deposit
        for (CompoundMineral min : CompoundMineral.values()) {
            String blockId = "syscore:" + min.primaryBlockId();
            List<StackEntry> drops;
            if (min.isEvaporite()) {
                drops = List.of(
                        new StackEntry("syscore:rock_salt", 3),
                        new StackEntry("syscore:borax_dust", 1)
                );
            } else {
                drops = List.of(new StackEntry("syscore:" + min.rawOrCrystalItemId(), min.maxDropCount()));
            }
            list.add(new CatalogEntry(
                    "syscore:worldgen/" + min.mineralId(),
                    "WORLDGEN",
                    "syscore:worldgen",
                    "mining",
                    List.of(new StackEntry(blockId, 1)),
                    List.of(),
                    drops,
                    List.of(),
                    0,
                    0
            ));
        }
        return list;
    }
}
