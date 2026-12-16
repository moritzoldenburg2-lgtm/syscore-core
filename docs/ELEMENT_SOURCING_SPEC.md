# Element Sourcing & Refining System Specification

Central architectural summary for `de.mts.syscore.registry.mineral` and `SysCoreDataGenerators`:

- **Goal:** Deterministic, 100% acyclic Survival sourcing for all **51 `ChemicalElement`s** without 1% RNG by-product rolls or redundant chemical bloat.
- **Auxiliary Process Fluids (`AuxiliaryFluid`):**
  - `brine` (`#B8D4D9`, density `1200`), `concentrated_brine` (`#94B8BF`, density `1450`), `sulfuric_acid` (`#D9C94A`, density `1840`, `syscore:corrosive`).
- **Auxiliary Intermediates (`AuxiliaryItem`):**
  - `rock_salt`, `borax_dust`, `kelp_ash`, `depleted_uranium_pellet`, plus `empty_ampoule` (`3x glass_pane + 1x tin_nugget -> 4x empty_ampoule`).
- **Four Deterministic Sourcing Pillars:**
  1. **Pillar 1 (`CompoundMineral`):** 13 geological compound ores (`bauxite`, `cassiterite`, `galena`, `sphalerite`, `pentlandite`, `ilmenite`, `chromite`, `cinnabar`, `fluorite`, `monazite`, Deepslate-only `wolframite`, `coltan`, `uraninite`) + `evaporite_deposit` (dual-pool `rock_salt` + `borax_dust`).
  2. **Pillar 2 (Brine & Electrolysis):** Water/Salt evaporation & electrolysis covering `H, O, Na, K, Cl, Li, Mg, Br, B, F`.
  3. **Pillar 3 (Vanilla Extraction & 2-Tier Air Separation):** Quartz (`Si`), Clay (`Al, Si`), Bone Meal (`P`), Dried Kelp (`I, K`), Sand (`Zr, Si`), Tier-1 `Air Collector` (`N, O, Ar`), and Tier-2 `Cryo Fractionator` (`Ne, He, Kr, Xe`).
  4. **Pillar 4 (Compound Refining, PGM/Copper Flotation & Nuclear Breeding):** Early-game 1:1 furnace fallbacks (`Sn, Pb, Zn`), full by-product refining trees, PGM & Copper flotation (`Pd, Ir, Mo`), and Breeder Reactor + Nuclear Reprocessor (`Pu`).
