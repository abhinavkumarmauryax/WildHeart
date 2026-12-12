# Design — Seasons & Custom Day–Night Cycle

Status: design refinement (pre-implementation). Phase 4. This is the riskiest
gameplay system, so its mechanics are pinned down here first.

**Model boundary (confirmed): purely 2D.** There is **no 3D planetary
simulation** — no axial tilt, no orbital mechanics, no rotating globe.
Seasons and daylight are calculated **per location on the 2D world map**
from latitude-like regional positioning (CLIMATE_MODEL §1), elevation,
climate zone and coastal/continental character. The season *clock* is
**globally synchronized** (one absolute-day counter for the whole world);
its *effects* are regional — the same season brings snowfall to cold
regions, rain to tropical regions, and mild conditions to warm coasts (§4).

## 1. Time model

Vanilla keeps one integer: `dayTime` 0–23999 (0 = sunrise-ish 06:00, 6000 =
noon, 12000 = sunset, 18000 = midnight) plus a day counter used for weather
and mob spawning. Rendering (sun/moon angle, sky light) is driven by
`dayTime`, so **all customisation must end up as `dayTime` values** — the
client, lighting engine and vanilla AI keep working unchanged.

WildHeart therefore owns *how fast* `dayTime` advances, never its meaning:

- For WildHeart worlds: gamerule `doDaylightCycle=false` (set once at world
  creation when seasons are enabled; pre-existing worlds are never silently
  rewritten — the setting is reported and applied only per config).
- Each server tick, the seasons engine advances a **fractional clock** and
  calls `setDayTime(round(fractional))` when the integer changes. This is the
  same cost class as the vanilla daylight handler it replaces.
- **Calendar (independent of vanilla day length):** the clock's rate is set
  by `dayLengthTicks` — game ticks per full calendar day (default 24000 =
  vanilla, proposed range 6000–96000, Advanced/main setting). The calendar
  also defines `yearLengthDays` (default 28), split into per-season
  durations (default 7 days each; individually overridable in Advanced),
  and `seasonTransitionDays` (default 3, range 0–14): seasonal values
  (temperature offset, day fraction) **lerp across the transition window**
  centred on each season boundary instead of switching abruptly (0 =
  instant). Every other system (climate drift, glaciers, migration,
  hazards) keys its timing to this calendar, never to raw vanilla time.
- An absolute day counter (`absoluteDay`, in `SavedData`) increments whenever
  the clock wraps past midnight, and when players sleep through to morning.
  Season derives from `absoluteDay`, never from `dayTime` alone (which repeats
  daily).

## 2. Seasonal day length (the custom cycle)

A calendar day always maps onto the full vanilla `dayTime` range
(0–23999) at a rate set by `dayLengthTicks` (§1), but the **split between
day and night changes by season** — summer days are longer *and slower*,
winter days shorter *and quicker* (fractions below at reference latitudes;
regional daylight *feel* — polar day/night brightness, twilight length —
is expressed per location through biome environment attributes and the
temperature model, since the sun position itself is global per dimension
in Minecraft: a documented approximation of the 2D model):

| Season | Day portion (sunrise→sunset) | Night portion | Day-length multiplier (rate) |
|---|---|---|---|
| Spring | 0.46 | 0.54 | 1.00 |
| Summer | 0.58 | 0.42 | 1.20 |
| Autumn | 0.46 | 0.54 | 1.00 |
| Winter | 0.36 | 0.64 | 0.80 |

Implementation: piecewise rate. Fractional progress `p ∈ [0,1)` through the
day maps to vanilla `dayTime` by stretching the day segment and compressing
the night segment around the season's sunrise/sunset anchors. Sky, mob
spawning light checks and sleep windows (>12000 and dark) all see ordinary
vanilla times — just more/fewer of them. Multipliers and anchors are config
(see CONFIG_AND_PRESETS.md).

Edge cases handled explicitly:

- **Sleeping:** vanilla wakes players at morning. The wrap detector sees the
  backward jump in `dayTime`, increments `absoluteDay` exactly like a natural
  midnight wrap, and re-syncs the fractional clock from the new `dayTime`.
- **`/time set` by operators** larger than a threshold: detected as a jump,
  fractional clock re-synced, `absoluteDay` adjusted by whole days if the jump
  crosses a full cycle; a warning is logged (time travel desyncs seasons).
- **Weather:** vanilla weather duration is tick-based and doesn't care who
  advanced the clock; WildHeart only biases *which* precipitation falls
  (rain vs snow) via biome/season checks, it doesn't replace the weather
  engine in v1.

## 3. Seasons

- `seasonLengthDays` (default 7, range 3–30): a season lasts that many
  absolute days; a year is `4 × seasonLengthDays` absolute days.
- Season index = `floor(absoluteDay / seasonLengthDays) mod 4`
  (0 Spring, 1 Summer, 2 Autumn, 3 Winter), then **hemisphere flip**:
  players/target locations south of the equator line use `index + 2 mod 4`.
  The equator is the line `z = equatorOffset` (seed-derived, or 0); latitude
  model is in CLIMATE_MODEL.md. Season-of-location is evaluated per player /
  per chunk query, never globally, so crossing the equator really flips
  your season.
- Season state (`absoluteDay`, fractional clock) lives in `SavedData`,
  saved with the world. A synced snapshot is sent to clients on login and on
  change (for foliage colours, HUD, particles).

## 4. Seasonal effects (gameplay hooks)

| System | Spring | Summer | Autumn | Winter |
|---|---|---|---|---|
| Temperature offset | +1 °C | +4 °C | +1 °C | −5 °C (hemisphere-aware) |
| Precipitation | rain | rain (+heat storms) | rain | snow where temp ≤ 0 °C |
| Crops | normal | fast if watered | normal | paused outdoors ≤ 0 °C |
| Foliage (client) | fresh green | deep green | orange/red (per species) | bare/snowy tint (later) |
| Water | — | — | — | freezes at temp ≤ 0 °C (block-event, sampled) |
| Day length | base | long | base | short |

All rows are config-scaled, including "off" (mild preset = vanilla behaviour).

## 5. Performance notes

- One `SavedData` tick handler per server, integer ops only — negligible.
- `setDayTime` calls happen only when the rounded value changes (same
  frequency class as vanilla).
- Seasonal queries for players are computed inside the existing ≥100-tick
  sampling pass (GAMEPLAY_SYSTEMS.md); chunk-level effects (freezing, crop
  events) are event-driven, not scanned.
