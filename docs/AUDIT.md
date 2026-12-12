# WildHeart — Design Audit (flaws, limitations, verifications)

Status: audit of the design docs against Minecraft 26.3 / NeoForge
26.3.0.119 sources and the actual library jars (Dec 2026). No code yet —
this decides what must be spiked or re-decided before implementation.

## Verified ✅ (checked in sources/jars)

| Claim | Evidence |
|---|---|
| Custom density-function types registrable | `Registries.DENSITY_FUNCTION_TYPE` exists (worldgen/density_function_type) |
| Custom biome sources registrable | `Registries.BIOME_SOURCE` codec registry exists |
| Overriding overworld noise settings / dimension type is a datapack-registry operation | `NOISE_SETTINGS`, `DIMENSION_TYPE` are datapack registries; vanilla overworld values read from the game jar |
| 26.3 noise-router fields | `chunk_surface_level, continents, depth, erosion, final_density, ridges, temperature, vegetation` (from vanilla jar) |
| Height limits ±2032 / 4064 span, 16-multiples | `DimensionType` codec + constructor (Y_SIZE 4064) |
| YACL has tabs + text controllers | `YACLScreen$CategoryTab`, TabNavigationBar classes in 3.9.7 jar |
| TerraBlender hooks vanilla MultiNoise | mixins `MixinMultiNoiseBiomeSource`, `MixinNoiseGeneratorSettings`, `MixinChunkGeneratorBiomeSource` in its jar |
| Networking payload registration exists in 26.3 NeoForge | `RegisterPayloadHandlersEvent` |
| Block interaction events exist | `net.neoforged.neoforge.event.level.BlockEvent` |
| Create World screen structure | `CreateWorldScreen` + `WorldCreationUiState` (seed via options, CycleButton widgets) — mixin/button approach is plausible |
| Library licences/versions/mod IDs | parsed from jars (DEPENDENCIES.md) — incl. YACL modId `yet_another_config_lib_v3` |

## Unverified — spike required before relying on them ⚠️

1. **Mod-jar datapack override ordering in 26.3** (our whole "override
   `minecraft:overworld`" strategy assumes mod datapack JSON with vanilla
   IDs loads after vanilla, as in classic Forge). FML was replaced
   (FancyModLoader 12.x) — ordering must be proven in a spike: tiny mod
   overriding one noise setting, fresh world, observe terrain/registry.
2. **Create-screen datapack write timing:** folder must exist with
   `datapacks/wildheart_generated/` *before* the server loads datapack
   registries, and the seed must be readable at that moment. Hook point
   unproven — spike with the mixin + a log line + a marker datapack.
3. **SERVER config sync semantics** under the 26.3 loader (per-world
   synced configs for gameplay settings). Spike: dedicated server without
   YACL + client with, confirm sync/no-crash.
4. **YACL screen parenting** from the Create World mixin (open/return
   stack, world-type CycleButton adjacency) — UI spike.

## Flaws & limitations found 🔴

- **F1 — Default height vs performance budget (high).** Default vertical
  span 2256 blocks = **141 chunk sections/column vs vanilla 24**. Density
  sampling, lighting and chunk memory scale with sections; our own rule
  ("chunk-gen within ~10–20% of vanilla") is almost certainly unattainable
  at that default. The design must either accept a slower default, add a
  generation early-out for above-surface cells, or lower the default and
  keep 1504 as a max preset. *Needs a benchmark spike + your decision (Q2).*
- **F2 — Biome placement fork (high, architectural).** Exact latitude
  climates need a **custom BiomeSource**; TerraBlender and Lithostitched
  biome injectors hook the **vanilla MultiNoiseBiomeSource** (verified
  mixins above). We cannot have both fully: custom source ⇒ TB/injector
  biomes (ours and addons') vanish; MultiNoise ⇒ latitude is only
  noise-shaped, no linear bands. *Decision needed before Phase 2 (Q1).*
- **F3 — Drainage vs detailed terrain consistency (medium-high).** Rivers
  are computed on the coarse (8-block) DEM, but final terrain adds noise
  detail — traced flow paths may not match the generated surface unless
  channel carving *dominates* detail noise along channels. Needs a
  prototype tracing generated chunks against the drainage raster.
- **F4 — Reproducibility depends on the datapack file (medium).** The
  generated datapack inside the world folder is the carrier of plate/sim
  parameters. Moving/copying a world without it (or deleting it) silently
  changes ungenerated chunks; auto-regenerating it from `SavedData`
  *before* datapack registries load has no obvious hook. Mitigation:
  load-time warning when the saved profile expects a missing datapack.
  Accept-as-limitation or invest in the regen problem (Q3).
- **F5 — Spawn in a finite island world (medium).** With ocean falloff at
  the edges and random continents, vanilla spawn selection may put the
  player in the sea. Needs a prototype check + likely land-seeking spawn
  adjustment on first load (Q5).
- **F6 — Raster cache lifecycle (medium).** The plate raster cache must be
  thread-safe (parallel chunk generation), keyed per-world/datapack, and
  bounded/evicting — a naive static cache leaks memory across many worlds
  in one JVM session and races on first build.
- **F7 — Scope size (high, planning).** The full design is several mods
  worth of systems. Without an explicit **v1 scope cut**, Phase 2 will
  balloon. Recommendation: v1 = finite world + plates/climate fields +
  terrain/hydrology geography + limestone/marble-tier materials + config/
  presets/creation screen; everything behavioural (hazards, ecosystems
  behaviour, agriculture…) stays designed-but-deferred (Q4).
- **F8 — Preview compute cost (low-medium).** Advanced-tab previews run
  the plate/drainage precompute on the client — must be async with
  progress, coarse grid, or players stall on the Create World screen.
- **F9 — Regional daylight is necessarily approximate (known, accepted).**
  Minecraft's sun is global per dimension; per-location daylight is
  expressed via light/temperature attributes, not actual sun angle (2D
  model constraint, already documented).
- **F10 — Addon API hosting unspecified (low).** The API artifact needs a
  public Maven home (GitHub Packages / Modrinth Maven) before external
  addons can consume it — a publishing decision for Phase 8.

## Improvements proposed

1. **Spike-first Phase 2 entry:** P0 datapack-override proof → P1 one
   custom density function (raster lookup, thread-safe cache) → P2
   biome-source fork prototype (both ways, measure + compatibility check)
   → P3 create-screen mixin + datapack timing. Each spike is hours, saves
   weeks of building on sand.
2. **Benchmark harness as a gate:** fixed-seed chunk-gen timings for
   (vanilla / default height / performance height) × (regional cell
   4/8/16) recorded in the repo before defaults freeze.
3. **Land-seeking spawn** on first load if inside the finite world
   (search near centre/ocean-falloff-aware) — small, high player-experience value.
4. **Missing-datapack warning** on world load (compare saved profile
   against datapack presence) — cheap honesty for F4.
5. **Async preview** computation for Advanced tab (background executor,
   cancellable, shows progress) — solves F8 cleanly.

## Resolution (user decisions + spike results, Dec 2026)

- **Spike 1 — datapack override ordering: PASS.** Temporary mod-jar
  override of `minecraft:overworld` dimension type (−256…256) on a fresh
  dedicated server produced chunks with **32 sections** (vs vanilla 24) —
  mod data overrides vanilla datapack registries in 26.3 as designed.
  (Spike file reverted after the test.)
- **Spike 2 — create-flow datapack timing: PASS (static trace).** 26.3
  `CreateWorldScreen` copies selected packs to a temp dir, bakes
  registries in `onCreate()`, then copies the temp dir into the new
  world's `datapacks/`. Our hook: mixin at `onCreate` head writes the
  generated pack into the temp dir and replicates vanilla's own
  datapack-selection reload (`WorldLoader.load(...).thenAcceptAsync(uiState::setSettings)`,
  blocked via `managedBlock`) so baked registries include it, and the
  copy carries it into the world for future loads.
- **Spike 3 — synced config: PASS with renaming.** 26.3 `ModConfig.Type`
  is `{LOCAL, CLIENT, SYNCED, STARTUP}` (no SERVER). SYNCED created
  `config/wildheart-synced.toml` on a dedicated server, supports
  per-world overrides in `<world>/syncedconfig/`, but values are only
  available from world-load time (accessing them in common setup crashes
  — recorded as a design rule). Client sync additionally uses our own
  login-snapshot payload (`RegisterPayloadHandlersEvent` verified), so
  nothing depends on config-sync semantics alone.
- **F1:** user cancelled the 10–20% budget — default height cost accepted;
  benchmarks still recorded (ARCHITECTURE §6.2 amended).
- **F2:** resolved without a custom BiomeSource. 26.3
  `NoiseRouter.createClimateSampler()` feeds router `temperature`/
  `vegetation` into the MultiNoise sampler (verified in sources), so
  Lithostitched `wrap_noise_router` adding our custom latitude/climate
  density functions steers biome placement by latitude while keeping
  TerraBlender + injectors (which accept arbitrary density parameters)
  fully compatible. Note: Lithostitched 2.0 *removed* its `axis` density
  type — latitude comes from our own density function. Phase-2 spike:
  confirm wrap visibly shifts biomes by latitude in a test world.
- **F3:** redesigned DEM-first (see HYDROLOGY §2): terrain samples the
  precomputed DEM raster that drainage was computed on (priority-flood
  conditioning + channel burning), detail noise damped near channels.
- **F4:** all authoritative data lives in the world itself — profile +
  plate table in `SavedData` (installed into the density cache on level
  load; marker density functions read it), generated datapack carries
  registry JSONs and is regenerated/verified from the saved profile;
  residual limitation: dimension-height JSON still needs the datapack
  file in the world folder (normal world copies include it) plus a
  load-time warning if it's missing.
- **F5:** land-seeking spawn implemented by design: first-load search
  (seeded spiral inside the border, above sea level, non-ocean biome)
  sets the default spawn; centre fallback.
- **F6:** dismissed by user (thread-safe keyed cache is standard practice).
- **F7:** v1 scope confirmed by user — finite world, plates/fields,
  terrain+hydrology geography, climate fields, first materials
  (limestone/marble tier), config/presets/creation screen; behaviour
  systems (hazards lifecycle, ecosystems behaviour, agriculture…) after.
- **F8/F9/F10:** accepted limitations (async preview, regional-daylight
  approximation, API hosting decision deferred to Phase 8).
- **Custom blocks decision (user):** WildHeart makes its own geological
  blocks; no block-content mod is adopted. Evaluated: Minecraft Mineralogy
  6 + MMD OreSpawn 4 (26.3 builds exist, 32-rock vocabulary — strongest
  candidate, but OreSpawn formations would fight our strata and it adds
  out-of-scope content), Quark (no 26.3 build), Blockus (Fabric only),
  Create (inappropriate dependency), Nova Stones/World of Stone/Rocks Done
  Right (no 26.3), Must Have More Bricks/DecorBlock (decorative only, no
  worldgen). Our limestone/marble (B1) stay; later tiers are ours too.

## Questions needing your decision

- **Q1 (biome fork):** custom BiomeSource (exact latitude, loses
  TerraBlender/injector compatibility) or vanilla MultiNoise +
  TerraBlender (compatible, latitude steering is noise-only)?
- **Q2 (default height):** keep 2256 default accepting slower generation,
  or lower the default (e.g. ~1024 span) and keep +1504 as an opt-in max?
- **Q3 (datapack dependence):** accept that the generated datapack must
  travel with the world (normal copy includes it), with the F4 warning?
- **Q4 (v1 scope):** confirm the proposed v1 cut (F7): finite world,
  plates, climate/geography fields, hydrology geography, first materials,
  config/presets/creation screen — behaviour systems after?
- **Q5 (spawn):** land-seeking custom spawn, or vanilla spawn behaviour?
- **Q6 (border expansion):** expanding the world border later reveals
  ocean-only terrain beyond the calculated plates — acceptable?
- **Q7 (preview cost):** async Advanced-tab preview (brief progress
  spinner) acceptable, or should previews be coarser/instant?
