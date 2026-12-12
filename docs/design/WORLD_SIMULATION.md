# Design — World Simulation: pipeline, resolutions & multi-scale runtime

Status: design (confirmed requirements). This doc is the architectural
backbone the other subsystem docs plug into: how a world is *calculated*
(staged pipeline), at what *resolutions* (hierarchical 2D grids), and how
it keeps *evolving* after creation (multi-scale runtime) — with tectonic
plates the one explicitly frozen exception.

## 1. Staged generation pipeline (dependency-driven)

World creation runs one pipeline; each stage consumes the previous stage's
fields and writes its own. No stage invents unrelated features — a later
stage that disagrees with earlier fields is a bug, by construction.

| # | Stage | Inputs → outputs |
|---|---|---|
| 1 | **Tectonics** | seed + profile → plate layout, simulated motion over `geologicalYears`, boundary classification, fault systems, accumulated deformation (GEOLOGY §1) |
| 2 | **Crust & composition** | plates/faults → rock layer stacks, intrusions, metamorphic grades, mineralisation process fields (GEOLOGY §2/§4) |
| 3 | **Elevation & landforms** | plate fields + erosion history → DEM: continents/oceans, ranges, plateaus, trenches, volcano cones/calderas (VOLCANOES §1) |
| 4 | **Hydrology** | DEM + precipitation → drainage network, watersheds, lakes/wetlands, groundwater, glaciers (HYDROLOGY) |
| 5 | **Climate & atmosphere** | latitude/DEM/ocean → temperature, prevailing winds & pressure, moisture transport, orographic precip/rain shadows, ocean gyres, climate zones (CLIMATE_MODEL §7) |
| 6 | **Soils & ecosystems** | climate + geology + hydrology → soil profiles/fertility, sediment deposits, ecoregions/ecotones, habitat suitability (ECOSYSTEMS_AND_SOILS) |
| 7 | **Caves & underground** | rock stacks + water table + faults + volcanic fields → karst/fault/lava-tube systems, aquifers, speleothems (CAVES_AND_UNDERGROUND) |
| 8 | **Finalise & save** | all fields → generated datapack (density/biome/feature parameters) + `SavedData` simulation state retained for gameplay. **The `SavedData` profile is authoritative** (AUDIT F4): full generation profile + plate table + sim inputs live in the world folder's data; on level load the mod installs them into the density-function cache (marker functions read the installed profile), verifies/regenerates the datapack from it where the hook allows, and warns if the datapack folder is missing — loading the same world anywhere with the mod restores everything from the world's own saved data |

Stages 1–6 run (or materialise from baked inputs) in the precomputation;
stage 7's *fields* are precomputed, its block-level caves are density/
feature generated per chunk; stage 8 is what makes the world reproducible
and the simulation state available to §3's runtime.

## 2. Hierarchical 2D simulation grids (configurable resolution)

Different systems live at different spatial resolutions (cell sizes are
Advanced settings; defaults scale with world size to cap total cells):

| Tier | Systems | Default cell (8000 world) | Cells | Notes |
|---|---|---|---|---|
| Global | latitudinal climate, circulation cells, pressure belts, ocean gyres | ~128 blocks | ~63² | cheapest fields; analytic + sparse raster |
| Regional | plates/boundaries/faults, DEM base, drainage, climate transport, ecoregions, soils | ~8 blocks | ~1000² | the main sim raster (§GEOLOGY 1.3); adaptive: cell grows if user/world would exceed ~1–4M cells unless overridden |
| Local | terrain detail, caves, soil blocks, vegetation placement | block level | — | density functions + noise at generation; no stored raster |

Advanced settings (`resolutionGlobal`, `resolutionRegional` — cell sizes,
e.g. regional 4/8/16/32 blocks) trade generation time + memory against
sharpness (finer regional = crisper boundaries/coastlines, more RAM and
slower creation). Presets pick points on that trade (Performance coarser);
the UI shows derived cell counts + estimated memory before creation.

## 3. Multi-scale runtime (after creation)

Plates never move again (§GEOLOGY 1.5). **Everything else keeps evolving**
as a living world — rivers eroding/depositing, lake & groundwater levels
fluctuating, vegetation spreading and succeeding, soils developing and
degrading, glaciers advancing/retreating, snow accumulating/melting,
seasonal and long-term climate variation, volcanic/seismic/hazard events,
wildlife populations and migration — under a strict multi-scale budget:

| Tier | Scope | Behaviour |
|---|---|---|
| Global | whole world | Season clock, climate drift (slow oscillation of fields), ocean/pressure indices — closed-form/interval updates, ~free |
| Regional | loaded region around players | Basin discharge, soil/vegetation succession clocks, glacier edges, hazard registries — sampled on ≥100-tick intervals per region |
| Local | detailed near players | Materialised block changes within per-tick budgets: bank erosion/deposition, floodplain inundation within saved flood masks, vegetation growth events, snow accumulation/melt, lava/ash deposits |
| Inactive | unloaded chunks | **No ticking.** Elapsed game time is accumulated; when a chunk/region loads, its systems catch up by applying the accumulated delta in one bounded pass (growth stages advanced, levels adjusted, deposits aged) — a decade away is one calculation, not a decade of ticks |

**World-unload pause (absolute):** all simulation clocks are *game* ticks
(absolute day counter, sampled-system timers). When the world/server is
unloaded, everything freezes — seasons, weather, ecosystems, hazards,
resource stocks — and resumes exactly where it stopped on next load. There
is **no wall-clock catch-up** across sessions; the inactive-region
accumulation above applies only *within* a loaded session (chunks unloaded
while the server keeps ticking), measured in elapsed game ticks.

Materialisation rule (consistency + performance): simulation *state* is
fields + clocks, not blocks. Block changes happen only where/when chunks
are loaded and inside hard per-tick budgets; base terrain geometry carved
at generation (river courses, valleys, caves) is permanent — dynamics act
on water levels, sediment, soil, ice edges and life within it.

## 4. Atmospheric & hydrological hazards (emergent, not random)

Floods/flash floods (precipitation vs basin saturation/infiltration),
droughts & heatwaves (persistent pressure anomalies), tropical cyclones
(warm gyre basins in season), severe storms, tornadoes (instability
fields over plains), blizzards/extreme cold (cold outbreaks × moisture),
wildfires (fuel/drought fields + ignition; burn scars feed succession,
ECOSYSTEMS §3) — each is a sampled event system reading the saved climate/
basin/vegetation fields, with the same radius/tick caps as geological
hazards (VOLCANOES_AND_HAZARDS §4/§6). Detailed triggers are designed with
the weather system they belong to; the architectural commitment recorded
here: **hazards emerge from interacting fields, never from a bare random
event picker.**
