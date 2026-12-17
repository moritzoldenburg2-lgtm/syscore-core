# SysCore Core — Hardcore / GregTech Progression Specification (T0 → T1A → T1B → T2 → T3 → T4)

Authoritative progression architecture for `syscore-core`, integrating:
1. Rubber Tree Worldgen, `wood_extractor`, and the 4-Fluid Polymer Chain (`raw_latex`, `molten_vulcanized_rubber`, `molten_silicone_rubber`, `molten_ptfe`).
2. 7 Industrial Alloys (`AlloyRegistry`: `bronze`, `brass`, `steel`, `soldering_alloy`, `cupronickel`, `osmiridium`, `red_alloy`).
3. 7 Tier-0 Durability Crafting Tools (`CraftingToolItem` in `iron` [128] & `steel` [512]: `forge_hammer`, `wire_cutter`, `metal_file`, `mortar`, `wrench`, `screwdriver`, `hand_saw`) + `treetap` [64].
4. Diabolical Tier-1 Split (**T1A Overworld** vs. **T1B Nether-Precision**), `MechanicalPartRegistry` (Screws, Small Gears, Reinforced Plates, Bearings, Multi-Gear Gearboxes, Chassis, PSU/Control Panels, and 7 Dedicated Process Cores).
5. 4-Group Machine Recipes (all strictly `<= 9` crafting slots) and 3-Stage Milestone DAG Verification (`ProgressionDagAuditTest`).

---

## 1. Workstation Sub-Process Mapping

Every `syscore:machine_processing` recipe maps deterministically to one of the 12 physical Core workstations:

| Physical Block | Accepted `machine` Sub-Processes | Input Slots / Fluid Tanks |
| :--- | :--- | :--- |
| `syscore:wood_extractor` | `wood_extractor` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:crusher` | `crusher`, `pulverizer`, `centrifuge`, `precision_saw` | 1 Item In, 2 Item Out |
| `syscore:plate_bender` | `plate_bender`, `rolling_mill`, `metal_former`, `compactor`, `extruder`, `weaving_press` | 3 Item In, 2 Item Out |
| `syscore:wiremill` | `wiremill`, `coiler` | 2 Item In, 2 Item Out |
| `syscore:electric_furnace` | `electric_furnace` (+ Vanilla `smelting` & `blasting`) | 1 Item In, 2 Item Out |
| `syscore:assembler` | `assembler` | 6 Item In (3x2), 2 Fluid In, 2 Item Out |
| `syscore:arc_smelter` | `arc_smelter`, `induction_smelter`, `arc_furnace`, `thermal_extractor`, `crystal_grower` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:fluid_caster` | `fluid_caster`, `fluid_bottler` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:electrolyzer` | `electrolyzer`, `evaporator` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:chemical_reactor` | `chemical_reactor`, `chemical_mixer`, `chemical_refiner` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:cryo_separator` | `cryo_separator`, `air_collector`, `air_separator`, `cryo_condenser`, `cryo_fractionator` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |
| `syscore:nuclear_cell` | `nuclear_cell`, `breeder_reactor`, `nuclear_reprocessor` | 2 Item In, 2 Fluid In, 4 Item Out, 4 Fluid Out |

---

## 2. Rubber Tree, Polymers, 7 Alloys & T0 Tools

### 2.1 Rubber Tree (`de.mts.syscore.registry.rubber`)
- **Blocks:** `rubber_log`, `stripped_rubber_log`, `rubber_resin_log` (`has_resin`, `facing`), `rubber_wood`, `rubber_planks`, `rubber_leaves`, `rubber_sapling`.
- **Worldgen:** `syscore:rubber_tree` + `syscore:rubber_trees` in `#syscore:has_rubber_trees` (`minecraft:swamp`, `minecraft:mangrove_swamp`, `#minecraft:is_jungle`, `#minecraft:is_forest`, step `vegetal_decoration`, 25 % trunk blocks as `rubber_resin_log[has_resin=true]`).
- **`treetap` (64 durability):** Right-click `rubber_resin_log[has_resin=true]` → `1–3x rubber_droplet`, sets `has_resin=false` (regenerates via `randomTick`).
- **T1A `plate_bender` Rubber Relief:** `1x rubber_bar -> 1x rubber_sheet` (`800 FE`, `40t`) and `1x rubber_sheet -> 2x rubber_ring` (`600 FE`, `30t`) bridge the gap between T0 hand-hammering and the T1B `chemical_reactor` (5x vulcanization boost).

### 2.2 The 7 Industrial Alloys (`de.mts.syscore.registry.alloy`)
- `bronze` (`#C78B46`), `brass` (`#D4B44C`), `steel` (`#65768F`), `soldering_alloy` (`#9CAAB5`), `cupronickel` (`#C99D85`), `osmiridium` (`#4E74BA`), `red_alloy` (`#B82E2E`).
- Vanilla furnace/blasting shortcuts are disabled for all `BLAST_ONLY` and `ARC_FURNACE` elements (`ElementRegistry.requireArcFurnaceForRefractories = true`); only `SmeltingTier.FURNACE` metals, `bronze`, `brass`, `soldering_alloy`, `red_alloy`, `steel_dust` (400t blast fallback), and early Sn/Pb/Zn mineral fallbacks allow Vanilla smelting/blasting.

### 2.3 The 7 Tier-0 Hand Tools (`CraftingToolItem`)
- `forge_hammer` (`#c:tools/hammers`), `wire_cutter` (`#c:tools/wire_cutters`), `metal_file` (`#c:tools/files`), `mortar` (`#c:tools/mortars`), `wrench` (`#c:tools/wrenches`), `screwdriver` (`#c:tools/screwdrivers`), `hand_saw` (`#c:tools/saws`) in `iron` (`128` durability) and `steel` (`512` durability).
- Lossy hand-forming applies strictly to T0/T1 metals (`iron`, `copper`, `tin`, `zinc`, `lead`, `silver`, `bronze`, `brass`, `steel`, plus `red_alloy` & `gold` foils/wires). `aluminum`, `cobalt`, `titanium`, `tungsten`, and `osmiridium` require powered machines.

---

## 3. Diabolical Tier-1 Split (T1A Overworld vs. T1B Nether-Precision) & 4-Group Machines

- **`machine_frame_lv` (9 slots):** `4x steel_plate + 4x bronze_rod + #c:tools/wrenches` (`iron_bolt` moved to `4x bronze_screw` in `heavy_chassis_t1a`).
- **T1A (Overworld-only, hours 5–15):** `circuit_lv_primitive`, `basic_gearbox` (2 distinct gears: `iron_gear` + `brass_small_gear`), `psu_lv`, `heavy_chassis_t1a` → unlocks `wood_extractor`, `crusher`, `plate_bender`, `wiremill`, `electric_furnace`.
- **T1B (Nether-Precision, hours 15–30 — requires Quartz, Glowstone, Blaze Powder, Obsidian):** `simple_processor`, `circuit_lv`, `precision_gearbox` (3 distinct gears: `steel_gear` + `bronze_gear` + `brass_small_gear`), `control_panel_lv`, `heavy_chassis_t1b`, `heavy_chassis_obsidian` → unlocks `assembler`, `fluid_caster`, `electrolyzer`, `chemical_reactor`, `arc_smelter`.
- **T2 (MV & SysCore IT, hours 30+ — requires Ender Pearls & Silicon Wafers):** `circuit_mv`, `ender_sync_core`, `heavy_gearbox_mv`, `copper_data_cable`, `autocrafter`, `network_tester`, `ar_goggles`.
- **T3 (HV) & T4 (EV):** `planetary_gearbox_hv`, `circuit_hv` → `cryo_separator` → Noble Gases (`Ar`, `He`) → `osmiridium` & `liquid_helium` → `circuit_ev` → `nuclear_cell` → `plutonium`.
