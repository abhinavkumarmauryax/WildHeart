# Design — Geology & Earth Materials

Status: design refinement (pre-implementation). Phases 2, 3, 6.

## 1. Finite world & explicit plates (precomputed)

The world is **finite**: a **square** of `worldBorderSize` blocks **on both
axes** (default 8000, minimum 4000; centre 0,0) — the size is the full side
length, i.e. the vanilla world border's X and Z extent at a 1:1 ratio. An
8000 world is an **8000 × 8000** boundary (x ∈ [−4000, 4000],
z ∈ [−4000, 4000]; corners at (±4000, ±4000)), enforced by the vanilla
world border. Because the
world is finite and every feature is Earth-like, its geography is
**calculated before creation** instead of being improvised from noise:

### 1.0 Reproducibility contract

**A WildHeart world is fully reproducible: every value revolves around the
world seed.** Plate seeds, shapes, velocities, boundary histories, climate
parameters, hotspots — all derive deterministically from
`worldSeed × settings × simVersion`. Rules that guarantee it:

- Dedicated RNG streams per subsystem (plates, warp noise, velocities,
  climate, hotspots), seeded by hashing the world seed with a per-stream
  constant — never `Math.random`, never iteration order of hash maps
  (plates always processed in ID order).
- Assignment-critical maths avoids platform-varying transcendentals
  (`StrictMath` or integer hash noise), and results are quantised into the
  sim raster, so client and server build the identical planet.
- Bumping `simVersion` (algorithm change) may change the planet for a given
  seed — that's a deliberate, documented migration, like a datapack change.
- **Runtime determinism (wherever practical):** post-creation systems draw
  randomness only from seeded streams keyed by (world seed, saved counters,
  region/entity id) — never wall-clock or unseeded RNG. The same seed +
  saved state + configuration + inputs reproduce the same trajectory
  (weather rolls, eruptions, migrations), aiding debugging, multiplayer
  consistency and save recovery. RNG stream positions are part of
  `SavedData`, so pausing (world unload) and resuming continues the exact
  sequence.
- **Settings are saved with the world and outrank global mod settings:** the
  exact profile used at creation lives in the world's generated datapack +
  `SavedData` snapshot; later edits to global/client config never alter an
  existing world (CONFIG_AND_PRESETS §5). Sharing a world = seed + exported
  profile.

### 1.1 Plate layout generation (at Create time)

**Initial arrangement method — default (first implemented):
Domain-Warped Fractal Noise.** Plate seed points are placed first (§1.1
below); a cell's plate is then the nearest seed to its **domain-warped
position** `p′ = p + warpStrength × fBmWarp(p)`, where `fBmWarp` is
multi-octave value noise domain-warped once more (q = fBm(p), offset =
fBm(p + q)), scaled relative to mean plate spacing (default ≈0.35×, an
Advanced-tab parameter). Borders curve and swirl instead of running
straight: bays, peninsulas, island arcs and blended basins emerge, while
plate identity stays clean for the simulation (seeds drift during
`geologicalYears` integration and regions follow, §1.5).

Deferred methods (added later as `plateArrangement` options, same seeds/
traits/simulation around them):

- **Biased Flood-Fill / Frontier Growth** — multi-source Dijkstra expansion
  from seed cells over the sim raster with noise/random-weighted priority
  cost: organic branching shapes, narrow necks.
- **Noise-Perturbed 2D Voronoi** — nearest-seed lookup with a smaller
  2D-noise offset: jagged borders, clean ownership (closest cousin of the
  default; mainly a straighter-edged style choice).
- **Particle / Clustered Convection** — plates as particle/cell clusters
  advected by a mantle-convection flow field: crust drifts, collides,
  piles up and splits dynamically. Most complex; last.

From the world seed + settings, the client computes (deterministic RNG) the
plates' **initial** layout at time −`geologicalYears`, then simulates their
motion forward to the present day (§1.5) — the world's geography is the
*outcome* of that history, not just the final plate positions:

- `plateCount = max(13, round(13 × (worldSize / 4000)²))` — plate *density*
  stays constant, so plates keep a realistic characteristic size (~1250
  blocks across) at any world size:

  | World size | 4000 | 8000 (default) | 12000 | 16000 (proposed max) |
  |---|---|---|---|---|
  | Plates | 13 | 52 | 117 | 208 |

- Plate seeds placed with minimum separation (poisson-style rejection) over
  the world square inset by a margin, so no plate is a sliver.
- Per plate: the full property set in §1.1.1, assigned automatically from the
  high-level settings (crust ratio, clustering, activity — §1.1.2) unless
  the player edits individual plates in the Advanced tab.
- Full plate list is serialised into the generated datapack's density
  functions (see §1.3) — this is the "calculate everything before creating
  the world" step. Same seed + settings ⇒ identical planet, every load.

#### 1.1.1 Plate properties (realistic traits + Minecraft-specific traits)

Every plate carries the traits a real tectonic plate would, plus the
extra traits the Minecraft simulation needs. These properties — not
hand-set outcomes — determine interactions and landforms (§1.2).

Realistic geological traits (generated in Earth-like ranges):

| Trait | Meaning / range | Drives |
|---|---|---|
| Crust type & continental fraction | continental / oceanic / mixed, 0–1 fraction | basement elevation, composition, subduction behaviour |
| Crust thickness | continental ~25–45 km, oceanic ~5–12 km | elevation, flexure, collision thickening |
| Crust density | continental ~2.6–2.8 g/cm³ (felsic), oceanic ~2.9–3.3 (mafic) | buoyancy, which plate subducts |
| Plate (lithosphere) age | Ma; oceanic density/thickness/depth grow with age (cooling lithosphere subsides & densifies) | seafloor depth, subduction polarity, arc behaviour |
| Composition | felsic (granite/gneiss basement + sediments) vs mafic (basalt/gabbro) | rock strata, ores (§2) |
| Basement elevation | derived from type/thickness/density/age (isostasy-flavoured) | continent vs ocean floor baseline |
| Velocity | direction (seeded) + speed from §1.1.3 (Earth-like cm/yr, map-scaled in-sim) | boundary type & rates over `geologicalYears` |
| Rigidity/strength | derived from age/thickness/composition | sharp ranges vs broad plateaus |

Minecraft-specific simulation traits:

| Trait | Use |
|---|---|
| Seed point, area, neighbour list | raster/boundary construction (§1.2–1.3) |
| Continent group | continental neighbours moving together = supercontinents |
| Erosion resistance | by composition — limestone/basalt provinces wear differently |
| Volcanic potential | arc/hotspot likelihood per plate |
| Sediment-basin potential | where sedimentary rock country (§2) accumulates |
| Cave character factor | limestone systems vs granite systems (§5) |
| Resource endowment | ore richness factor (§4) |

Interaction rules fall out of the traits: old dense oceanic lithosphere
subducts under continental crust (trench + volcanic arc + coastal range);
young buoyant oceanic crust accretes/obducts instead (coastal ranges,
basalt slices); oceanic–oceanic pairs subduct the older plate (island
arcs); continental–continental pairs cannot subduct (collision plateau +
high ranges). Divergent pairs always create new crust (ridge or rift by
crust type), transform pairs a fault valley.

#### 1.1.2 Crust-ratio assignment (35% continental by default)

`continentalPercent` (customization menu, **default 35** — oceanic rest) is
an **area-weighted** target, not a plate count. Assignment grows continents
geologically rather than checkerboarding: continental seed plates are
chosen, then grown through neighbours until cumulative continental area
≈ target (clustering setting controls growth-vs-scatter, §CONFIG). Each
plate's `continentalFraction` is then mostly near 0 or 1, with mixed
plates at margins — as on Earth. Advanced-tab edits (§CONFIG) may override
the result; the UI then shows the *effective* percentage.

#### 1.1.3 Plate movement speed model

Earth-like by default, adjustable in Advanced settings:

- **`plateSpeedAverage`** (Advanced): the global average plate speed in
  cm/yr, **default 4.0 cm/yr** (Earth's plates mostly move 2–10 cm/yr;
  proposed range 0–12). The high-level `geologicalActivity` preset scales
  it effectively (Low ×0.5 / Normal ×1.0 / High ×1.5, proposed).
- **Individual plates scatter around that average**: each plate's speed is
  `clamp(average × jitter × geologicalFactor, 0, 15 cm/yr)` where
  `jitter` is a seeded slight random factor (~0.7–1.3) and
  `geologicalFactor` (mean ≈1.0) is computed from the plate's own traits:
  - crust type: oceanic plates faster (×~1.25), continental slower
    (×~0.75), interpolated by continental fraction — slab pull vs
    continental drag/anchoring;
  - age: older oceanic lithosphere is colder/denser ⇒ stronger slab pull
    (×0.85 young → ×1.2 old); continental age effect mild;
  - thickness: thicker lithosphere drags more (× clamped ~0.85–1.15).
- **Direction** is generated per plate (seeded); both speed and direction
  are individually editable per plate in the Advanced tab (manual values
  replace the computed ones for that plate).
- **Simulation conversion:** cm/yr × `geologicalYears` converted at a fixed
  abstract map scale (proposed 1 block = 10 km, calibration constant of
  the sim, tuned with playtests): at defaults (4 cm/yr, 1B years) a typical
  plate drifts ~4000 blocks — world-scale, as intended. Longer spans move
  seeds beyond the finite square (clipped at rasterise, §1.5) and
  deformation saturates at equilibrium.

### 1.2 Boundary classification & terrain effects

From the seed points, a raster (≤1024×1024 cells over the world; cell =
`ceil(worldSize/1024)` blocks) is built once per world load and cached:

- nearest plate (Voronoi), second-nearest distance ⇒ **boundary proximity**
  (`(d2 − d1)` is ~0 exactly on a boundary),
- per boundary cell, **boundary type** from the two plates' relative
  velocity across the border: *convergent*, *divergent*, or *transform*,
  plus which side is oceanic/continental.

Terrain reads these fields (custom density functions, §1.3):

| Setting | Effect |
|---|---|
| Continental plate interior | high base elevation, granite basement, wide plains/mountains by erosion noise |
| Oceanic plate interior | deep ocean floor, basalt crust (depth by plate age, §1.1.1) |
| Convergent oceanic→continental | coastal mountain range at boundary, **volcanic arc** offset onto the overriding plate, trench on the oceanic side |
| Convergent continental↔continental | broad high ranges/plateau (Himalaya-like) |
| Divergent | rift valley (depression) with basalt rift hills |
| Transform | straight fault valley + offset ridges |
| Hotspots (few per world) | isolated volcano cone/island, independent of plates |

#### 1.2.1 Automatic boundary classification

Every boundary segment is classified **automatically** from the two
plates' relative velocity decomposed against the boundary normal
(*convergent* approach rate, *divergent* separation rate, *transform*
along-strike rate) and their crust/density/age polarity. The stored raster
keeps the continuous rates, not just the label; classification is
re-evaluated each simulation step (boundaries migrate) and the final
classification is saved with the world.

| Class | Subtype (by crust & polarity) | Geological consequences |
|---|---|---|
| Convergent | Oceanic(old/dense) subducts under continental | Trench, accretionary coastal range at the margin, **volcanic arc** offset onto the continent, forearc/back-arc basins, thrust fault system (§1.2.2) |
| Convergent | Young buoyant oceanic meets continental | Poorly subducting: accretionary coastal ranges, possible obducted basalt slices (ophiolite terrain, later content) |
| Convergent | Oceanic–oceanic | Older/denser plate subducts: trench + **island volcanic arc**, forearc |
| Convergent | Continental–continental | Neither subducts: crustal thickening, high plateau + broad ranges, suture zone along the seam |
| Divergent | Oceanic–oceanic | Mid-ocean ridge: elevated basalt ridge + axial rift valley, new crust (age 0 at ridge, increasing away), transform **fracture zones** offsetting the ridge |
| Divergent | Continental–continental | Rift valley with paired normal faults, horst-and-graben, lakes/sediment basins |
| Divergent | Mixed | Marginal ridge→rift transition |
| Transform | Any pairing, strike-slip dominant | Master strike-slip fault (§1.2.2), linear fault valley, small pressure ridges; oceanic fracture zones where transforms offset ridges |
| Oblique | Mixed normal+tangential rates | Combined consequences (e.g. oblique subduction: trench/arc + strike-slip faults) |

#### 1.2.2 Fault systems

Faults are generated from the boundary classification and accumulated
stress during the pre-creation simulation, rasterised as fault polylines
into the same cached fields (type, throw rate, strike per cell) — so
terrain, valleys and underground geology stay consistent (scientific
plausibility over per-chunk fakery):

- **Reverse/thrust faults** — at convergent margins: range-front thrust
  sheets stacking the accretionary wedge; foreland thrusts ahead of
  continental collision ranges; the subduction megathrust offshore
  (influences trench-slope structure and later mineralisation).
- **Normal faults** — flanking divergent rifts (graben-bounding), tensional
  settings behind volcanic arcs (back-arc extension), and hotspot flanks;
  produce scarps whose throw accumulated over `geologicalYears`, softened
  by the erosion pass.
- **Strike-slip faults** — transform boundaries; terrain detail (ridges,
  drainage) is laterally offset across the trace in the detail layer.
- **Rift systems** — propagating rifts that taper beyond their tips,
  linked graben segments, eventual failed arms (aulacogens) preserved as
  sedimentary basins.
- **Fracture zones** — oceanic transforms extending beyond ridge segments
  into the adjacent plates as long linear basement features.
- **Radial dike swarms** — around hotspots: radial basalt dike traces
  (underground basalt walls, surface fissure hints).

Volcano types, eruption mechanics, earthquakes and secondary hazards are
designed in [VOLCANOES_AND_HAZARDS.md](VOLCANOES_AND_HAZARDS.md): all major
volcanism types form during evolution (subduction arcs, island arcs,
hotspot tracks, flood basalts, rift volcanism, calderas), while eruptions
and earthquakes continue during gameplay from the saved registry — plates
themselves stay stationary.

Effects: elevation steps/scarps and range-front cliffs in terrain;
fractured-rock bands along traces (cave-prone, §5); preferential mineral
pathways along faults for the ore phase (§4); basin-bounding structure for
sedimentary rock country (§2). Final fault traces are stored in the saved
geological configuration (SavedData summary, §1.5) for later systems.

### 1.3 How generation samples it (performance)

- Custom NeoForge-registered **density function types** in Java
  (`wildheart:plate_elevation`, `wildheart:plate_boundary`, …) whose codec
  parameters **are the precomputed plate list + world size** from the
  generated datapack. Instances build the §1.2 raster once (static cache
  keyed by the plate data) and then answer every sample with an O(1) cell
  lookup (+ optional bilinear interpolation). Outside the finite extent the
  fields return deep-ocean defaults, so flying past the border is safe.
- Vanilla/Lithostitched noise fields (erosion, ridges detail, caves) are
  then *modulated* by the plate fields — plates decide the planet, noise
  adds the detail. This replaces the earlier "ridged-noise plate field"
  idea: plates are now explicit objects, exactly as a simulation needs.

### 1.4 Edges of the finite world

Elevation tapers to deep ocean across an edge margin (default ~8% of world
size, configurable) using Chebyshev distance to the square border, so the
world reads as a finite planet-island rather than a hard cut. The vanilla
world border is set to the chosen size (centre 0,0) on first world load.
Expanding the border later reveals ocean — the plates were calculated for
the original size, and the docs/UI say so. **Spawn:** on first world load a
deterministic land-seeking search (seeded spiral from the centre, inside
the border, above sea level, non-ocean biome) sets the default spawn, so
players always start on land (AUDIT F5); centre fallback if none found.

### 1.5 Tectonic simulation over geological time — then frozen

**Plates move only before creation. Once the world exists, plate movement
stops permanently** — no boundary migration, uplift or subsidence during
gameplay, ever. All geological change is history by the time the player
spawns.

The customization menu has a **`geologicalYears` setting — Geological
simulation time**, specified as a **numeric input in actual years**
(supporting millions and billions; plain integers, optional `M`/`B`
suffixes, stored as `long`) with a **slider from 0 to 10,000,000,000
years** and **default 1,000,000,000 years (1 billion)**.
The pre-creation simulation integrates plate motion over that span (step
size scales with the span so the step count stays ≤ ~200 — cost is
independent of the number of years; plate speeds are generated in real
cm/yr ranges and converted at a fixed map scale, seeds may drift outside
the finite square during integration and are clipped when rasterising,
and deformation saturates at erosional equilibrium for very long spans):

1. **Initialise** plates (seeds, type, velocity) at t = −years (§1.1).
2. **Step forward** in bounded steps (step size scales so total steps ≤ ~200
   for performance). Each step: seeds move by `velocity × dt` (plate speeds
   are generated per plate, map-scaled); boundaries (Voronoi edges) migrate
   with them; deformation **accumulates where boundaries have been**:
   - convergent boundary ⇒ uplift added along its path (ranges widen as the
     boundary sweeps), trench deepened on the subducting side, volcanic-arc
     field deposited at the arc offset;
   - divergent boundary ⇒ rift depression carved along its path;
   - transform boundary ⇒ fault-valley graze along its path;
   - continental collisions ⇒ plateau thickening.
3. **Erode between steps**: uplift fields are smoothed/decayed toward
   equilibrium (older, longer simulations produce broader, more worn
   ranges and wider valleys; young simulations stay jagged and narrow).
   Sedimentary basins accumulate behind arcs and in rifts (future
   limestone/shale country, §2).
4. **Freeze**: final plate positions, boundary types and accumulated fields
   are the world's permanent geography. There is no runtime tectonic tick.

Effect of the setting (the simulation-time dial):

| geologicalYears | Resulting world character |
|---|---|
| 0–50,000,000 | Young planet: narrow jagged ranges, sharp fresh boundaries, dramatic volcanoes, raw crust, little erosion |
| ~1,000,000,000 (default) | Mature equilibrium: broad mountain belts along migrated boundaries, incised valleys, established trenches/rifts, worn plains |
| 5,000,000,000–10,000,000,000 | Saturated/ancient: ranges fully eroded to equilibrium profiles and widened (some decayed away), deep sedimentary basins, mature/supercontinent configurations |

**Compact baking, deterministic rebuild:** the generated datapack embeds
the simulation *inputs* (initial seeds, velocities, years, step/erosion
parameters, sim version) — small JSON — inside the density-function codec.
The identical simulation then runs once on world load (client or server,
same code, ~512² sim grid with boundary-local updates) to materialise the
final rasters, which are cached like §1.3. Same seed + settings ⇒ same
planet on every machine, and creating the world is still where every
decision is calculated and fixed.

**Saved with the world.** The resulting geological configuration travels
with the save in two forms: (1) the generated datapack itself lives in the
world folder (`datapacks/wildheart_generated/`), carrying the plate table
and simulation inputs; (2) on first load, the final plate summary (traits,
neighbours, boundary classifications, volcano/arc locations) is persisted
into the world's `SavedData`, so later gameplay features (volcanism,
geology queries) can use it without recomputing neighbours. If a player
deletes the datapack, ungenerated chunks fall back to default density
fields — existing chunks and the `SavedData` summary are unaffected.

### 1.6 What "calculate everything" covers at create time

Plate layout + its full simulated history (§1.1–1.5, driven by
`geologicalYears`), continent grouping, volcano/hotspot positions, equator
offset (CLIMATE_MODEL), and the climate field parameters — all derived
from seed + profile and written into the generated datapack before the
world exists. Rivers/lakes/watersheds/groundwater are precomputed drainage
fields (HYDROLOGY.md); caves and fine detail stay density-noise driven at
generation (local detail, not planetary structure).

## 2. Geological composition: rocks, layers & formation processes

Rock distribution follows **geological history, not arbitrary biome-based
placement**. The pre-creation simulation tracks, per raster column, the
processes that made the rocks there — sedimentation (basin fill sequences
from erosion products), burial pressure & geothermal temperature with
depth, tectonic pressure (folding, §1.5), igneous intrusion/volcanism
(§VOLCANOES_AND_HAZARDS), metamorphism where pressure×temperature rewrite
an existing rock, and weathering at the surface (§3). The resulting
**layer stack** per column (sequence of rock units with thicknesses) is
what surface rules and density features sample at generation; depth bands
stay anchored **relative to surface/sea level** (§2 intro below), so raising
the vertical span deepens basement without stretching the sedimentary belt.

Formation rules (applied during/after the tectonic integration):

- **Sedimentation:** basins (rift, forearc/back-arc, passive margins,
  foreland) accumulate layered fills — sandstone (clastic rivers/deltas/
  deserts), shale/mudstone (quiet water), limestone (warm shallow marine
  carbonate), conglomerate (alluvial fans at range fronts). Fill thickness
  grows with basin subsidence over `geologicalYears`.
- **Igneous:** oceanic crust & ridges = basalt (gabbro at depth, later);
  arc roots & continental cores = granite plutons; volcanoes/dikes = flows
  and intrusions (§VOLCANOES); obsidian at fresh flow margins (vanilla).
- **Metamorphic:** by grade — low (slate from shale, marble from limestone
  near intrusions/boundaries) → medium (schist) → high (gneiss in deep
  roots/collision cores). Grade fields come from burial depth × tectonic
  pressure × intrusion proximity in the simulation.
- **Weathering:** surface profiles by climate (§3 soils; laterite,
  bauxite enrichment ties into §4).

```
y bands (warped by fold noise ±8 blocks, scaled by plate pressure):
  topsoil / sediment cap      climate-dependent (see §3)
  sedimentary belt            limestone, sandstone, shale   (lowlands, shallow seas, plains)
  basement                    granite, slate                (continental cores, deep crust)
  oceanic crust               basalt, gabbro (later tiers)  (under oceans, deep trenches)
  metamorphic zones           marble (from limestone near plate heat/pressure),
                              slate (from shale), gneiss/schist (later tiers)
```

| Rock family | Processes → where | Blocks |
|---|---|---|
| Limestone | Warm shallow-marine sediment in basins | **Tier 1**: full family (Phase 1) |
| Marble | Limestone + heat/pressure (contact/regional) | **Tier 1**: full family (Phase 1) |
| Granite | Continental plutons, deep roots | vanilla, rebased underground |
| Basalt | Oceanic crust, ridges, volcanoes | vanilla, new placement rules |
| Sandstone / red sandstone | Fluvial/aeolian sediment | vanilla, process-placed |
| Shale / mudstone | Quiet-water basin fill | Tier 2 (shale) |
| Slate | Shale + low-grade metamorphism | Tier 2 |
| Gabbro | Slow-cooled mafic intrusions, oceanic deep crust | Tier 2 |
| Tuff / volcanic ash rock | Ash deposits near volcanoes | Tier 2 |
| Conglomerate | Range-front alluvial fans | Tier 2 |
| Gneiss, schist | Medium/high-grade metamorphism (roots, collisions) | Tier 3 |
| Chalk | Deep marine carbonate (soft limestone variant) | Tier 3, maybe |
| Peridotite | Mantle: deepest oceanic lithosphere, kimberlite/outcrops | Tier 3, rare |

Custom blocks are added **wherever vanilla lacks a suitable material**
(above), each with the §7 test: formation condition + use. Vanilla blocks
(granite, basalt, obsidian, sandstone, andesite, deepslate, tuff…) keep
their identity; WildHeart changes *where geology puts them*.

**First content set (Phase 1): limestone + marble** — full block families
(block, stairs, slab, polished, chiseled, bricks where sensible), lang,
models/textures, mineable tags, smelting/furnace products (e.g. quicklime/
cement is *later*, not v1). Everything generated via datagen.

## 3. Soils (surface cap, Phase 3)

Full soil-profile/horizon, fertility, erosion–sediment and ecosystem model:
[ECOSYSTEMS_AND_SOILS.md](ECOSYSTEMS_AND_SOILS.md) §1. Summary — climate +
parent-rock driven surface blocks, kept deliberately small:

- grass-topped variants are handled by biome surface rules (vanilla grass
  blocks stay); WildHeart adds diggable **topsoil** under grass in temperate
  zones, **laterite** (hot-dry), **peat** (cold-wet), **chernozem-dark soil**
  (temperate grassland) as farming-relevant blocks with crop-growth bonuses
  (GAMEPLAY_SYSTEMS). No soil block ships without a gameplay or building use.

## 4. Mineral & ore distribution (geology-dependent, never random/biome-based)

Deposits form by **geological process**, which also determines their depth,
concentration (grade fields in the raster) and accessibility. The raster
carries per-process mineralisation fields (intrusion proximity, fault
density, basin type, metamorphic grade, weathering intensity) built during
the pre-creation simulation; ore features sample those fields, so a player
can prospect by reading terrain/rocks (§6.4).

| Process | Deposits (examples) | Vanilla ores mapped there |
|---|---|---|
| Magmatic segregation (slow-cooling intrusions) | Chromite/PGE-style bodies in gabbro/peridotite intrusions | Iron (mafic intrusions), later custom |
| Porphyry/intrusion-related | Copper–gold–molybdenum systems above arc plutons | Copper, gold (arc roots) |
| Hydrothermal veins | Veins along faults, intrusion contacts, shear zones | Gold, copper, iron, lapis veins |
| Skarn (contact metamorphic) | Replacement deposits where intrusions meet limestone | Iron, gold (limestone contacts — marble country!) |
| Sedimentary basins | Coal seams (swamp fills), phosphate (later), evaporites in restricted marine basins (later) | Coal |
| Banded iron / basement | Ancient iron formations in old continental cores | Iron (major) |
| Metamorphic remobilisation | Gold in greenstone belts/shear zones, emerald in schist | Gold, emerald |
| Weathering & surface enrichment | Bauxite (laterite), supergene copper enrichment, **placer** gold/iron in river gravels | Gold/iron placers in riverbeds |
| Volcanic/hydrothermal fields | Sulfur, geothermal-related minerals near active systems | Later/custom |
| Deep mantle pathways | Rare kimberlite pipes in ancient cold cores | Diamond (rare) |

Vanilla diamond/emerald/redstone keep their rarity *kind* but move to the
geologies above (diamond: deep cold basement/kimberlite; emerald: schist
belts; redstone: hydrothermal/deep systems — final mapping tuned in playtests).
"Vanilla-like" preset restores vanilla distribution. Implementation:
`configured_feature` ore features gated by Lithostitched density features
sampling the process fields; biome-independent within the right geology.

## 5. Caves & underground systems

Full design in [CAVES_AND_UNDERGROUND.md](CAVES_AND_UNDERGROUND.md):
process-formed systems (karst dissolution in limestone by groundwater,
lava tubes in flows, fault/fracture caves, deep caverns), multi-level
histories from former water tables, underground rivers/lakes/aquifers,
speleothems and mineral formations by rock, deep geological layers, and
underground ecosystems. Base remains tuned vanilla cheese/spaghetti +
aquifers modulated by the cave fields — no custom cave generator.

## 6. Progression (principles — details refined with playtests)

A new progression *feel* without replacing vanilla tiers wholesale:

1. **Local materials first** — early tools come from whatever the local
   geology gives (limestone tools: fast to get, low durability; granite:
   slow, durable). The world decides your first steps, not a fixed recipe.
2. **Climate adaptation gates** — cold/hot starts need insulation/heating
   (leather, wool, shelter) before deep exploration (GAMEPLAY_SYSTEMS).
3. **Seasonal agriculture** — winter stops outdoor crops in cold climates;
   greenhouses/storage become progression, not decoration.
4. **Geology gates metallurgy** — reaching iron/copper belts requires
   prospecting (reading terrain/rock outcrops), supporting a light
   "geologist" playstyle: outcrop blocks hint at what's below.
5. Vanilla milestones (diamond, nether, ender dragon) remain reachable and
   unchanged in requirement *kind*, only their *world-side* prerequisites
   (where ores are, how hot/cold the journey is) change.

## 7. Materials content scope control

Every new block/item must answer: *where does geology/climate put it, and
what is it for?* Decorative variants ship only for rocks that already pass
that test. This keeps the mod performant to generate, small to texture,
and coherent to play.
