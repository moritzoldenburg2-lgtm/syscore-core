package de.mts.syscore.core.manual;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Data-driven JSON manual registry supporting bilingual ({@code de_de} / {@code en_us}) illustrated
 * tutorial chapters from SysCore Core and add-ons, including automatic classpath bootstrap on clients.
 */
public class ManualRegistry {

    private static final ManualRegistry INSTANCE = new ManualRegistry();
    private static final Gson GSON = new Gson();
    private static final String FALLBACK_LANG = "en_us";

    private static final List<String> BUILTIN_CHAPTER_FILES = List.of(
            "01_getting_started.json",
            "02_workbench_and_autocrafter.json",
            "03_power_and_cabling.json",
            "04_machines_and_processing.json",
            "05_fluids_and_elements.json"
    );

    private final Map<String, Map<String, ManualChapter>> chaptersByLang = new LinkedHashMap<>();

    public static ManualRegistry getInstance() {
        return INSTANCE;
    }

    public void registerChapter(String langCode, ManualChapter chapter) {
        Objects.requireNonNull(langCode, "langCode");
        Objects.requireNonNull(chapter, "chapter");
        String normLang = langCode.toLowerCase(Locale.ROOT);
        chaptersByLang.computeIfAbsent(normLang, k -> new LinkedHashMap<>())
                .put(chapter.namespace() + ":" + chapter.chapterId(), chapter);
    }

    public void loadFromJson(String langCode, String jsonContent) {
        loadFromJson(langCode, jsonContent, "syscore");
    }

    /**
     * Loads a chapter; {@code defaultNamespace} (the resource-pack namespace of the file) is used when the
     * JSON has no explicit {@code namespace}, so add-on chapters never collide with core chapter ids.
     */
    public void loadFromJson(String langCode, String jsonContent, String defaultNamespace) {
        Objects.requireNonNull(langCode, "langCode");
        Objects.requireNonNull(jsonContent, "jsonContent");
        JsonObject root = GSON.fromJson(jsonContent, JsonObject.class);
        if (root == null) {
            throw new IllegalArgumentException("Invalid empty manual JSON");
        }
        String chapterId = requireString(root, "chapterId");
        String namespace = root.has("namespace") ? root.get("namespace").getAsString() : defaultNamespace;
        int sortOrder = root.has("sortOrder") ? root.get("sortOrder").getAsInt() : 0;
        String title = requireString(root, "title");
        String category = root.has("category") ? root.get("category").getAsString() : "general";

        List<ManualPage> pages = new ArrayList<>();
        if (root.has("pages") && root.get("pages").isJsonArray()) {
            JsonArray arr = root.getAsJsonArray("pages");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject p = el.getAsJsonObject();
                String pTitle = requireString(p, "title");
                String pBody = requireString(p, "body");
                Optional<String> icon = optionalString(p, "iconItemId");
                Optional<String> recipe = optionalString(p, "recipeId");
                List<ManualPage.ShowcaseCard> cards = new ArrayList<>();
                if (p.has("cards") && p.get("cards").isJsonArray()) {
                    for (JsonElement cEl : p.getAsJsonArray("cards")) {
                        if (!cEl.isJsonObject()) {
                            continue;
                        }
                        JsonObject cObj = cEl.getAsJsonObject();
                        Optional<String> item = optionalString(cObj, "item");
                        Optional<String> label = optionalString(cObj, "label");
                        String sub = optionalString(cObj, "sub").orElse("");
                        if (item.isPresent() && label.isPresent()) {
                            cards.add(new ManualPage.ShowcaseCard(item.get(), label.get(), sub));
                        }
                    }
                }
                pages.add(new ManualPage(pTitle, pBody, icon, recipe, cards));
            }
        }
        registerChapter(langCode, new ManualChapter(chapterId, namespace, sortOrder, title, category, pages));
    }

    public List<ManualChapter> getChapters(String langCode) {
        String normLang = (langCode == null || langCode.isBlank()) ? FALLBACK_LANG : langCode.toLowerCase(Locale.ROOT);
        if (chaptersByLang.isEmpty()) {
            ensureBuiltinChaptersLoaded();
        }
        Map<String, ManualChapter> map = chaptersByLang.get(normLang);
        if ((map == null || map.isEmpty()) && normLang.startsWith("de_")) {
            map = chaptersByLang.get("de_de");
        }
        if (map == null || map.isEmpty()) {
            map = chaptersByLang.get(FALLBACK_LANG);
        }
        if (map == null || map.isEmpty()) {
            return Collections.emptyList();
        }
        List<ManualChapter> sorted = new ArrayList<>(map.values());
        sorted.sort(Comparator.comparingInt(ManualChapter::sortOrder)
                .thenComparing(ManualChapter::namespace)
                .thenComparing(ManualChapter::chapterId));
        return Collections.unmodifiableList(sorted);
    }

    public void ensureBuiltinChaptersLoaded() {
        for (String lang : List.of("de_de", "en_us")) {
            for (String file : BUILTIN_CHAPTER_FILES) {
                String path = "/data/syscore/syscore_manual/" + lang + "/" + file;
                try (InputStream in = ManualRegistry.class.getResourceAsStream(path)) {
                    if (in != null) {
                        loadFromJson(lang, new String(in.readAllBytes(), StandardCharsets.UTF_8));
                    }
                } catch (IOException | RuntimeException ignored) {
                }
            }
        }
    }

    public void clear() {
        chaptersByLang.clear();
    }

    private static String requireString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            throw new IllegalArgumentException("Missing required manual field: " + key);
        }
        return obj.get(key).getAsString();
    }

    private static Optional<String> optionalString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return Optional.empty();
        }
        String val = obj.get(key).getAsString();
        return val.isBlank() ? Optional.empty() : Optional.of(val);
    }
}
