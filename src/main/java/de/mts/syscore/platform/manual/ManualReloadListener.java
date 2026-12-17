package de.mts.syscore.platform.manual;

import de.mts.syscore.core.manual.ManualRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.IOException;
import java.io.Reader;
import java.util.Map;

/**
 * Reload listener loading bilingual manual JSON chapters from data/&lt;namespace&gt;/syscore_manual/&lt;lang&gt;/*.json.
 */
public class ManualReloadListener implements ResourceManagerReloadListener {

    public static final String DIRECTORY = "syscore_manual";

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        ManualRegistry registry = ManualRegistry.getInstance();
        registry.clear();

        Map<Identifier, Resource> resources = resourceManager.listResources(
                DIRECTORY,
                id -> id.getPath().endsWith(".json")
        );

        for (Map.Entry<Identifier, Resource> entry : resources.entrySet()) {
            Identifier id = entry.getKey();
            // Expected path: syscore_manual/<lang>/<chapter>.json
            String path = id.getPath();
            String[] parts = path.split("/");
            if (parts.length < 3) {
                continue;
            }
            String langCode = parts[1];
            try (Reader reader = entry.getValue().openAsReader()) {
                StringBuilder sb = new StringBuilder();
                char[] buf = new char[2048];
                int read;
                while ((read = reader.read(buf)) != -1) {
                    sb.append(buf, 0, read);
                }
                registry.loadFromJson(langCode, sb.toString(), id.getNamespace());
            } catch (IOException | RuntimeException ignored) {
                // Ignore malformed optional manual chapter so reload stays resilient
            }
        }
    }
}
