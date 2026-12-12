# Design — Configuration Schema & Presets

Status: design refinement (pre-implementation). Phase 1.

## 1. Setting scopes

| Scope | Storage | When it applies | Examples |
|---|---|---|---|
| **Pre-creation / worldgen** | profile at Create; baked into generated datapack in the new world | terrain already generated is never regenerated | sea level, terrain amplitude, plate activity, temperature scale, cave density |
| **Per-world gameplay** | NeoForge SERVER config + `SavedData` snapshot | live, synced client↔server | seasons on/off, season length, temperature/hunger/wind effects |
| **Client** | NeoForge CLIENT config | local only | HUD on/off, particles, foliage colours |

The pre-creation screen edits all three scopes (worldgen ones are labelled
"applies to new worlds"); the in-game screen shows worldgen values read-only
with that label, gameplay/client fully editable.

### 2.1 Interface structure (nine categories)

The customization screen (pre-creation button **next to the world-type
button**, and the same screen from the Mods menu) is organised into nine
categories, with subcategories and Advanced controls inside each:

| # | Category | Contents |
|---|---|---|
| 1 | **Basic** | presets selector, world seed (mirrors/syncs the Create World seed field), world size + boundaries (finite toggle, border size, vertical bounds) |
| 2 | **Geology** | tectonics (method, years, crust ratio, activity, speeds), geological history, rocks/materials, minerals/ores, caves |
| 3 | **Geography** | terrain & elevation, coastlines, hydrology (rivers/lakes/groundwater settings) |
| 4 | **Climate** | atmosphere & weather, seasons & calendar, sunlight/sky |
| 5 | **Ecology** | biomes/ecoregions, vegetation, wildlife, soil, oceans/marine |
| 6 | **Physics** | water, wind, fire, materials, structural physics (interactions/coefficients) |
| 7 | **Gameplay** | survival (temperature/hunger), agriculture, progression, civilizations |
| 8 | **Simulation** | grid resolutions, update frequencies, performance mode/budgets, time (calendar rates) |
| 9 | **Advanced** | individual objects (plates §3.1, rivers/basins, regions, species, deposits), algorithms (alternative implementations), dependencies status (libraries/addons + versions), experimental controls |

Creation-locked settings are badged "new worlds only" wherever they appear
(in-game screen shows them read-only).

## 2. Presets (concrete defaults)

Two layers: **utility presets** (Vanilla-like, Performance) and **scenario
presets** (world character). A preset selector sits at the top of the
customization screen; applying one fills every setting (with a confirm if
manual edits would be lost). **Any manual edit flips the profile to
"Custom"** (keeping the base preset name noted); every individual control
below remains available regardless of preset — presets are starting points,
never locks. Full manual customization covers world dimensions, geological
history (`geologicalYears`), plate generation (method/settings/Advanced
per-plate tab), climate, hydrology, ecosystems, simulation resolution,
calendar and gameplay systems.

Scenario presets (deltas from Earth-like; unlisted = Earth-like values):

| Scenario | Key settings |
|---|---|
| **Earth-like** (default; = Realistic column below) | continental 35%, 1B years, maxLatitude 60°, activity Normal |
| **Tropical** | temperature +6 °C base, humidity ×1.3, maxLatitude 35° (edges stay warm), continental 20% (archipelago seas), activity Normal |
| **Arid** | humidity ×0.45, temperature +3 °C, precipitation scarce (rain shadows extreme), continental 45% |
| **Cold / Ice Age** | temperature −8 °C base, maxLatitude 85°, glaciers extensive, continental 35%, activity Low |
| **Tectonically Active** | activity High, plateSpeedAverage ×1.5, geologicalYears 10B, volcano density high, continental 35% |
| **Extreme Earth** | the Extreme column below (4000 span, 10B years, amplitude 1.8) |

Utility presets (full-column overrides): **Vanilla-like** (finite off,
vanilla worldgen/climate, all gameplay systems off) and **Performance**
(coarse resolutions, short vertical span, reduced densities — terrain
systems on, cosmetic/gameplay systems minimised). The concrete matrix:

| Setting | Vanilla-like | Realistic (default) | Extreme Earth | Performance |
|---|---|---|---|---|
| Finite world / world size | off (infinite vanilla) | 8000 | 8000 | 4000 |
| Vertical bounds (lowest…highest Y) | vanilla (−64…320) | −752…1504 (span 2256) | −2000…2000 (span 4000) | −256…512 (span 768, proposed) |
| Geological years simulated (actual years; pre-creation only, frozen after) | n/a (vanilla) | 1,000,000,000 | 10,000,000,000 | 100,000,000 |
| Continental crust % (oceanic = rest) | n/a (vanilla) | 35 | 35 | 35 |
| Geological activity | n/a | Normal | High | Normal |
| Terrain amplitude (mountain height ×) | 1.0 (vanilla fields) | 1.3 | 1.8 | 1.1 |
| Plate activity (boundary boost) | off | on | on ×1.5 | on |
| Sea level | 63 | 63 | 56 | 63 |
| blocksPerDegree (latitude) | — (off) | 1000 | 600 | 1500 |
| Temperature field | vanilla biome temps | §2 formula | formula, ±5 °C noise | formula, no extra noise |
| Cave density multiplier | 1.0 | 1.15 | 1.4 | 0.85 |
| Volcanoes | off | on, rare | on, frequent | on, rare |
| Seasons enabled | off | on | on | on |
| Season length (days) | — | 7 | 10 | 5 |
| Day-length variation | off | on (table in SEASONS…) | stronger (±25%) | on |
| Temperature effects | off | mild→realistic tier | realistic + damage sooner | mild only |
| Wind | off | on (particles+arrows) | on + fire/snow drift | particles off, arrows on |
| Hunger multiplier | 1.0 | ≤1.6× at extremes | ≤2.0× | ≤1.25× |
| Seasonal foliage/crops | off | on | on | crops on, foliage off |

Presets are starting points; every cell is an individual setting.

## 3. Full setting schema (v1 target)

**World (pre-creation, worldgen-baked)**
`finiteWorld` bool · `worldBorderSize` **text input**, default **8000**,
minimum **4000**, proposed maximum 16000 — the **full side length of the
square world on both axes** (vanilla world border X/Z extent, 1:1; 8000 ⇒
8000×8000, x/z ∈ [−4000, 4000]) (validation: digits only, clamped with a
warning; derived plate count `max(13, round(13×(size/4000)²))` shown
read-only next to the field) · `edgeFalloff` 0.02–0.2 (fraction of size) ·
`lowestY` / `highestY` **independent inputs**, entered defaults **−750 /
1500**, permitted lowest **−2000**, highest **+2000**, max span **4000**;
both auto-rounded to the nearest 16 (`round(v/16)×16`) — effective defaults
**−752 / +1504**, span 2256, highest usable block 1503 (upper boundary
exclusive). Engine hard limits (26.3 `DimensionType`, verified): boundaries
16-aligned, lowest ≥ −2032, upper ≤ 2032, span ≤ 4064 — UI limits stay
inside them. UI shows derived total height + section count. Minimum span:
engine allows 16; a playable minimum is proposed at 256 (TBD in planning) ·
`terrainAmplitude` 0.5–2.5 · `plateActivity` 0–2 · `geologicalYears`
(**actual years**, menu label "Geological simulation time"): numeric input
stored as `long`, plain integer years (optional `M`/`B` suffixes accepted),
formatted display (e.g. `1,000,000,000 years (1.0 billion)`); **slider
0–10,000,000,000**, **default 1,000,000,000** — pre-creation only; plates
frozen after creation. Simulation steps are capped (~200) with step size
scaling to the span, so cost is independent of the year count ·
`plateSpeedAverage` (Advanced settings) average plate speed, default
**4.0 cm/yr**, range 0–12 (Earth-like); individual plates scatter around it
× seeded jitter × geological factor (crust type/age/thickness), clamped
0–15 cm/yr; per-plate speed+direction editable in the Advanced tab
(GEOLOGY §1.1.3) · `plateArrangement` {Domain-Warped Noise (default, first implemented),
Biased Flood-Fill, Noise-Perturbed Voronoi, Particle Convection}
(deferred methods appear when shipped) · `continentalPercent` 0–100 (default **35**; oceanic = 100 − value, shown
live; area-weighted target assigned by geological rules, GEOLOGY §1.1.2;
extremes warned, not forbidden) · `continentClustering`
{Clustered, Mixed, Scattered} (default Mixed) · `geologicalActivity`
{Low, Normal, High} (scales velocities/uplift/volcano rates) ·
`plateSizeScale` 0.5–2.0 (proposed; multiplier on the area-derived plate
count, preview updates) · `seaLevel` 40–80 ·
`maxLatitudeDeg` 30–85 (default 60; replaces blocksPerDegree — finite
worlds normalise latitude, CLIMATE_MODEL §1) · `equatorMode` {seed, fixed-0} ·
`temperatureScale` 0.5–1.5 · `humidityScale` 0.5–1.5 · `caveDensity`
0.5–2.0 · `aquiferWetness` 0–1 · `volcanoDensity` 0–2 · `oreRichness`
0.5–2.0 · `riverCarve` 0–1.5

**Seasons & time / Calendar (per-world)**
`seasonsEnabled` bool · `dayLengthTicks` 6000–96000 (default 24000 =
vanilla; game ticks per calendar day) · `yearLengthDays` default 28 ·
per-season durations (default 7 each, Advanced override; year = sum) ·
`seasonTransitionDays` 0–14 (default 3; lerp window, 0 = instant) ·
`dayLengthVariation` bool ·
`summerDayFraction` 0.5–0.65 / `winterDayFraction` 0.3–0.5 ·
`seasonTempAmplitude` 0–8 °C · `hemisphereFlip` bool (default on)

**Gameplay (per-world)**
`temperatureEffects` {off, mild, realistic} · `comfortLow/High` °C ·
`windStrength` 0–2 · `windParticles` client bool · `hungerTempFactor`
0–0.05/°C · `cropSeasonality` bool · `waterFreezing` bool

**Client**
`hudTemperature` bool · `hudWind` bool · `seasonalFoliage` bool ·
`windParticles` bool · `particleDensity` {low, medium, high}

**Simulation resolution (Advanced, pre-creation)**
`resolutionGlobal` / `resolutionRegional` raster cell sizes in blocks
(defaults ~128 / ~8 at 8000 world; regional adaptive to cap total cells
unless overridden) — finer = sharper fields, slower creation, more memory;
UI previews cell counts + estimated memory (WORLD_SIMULATION §2)

**Environmental physics framework (Core; global configurability)**
Per-subsystem toggles (wind effects, solar/thermal, water pressure/flow,
material/structural, erosion/transport), per-parameter coefficients with
units/ranges (drag, erosion rates, attenuation, albedo/density tables…),
accuracy mode {Simplified, Standard, Realistic}, per-subsystem resolution/
update-interval scaling, and the interaction matrix (wind→fire, wind→
erosion, solar→surface temperature, water→erosion, temperature→wind…)
(PHYSICS_FRAMEWORK.md §2)

**System modules (independent enable/disable; creation-locked ones labelled)**
Toggles for: tectonics *(creation-locked)*, hydrology, climate/atmosphere,
ecosystems, caves *(creation-locked fields)*, oceans/marine, agriculture,
survival gameplay, geological hazards, atmospheric hazards, civilization/
NPCs *(future)*, materials/progression, sky visuals *(client)*. Disabling
degrades dependents to fallbacks, never breaks the world
(ARCHITECTURE §8). Default: all on (Realistic).

**Performance (per-world, affects generation choices)**
`densityBudget` {performance, balanced, quality} — gates extra density
nodes/fields at datapack-generation time; `featureDensityScale` 0.5–1.5

### 3.1 Advanced category (9) — per-plate editing (pre-creation only)

The main customization screen stays high-level (ratio, distribution,
activity, years). An **Advanced tab** in the same screen exposes every
plate individually — generated on open from the current seed + high-level
settings (changing seed/size/years afterwards regenerates, with a confirm):

- Plate list (auto-named plates with type/area at a glance) → select one →
  editable traits: continental fraction, crust thickness, density, age,
  composition, basement elevation bias, velocity direction + speed,
  erosion resistance, volcanic potential (GEOLOGY §1.1.1)
- Actions: *Regenerate plates*, *Randomize plate*, *Reset plate to
  auto-calculated*, *Reset all*
- Live feedback: effective continental % recomputed from edits — if the
  player overrides the main-screen target, the tab shows both values and
  the effective one wins (datapack embeds the edited plate table)
- Advanced edits mark the profile "Custom plates"; the main screen shows a
  badge pointing at the tab

Individual plate properties are pre-creation only: once generated, the
plate table is frozen and saved with the world (GEOLOGY §1.5).

Beyond plates, the Advanced tab also lists and edits individual generated
objects — rivers/reaches, lakes/wetlands, watersheds, climate regions,
plant & animal species (density/population multipliers), and mineral
deposits (grade/depth/on-off) — computed from the seed before creation.
Edits store as a simulation override layer (deltas on the fields, baked
into the generated datapack + `SavedData`), validated for physical
consistency, and apply identically to generation and runtime; in-game, an
inspector tool exposes the same editors over the synced registries.
(PLAYER_INTERACTION.md §1)

## 4. Pre-creation flow (detailed)

1. Player opens Create World; **Customize WildHeart** button (client mixin)
   opens the YACL screen seeded from the active preset/profile.
2. *Done* returns to Create World (profile kept in memory + persisted to the
   client profile file, so it is the default next time).
3. On *Create New World*: before vanilla builds the level, WildHeart writes
   `saves/<world>/datapacks/wildheart_generated/` containing parameterized
   worldgen JSON (overworld noise settings, density functions, biome-source
   parameters — all generated from the profile), enables it, and only then
   lets creation proceed. The datapack is a normal world datapack: visible,
   editable, deletable (with the usual "world was generated with X" caveat).
4. On first server load, gameplay settings are imported into the world's
   `SavedData` + SERVER config; if the generated datapack is missing, the mod
   logs a clear warning and falls back to the shipped default preset
   (worldgen already baked into existing chunks is unaffected either way).
5. Dedicated servers: same profile via server config file / generated
   datapack placed in the world folder before first start (documented).

## 5. Sharing & reproducibility (seed + saved settings)

- **Seed determines the world:** seed + profile settings + `simVersion`
  fully determine the initial geological, geographical, climatic and
  ecological configuration (GEOLOGY §1.0). Same seed + same settings ⇒
  same initial world, every machine; different seed ⇒ different planet.
- **Saved with the world, independent of global settings:** the exact
  generation settings are stored in the world's generated datapack
  (`profile.json` + plate/sim data) and snapshotted into `SavedData`.
  An existing world never consults later changes to global/client mod
  settings — editing the global config affects only *new* worlds (and
  purely client preferences). Caveat, documented in-world: a future mod
  *version* that changes the simulation algorithm bumps `simVersion`;
  the saved plate summary stays authoritative for gameplay, and any
  terrain drift in ungenerated chunks behaves like a datapack change.
- **Sharing:** the customization screen can **export the profile**
  (seed + settings as portable JSON text/file) and **import** it
  (validated against the same ranges as §6) — a shared world is
  seed + profile, not seed alone. The exported profile is exactly what
  the generated datapack stores, so a downloaded world can also be
  inspected/recreated from its own folder.

## 6. Validation

Invalid datapack JSON must never brick a world: generation writes to a temp
folder, validates by re-parsing, and only then enables it; failure falls
back to the previous/default preset with a logged reason and an on-screen
note in the customization UI.
