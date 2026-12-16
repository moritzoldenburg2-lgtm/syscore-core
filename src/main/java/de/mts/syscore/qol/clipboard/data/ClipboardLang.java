package de.mts.syscore.qol.clipboard.data;

/** All Engineer's Clipboard translation keys (de_de / en_us), contributed to the shared lang datagen. */
public final class ClipboardLang {

    @FunctionalInterface
    public interface Sink {
        void put(String key, String de, String en);
    }

    private ClipboardLang() {
    }

    public static void contribute(Sink s) {
        s.put("item.syscore.engineers_clipboard", "Ingenieurs-Checkliste", "Engineer's Clipboard");
        s.put("message.syscore.clipboard.added", "+1 %s (Ziel: %s)", "+1 %s (Target: %s)");
        s.put("tooltip.syscore.clipboard.entries", " (%s Einträge)", " (%s entries)");
        s.put("tooltip.syscore.clipboard.hud_active", "HUD-Overlay: Aktiv", "HUD overlay: Active");
        s.put("tooltip.syscore.clipboard.usage", "Rechtsklick: Öffnen | Shift+Rechtsklick auf Block: Hinzufügen",
                "Right-click: Open | Shift+Right-click block: Add");
        s.put("ui.syscore.clipboard.add_material", "+ Material", "+ Material");
        s.put("ui.syscore.clipboard.add_task", "+ Aufgabe", "+ Task");
        s.put("ui.syscore.clipboard.clear", "Leeren", "Clear");
        s.put("ui.syscore.clipboard.search", "Suchen...", "Search...");
        s.put("ui.syscore.clipboard.from_inventory", "Aus deinem Inventar", "From your inventory");
        s.put("ui.syscore.clipboard.more", "+ %s weitere...", "+ %s more...");
        s.put("ui.syscore.clipboard.empty", "Keine Einträge", "No entries");
        s.put("ui.syscore.clipboard.pin", "Im HUD anheften", "Pin to HUD");
        s.put("ui.syscore.clipboard.filter", "Erledigte ausblenden", "Hide completed");
        s.put("ui.syscore.clipboard.task_hint", "Aufgabe eingeben, Enter bestätigt", "Enter task, press Enter");
        s.put("ui.syscore.clipboard.title_hint", "Projekttitel", "Project title");
    }
}
