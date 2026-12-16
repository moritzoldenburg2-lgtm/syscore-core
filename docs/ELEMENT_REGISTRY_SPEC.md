# ElementRegistry & Processing Chains — SysCore Core Specification

Data-driven 51-element industrial registry (`de.mts.syscore.registry.element.ChemicalElement` & `ElementRegistry`):
- **Categories:** `BASE_METAL` (12), `NOBLE_REFRACTORY` (11), `SEMIMETAL` (5), `REACTIVE_NUCLEAR` (7), `NONMETAL` (6), `GAS` (10).
- **Vanilla Overrides:** `iron`, `copper`, and `gold` reuse native Vanilla raw ores, ingots, nuggets, and storage blocks without duplicate registrations.
- **Fluids & Gases (`FluidUnits`):** `INGOT_MB = 144`, `AMPOULE_MB = 250`, `GAS_TO_CRYO_RATIO = 10`. Uses NeoForge `FluidType` + `BaseFlowingFluid` (`MOLTEN`, `LIQUID_RT`, `CRYO_LIQUID`, and negative-density `GAS` transported via `DataComponent`-backed `GasCanisterItem`).
- **Build-Time JAPPA Assets:** `tools/generate_element_textures.py` + `tools/templates/*.png` (5-step JAPPA hue-shifting, zero `#000000`, zero flat runtime tinting).
- **Datagen (`./gradlew runData`):** `SysCoreDataGenerators` emits all blockstates, models, loot tables, `c:` common tags (+ `aluminium` UK aliases & hazard tags), worldgen features/modifiers, localization, and all 19 processing machine rules.
