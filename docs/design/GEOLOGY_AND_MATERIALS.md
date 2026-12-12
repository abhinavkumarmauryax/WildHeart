# Design — Geology & Earth Materials

Status: design refinement (pre-implementation). Phases 2, 3, 6.

## 1. Plate field

Tectonic character comes from ridged low-frequency noise (the **plate
field**), folded into the terrain pipeline alongside vanilla's
continentalness/erosion/peaks-and-valleys:

- **Near plate boundaries** (plate field crosses its zero band): terrain
  amplitude boosted → mountain ranges; some boundary segments flagged
  *convergent* (high, steep) vs *divergent* (rift valleys) by a second
  low-frequency sign field.
- **Volcanic arcs**: volcano cones sit at a fixed offset from convergent
  boundaries (subduction-like) and at rare "hotspot" points (plate field
  local maxima). Phase 6 adds eruption events there.
- **Implementation**: pure density functions — a ridged-noise plate field
  multiplied into peaks/valleys splines. No per-column Java. One extra
  low-frequency noise octave is the whole worldgen cost (budget-checked in
  Phase 2, ARCHITECTURE §6).

Deterministic from world seed: the same seed always yields the same plate
layout; `equatorOffset` (CLIMATE_MODEL) is derived from the same seed.

## 2. Rock strata (surface + underground)

Depth banding with noise-warped boundaries (folding), chosen by surface
rules + Lithostitched density features:

```
y bands (warped by fold noise ±8 blocks, scaled by plate pressure):
  topsoil / sediment cap      climate-dependent (see §3)
  sedimentary belt            limestone, sandstone, shale   (lowlands, shallow seas, plains)
  basement                    granite, slate                (continental cores, deep crust)
  oceanic crust               basalt, gabbro(blank: basalt only v1)  (under oceans, deep trenches)
  metamorphic zones           marble (from limestone near plate heat/pressure),
                              slate (from shale), gneiss (later)
```

| Rock | Where | Why there | Notes |
|---|---|---|---|
| Limestone | sedimentary belt, warm shallow seas, plains | carbonate sediment | soft, easy mining; caves in limestone = big systems |
| Marble | metamorphic zones adjacent to plate boundaries | limestone + heat/pressure | prestige building stone; polished variants |
| Granite | basement, mountain roots | continental crust | hard; already vanilla — rebased underground |
| Basalt | oceanic crust, volcanoes | mafic lava | vanilla block reused, new placement rules (gabbro deferred) |
| Sandstone / Red sandstone | dry sedimentary areas | aeolian/fluvial | vanilla, climate-placed |
| Shale | deep sedimentary basins | mudrock | splits easily; footing for clay/coal seams (later) |
| Slate | metamorphic (from shale) | low-grade metamorphism | roofing/flat stone (later variants) |

**First content set (Phase 1): limestone + marble** — full block families
(block, stairs, slab, polished, chiseled, bricks where sensible), lang,
models/textures, mineable tags, smelting/furnace products (e.g. quicklime/
cement is *later*, not v1). Everything generated via datagen.

## 3. Soils (surface cap, Phase 3)

Climate + parent-rock driven surface blocks, kept deliberately small:

- grass-topped variants are handled by biome surface rules (vanilla grass
  blocks stay); WildHeart adds diggable **topsoil** under grass in temperate
  zones, **laterite** (hot-dry), **peat** (cold-wet), **chernozem-dark soil**
  (temperate grassland) as farming-relevant blocks with crop-growth bonuses
  (GAMEPLAY_SYSTEMS). No soil block ships without a gameplay or building use.

## 4. Ores & minerals (Phase 3 rebalance)

Principles, not final numbers:

- Ores move from uniform depth bands to **geology-anchored** generation:
  coal in sedimentary basins, iron in banded basement/plate zones, copper
  near basalt/volcanic, gold+emeralds deep near plate roots, diamonds only
  in old cold basement cores.
- Configurable "vanilla-like" preset restores vanilla distribution.
- Implemented as `configured_feature` ore features with density/height
  conditions via Lithostitched density features; biome-independent so they
  work in every biome of the right geology.

## 5. Caves

- v1: tuned vanilla cheese/spaghetti + aquifers over the new terrain.
- Rock character: density-feature passes make limestone cave systems larger
  and wetter, granite systems tighter/drier, basalt tubes near volcanoes.
- No custom cave generator; all density/feature driven (§6 performance).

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
