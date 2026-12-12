# Design — Hydrology (the water cycle, simulated 2D)

Status: design (confirmed requirement). Terrain-facing parts (rivers,
lakes, aquifers, glaciers as *geography*) ship with the terrain phases;
moving water (discharge, floods, droughts) is gameplay-layer later.

Because the world is finite and precomputed, hydrology is **calculated on
the raster before generation**, exactly like plates: the drainage network
the player sees is the one the terrain/climate fields produce — an
interconnected system, not scattered decorative ponds.

```
ocean ──evaporation──▶ atmosphere (wind transport, CLIMATE_MODEL §7)
  ▲                          │
  │                          ▼ precipitation (orographic, convective, frontal)
  │                     land surface
  │                    ╱          ╲
  │            runoff (rivers)   infiltration (groundwater/aquifers)
  │                    ╲          ╱
  └──── discharge ─── lakes/wetlands ── baseflow springs
        glaciers ◀── snow accumulation (cold) ──▶ snowmelt feeding rivers/lakes
```

## 1. Precomputed drainage analysis (at world load, from §1.5 fields)

On the coarse sim raster from final elevation + plate fields:

- **Flow direction** (D8 steepest descent) and **flow accumulation**
  (how much upstream area drains through each cell) — the stream network
  is where accumulation crosses thresholds; **stream order** (Strahler)
  gives channel width/depth per reach. Tributaries emerge naturally.
- **Watersheds / drainage basins**: every cell labelled by its basin
  (outlet at ocean or lake); basin IDs saved with the geological
  configuration for later features (flooding, pollution, ecology).
- **Lakes**: closed depressions (filled basins) become lakes with
  shoreline/wetland margins; **wetlands** where slope ≈ 0 and water table
  is at the surface.
- **Groundwater**: recharge from precipitation minus runoff/evaporation
  (climate fields); permeability by rock (limestone karst high, shale
  aquitard, granite fracture-based) yields a **water-table depth field** —
  drives aquifer wetness in caves (§GEOLOGY 5), spring lines where the
  water table daylights on valley sides, and well/cistern logic later.

## 2. Rivers, lakes & terrain integration (worldgen) — DEM-first

**DEM-first principle (AUDIT F3 fix):** terrain generation samples the
*precomputed DEM raster itself* (regional grid, bilinear) as its base
elevation surface — the same raster drainage was computed on — instead of
adding independent noise on a coarse base. The DEM is conditioned for
hydrology before routing (priority-flood depression filling, channel
burning along traced paths, lake level flats), so traced rivers and the
generated surface cannot disagree. Local detail noise is added with
amplitude **damped to near-zero inside channels/floodplains** (and scaled
by slope), preserving flow directions while keeping banks organic.

- Channels are therefore **carved into the DEM** (valley profiles widened
  by accumulated uplift/erosion history), placed where the drainage
  analysis puts them — rivers follow real flow paths downhill to
  lakes/ocean, with tributaries joining at order-consistent junctions.
- Riverbed/levee/floodplain surface rules by climate + sediment supply
  (sand/gravel/clay; placers concentrate gold/iron here, GEOLOGY §4).
- Lakes/wetlands use the filled-depression mask; seasonal gameplay layer
  later varies levels within the floodplain mask only (geometry is fixed
  pre-creation, water *level* is the gameplay variable).

## 3. Oceans & circulation

- Sea level (config, default vanilla 63) + plate-type bathymetry (young
  ridges shallow, old abyssal plains deep, trenches deepest) + edge falloff.
- **Ocean currents:** wind-driven gyre field computed on ocean cells
  (subtropical gyres rotate anticyclonically; western boundary currents
  warm, eastern cold — simplified vector field). Currents feed back into
  climate (§CLIMATE_MODEL §7: coastal temperature moderation, fog/upwelling
  zones deserts) and are saved for later surface-drift gameplay.

## 4. Glaciers & snow

- Where temperature ≤ 0 °C persistently (high latitude/altitude): snow
  accumulation fields become **ice caps/glacier bodies** in surface rules;
  glacial valleys (U-shaped profiles) are carved in the terrain fields
  (density step exponent by ice-cover field), with meltwater streams
  feeding downstream lakes/rivers.
- Seasonal snow cover is a gameplay-layer field (§SEASONS); the glacier
  *bodies* are permanent geography.

## 5. Gameplay layer (later, on the same fields)

Precipitation events from the weather system raise discharge in the
current basin (visual flow, floodplain inundation within saved flood
masks), snowmelt pulses in spring, droughts in dry seasons/zones,
groundwater levels for wells/farming. All sampled on intervals from the
saved basin/raster fields — no per-tick water simulation.

## 6. Performance

Drainage analysis is O(cells) once per world load (≤ ~1M cells, simple
integer/float ops); generation samples finished fields in O(1) like the
plate fields. No runtime flow simulation at terrain stage.
