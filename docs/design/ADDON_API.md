# Design — Addon API & Extension Framework

Status: design (confirmed requirement). Other mods extend WildHeart
through an **official, documented API** as independent mods of their own —
WildHeart's core systems stay independent and addons plug in only through
controlled interfaces. Addons are external mods that depend on WildHeart
(never bundled into it; same external-dependency policy as libraries,
DEPENDENCIES.md).

## 1. API surface & versioning rules

- Public API lives under `io.github.abhinavkumarmauryax.wildheart.api.*`
  (published as a separate API artifact for compile-time use;
  `compileOnly` + dev `localRuntime`, exactly like the library deps).
  Everything outside `api` packages is internal and may change freely.
- **Semantic versioning:** `MAJOR.MINOR` API version, independent of mod/
  Minecraft versions. Minor = additive (new interfaces/parameters).
  Major = breaking (removals/signature changes) with migration notes;
  deprecated members are kept through one full major before removal.
- Addons declare compatibility in their `neoforge.mods.toml`:
  dependency on `wildheart` with `versionRange` covering the API range
  they were built against — loading fails cleanly outside it instead of
  crashing mid-simulation.
- **Defensive boundaries:** addon field providers / event contributors run
  behind framework wrappers — exceptions or invalid values degrade that
  contribution to neutral (logged), never corrupt core fields or crash
  the world load. Contributions may only read core fields and write
  *their own* field layers/override deltas (PLAYER_INTERACTION §1 rules
  apply to addons identically).

## 2. Extension points

| Area | Interface (data-driven where possible) |
|---|---|
| Geological materials | Material definitions (datapack JSON schema): rock/mineral name, composition class (igneous/sedimentary/metamorphic), formation conditions over simulation fields (pressure, temperature, basin, proximity…), block/item bindings, ore process type. Core places them by the same rules as its own rocks (GEOLOGY §2/§4). |
| Plants, animals, ecosystems | Species definitions: habitat suitability predicates over climate/soil/hydrology fields, ecoregion contributions, spawn/vegetation rule sets; behaviour hooks (growth/migration) via the ecosystem module's sampled interfaces. |
| Environmental & physical systems | Register new physics subsystems/fields through the shared framework (PHYSICS_FRAMEWORK §1): field providers, parameter/coefficient contributions (they appear in the Advanced physics group), interaction-matrix entries. |
| World-generation components | Custom density-function types (NeoForge registry), biome modifiers, configured/placed features, pipeline-stage field contributions at defined stage hooks (WORLD_SIMULATION §1 stages 1–7), plate-trait extensions (additional per-plate properties consumed by the addon). |
| Machines, tools, technologies | Standard NeoForge content + WildHeart progression hooks: recipe conditions keyed to materials/climate fields, material-property queries (density/strength) for machine/structural physics. |
| Survival & progression mechanics | Event/condition hooks into survival & progression modules (temperature/wind/agriculture contributions, custom effects with declared field inputs). |
| Simulation algorithms & parameters | Alternative implementations behind the same interfaces (e.g. another plate-arrangement method, erosion model) selectable in Advanced settings (§CONFIG 9. Advanced), registered with metadata (name/version/author). |

## 3. Configuration contribution

Addon parameters join the nine-category customization interface
(CONFIG_AND_PRESETS §2.1) under their declared category (or Advanced),
with the same scopes/ranges/validation as core settings, and are saved
per-world like everything else. The Advanced category also *lists*
installed addons + API versions (read-only status, from the mods list) so
players can see what a world depends on.

## 4. Developer support (ships with the API)

- Developer documentation: this `docs/design/` set as the reference,
  an ADDONS guide (getting started, material/species JSON schemas with
  examples, versioning/compatibility rules above).
- Javadoc-published API artifact + a maintained **example addon**
  (in-repo test module: one custom rock, one species, one deposit) built
  in CI against the public API only — proving the boundary stays clean.
- Compatibility test kit guidance: generate fixed-seed test worlds and
  diff their saved simulation summaries (determinism, GEOLOGY §1.0) to
  catch accidental core changes per API version.
