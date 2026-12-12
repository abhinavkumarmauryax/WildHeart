# WildHeart — Execution Plan (build-by-build)

Working plan from design freeze (docs/VISION, ARCHITECTURE, design/*,
AUDIT). Each build ends with: `./gradlew build` green, dedicated-server
smoke test, commit + push to `main`, a **full GitHub release** (never a
pre-release) with the built jar attached, and a test report to the
project owner.

v1 scope (confirmed): finite world, plates/climate fields, terrain &
hydrology geography (DEM-first), climate fields, first materials
(limestone/marble tier), config/presets/creation screen. Behaviour
systems after v1.

## B1 — Foundation ✅ (this build)
- External deps wired (Lithostitched/TerraBlender/YACL: `compileOnly` +
  `localRuntime`, declared in mods.toml — never bundled)
- Template examples removed; SYNCED config skeleton (finite world, border
  size, Y bounds, geological years)
- Limestone + marble block families (20 blocks) with generated
  textures/models/lang/tags/loot/recipes; creative tab
- Dimension height override shipped in mod data (default −752…+1504)
- Custom density function `wildheart:latitude_temperature` + Lithostitched
  `wrap_noise_router` on `temperature` (latitude-biased biomes, F2 path)
- `WorldProfileData` SavedData skeleton: first-load world border applied
  from config (default 8000, centre 0,0) and profile installed
- Verify: build, fresh dedicated server (checks: Done, 141 chunk
  sections, `world_border.dat` size = 8000, synced config created)

## B2 — Creation screen & profile datapack
- Customize button next to world-type button (mixin), YACL screen:
  Basic + Geology tabs this build (presets incl. Earth-like, seed mirror,
  world size text input with plate-count preview, Y bounds with rounding,
  geological years slider/input)
- Generated-datapack hook at `onCreate` (AUDIT spike design): write pack
  to temp dir + WorldLoader reload; profile also written to SavedData
- Verify: client smoke (user), server ignores YACL

## B3 — Plates & DEM v1 ✅
- Domain-warped plate layout from seed (traits auto-assigned, 35% crust),
  raster build (thread-safe bounded cache), `wildheart:plate_elevation`
  marker density reading installed profile, wrapped onto final_density
  (plate elevation bias + boundary convergence/rift effects on vanilla base;
  full DEM replacement + channel conditioning in B4)
- Land-seeking spawn on first load (expanding-ring search)
- Verified: fixed-seed dedicated runs ×2 — identical plate hash
  (70600b6e1acf4a8a @ seed 12345) and identical spawn (96,340,-42)

## B4 — Drainage & climate fields v1
- Priority-flood conditioning + channel burning → flow accumulation,
  watersheds, lakes; carved into DEM; precipitation transport (prevailing
  winds v1) + temperature field wired into router wraps

## B5 — Biomes/ecoregions, surface geology, caves v1
- Ecoregion classification → biome params (MultiNoise + injectors),
  surface rules by strata (limestone/marble exposure), cave character by rock

## B6 — v1 freeze
- Volcano cones v1 (arc/hotspot landforms), trees v1 per ecoregion,
  preset tuning + fixed-seed benchmark report, tag `v1.0.0-terrain`

Post-v1: Phases 4–8 of ROADMAP (seasons/calendar runtime, hazards,
ecosystems behaviour, agriculture, living-world dynamics, addon API).
