# Native Elemental Ores — SysCore Core Specification

Data-driven ore system (`de.mts.syscore.registry.element.OreMaterial`) for 7 geologically real native elements:
- **Metallic Ores (`DropExperienceBlock`, 0 mining XP, Fortune Raw Ore drops):**
  - `silver` (`silver_ore`, `deepslate_silver_ore`, `needs_iron_tool`, `3.0f / 4.5f`)
  - `bismuth` (`bismuth_ore`, `deepslate_bismuth_ore`, `needs_iron_tool`, `3.0f / 4.5f`)
  - `antimony` (`antimony_ore`, `deepslate_antimony_ore`, `needs_iron_tool`, `3.0f / 4.5f`)
  - `platinum` (`deepslate_platinum_ore` only, `needs_diamond_tool`, `5.5f / 6.0f`, `Y <= -16`)
  - `osmium` (`deepslate_osmium_ore` only, `needs_diamond_tool`, `6.0f / 9.0f`, `Y <= -32`)
- **Nonmetallic Ores (`DropExperienceBlock`, multi-drop with Fortune + mining XP):**
  - `graphite` (`graphite_ore`, `deepslate_graphite_ore`, `needs_stone_tool`, `1–2 graphite`, `0–2 XP`)
  - `sulfur` (`sulfur_ore`, `deepslate_sulfur_ore`, `needs_stone_tool`, `2–4 sulfur`, `1–3 XP`)

All 16x16 assets are generated deterministically by `tools/generate_element_textures.py` onto authentic Vanilla `stone` and `deepslate` backgrounds with 1px contact shadows and calibrated 5-step JAPPA ramps.
