# Design — Shared Environmental Physics Framework

Status: design (confirmed requirement). One framework in the Core module
provides the physical quantities every other module consumes, so all
systems agree on the same wind velocity, temperature, moisture, water
pressure/depth, material density and solar irradiance at a given place
and time — instead of each module inventing incompatible physics.

## 1. Shared environment queries (common interfaces)

Modules never compute physics privately; they query the framework
(server-side, cached per region/player sample — the same ≥100-tick
sampling class as everything else):

| Query | Returns (units) | Used by |
|---|---|---|
| `windVelocity(pos)` | vector, m/s (global field × altitude/exposure, GAMEPLAY §2) | movement, projectiles, fire/smoke, sailing, erosion, structures |
| `airTemperature(pos)` / `feelsLike(entity)` | °C | survival, growth, hazards |
| `solarIrradiance(pos, time)` | W/m² at surface (sun elevation × atmospheric transmissivity, §CLIMATE 9) | surface temperature, photosynthesis/growth, visibility, body heating |
| `moisture(pos)` / soil water content | 0–1 | crops, soil, erosion, fire fuel |
| `waterDepth(pos)` / `waterPressure(pos)` | blocks / kPa (depth × density) | swimming/buoyancy hooks, hydrology materialisation, drowning pressure later |
| `materialProperties(block)` | density (kg/m³), strength, permeability, flammability… (material registry) | structures/wind loading, erosion, caves, heat conduction |
| `humidity(pos)`, `aerosolLoad(pos)` | 0–1 / 0–1 | sky/fog, evaporation, fire |

Values are sampled/cached with validity windows (position cell × time
bucket); repeated queries in the same sample are free. Multiplayer:
framework state is server-side; clients receive results (sky, HUD,
projectile drift is server-simulated), never recompute physics.

## 2. Configurability (global design requirement)

The framework itself is configurable in the customization menu (main
screen essentials + Advanced parameters), like every other system:

- **Active subsystems:** toggles per physics domain (wind effects,
  solar/thermal, hydrology pressure/flow, material/structural, erosion/
  transport…) — disabling one removes its effects while queries return
  neutral defaults to dependents (safe-disable rule, ARCHITECTURE §8).
- **Parameters & coefficients:** each subsystem exposes its physical
  constants with units + ranges (drag coefficients, erosion rates,
  attenuation, albedo tables, density values…) — listed in the config
  schema; defaults are the physically grounded values from the subsystem
  docs.
- **Accuracy & resolution:** spatial cell size and update interval per
  subsystem (the hierarchical grids of WORLD_SIMULATION §2 applied to
  physics queries); coarser = cheaper + smoother, finer = sharper.
- **Modes:** *Simplified* (fewer couplings, larger intervals, analytic
  approximations), *Standard* (default), *Realistic* (tighter coupling,
  finer sampling) — a global mode that scales intervals/resolutions,
  still bounded by the Performance preset caps.
- **Interactions:** an interaction matrix toggles cross-system couplings
  (wind→fire spread, wind→erosion, solar→surface temperature,
  water→erosion, temperature→air density→wind…) so players can cut
  coupling chains for performance or preference without breaking the
  individual systems.

## 3. Wind physics effects (consumer of the framework)

Wind velocity (GAMEPLAY §2 field) physically affects, each toggleable and
coefficient-tunable in §2:

- **Movement:** horizontal drag/assist on players and mobs in the open
  (altitude/exposure-scaled; off indoors/underground).
- **Falling objects & particles:** projectiles (arrows etc.), falling
  blocks, smoke/ash/leaf/snow particles drift with the vector.
- **Fire & smoke:** flame spread direction/rate biased downwind; smoke
  plume bent downwind (client particles from server state).
- **Vegetation:** sway (client cosmetic), windthrow damage to trees in
  extreme storms (event-sampled), pollination/seed dispersal rates.
- **Erosion & sand movement:** aeolian transport in arid exposed cells —
  local materialised sand drift in loaded chunks under tick budgets
  (dunes migrate at glacial pace, not per-tick chaos).
- **Sailing/transport:** boats gain/lose velocity by wind component along
  heading (sail-less hulls get a small factor; coefficient configurable).
- **Structural wind loading:** tall/exposed structures sample storm peaks;
  load = ½ρv² × exposed area (abstracted per-structure counters) vs
  material strength — damage/collapse only in extreme events, capped and
  event-driven, never per-tick structural scans.

## 4. Performance rules (framework-specific)

Query caching is the optimisation: one sampled value serves every
consumer in its validity window. Accuracy modes and resolutions are the
honest dials — the framework never silently degrades the *consistency*
(§1) to save time; it degrades resolution/intervals, which all consumers
share identically.
