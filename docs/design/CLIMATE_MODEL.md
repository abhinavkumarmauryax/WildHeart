# Design — Climate Model

Status: design refinement (pre-implementation). Phases 2 + 4.

WildHeart uses one climate model twice: at **worldgen** (density functions
and biome parameters, where it must be cheap inside the noise pipeline) and
at **runtime** (per-player temperature, where a Java approximation of the
same formulas runs on the ≥100-tick sampling pass).

## 1. Fields

| Field | Worldgen form | Runtime approximation |
|---|---|---|
| Latitude proxy | `z` coordinate → angular distance from equator line | identical formula in Java |
| Altitude | terrain height from density pipeline | entity/block Y |
| Continents / erosion / ridges | vanilla-style noise fields extended by plate field | biome's vanilla temperature/downfall |
| Humidity | low-frequency noise + ocean/coast factor | biome downfall |
| Temperature field | computed density function (see §3) | §3 formula in Java |
| Precipitation / humidity transport | raster advection + orographic extraction (§7) | biome/season approximation |
| Drainage, watersheds, water table | precomputed flow analysis (HYDROLOGY) | saved basin fields |
| Ecoregion, soil profile/fertility, sediment deposits | raster classification from climate+geology+hydrology (ECOSYSTEMS_AND_SOILS) | saved fields |
| Ocean currents | precomputed gyre field (§7) | saved field |
| Season | — (worldgen is season-independent) | SEASONS_AND_TIME.md |

The world is finite (§1.1 of GEOLOGY_AND_MATERIALS), so latitude is
**normalised to the world**: the equator is the line `z = equatorOffset`
(seed-derived within ±10% of half the world size, or fixed 0), and

```
latDeg = clamp(((z − equatorOffset) / halfWorldSize) × maxLatitudeDeg, −90, 90)
```

with `maxLatitudeDeg` default **60** (range 30–85, configurable): the
world's edges sit at ±60° latitude, so a default 8000 world spans
equator-to-temperate/polar-edge climates across its height, and
`blocksPerDegree = halfWorldSize / maxLatitudeDeg` is derived, never set
directly. Hemisphere (season flip) is the sign of `latDeg`.

## 2. Temperature formula (shared)

```
baseTemp(lat)   = equatorTemp − equatorTemp × (|lat| / 90)^1.3     // 28 °C → ~ −2 °C
altitudeLapse   = −lapseRate × max(0, y − seaLevel)                 // lapseRate ≈ 0.0065 °C/block
oceanModeration = coast/ocean columns pulled toward sea-level air temp
fieldTemp       = baseTemp − altitudeLapse + continentalNoise×3 °C  // small ±3 °C noise (±1.5 runtime)
seasonOffset    = SEASONS table, hemisphere-flipped, scaled by |lat| // 0 at equator, full at poles
feelsLike       = fieldTemp + seasonOffset + weather − windchill (runtime only, GAMEPLAY_SYSTEMS)
```

Worldgen uses `fieldTemp` (season offset excluded) to pick biomes and
surface rules. Runtime adds season + weather + wind. The ±noise term is
*small* by design so runtime approximation and worldgen never disagree
wildly.

## 3. Worldgen integration

- New density functions (datagen JSON): `wildheart:latitude`, and a blended
  `wildheart:temperature` = latitude term − lapse×(terrain height proxy) +
  scaled noise. Height proxy inside the density pipeline reuses the same
  continental/erosion/ridge inputs vanilla uses, keeping node cost linear
  in what vanilla already computes.
- The overworld **multi-noise biome source** parameters are rebuilt around
  (temperature, humidity, continentalness, erosion, weirdness) using the
  classification in §4. Vanilla biome IDs are kept; their JSON temperature
  values are set from the same formula so `getBaseTemperature()`-based
  vanilla checks (snow layers, ice, etc.) agree with WildHeart's fields.
- **Latitude steering without a custom BiomeSource (verified pathway):**
  in 26.3, `NoiseRouter.createClimateSampler()` feeds the router
  `temperature`/`vegetation` density fields into the MultiNoise sampler.
  Wrapping those router fields (Lithostitched `wrap_noise_router`) with
  `add(wildheart:latitude_temperature)` — our own custom density function
  of z (Lithostitched 2.0 removed its `axis` type) — shifts biome
  placement by latitude while the vanilla MultiNoise source, TerraBlender
  biomes and Lithostitched injectors (which accept arbitrary density
  functions as parameters) all keep working. AUDIT F2 resolution.
- Surface rules read the temperature field: snow cover above the 0 °C line,
  ice by climate, sand vs gravel vs clay by hydrology (GEOLOGY… §5).

## 4. Biome classification (target layout)

Rows are `fieldTemp` bands, columns humidity bands. Vanilla IDs are reused
and overhauled; WildHeart-original biomes (via TerraBlender) only where
vanilla has no equivalent (marked ✦, added later phases).

| Temp band | Dry | Moderate | Wet |
|---|---|---|---|
| Hot (>24 °C) | desert, badlands | savanna | jungle |
| Warm (16–24 °C) | savanna/roofed→steppe ✦ | plains, birch forest | forest, jungle-edge |
| Cool (6–16 °C) | steppe ✦, windy plains | plains, forest, taiga (upland) | forest, swamp, birch |
| Cold (−2–6 °C) | cold desert ✦ (Gobi-like) | taiga, snowy plains (high alt) | taiga, snowy taiga |
| Freezing (<−2 °C) | cold desert, ice spikes | snowy plains, grove | frozen river/peaks, ice spikes |

Altitude overrides everywhere: above the snow line a biome becomes its
"peaks/grove/ice" variant regardless of latitude (vanilla already does this
for frozen peaks/jagged peaks — WildHeart extends the pattern).

## 5. Hydrology tie-in

Full treatment in [HYDROLOGY.md](HYDROLOGY.md): precipitation/runoff fields
drive the precomputed drainage network (rivers, tributaries, lakes,
wetlands, watersheds), groundwater/aquifers from geology, ocean
circulation, and glaciers/snowmelt. Climate supplies the precipitation
and evaporation fields; hydrology returns basin/water-table fields that
feed surface rules, caves and later gameplay.

## 7. Atmosphere: circulation, currents, derived climate

Climate is **derived from interacting geographical/atmospheric systems**,
never from fixed per-biome temperatures. On the finite 2D map, at
precomputation (same raster pass as plates/hydrology):

- **Circulation cells & prevailing winds** by latitude band (simplified
  Hadley/Ferrel/Polar): trade easterlies in the tropics, westerlies in
  mid-latitudes, polar easterlies near the edges; bands and the convergence
  zone **shift seasonally** with the synchronized season clock
  (SEASONS_AND_TIME) — the 2D stand-in for thermal equator migration.
- **Pressure belts** (subtropical highs, subpolar lows) from the cells;
  **monsoon reversal** on tropical coasts (seasonal wind flip where land/
  sea heating contrast is strong).
- **Moisture transport & precipitation:** humidity is advected from oceans
  along prevailing winds over the raster; forced ascent over ranges
  (**orographic precipitation**) extracts it — producing **rain shadows**
  measured from the actual upwind barrier heights (plate ranges), then
  from lakes/wetlands as secondary sources.
- **Ocean currents:** wind-curl gyres on ocean cells (warm western
  boundary, cold eastern boundary currents) feeding back as coastal
  temperature/humidity modifiers — cold-current coasts stay arid/foggy,
  warm-current coasts mild/wet.
- **Climate zones** are *classified from the computed fields* (temperature
  + precipitation + seasonality, Köppen-style) and mapped to biomes
  (§4) — zones move if the player changes latitude span, currents fall
  elsewhere, or ranges shift; long-term patterns are emergent, not painted.
- **Storms/cyclones/extreme weather** (gameplay layer, later): tropical
  cyclones seeded in warm-ocean gyre basins in the warm season, frontal
  storms along subpolar lows, heatwaves/droughts from persistent pressure
  anomalies — all sampled from these fields, none hard-coded to biome IDs.

## 8. Sky & atmosphere visuals (physically informed, client cosmetic)

The sky is an environmental system, not a decorative skybox — driven
server-side by the synced atmosphere state (cloud cover, storm state,
aerosol/ash load, humidity/fog) and rendered client-side. Still 2D: sun/
moon are the vanilla time-driven discs (moon phase from the calendar day
counter); no 3D orbital model, no eclipses v1 (rare alignment events are
a later cosmetic option).

- **Sky colours by scattering:** gradient stops by sun elevation —
  Rayleigh-flavoured blue at noon, warm scattering at dawn/dusk — tinted
  by aerosol/humidity/ash load (smoky orange-grey near eruptions/fires,
  hazy pale in humid tropics, deep clear blue in dry polar air).
- **Clouds:** fields from humidity × pressure × weather fronts — types
  (fair cumulus, stratus deck, cumulonimbus storm towers), coverage/
  density, movement by the prevailing-wind field, precipitation tied to
  type (the same state that drives rain/snow).
- **Stars:** visibility = darkness × cloud-free × aerosol clarity ×
  (1 − light pollution); light-pollution field ≈ 0 until civilization
  density exists (CIVILIZATION module), then settlement-based.
- **Haze/fog/visibility:** fog density/distance from humidity, aerosols,
  ashfall and weather (blizzard whiteout, volcanic vog) — synced as
  atmosphere state, applied client-side.
- **Illumination:** sunlight intensity/colour shifts through the day and
  with weather/season (via dimension/biome environment attributes where
  the 26.3 API allows), so overcast winter noon genuinely feels darker
  than clear summer noon; shadows follow the vanilla sun.
- Disabling the Sky module (client toggle) restores the vanilla sky
  exactly; server state is unaffected (ARCHITECTURE §8).

## 9. Sunlight: intensity, colour & angle (calculated, not decorative)

Solar input is a physical field computed from simulated time (calendar
fraction + season), geographical location (latitude proxy, elevation),
atmosphere (cloud cover, aerosol/ash, humidity — transmissivity) and
seasonal variation (declination proxy of SEASONS_AND_TIME §2), exposed
through the shared physics framework (`solarIrradiance`, PHYSICS §1):

- **Intensity:** top-of-atmosphere geometry (sun elevation curve stretched
  by the seasonal day fraction) × transmissivity. Drives surface energy
  balance: ground temperature contribution (with albedo by surface
  material — snow high, forest/water low), player/body heating (GAMEPLAY
  §1 heatGain), and evaporation rates.
- **Colour:** warm at low elevation (long atmospheric path), neutral at
  noon, shifted by aerosols/ash — the same scattering model as §8 sky
  colours, so light and sky always agree.
- **Angle:** the sun's path follows the calendar mapping (seasonal
  elevation curve is the 2D-model declination); per-location variation is
  expressed through intensity/colour/attribute brightness (documented
  approximation — Minecraft's sun disc is global per dimension).
- **Photosynthesis:** plants integrate irradiance (PAR proxy) over the
  day from this field — crop/wild growth rates (§AGRICULTURE) respond to
  season, latitude, altitude, cloudiness and canopy shading, not just
  vanilla light level. Visibility/fog effects share the aerosol terms
  with §8.

## 6. Performance notes

- Latitude is a linear function of z — the cheapest field in the pipeline.
- Temperature density reuses already-computed continent/height inputs; no
  extra noise octaves beyond one small continental noise.
- Runtime temperature never evaluates density functions; it uses biome
  values + the §2 formula (≈50 flops per sampled player per 100 ticks).
