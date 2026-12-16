# Tool Tiers, Paxes & Industrial Shears — Implementierungs-Spezifikation

Umsetzung der Spezifikationen „Elemental Tool Tiers“ und „Paxes & Industrial Shears“ für **SysCore Core (MC 26.1.2 / NeoForge 26.1.2)**.
Die Original-Spezifikation wurde für NeoForge 1.21.1 formuliert; die API-Abbildung ist in Abschnitt 6 dokumentiert.

Code: `de.mts.syscore.registry.tool` (`SysCoreToolTier`, `SysCoreToolKind`, `PaxeItem`, `IndustrialShearsItem`, `SysCoreShears`, `ToolRegistry`, `ToolEvents`), Block-Tags: `de.mts.syscore.platform.registry.ModBlockTags`.

## 1. Tiers (`SysCoreToolTier` → `ToolMaterial`)

| Tier | incorrectBlocksForDrops | uses | speed | attackDamageBonus | enchantability | Reparatur |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| SILVER | `#minecraft:incorrect_for_iron_tool` | 190 | 8.0 | 1.5 | 20 | `#c:ingots/silver` |
| COBALT | `#minecraft:incorrect_for_iron_tool` | 680 | 7.0 | 2.5 | 14 | `#c:ingots/cobalt` |
| TITANIUM | `#minecraft:incorrect_for_diamond_tool` | 1450 | 9.0 | 3.0 | 12 | `#c:ingots/titanium` |
| TUNGSTEN | `#minecraft:incorrect_for_netherite_tool` | 2400 | 8.5 | 4.5 | 10 | `#c:ingots/tungsten` |
| OSMIUM | `#syscore:incorrect_for_osmium_tool` (leer) | 3200 | 10.5 | 5.0 | 16 | `#c:ingots/osmium` |

- `#syscore:needs_osmium_tool` (leer, reserviert) ist in **allen** `minecraft:incorrect_for_*_tool`-Tags eingetragen. Vanilla vererbt diese Tags nicht untereinander, daher die explizite Eintragung pro Tier.
- TUNGSTEN & OSMIUM sind `fireResistant()`.

## 2. Attribut-Matrix (`baseDamage`, `attackSpeed`)

| Tier | Schwert | Spitzhacke | Axt | Schaufel | Hacke | Paxe (Haltbarkeit) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| SILVER | 3, -2.3 | 1.0, -2.7 | 5.5, -3.0 | 1.5, -2.9 | -1.5, -1.0 | 5.0, -3.0 (305) |
| COBALT | 3, -2.4 | 1.0, -2.8 | 5.5, -3.1 | 1.5, -3.0 | -2.5, -0.5 | 5.0, -3.1 (1090) |
| TITANIUM | 3, -2.3 | 1.0, -2.7 | 5.0, -2.9 | 1.5, -2.9 | -3.0, 0.0 | 4.5, -2.9 (2320) |
| TUNGSTEN | 3, -2.5 | 1.0, -2.9 | 5.0, -3.1 | 1.5, -3.1 | -4.5, 0.0 | 4.5, -3.1 (3840) |
| OSMIUM | 3, -2.4 | 1.0, -2.8 | 5.0, -3.0 | 1.5, -3.0 | -5.0, 0.0 | 4.5, -3.0 (5120) |

Effektiver Schaden = `1 + baseDamage + attackDamageBonus` (identisch zu 1.21.1 `createAttributes`).

## 3. Sonder-Eigenschaften & Tooltips (`ToolEvents`)

- **Silber-Waffen** (`silver_sword`, `silver_axe`, `silver_paxe`): `LivingIncomingDamageEvent` → `+3.0` Schaden gegen `#minecraft:undead` (nur direkter Nahkampf mit der Waffe in der Haupthand).
- **Tooltips** (Client, `ItemTooltipEvent`): `+3 Schaden gegen Untote` (`#79BAFF`), `Leichtbau: Erhöhte Angriffsgeschwindigkeit` (`#A9B7CC`, Titan), `Hitzebeständig` (`#E0A82E`, Wolfram/Osmium), `Spitzhacke & Axt kombiniert` (`#A9B7CC`, Paxes), `Industrie-Klinge (Dispenser- & Automatisierungsfähig)` (`#79BAFF`, Scheren).

## 4. Rezepte

| Tier | Kopf | Stiel |
| :--- | :--- | :--- |
| SILVER | `#c:ingots/silver` | `#c:rods/wooden` |
| COBALT | `#c:ingots/cobalt` | `#c:rods/iron` (Industrie-Griff ab Mid-Game) |
| TITANIUM | `#c:ingots/titanium` | `#c:rods/iron` |
| TUNGSTEN | `#c:ingots/tungsten` | `#c:rods/carbon` |
| OSMIUM | `#c:ingots/osmium` | `#c:rods/tungsten` |

- Paxe: `P M A / _ H _ / _ H _` (P = `<tier>_pickaxe`, M = `#c:ingots/<tier>`, A = `<tier>_axe`, H = Tier-Stiel).
- Scheren (2x2): `_ P / P B` — Titan: `#c:plates/titanium` + `#c:bolts/iron`; Wolfram: `#c:plates/tungsten` + `#c:bolts/titanium`.

## 5. Industrie-Scheren (`IndustrialShearsItem extends ShearsItem`)

| Item | Haltbarkeit | Speed-Faktor | Reparatur | Enchantability | Feuerfest |
| :--- | :---: | :---: | :--- | :---: | :---: |
| `titanium_shears` | 1500 | 1.5 | `#c:ingots/titanium` | 12 | Nein |
| `tungsten_shears` | 3200 | 2.0 | `#c:ingots/tungsten` | 10 | Ja |

- Tool-Regeln: Spinnennetz `15 × f` (correctForDrops), `#leaves` `15 × f`, `#wool` `5 × f`, Ranken/Leuchtflechte `2 × f`.
- Alle `ItemAbilities.DEFAULT_SHEARS_ACTIONS` bleiben erhalten; Dispenser-Verhalten (`ShearsDispenseItemBehavior`) wird in `FMLCommonSetupEvent#enqueueWork` registriert.
- **Automatisierungs-Vertrag:** SysCore-Maschinen akzeptieren Scheren ausschließlich über `stack.canPerformAction(ItemAbilities.SHEARS_HARVEST)` bzw. `stack.is(Tags.Items.TOOLS_SHEAR)` – niemals über `Items.SHEARS`.

## 6. API-Abbildung 1.21.1 → 26.1

| 1.21.1-Spezifikation | Umsetzung in 26.1 |
| :--- | :--- |
| `SimpleTier` | `ToolMaterial`-Record |
| `DiggerItem` / `*.createAttributes` | `Item.Properties#tool/pickaxe/sword`, `AxeItem/ShovelItem/HoeItem(material, dmg, speed, props)` |
| `PaxeItem extends DiggerItem` | `PaxeItem extends Item` + `ToolMaterial#applyToolProperties(props, #syscore:mineable/paxe, …)` + `.durability(paxe)` |
| `DEFAULT_PICKAXE_ACTIONS ∪ DEFAULT_AXE_ACTIONS` | `DEFAULT_AXE_ACTIONS` (Pickaxe-Abilities existieren in NeoForge 26.1 nicht mehr; Abbau läuft über die Tool-Komponente) |
| `isValidRepairItem` / `getEnchantmentValue` | `Item.Properties#repairable(TagKey)` / `#enchantable(int)` |

## 7. Tags

- Item: `minecraft:{swords,pickaxes,axes,shovels,hoes}`, `c:tools`, `c:tools/melee_weapon` (Schwert, Axt, Paxe), `c:tools/mining_tool` + `minecraft:cluster_max_harvestables` (Spitzhacke, Paxe), `c:tools/shear` (Scheren), `minecraft:enchantable/{durability,vanishing,mining,mining_loot,weapon,sharp_weapon,sword,fire_aspect}` je nach Werkzeug.
- Block: `syscore:mineable/paxe` = `#minecraft:mineable/pickaxe` + `#minecraft:mineable/axe`; `syscore:needs_osmium_tool`, `syscore:incorrect_for_osmium_tool`.

## 8. Texturen

Generator: `tools/generate_element_textures.py`, Templates: `tools/templates/tools/{sword,pickaxe,axe,shovel,hoe,paxe,shears}.png` (3-Zonen-Maske: Kopf/Klinge, Griff, Zwinge/Bolzen). Handheld-Werkzeuge → `minecraft:item/handheld`, Scheren → `minecraft:item/generated`.

## 9. Abnahme (manuell im Spiel)

1. `silver_pickaxe`/`cobalt_pickaxe` bauen Diamanterz ab, aber kein Obsidian; `titanium_pickaxe` baut Obsidian ab.
2. `titanium_paxe` baut Obsidian und Eichenstämme mit voller Geschwindigkeit ab und entrindet Holz per Rechtsklick.
3. Ein Werfer mit `titanium_shears`/`tungsten_shears` schert Schafe und erntet volle Bienenstöcke (−1 Haltbarkeit).
4. `tungsten_*`, `osmium_*` und `tungsten_shears` verbrennen nicht in Lava.
5. Alle Werkzeuge nehmen am Zaubertisch die passenden Verzauberungen an.
