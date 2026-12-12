# Design — Gameplay Systems (Temperature, Wind, Hunger, Vegetation)

Status: design refinement (pre-implementation). Phases 4–5.

Common rules for everything here (ARCHITECTURE §3/§6): server-side, sampled
on intervals ≥100 ticks per player, cached, strictly config-gated
(off / mild / realistic), never scanning the world per tick.

## 1. Temperature (per player)

Sampled every 100 ticks (5 s), stored on the player (`Attachment` synced to
client for the HUD), smoothed by lerping toward the target value so
crossing a biome boundary feels gradual.

```
envTemp   = CLIMATE_MODEL §2 runtime form (biome temp→°C, altitude lapse,
            season offset by player's hemisphere, weather wetness)
windChill = − windSpeed × k × max(0, 10 − envTemp)/10        (only below 10 °C)
heatGain  = +sun exposure (daytime, sky-visible) − shade
inWater   = water pulls strongly toward water temp (≤4 °C cold water shock)
shelter   = +insulation if sky-blocked (canSeeSky sample) or indoors
equipment = insulation points: leather +2, wool/fur +3, iron −1… (tag-driven)
heatSrc   = lava/fire/campfire in 3×3×3 (sampled only when envTemp < 10 °C)
feelsLike = envTemp − windChill + heatGain + shelter + equipment + heatSrc
```

Scale: comfort band configurable, default **10–26 °C**. Outside it, the
*temperature meter* drains/fills; effects scale with distance and config
level: mild = HUD warning + small exhaustion; realistic = slowness/fatigue
at extremes, damage only at deep extremes (configurable, default damage
only beyond ±15 °C past the comfort band, slow tick-based).

Conversion note: vanilla biome temperature (0.0–2.0) maps to °C by
`°C = temp × 15 − 5` as the runtime base, then WildHeart terms apply. This
keeps frozen/hot vanilla biomes sensible before the Phase-2 field exists.

## 2. Wind

- Global wind `SavedData`: direction slowly rotating (sum of two sines over
  absoluteDayTime, period ~2–5 world days), base speed 0–8 m/s, gust factor
  `1 + 0.5×sin(...)`. Altitude exposure multiplier per player: plains 1.0,
  mountains 1.6, indoors/underground 0 (canSeeSky/height sample).
- Effects (full specification in [PHYSICS_FRAMEWORK.md](PHYSICS_FRAMEWORK.md) §3;
  each individually toggleable/coefficient-tunable there): movement drag,
  projectile/falling-object drift, fire & smoke behaviour, vegetation
  sway/windthrow, wind erosion and sand transport, sailing assist, and
  structural wind loading in extreme storms. Solar heating in §1 reads the
  framework's `solarIrradiance` (CLIMATE_MODEL §9) instead of a private
  sun model.
- Wind feeds temperature `windChill` (§1) every sample.

## 3. Hunger & exhaustion

- Vanilla exhaustion sources stay. WildHeart multiplies exhaustion by:
  temperature extremity (`×1 + 0.02×°C outside comfort`), high wind chill,
  and activity is already vanilla's job — no double-counting.
- Mild preset: multiplier clamped near 1.0 (≤1.15×). Realistic: up to ~1.6×
  at extremes. Hunger *gain* from food is untouched.
- **No thirst system** in current scope (revisit only on explicit request).

## 4. Vegetation & crops

- **Crops**: full suitability model in [AGRICULTURE.md](AGRICULTURE.md)
  (soil × season × water × nutrients, rotation/degradation, breeding).
  Mechanism summary: NeoForge crop-grow events (verify exact 26.3 event
  names at implementation) consult cached season + sampled temperature at the crop's
  chunk (chunk-level cache refreshed on season change, not per-grow):
  winter ≤0 °C outdoors → paused; summer warm+water-adjacent → bonus;
  soil type (§3 of GEOLOGY) present → small bonus. Event cost is one map
  lookup per grow attempt — already event-driven by vanilla.
- **Trees**: biome feature overhaul (Phase 5) — species/density by climate
  table; saplings inherit the biome, so farms follow the same rules.
- **Seasonal foliage colour (client)**: `BlockColorProvider` for leaves
  reads the synced season+hemisphere snapshot and lerps vanilla colour by:
  spring fresh (+0.08 G), summer deep (−0.05 B), autumn species-group hue
  shift (birch→yellow, oak→orange, maple-like→red where species exists),
  winter desaturate. Pure client cosmetic, zero server cost beyond the
  already-synced season snapshot.

## 5. HUD & feedback

Optional, config-gated overlay (default **on** at Realistic): compact
temperature bar + wind arrow/compass in the vanilla HUD corner, using the
synced per-player snapshot. No screen opens, no per-frame allocation beyond
standard GUI rendering. Off in Performance preset besides text-only.

## 6. Performance accounting (per system)

| System | Tick cost | Worldgen cost | Notes |
|---|---|---|---|
| Temperature | ~50 flops/player/100t | — | plus rare 3³ heat-source scan |
| Wind | trivial (global) + projectiles | — | direction from closed-form sines |
| Hunger | one multiply on vanilla events | — | rides vanilla exhaustion pipeline |
| Crops | map lookup per grow event | — | chunk cache invalidates on season change |
| Foliage colour | — | — | client-only colour lerp |
