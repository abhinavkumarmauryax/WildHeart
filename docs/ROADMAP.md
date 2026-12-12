# WildHeart — Roadmap

Phased so every milestone is playable and performance-checked before the next.
Nothing here adds a world type or a new dimension.

**Current focus: terrain only** (custom terrain, biomes, trees, geological
composition, world-generation rules + first earth materials). Gameplay
simulation — wind, hunger, temperature, seasons — is designed in
`docs/design/` but deferred until terrain is in place. Customization:
extensive pre-creation configuration via a button **next to the world-type
button** on the Create World screen.

**v1 scope (confirmed, AUDIT F7):** finite world + plates/climate fields +
terrain & hydrology geography (DEM-first) + first materials (limestone/
marble tier) + config/presets/creation screen. Behaviour systems
(hazards lifecycle, ecosystem behaviour, agriculture, hazards…) after v1.
Entry spikes before Phase 2 build-out: P2 router-wrap biome latitude
check, P3 create-screen datapack-timing hook (AUDIT Resolution).

## Phase 0 — Foundation ✅ / in progress
- [x] NeoForge 26.3 MDK base (ModDevGradle, Java 25), build + server-load verified
- [x] Vision / architecture / roadmap recorded (this folder)
- [ ] Add Lithostitched, TerraBlender, YACL as dependencies (compile +
      `localRuntime`); declare in `neoforge.mods.toml`; parity-check versions
- [ ] Replace template example content with a clean skeleton
      (registries in `registry/`, empty-but-wired datagen)
- [ ] CI build (GitHub Actions already in repo)

## Phase 1 — Config & customization platform
- [ ] `config/` — full `ModConfigSpec` (`wildhearts-common.toml`): world,
      climate/seasons, gameplay, performance groups + named presets
      (Vanilla-like / Realistic / Extreme / Performance)
- [ ] YACL screens in the nine-category structure (Basic…Advanced,
      CONFIG §2.1): Mods-menu config screen; pre-creation **Customize**
      button next to the world-type button (client mixin), incl. the
      `worldBorderSize` text input (default 8000, min 4000) with live
      derived plate-count preview
- [ ] World-settings snapshot: on world create, write profile +
      **generated worldgen datapack** into the new world; import gameplay
      settings into per-world `SavedData`
- [ ] Preset selector (Vanilla-like, Earth-like, Tropical, Arid, Cold,
      Tectonically Active, Extreme Earth, Performance; manual edit →
      "Custom") + profile export/import for sharing seed+settings worlds
- [ ] Advanced tab: per-plate property editor (crust fraction, thickness,
      density, age, composition, velocity…) over auto-generated plates;
      high-level controls stay on the main screen (continental % default
      35, clustering, activity)
- [ ] First real content: **limestone & marble** block sets
      (block, stairs, slab, polished/chiseled variants as appropriate),
      items, lang, models/textures, mining tags, creative tabs

## Phase 2 — Default Overworld override (terrain & climate prototype)
- [ ] Finite world first: `worldBorderSize` (text input, default 8000,
      min 4000) → plate layout calculated at create time, all values
      derived reproducibly from the world seed (min 13 plates at
      4000, area-scaled) and embedded in the generated datapack; custom
      density functions (`wildheart:plate_elevation` / `plate_boundary`)
      sampling a cached raster O(1) — plates first integrated over
      `geologicalYears` (actual years, numeric input + 0–10B slider,
      default 1,000,000,000) with
      accumulated uplift/trench/rift/arc fields + erosion, then frozen
      permanently (no movement during gameplay); edge falloff to ocean; vanilla world
      border set to the chosen size on first load; vertical bounds
      (independent lowest/highest Y, −2000…+2000, auto-rounded to 16,
      defaults −752/+1504) written into the overridden dimension type,
      with per-preset chunk-gen/lighting/memory benchmarks (2256-block
      default span = 141 sections/column vs vanilla 24)
- [ ] Datagen override of `minecraft:overworld` noise settings: extended
      continental/erosion/ridge fields modulated by plate fields,
      temperature & humidity fields, sea level, surface rules (geology +
      hydrology), tuned aquifers and cave densities
- [ ] Precomputed climate/hydrology fields on the raster: prevailing-wind
      moisture transport, orographic precipitation + rain shadows, ocean
      gyre currents, drainage analysis (flow accumulation, watersheds,
      lakes/wetlands, groundwater), glaciers — all sampled by worldgen
      fields (HYDROLOGY.md, CLIMATE_MODEL §7)
- [ ] Keep vanilla biome IDs; overhaul climate parameters via biome JSON +
      biome modifiers; TerraBlender placement so layout blends seamlessly
- [ ] Lithostitched terrain injection for rock banding by depth/plate field
- [ ] Other plate arrangement methods after the Domain-Warped default:
      Biased Flood-Fill/Frontier Growth, Noise-Perturbed Voronoi,
      Particle/Clustered Convection (same traits/simulation around each)
- [ ] Measure: chunk-gen time vs vanilla on fixed seeds; tune until within
      budget (§6 of ARCHITECTURE)

## Phase 3 — Earth materials & progression groundwork
- [ ] Rock/soil/mineral sets: limestone, marble, granite, basalt, slate,
      shale, sandstone/clay variants, topsoils — worldgen-placed by geology
- [ ] Ore distribution rebased on depth + geology; early-game tool/material
      progression rework behind config levels

## Phase 4 — Climate gameplay (seasons, temperature, wind, hunger) ⏸ DEFERRED

Designed (`docs/design/SEASONS_AND_TIME.md`, `GAMEPLAY_SYSTEMS.md`); build
only after terrain phases. Current focus is terrain/worldgen only.
- [ ] Calendar engine (`SavedData`): independent day length
      (`dayLengthTicks`), year/season durations, transition smoothing;
      season cycle, temperature offsets, precipitation type, foliage
      colours, crop modifiers, freezing — globally synchronized clock,
      regional (2D location-based) effects, no 3D tilt/orbital model
- [ ] Custom day–night cycle: seasonal day length (manual time advance),
      sleep bridging — own spike with tests before enabling by default
- [ ] Per-player temperature + wind systems (sampled, cached), HUD feedback,
      hunger/exhaustion modifiers

## Phase 5 — Biomes, ecosystems & vegetation overhaul
- [ ] Ecoregion classification from climate+soil+geology+hydrology fields
      (vanilla biome IDs kept where they match), ecotone transition zones
      with mixed vegetation, soil horizon profiles/fertility/drainage,
      sediment transport → floodplains/deltas/coastal deposition fields
- [ ] Climate-true trees/plants per ecoregion (native species pools by
      soil/moisture), habitat-suitability spawn tables, seasonal leaf
      colours affecting block colours on client, dead/snowy variants
- [ ] Behaviour layer: plant growth/reproduction by field conditions,
      wildlife populations/migration sampled from habitat fields,
      ecological succession on disturbed ground via surface-age field
- [ ] Renewable-resource stocks (forests, fish, wildlife, freshwater,
      fertility) with depletion/recovery by environment + player activity;
      marine ecosystems (reefs, kelp, seagrass, deep-sea) from ocean fields
- [ ] Agriculture & domestication: crop suitability windows, irrigation/
      drainage, nutrient rotation/degradation, selective breeding,
      livestock/pasture management (AGRICULTURE.md)
- [ ] Rivers/lakes/beaches refinement, cave-biome character by rock type

## Phase 6 — Volcanoes, earthquakes & secondary hazards
- [ ] Volcanic landforms for all major types (subduction arcs, island
      arcs, hotspot tracks, flood basalts, rift volcanism, calderas):
      cones/vents (density + placed features), lava/ash deposits, dike
      swarms; registries saved with the world
- [ ] Eruption system during gameplay (plates frozen): magma-chamber
      pressure, dormant/active states, effusive flows and explosive
      eruptions, budget-capped
- [ ] Earthquake system: fault stress accumulation from stored loading
      rates, magnitude from rupture length, Omori aftershocks, surface/
      underground consequences, region-dependent rates
- [ ] Secondary hazards connected to other systems: tsunami, landslide,
      avalanche, soil liquefaction, ashfall (wind), lahars (rain)
      — each gated on its input systems (VOLCANOES_AND_HAZARDS.md §4)

## Phase 7 — Living world simulation (multi-scale runtime)
- [ ] Staged pipeline + hierarchical grids (global/regional/local) with
      Advanced resolution settings; simulation state retained in SavedData
- [ ] Multi-scale runtime: global climate/season drift, regional basin/
      soil/vegetation/glacier updates, local budgeted materialisation,
      inactive-region time-accumulated catch-up on chunk load
- [ ] Player-interaction inputs: excavation/groundwater exposure,
      damming & flow rerouting, deforestation→erosion/habitat, mining
      stability, construction drainage/runoff (PLAYER_INTERACTION.md §2)
- [ ] Dynamic systems: river erosion/deposition, lake & groundwater
      levels, vegetation spread + succession, soil development/degradation,
      glacier advance/retreat + snowpack, wildlife populations/migration
- [ ] Modularisation pass: module registry + interfaces, per-module
      enable/disable with safe fallbacks, deterministic RNG streams
      (seed + saved counters), full pause on world unload
- [ ] Shared environmental physics framework: common cached queries
      (wind, temperature, solar irradiance, moisture, water pressure,
      material properties), configurable subsystems/coefficients/
      resolutions/interactions/accuracy modes; sunlight model feeding
      surface temperature, photosynthesis/growth and visibility;
      wind physical effects (movement, projectiles, fire/smoke,
      vegetation, erosion/sand, sailing, structural loading)
- [ ] Sky system (client): scattering colours, typed moving clouds,
      star visibility by atmosphere/light pollution, haze/fog, dynamic
      illumination from synced atmosphere state
- [ ] Multiplayer/dedicated-server hardening: server-authoritative
      simulation throughout, login snapshots + throttled deltas (calendar,
      weather, hazards, per-player samples), radius-limited event
      broadcasts, headless profile/datapack install path
- [ ] Atmospheric/hydrological hazards emerging from the fields: floods/
      flash floods, droughts/heatwaves, tropical cyclones/severe storms,
      tornadoes, blizzards, wildfires (+ ecological aftermath)

## Phase 8 — Addon API, polish, presets, compatibility
- [ ] Addon API v1: public `api` surface (materials/species data schemas,
      field/physics providers, worldgen/stage contributions, progression
      hooks), semantic versioning + compatibility ranges, defensive
      wrappers, developer docs + in-repo example addon built in CI against
      the public API only (ADDON_API.md)
- [ ] Preset tuning passes with timings on low-end targets
- [ ] Datapack/mod compatibility pass (structures, biome tags, other mods'
      biomes via TerraBlender/Lithostitched hooks)
- [ ] Docs: in-game help, wiki pages per system, config reference

## Explicitly deferred
- WorldWeaver / BCLib adoption (revisit when stable & NeoForge-official)
- Nether/End changes, new dimensions, literal-Earth maps
