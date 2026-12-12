# Design — Ecosystems, Biodiversity, Soils & Surface Processes

Status: design (confirmed requirements). Geography/habitat assignment is
precomputed with the other fields (terrain phases); behaviour over time
(growth, migration, succession after disturbance) is gameplay-layer later,
sampled from the same fields.

Everything here is **derived from environmental conditions** — climate
(CLIMATE_MODEL), soil (below), geology (GEOLOGY §2), hydrology
(HYDROLOGY) and elevation — never from arbitrary biome assignment. Biomes
in Minecraft terms are the *output* classification of those fields.

## 1. Soil & surface processes (the soil column model)

Precomputed per raster column during world creation:

- **Weathering:** bedrock (parent rock from GEOLOGY §2) breaks down at a
  rate by temperature × precipitation × rock resistance — deep profiles in
  hot-wet climates (laterite), thin/rendzina over limestone, podzols in
  cold-wet conifer zones, chernozem under temperate grassland.
- **Horizons:** O (organic litter) → A (topsoil, humus-rich) → B (subsoil,
  mineral accumulation — leached pale in podzols, iron-red in laterites) →
  C (weathered parent/saprolite) → R (bedrock). In blocks: the top 1–2
  horizons become distinct surface materials where they read at Minecraft
  scale (§GEOLOGY 3 — topsoil, peat, laterite, dark chernozem soil…);
  deeper horizons are fields that drive colour/crop behaviour, not
  separate blocks everywhere.
- **Texture & drainage:** sand/silt/clay mix from parent rock + transport
  history (alluvium is sorted by water) → drainage class (free → waterlogged).
- **Moisture & fertility:** organic matter input (litterfall ∝ vegetation
  density) minus decomposition (temperature/moisture) plus mineral nutrient
  release (parent rock: basalt fertile, granite leached-poor, limestone
  alkaline) → **fertility field**, used by crops (§GAMEPLAY) and vegetation
  density. River flooding renews fertility (alluvium) — the reason
  floodplains farm well.
- **Erosion & sediment transport:** erosivity (rainfall × slope from the
  DEM) × erodibility (soil/rock) moves topsoil downhill; the hydrology
  accumulation field carries it downstream. **Deposition** where energy
  drops: point bars and levees along channels, **floodplains** (thick
  fertile silt), **deltas** (sediment lobes prograding at river mouths in
  the precompute), and coastal sedimentation (beach width by sediment
  supply). Surface rules read the deposit fields (sand/gravel/clay/silt
  choices), so coastlines and riverbanks are *built by* the simulation.

## 2. Ecosystems & ecoregions

- **Ecoregion raster:** each cell classified by (temperature ×
  precipitation seasonality, soil type/fertility, hydrology — watershed,
  wetland, floodplain — elevation, geology/parent rock). Classification
  feeds the biome source: vanilla biome IDs where they match (keeping
  structures/datapack compatibility), WildHeart biomes where vanilla has
  no equivalent. Elevation overrides (peaks/grove/ice) still apply.
- **Ecotones (transition zones):** cells near classification boundaries
  (distance field on the raster) become transition zones: mixed vegetation
  features from both neighbouring systems at reduced density, gradual
  species turnover — no hard biome walls.
- **Native vegetation:** per-ecoregion species pools (tree types, understory,
  ground cover) by climate × soil × hydrology — rainforest, boreal conifer,
  temperate oak woodland, savanna, steppe, tundra, wetland reeds, alpine
  cushion plants… Placement density by suitability fields (fertility ×
  moisture × slope), so forest edges follow soil, not noise alone.
- **Habitat suitability:** per species-group fields (forest interior,
  wetland, grassland, rocky slope, coast…) from the same inputs; spawn
  tables (vanilla mobs retuned per biome; custom wildlife later) sample
  suitability, not biome name alone.

## 3. Behaviour over time (gameplay layer, later)

- **Plant growth & reproduction:** growth rates by temperature/moisture/
  fertility/season (crops already specified in GAMEPLAY_SYSTEMS; wild
  plants follow the same field logic), wind/animal seed dispersal as a
  slow colonisation of suitable cells after disturbance.
- **Wildlife:** herds/packs as sampled populations per habitat field —
  density caps, predator/prey ratios as emergent limits, **seasonal
  migration** between ranges (e.g. wet↔dry season grounds along watershed
  corridors) and elevational migration in mountains. No per-animal
  intelligence claims: suitability-driven spawning/movement on intervals.
- **Ecological succession:** disturbed ground (lava flows, landslides,
  ash-buried terrain, flood-deposited bars) carries a **surface-age
  field** (when the precompute/gameplay event disturbed it): bare → pioneer
  herbs → shrubs → forest as game time passes, rate by climate/soil. Old
  flows grow forest; fresh ones stay barren — visible succession, driven
  by the same registry that records eruptions/landslides.

## 4. Renewable resources: regeneration & depletion

Resource availability is a **stock with flows**, per region/basin field,
driven by environment and player activity — never infinite, never fixed:

- **Forests/timber & harvestable plants:** regrowth via succession (§3)
  at rates by climate/soil; clear-cutting resets surface-age locally.
- **Fish stocks** (per basin/region): reproduction by habitat/season
  (OCEANS_AND_MARINE §4), harvest pressure depletes, recovery when rested.
- **Wildlife & hunting pressure:** sampled populations (§3) decline under
  sustained hunting, recover under light pressure/protection by habitat.
- **Freshwater:** lake/aquifer levels from the water balance (HYDROLOGY);
  overdraw/drought draw stocks down, recharge refills.
- **Soil fertility for farming:** §AGRICULTURE depletion/rotation/recovery.
- **Ecosystem recovery:** after depletion/disturbance, recovery follows
  succession timescales by climate — fast in warm-wet, slow in tundra/
  desert — so identical player actions have different consequences in
  different environments. All stocks are interval-sampled counters in
  `SavedData`, updated on harvest/kill/fishing events and slow ticks.

## 5. Performance

All classification is raster precompute at creation (ecoregion, soil
profile fields, suitability, sediment). Generation samples O(1) fields.
Gameplay behaviours are interval-sampled populations/growth events —
no per-tick ecosystem simulation, no world scans.
