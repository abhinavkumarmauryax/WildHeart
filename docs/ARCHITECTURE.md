# WildHeart — Architecture

Detailed subsystem designs live in [`docs/design/`](design/):
[Seasons & Time](design/SEASONS_AND_TIME.md) ·
[Climate Model](design/CLIMATE_MODEL.md) ·
[Hydrology](design/HYDROLOGY.md) ·
[Ecosystems & Soils](design/ECOSYSTEMS_AND_SOILS.md) ·
[Caves & Underground](design/CAVES_AND_UNDERGROUND.md) ·
[World Simulation](design/WORLD_SIMULATION.md) ·
[Oceans & Marine](design/OCEANS_AND_MARINE.md) ·
[Agriculture](design/AGRICULTURE.md) ·
[Player Interaction](design/PLAYER_INTERACTION.md) ·
[Addon API](design/ADDON_API.md) ·
[Geology & Materials](design/GEOLOGY_AND_MATERIALS.md) ·
[Gameplay Systems](design/GAMEPLAY_SYSTEMS.md) ·
[Volcanoes, Earthquakes & Hazards](design/VOLCANOES_AND_HAZARDS.md) ·
[Config & Presets](design/CONFIG_AND_PRESETS.md)

## 1. No new world type: modifying the default Overworld

The player picks the vanilla **Default** world preset. WildHeart changes what
that preset generates:

- **`minecraft:overworld` noise settings override** — a datapack-loaded
  replacement of the vanilla overworld `NoiseSettings` (density functions,
  surface rules, sea level, default blocks, aquifers and cave settings). Mod
  datapack JSON loads after vanilla, so the same IDs (`minecraft:overworld`)
  get WildHeart's values while the preset itself stays vanilla.
- **Biome source** — the overworld's multi-noise biome source is replaced with
  a WildHeart climate layout. Vanilla biome IDs are kept (same
  `minecraft:plains`, `minecraft:desert`, …) with overhauled parameters,
  features and spawn settings, so structures and datapacks referencing vanilla
  biomes keep working. New WildHeart biomes, where needed, are placed with
  TerraBlender/Lithostitched injectors so they appear inside the default
  preset too.
- **Biome modifiers** (`neoforge:biome_modifier`, JSON) adjust vanilla biome
  features/spawns without code.
- **Lithostitched terrain injection** applies additional density-function
  terrain shaping (its `anchored`/FastNoise density types) in a
  datapack-compatible way.
- Everything above is generated with NeoForge **datagen** providers
  (`GatherDataEvent`) so JSON stays in sync with code constants.

Why not a `ChunkGenerator` mixin or a custom preset? Because the requirement
is *"just create a world"*. Data-driven overrides keep full datapack/Mod
compatibility, keep worldgen inside vanilla's optimised noise pipeline, and
avoid a separate world type entirely.

## 2. Earth-systems model (worldgen)

Worldgen climate/terrain fields (all seed-derived, low-frequency first):

| Field | Source | Drives |
|---|---|---|
| Explicit plates | precomputed Voronoi plate layout (finite world, §2.1) | continents/oceans, mountain ranges, volcano arcs, rifts, faults |
| Continentalness | vanilla-like, extended | oceans vs land, shelf/beach |
| Erosion | vanilla-like | plains vs hills, river carving |
| Ridge / peaks | vanilla-like + plate field | mountains, volcanoes |
| Temperature | latitude-proxy (distance from "equator" line) + altitude lapse rate + continent/coast moderation | biome, surface rules, snow, vegetation |
| Humidity | wind/coast/ocean proximity noise | biome, rivers/lakes, vegetation density |
| Weirdness | vanilla | biome variants, cave character |

- **Surface rules** choose top blocks by climate + geology: limestone plains,
  marble outcrops, sand/gravel/clay by hydrology, soil types by climate,
  snow/ice by temperature & season-independent altitude.
- **Caves** start from tuned vanilla cheese/spaghetti + aquifers, then rock-
  type banding (limestone cave systems behave differently from granite ones)
  via density features (Lithostitched `density` feature type).
- **Hydrology** — sea level, river/lake carving in the terrain density,
  aquifer settings, beach/riverbed surface rules.
- **Volcanoes** — cone landforms where plate ridges intersect "hotspot"
  noise, built from density + a placed feature for crater/vent/lava.

### 2.1 Finite world & precomputation

The world is finite (`worldBorderSize`, default 8000, min 4000). At Create
time the client calculates the full plate layout from seed + profile —
**everything derives deterministically from the world seed** (dedicated
seeded RNG streams per subsystem, sim-versioned; GEOLOGY §1.0). Initial
plate arrangement uses **Domain-Warped Fractal Noise** by default (first
implemented; flood-fill, perturbed-Voronoi and particle-convection methods
follow later),
(GEOLOGY_AND_MATERIALS §1: `plates = max(13, round(13 × (size/4000)²))`)
and embeds it in the generated datapack; custom density-function types then
sample a cached raster of plate/boundary fields in O(1) per sample.
Elevation tapers to ocean at the edges, and the vanilla world border is set
to the chosen size on first load.

**Vertical dimension.** The generated datapack also overrides the
`minecraft:overworld` dimension type's `min_y` / `height` /
`logical_height` from the independently-configured lowest/highest Y inputs
(entered default −750/+1500, permitted −2000…+2000, span ≤ 4000, effective
defaults **−752/+1504** after rounding — see CONFIG_AND_PRESETS). Verified
26.3 engine constraints (`DimensionType` codec/constructor): `min_y` and
`height` must be multiples of 16, `height` ∈ [16, 4064], upper boundary
(`min_y + height`) ≤ 2032 exclusive, lowest ≥ −2032; our ±2000 UI limits sit
inside those. UI rounding is `round(v/16)×16` applied per boundary, with
clamping and span validation before the datapack is written. Note the cost:
the default span of 2256 blocks is 141 chunk sections per column vs
vanilla's 24 — Phase 2 must benchmark generation/lighting/memory per height
preset (§6).

Plates are explicit simulated objects
(type, velocity, neighbours) — neighbouring plates classify each boundary
as convergent/divergent/transform, which drives ranges, arcs, rifts and
faults. This is the core of "calculate everything before creating the
world": planetary structure is decided up front, local noise adds detail
during generation.

**Tectonic time.** Before creation, plates are integrated over
`geologicalYears` (actual years, numeric input + 0–10 billion slider,
default **1,000,000,000**): boundaries migrate, uplift/trench/rift/volcanic
fields accumulate along their paths, and erosion wears ranges toward
equilibrium (GEOLOGY_AND_MATERIALS §1.5). The generated datapack embeds the
simulation inputs; the identical bounded simulation materialises the final
rasters once on load, deterministically. **After creation plates never move
again** — there is no runtime tectonic simulation by design.

## 3. Gameplay systems (runtime)

All runtime systems are **server-side, sampled, and cached**:

- **Seasons engine** — a `SavedData` holds world day count. Season =
  `floor(day / seasonLength) % 4` (configurable). Drives temperature offset,
  foliage colour data synced to clients, crop growth modifiers, precipitation
  type (rain vs snow) overrides, and day length.
- **Custom day length** — `doDaylightCycle` is disabled for WildHeart worlds
  and server time is advanced manually each tick by a season-dependent
  fraction (stored as fractional time in `SavedData`). Sleep/sunrise handling
  is bridged carefully; this is the riskiest system and gets its own spike.
- **Temperature** — per-player value sampled every ~100 ticks: biome base
  temperature + altitude lapse + season + time of day + weather − equipment/
  shelter modifiers. Effects: slow drain/debuffs at extremes, HUD feedback.
- **Wind** — global wind vector from slow noise over time + altitude factor.
  Effects: particle drift, arrow/projectile drift (later), fire spread rate,
  leaf/snow particles, sailing/flight feel (later).
- **Hunger/survival** — food exhaustion multiplier from temperature, activity
  and season; configurable to vanilla-like at the mildest preset.
- **Progression** — material/climate gating of recipes as a later phase
  (`neoforge:recipe_condition` / custom conditions driven by world settings).
- **Volcanic & seismic hazards** — plates stay frozen after creation, but
  volcanoes (magma-chamber pressure, dormant/active states, eruptions) and
  faults (stress accumulation, magnitudes, Omori aftershocks) keep running
  from the saved geological configuration, with secondary hazards
  (tsunami, landslide, avalanche, liquefaction, ashfall, lahar)
  propagating through terrain/climate/wind/weather systems
  ([VOLCANOES_AND_HAZARDS.md](design/VOLCANOES_AND_HAZARDS.md)).

Sampling rule of thumb: **nothing scans the world per tick**. Per-player or
per-chunk values are computed on intervals (≥ 20 ticks, typically 100),
cached in maps/`SavedData`, and invalidated lazily.

### 3.1 Multiplayer & dedicated servers (server-authoritative)

WildHeart fully supports multiplayer and dedicated NeoForge servers.
**The server is the only simulator** — clients never calculate world
state independently:

- **Authority:** calendar/season clock, weather, volcano pressure,
  fault stress, hazard events, water levels, resource stocks, wildlife
  populations and climate drift live in server `SavedData`/SYNCED config
  (26.3 `ModConfig.Type.SYNCED` — verified by spike; values readable only
  from world-load time, per-world overridable via `<world>/syncedconfig/`)
  (WORLD_SIMULATION §3 tiers are all server-side; "local" means near
  players *on the server*). Terrain chunks are generated server-side from
  the saved plate/config data (the baked datapack + deterministic rebuild)
  and sent as ordinary chunk packets — clients do not generate terrain.
  Lithostitched/TerraBlender are therefore required on both sides so the
  client and server agree on registries/biomes, while YACL is declared
  client-only: a dedicated server needs no config-screen library and must
  never class-load client code.
- **Synchronisation (throttled, delta-first):** on login each client
  receives one compact snapshot (calendar/season, weather state, active
  hazard/volcano states, its own temperature/wind sample, synced settings).
  Afterwards only changes flow: season/weather transitions, per-player
  samples on interval/change, and event broadcasts radius-limited to
  affected players (e.g. earthquake shake, eruption warnings nearby).
  Full rasters/field data are **never sent** — clients need only vanilla
  biome/chunk packets plus these small payloads (NeoForge custom payloads;
  exact 26.3 registration API verified at implementation). Joining during
  an ongoing eruption/storm gives the current state from the snapshot.
- **Consistent behaviour:** one shared simulation state for all players;
  regional differences (hemisphere season, altitude temperature) are
  computed server-side per player/location and reflected identically for
  anyone observing the same place. Client code is cosmetic only
  (particles, shake, foliage colours, HUD) driven by synced snapshots.
- **Dedicated-server workflow:** place the generated datapack (+ profile)
  in the world folder and SERVER config before first start (headless; no
  Create World screen exists there). Per-world settings remain the saved
  snapshot (§4) — global server config edits affect new worlds only.
  Server operators get the same profile export/import as clients
  (CONFIG_AND_PRESETS §5) via files, documented for headless installs.

## 4. Customization: before creation first

Three layers, in priority order:

1. **Pre-creation screen (primary).** A **WildHeart** button added **next to
   the world-type button** on the vanilla Create World screen (client mixin
   into the create-world flow) opens a
   [YACL](https://docs.isxander.dev/yet-another-config-lib) screen
   with every setting, grouped: World (terrain amplitude, sea level, plate
   activity, volcanoes, cave density…), Climate & Seasons (enabled, lengths,
   temperature range, day-length variation…), Gameplay (wind strength,
   temperature/hunger effects…), Performance (density budget presets).
   On *Create*, the chosen profile is snapshotted:
   - gameplay/climate settings → written for the new world and imported into
     its `SavedData` on first load;
   - **worldgen settings → a generated datapack is written into the new
     world's `datapacks/` folder before the world is created**, so the
     parameterized worldgen JSON is active for generation. This is the only
     reliable way datapack-driven worldgen can honour pre-creation choices.
     The finite-world plate layout is calculated here too (§2.1): the
     `worldBorderSize` text field (default 8000, min 4000) plus seed produce
     the plate list embedded in the datapack, and the UI shows the derived
     plate count live.
2. **Mods-menu config screen** (YACL via NeoForge `IConfigScreenFactory`) —
   same screen, for browsing defaults / client preferences.
3. **Per-world config file** (`wildhearts-common.toml` via NeoForge
   `ModConfigSpec`, synced) — the persisted, server-authoritative copy of a
   world's settings; editable in-game where safe (terrain settings locked
   once chunks exist, and labelled as such).

Presets: *Vanilla-like*, *Realistic (default)*, *Extreme Earth*,
*Performance*, plus fully custom. Every toggle has a performance note.

## 5. Dependencies (26.3 / NeoForge) — policy & current decisions

Rule: a library becomes a **hard dependency only if** it has a maintained
NeoForge build for our exact Minecraft version, is stable enough to build a
mod on, and earns its runtime cost. Dev uses `localRuntime`; players install
it as a normal mod. **Libraries are never bundled, shaded, or jar-in-jar
embedded into WildHeart** — they are declared dependencies that users
download externally (see [DEPENDENCIES.md](DEPENDENCIES.md) for the verified
requirements of each one). This keeps licensing clean (WildHeart is
All Rights Reserved; libraries keep their own licenses) and avoids
licence/linkage issues from embedding other authors' code.

| Library | Version pinned (target) | Status | Role |
|---|---|---|---|
| Lithostitched | 2.0.8-neoforge-26.3 | ✅ Adopt | Terrain injection (`wrap_noise_router` on `ridges`/`temperature`/… — 26.3 router fields verified against the game jar), new density types, biome/feature injectors, worldgen modifiers |
| TerraBlender | 26.3.0.0.9 | ✅ Adopt | Biome placement/blending inside the default preset |
| YACL (YetAnotherConfigLib) | 3.9.7+26.3-neoforge (modId `yet_another_config_lib_v3`) | ✅ Adopt | All config/customization screens (client-side declaration) |
| WorldWeaver | — | ⏸ Defer | Early/unstable upstream API; NeoForge builds unofficial. Re-evaluate when API stabilises |
| BCLib | — | ⏸ Defer | NeoForge via unofficial port; upstream adds its own world type, against our constraint |

Licence note: TerraBlender and YACL are LGPL — used as external runtime
dependencies (never shaded/bundled), which keeps that simple. Full verified
requirements, version ranges and side declarations:
[DEPENDENCIES.md](DEPENDENCIES.md).

## 6. Performance rules

1. Worldgen stays in the **density-function pipeline**; avoid custom
   `ChunkGenerator` subclasses and per-block Java in generation.
   Optimisations must preserve geological consistency (scientific
   plausibility first): terrain, surface rocks, caves and (§ later) ores
   sample the *same* precomputed plate/boundary/fault fields — runtime
   shortcuts may not invent geography that contradicts the simulation.
2. Noise budget: low-frequency fields are sampled at coarse cell sizes;
   every added density node must be justified. (The earlier "~10–20% of
   vanilla" chunk-gen target was **cancelled** by decision — the tall
   default world is accepted to cost more; timings are still measured with
   `runGameTestServer`/fixed-seed benchmarks and recorded per preset so
   the trade-off stays visible and the Performance preset stays honest.)
3. Runtime systems sample on intervals (see §3); no block scanning, no
   per-tick biome lookups for all entities.
4. Features are datapack-configured (`configured`/`placed_feature`) so their
   counts are tunable and they early-out on conditions (biome, height,
   temperature) before expensive placement.
5. Client rendering additions (seasonal colours, wind particles) are
   cosmetic-only, capped, and part of the Performance preset.
6. Vertical span multiplies per-column section work (default 2256 blocks =
   141 sections vs vanilla 24): benchmark generation, lighting and chunk
   memory per height preset before shipping defaults; the Performance
   preset ships a much shorter span.
7. Every system ships with an **off/mild/realistic** config level, defaulting
   to a preset that keeps a vanilla-grade machine comfortable.

## 6.1 World simulation architecture (pipeline, grids, runtime tiers)

Generation is a **dependency-driven staged pipeline** (tectonics → crust/
composition → elevation → hydrology → climate → soils/ecosystems → caves →
finalise+save), each stage consuming the previous fields; the resulting
simulation state is retained in `SavedData` for gameplay. Simulation runs
on **hierarchical 2D grids** (global ~128-block cells for planetary
climate, regional ~8-block main raster, local block-level detail via noise
at generation), with resolutions configurable in Advanced settings
(trading generation time/memory for detail). After creation, everything
except plate motion keeps evolving under a **multi-scale runtime**: global
systems on slow closed-form updates, regional systems sampled per loaded
region, local materialised block changes near players inside hard tick
budgets, and **inactive regions accumulate elapsed time and catch up in one
bounded pass when loaded** — a living world without per-tick world scans.

## 7. Package layout (evolution of the template)

```
io.github.abhinavkumarmauryax.wildheart
├── WildHeart.java            # @Mod entry, registries, config registration
├── WildHeartClient.java      # client setup, config screen factory
├── config/                   # ModConfigSpec definitions + profiles/presets
├── worldgen/                 # datagen: noise settings, density fns, biomes,
│                             #   surface rules, features
├── gameplay/                 # seasons, temperature, wind, hunger systems
├── registry/                 # blocks/items (rocks, soils, minerals)
└── client/
    └── screen/               # YACL customization screens (incl. pre-creation)
```

## 8. Modular architecture & independent disablement

WildHeart is a collection of independent-but-interconnected modules with
defined interfaces (field providers in, fields/events out), not a monolith:

| Module | Responsibility | Disable fallback |
|---|---|---|
| Core Simulation Engine | calendar/clock, multi-scale scheduler, determinism RNG streams, module registry, `SavedData` state, **shared environmental physics framework** (common wind/temperature/water/solar/material queries, PHYSICS_FRAMEWORK.md) | always on (the spine everything registers with); individual physics subsystems/coefficients themselves configurable/disableable |
| Geological & Tectonic Engine | plates, boundaries, faults, crust/composition, ores *(creation-time; locked per world after creation)* | Vanilla-like preset: vanilla overworld untouched |
| Terrain & Hydrology Engine | elevation fields, drainage, rivers/lakes, groundwater, glaciers, oceans | static water levels; vanilla-ish terrain detail only |
| Climate & Atmosphere Engine | derived climate fields, weather, storms, sky state (§CLIMATE 7–8) | vanilla biome temperatures/weather sky |
| Ecosystem & Biodiversity Engine | ecoregions, vegetation, soils, habitats, wildlife, succession | vanilla biome vegetation/spawns |
| Survival & Gameplay Engine | temperature, wind, hunger, agriculture, domestication | vanilla survival rules |
| Civilization & NPC Engine | settlements/populations/light pollution (future scope) | vanilla villages untouched |
| Materials, Crafting & Progression Engine | custom blocks/items/recipes gating | vanilla progression; existing blocks remain placed |
| Rendering, UI & Configuration | sky rendering, HUD, YACL screens, profiles | vanilla sky/HUD; config files only |

Rules: every module (except Core) has a per-world enable toggle (+ levels
where §6.7 applies); modules may only depend on *fields/events* of others,
never on their internals, so disabling one degrades dependents to the
fallback above instead of breaking them (e.g. ecosystems off ⇒ vanilla
vegetation on WildHeart terrain; climate off ⇒ vanilla biome temps on
WildHeart geography). Creation-time modules lock at world creation (their
toggle is a pre-creation setting, labelled as such); runtime modules toggle
live. This modularity is also the development/testing unit: modules ship
and benchmark independently.

**Addon extension points:** other mods extend WildHeart through the public
Addon API (ADDON_API.md) — material/species definitions, physics/field
providers, worldgen components, pipeline-stage contributions, progression
hooks — behind defensive wrappers and API version ranges. Core modules
expose fields/events only; addons never reach internals, and their
parameters join the nine-category customization interface.
