# Mod Corporate Identity & Design System (Industrial Slate)

Verbindliche Spezifikation für alle 16x16-Assets, Block-Texturen, Item-Sprites, GUI-Atlanten und Screen-Renderer in diesem Projekt. Bei jeder Erstellung oder Änderung von UI-Code und Grafiken sind diese Vorgaben strikt einzuhalten.

## 1. Kernprinzipien

- **Vanilla-Silhouette (Items):** Alle Items (Barren, Staub, Nuggets, Werkzeuge, Bauteile) übernehmen exakt die 16x16-Pixelmasken der jeweiligen Vanilla-Vorbilder. Differenzierung erfolgt ausschließlich über Farbton, Kontrast und Glanzpunkte.
- **Geometrie (1px-Micro-Fase):** Keine abgerundeten Ecken. Alle Fenster, Tabs, Panels und Maschinenrahmen nutzen harte 90°-Kanten oder eine exakte 1-Pixel-45°-Fase an den Außenecken.
- **Lichtquelle:** Fix von **oben links** bei allen 16x16-Sprites und GUI-Bevels (Highlights oben/links, Schatten unten/rechts).
- **JAPPA-Hue-Shifting:** Schatten niemals mit reinem Schwarz (`#000000`) abdunkeln. Mit sinkender Helligkeit verschiebt sich der Farbton leicht Richtung kühles Blau-Schiefer, Highlights verschieben sich Richtung neutrales Eisweiß.
- **Kein Anti-Aliasing:** Keine weichen Übergänge oder Halbtransparenzen in Pixel-Art-Sprites (Ausnahme: Tooltip-Hintergrund mit 94 % Deckkraft).
- **Farbdisziplin:** Oberflächen bleiben ruhig und rauscharm. Farbe trägt immer Semantik (Energie, Fortschritt, IO, Status) und dient nie reiner Dekoration.

---

## 2. Master-Farbpalette

### A. UI- & Gehäuse-Neutrals (Aufgehelltes Industrial Slate)

| Token | Hex | ARGB (Java) | Verwendung |
| :--- | :--- | :--- | :--- |
| `BORDER_DEEP` | `#191F28` | `0xFF191F28` | Äußerer 1px-Rahmen, Trennlinien, harte Schatten |
| `SLOT_RECESSED` | `#262E3B` | `0xFF262E3B` | Innenfläche von Item-Slots und leeren Balken |
| `PANEL_BASE` | `#333D4D` | `0xFF333D4D` | Primäre Hintergrundfläche aller GUIs und Menüs |
| `SURFACE_ELEVATED` | `#414D61` | `0xFF414D61` | Titelleisten (Header), Standard-Buttons, aktive Tabs, Ghost-Icons |
| `SLOT_EDGE_LIGHT` | `#4D5B72` | `0xFF4D5B72` | Untere/rechte 1px-Innenkante vertiefter Slots, helle Trennlinie |
| `BEVEL_HIGHLIGHT` | `#5B6B85` | `0xFF5B6B85` | 1px-Lichtkante oben/links (Micro-Fase & Tiefenwirkung) |
| `TEXT_PRIMARY` | `#F0F5FA` | `0xFFF0F5FA` | Fenstertitel, numerische Werte, aktive Beschriftungen |
| `TEXT_SECONDARY` | `#A9B7CC` | `0xFFA9B7CC` | Einheiten, Sekundärinfos, inaktive Tabs, Inventar-Label |

### B. Primäre System-Akzentfarbe (Signal-Blau)

| Token | Hex | ARGB (Java) | Verwendung |
| :--- | :--- | :--- | :--- |
| `ACCENT_DEEP` | `#234B82` | `0xFF234B82` | Gedrückte/aktive Buttons, hinterlegte Balkenbereiche |
| `ACCENT_CORE` | `#3B8DF8` | `0xFF3B8DF8` | Fortschrittsbalken, aktive Energie, Hover-Rahmen, Input-Marker |
| `ACCENT_GLOW` | `#79BAFF` | `0xFF79BAFF` | 1px-Spitze (Leading Edge), Fokus-Icons, Messwerte in Tooltips |

### C. Semantische Statusfarben

| Status | Basis (Hex / ARGB) | Highlight (Hex / ARGB) | Bedeutung |
| :--- | :--- | :--- | :--- |
| **Optimal / Aktiv** | `#36B34E` / `0xFF36B34E` | `#6CE681` / `0xFF6CE681` | Betriebsbereit, Ziel erreicht, grüne Status-LED |
| **Warnung / Output** | `#E0A82E` / `0xFFE0A82E` | `#F7D774` / `0xFFF7D774` | Hitze, Auslastung, Ausgangs-Slot-Markierung |
| **Kritisch / Fehler** | `#E54845` / `0xFFE54845` | `#FF8C85` / `0xFFFF8C85` | Energiemangel, Blockade, Überlastung, Lösch-Aktion |

---

## 3. GUI-Architektur & Pixel-Spezifikation

### Layout & Fensterrahmen
- **Breite:** Standard `176px` (bündig zum 9x3-Spielerinventar); komplexe Maschinen `212px` oder über seitlich angedockte Panels.
- **Abstände:** `8px` Außen-Padding zum Fensterrand; mindestens `4px` Abstand zwischen funktionalen Gruppen.
- **Micro-Fase (Rahmen):**
  - Außenkante: `1px` `BORDER_DEEP` (`#191F28`). Die 4 äußersten Eckpixel bleiben transparent; das jeweils diagonal innenliegende Pixel erhält `BORDER_DEEP`.
  - Innenkante: `1px` `BEVEL_HIGHLIGHT` (`#5B6B85`) oben/links; `1px` `SLOT_RECESSED` (`#262E3B`) unten/rechts.
  - Grundfläche: Glattes `PANEL_BASE` (`#333D4D`) ohne Textur-Rauschen.

### Header & Bereichstrennung
- **Titelleiste:** Obere `18px` in `SURFACE_ELEVATED` (`#414D61`), nach unten getrennt durch `1px` `BORDER_DEEP`.
  - Titel links (`x=8, y=5`): `TEXT_PRIMARY` (`#F0F5FA`), ohne Vanilla-Schlagschatten (optional harter 1px-Schatten in `BORDER_DEEP`).
  - Status-LED rechts (`x=width-12, y=7`): `4x4px` in Semantikfarbe (Idle: `TEXT_SECONDARY`).
- **Inventar-Trennlinie:** Durchgehende horizontale Doppellinie zwischen Funktionsbereich und Spielerinventar (`1px` `#191F28` oben, `1px` `#4D5B72` direkt darunter).

### Item-Slots
- **Standard-Slot (`18x18px`):** Innenfläche `16x16px` in `SLOT_RECESSED` (`#262E3B`); 1px-Rahmen oben/links `BORDER_DEEP` (`#191F28`), unten/rechts `SLOT_EDGE_LIGHT` (`#4D5B72`).
- **Input-Slot:** Dezente 1px-Markierung an der Unterkante oder umlaufend in `ACCENT_CORE` (`#3B8DF8`).
- **Output-Slot:** Optional `26x26px` Fokus-Einfassung in `SURFACE_ELEVATED` (`#414D61`) mit 1px-Markierung in `#E0A82E`.
- **Ghost-Icons (leere Spezial-Slots):** Zentriertes `16x16`-Piktogramm in `SURFACE_ELEVATED` (`#414D61`) auf `SLOT_RECESSED` (`#262E3B`); verschwindet beim Einlegen eines Items.

### Fortschritts- & Energie-Widgets
- **Prozessbalken / Pfeil:** Kantige Form (`24x6px` oder `22x15px`), `1px` `BORDER_DEEP` Rahmen, leerer Hintergrund `SLOT_RECESSED`. Füllung in `ACCENT_CORE` (`#3B8DF8`) mit 1px-Spitze (Leading Edge) in `ACCENT_GLOW` (`#79BAFF`).
- **Energie- / Speicherbalken:** Vertikal (`10x52px`) am linken oder rechten Rand des Arbeitsbereichs. Horizontale `1px`-Skalierungsstriche in `PANEL_BASE` (`#333D4D`) im Abstand von `10px` (20%-Schritte).

### Interaktionszustände (Buttons & Tabs)
Standardgrößen: `16x16px` für Icon-Buttons, `22x22px` für seitliche Tabs. Seitliche Tabs docken bündig an (Außenkanten mit 1px-Micro-Fase); aktive Tabs verbinden sich nahtlos mit `PANEL_BASE`.

| Zustand | Hintergrund | Rahmen (Oben/Links – Unten/Rechts) | Icon / Text |
| :--- | :--- | :--- | :--- |
| **Default** | `#414D61` | `#5B6B85` – `#191F28` | `#F0F5FA` |
| **Hover** | `#4C5A70` | Umlaufend `1px` `#3B8DF8` | `#FFFFFF` |
| **Active / On** | `#234B82` | Invertiert: `#191F28` – `#3B8DF8` | `#79BAFF` |
| **Disabled** | `#2A3240` | Umlaufend `1px` `#3A4557` | `#6E7D94` |

### Tooltips
- **Hintergrund:** `#191F28` bei 94 % Deckkraft (`0xF0191F28`).
- **Rahmen:** Scharfe `1px`-Linie in `ACCENT_CORE` (`#3B8DF8`) für technische Widgets/Maschinen oder `BEVEL_HIGHLIGHT` (`#5B6B85`) für Standard-Items.
- **Typografie:** Titel in `#F0F5FA`, Zahlenwerte in `#79BAFF`, Einheiten/Labels in `#A9B7CC`, Statuszeilen in Semantikfarbe.

---

## 4. Textur- & Material-Regelwerk (16x16)

### Blöcke & Maschinen-Gehäuse
- Jede Blockseite besitzt einen 1px-Außenrahmen mit abgedunkelten Eckpixeln (optische Micro-Fase) für ein sauberes Raster im Maschinenverbund.
- Inaktive Seiten bleiben kontrastarm (Material-Stufen 1–3). Nur die Funktionsfront trägt kontrastreiche Displays, Ports und eine `2x2px` Status-LED.

### 5-Stufen-Material-System (Referenz: Stahl)
Jedes Material erhält exakt 5 Helligkeitsstufen. Die Spanne zwischen Stufe 3 und 5 definiert die Oberfläche (großer Sprung = hartes Metall; kleiner Sprung = mattes Gestein/Pulver).

| Stufe | Hex | Position im 16x16-Sprite |
| :--- | :--- | :--- |
| **1 – Outline** | `#27303E` | Äußere Kontur |
| **2 – Schatten** | `#414E61` | Untere rechte Flanke und innere Kerben |
| **3 – Basiston** | `#65768F` | Hauptkörper |
| **4 – Lichtkante** | `#93A6C0` | Obere linke Kante und Facetten |
| **5 – Specular** | `#CBD9EB` | Maximal 2–4 Pixel als harter metallischer Glanzpunkt |

---

## 5. Verbindliche Abnahme-Kriterien (Agent-Linting)

Jede generierte Grafik und jeder GUI-Screen gilt nur bei Erfüllung aller Punkte als konform:
1. Keine `#000000`-Outlines auf Items, Blöcken oder Rahmen.
2. Kein Vanilla-Grau (`#C6C6C6`) in Mod-GUIs.
3. Strikte 1px-Micro-Fase an allen Fenster- und Tab-Ecken (keine abgerundeten Radien).
4. Konsistente Lichtrichtung von oben links bei allen Sprites und Bevels.
5. Maximal eine primäre Akzentfarbe (`#3B8DF8`) pro Screen; Grün, Gelb und Rot ausschließlich für echte Status- oder IO-Signale.
