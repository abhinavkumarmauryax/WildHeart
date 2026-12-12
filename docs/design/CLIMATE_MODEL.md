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

Humidity field + erosion field drive river/lake density carving and the
surface-rule choices for riverbeds/beaches (sand warm-dry, gravel cool-wet,
clay temperate). Aquifer settings stay vanilla-tuned in v1; rock-specific
caves come in GEOLOGY_AND_MATERIALS.md.

## 6. Performance notes

- Latitude is a linear function of z — the cheapest field in the pipeline.
- Temperature density reuses already-computed continent/height inputs; no
  extra noise octaves beyond one small continental noise.
- Runtime temperature never evaluates density functions; it uses biome
  values + the §2 formula (≈50 flops per sampled player per 100 ticks).
