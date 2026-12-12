# Design — Volcanoes, Earthquakes & Secondary Hazards

Status: design (confirmed requirements). Volcanic *landforms and deposits*
are part of the terrain phases; eruptions, earthquakes and secondary
hazards are gameplay systems built after terrain (plates themselves never
move after creation — these systems run on the saved geological
configuration: volcano registry + fault/stress model in `SavedData`).

Scientific plausibility is the priority: models are physically grounded
approximations (magma viscosity by composition, eruption style by
volatility/viscosity, moment magnitude from rupture length, Omori-law
aftershock decay, depth–age seafloor relations), with performance caps
that preserve the causal chain (event → propagation → deposits) rather
than faking disconnected effects.

## 1. Volcanism during geological evolution (pre-creation)

All major types are simulated during the `geologicalYears` integration and
their locations, formations and deposits become part of the generated
world:

| Type | Setting | Landform & deposits in world |
|---|---|---|
| Subduction-zone arc (continental) | Overriding continental plate, arc line parallel to trench at melt-depth offset | Chain of steep stratovolcano cones; andesite/dacite lava flows (short, thick), ash layers, crater lakes in dormant cones |
| Island arc (oceanic–oceanic) | Overriding oceanic plate | Chain of volcanic islands/cones emerging from sea, basalt–andesite |
| Hotspot / mantle plume | Stationary plume point; plate drifts over it during the simulation | **Age-progressive chain** (Hawaiian-style): young active shield volcano at the plume, older eroded cones/islands down-track; low-viscosity basalt flows, calderas on the largest |
| Mantle-plume flood basalts (rare) | Plume head at continental interior | Extensive stacked basalt flow plateaus (traps) — rare, at most one province per world |
| Rift-related | Divergent boundaries & rift faults | Fissure vents, rows of small scoria/shield cones along faults, fluid basalt flows filling rift floor |
| Caldera systems (rare) | Mature arc/hotspot chambers | Large summit caldera depressions (collapsed cones), silicic deposits; crater lakes |

Magma composition follows setting (basaltic at hotspots/rifts/ocean arcs →
effusive shields and long flows; andesitic–silicic at continental arcs →
steep cones, explosive potential). Radial dike swarms (GEOLOGY §1.2.2)
feed from the same chambers. Volcano registry entries (location, type,
composition/viscosity, chamber size, dormancy class) are saved with the
world for §2.

## 2. Eruptions during gameplay (independent of plate motion)

Plates are frozen, but magma systems keep working from the saved registry:

- **Magma chamber model (per volcano):** chamber volume + pressure.
  Pressure accumulates at a supply rate by type/setting (sampled on a slow
  interval, stored in `SavedData`); eruptions trigger when pressure exceeds
  the volcano's strength threshold (or probabilistically, scaled by
  pressure). Dormancy is a state, not an on/off: *active* (frequent small
  eruptions), *dormant* (long recharge, rarer/larger), *extinct* (never —
  fully eroded old cones from the hotspot track).
- **Effusive eruptions** (low-viscosity): lava flow front propagation —
  budgeted block placement per tick within a radius cap, cooling to
  basalt (or obsidian on water contact), igniting terrain, damming
  valleys/lakes. Flow follows the saved terrain slope fields.
- **Explosive eruptions** (silicic): ash column (client particles),
  pyroclastic density current approximated as a capped expanding surge
  ring (deposit + ignition/scorch), caldera collapse for the largest
  events, ashfall (§4).
- **Aftermath:** new deposits persist (flows, ash layers), volcano height/
  crater may change, pressure resets partially (style-dependent), hazard
  registry updated. All event effects are radius- and tick-budget-capped;
  nothing scans the world per tick.

## 3. Earthquakes during gameplay

Driven by the generated fault systems (§GEOLOGY 1.2.2) and a stress model:

- **Stress accumulation:** each saved fault segment carries a loading rate
  (from its pre-creation convergence/extension rate) and a stress
  accumulator in `SavedData`. Stress recharges continuously (abstracted
  geological clock: gameplay time is scaled so seismic cycles complete in
  player-relevant time — a documented approximation, config-scaled).
  Plates do not move geographically; only the stress budget evolves.
- **Events:** rupture when a segment's stress exceeds its strength
  (probabilistic sampling per region on intervals, never per-tick scans).
  Magnitude from rupture length via empirical moment-magnitude relations
  (approximate Mw from segment length, capped per fault type: megathrusts
  largest, transforms moderate/frequent, rift normal faults smaller,
  intraplate rare/low). Depth from fault type (megathrust shallow —
  most hazardous).
- **Aftershocks:** Omori-law decay (`n(t) = K/(c+t)^p`) — sequences of
  smaller events along the ruptured segment, decaying over game-days.
- **Consequences by magnitude/distance** (simplified attenuation):
  client screen shake + sound by proximity; surface cracking and column
  collapses, structure damage; underground rockfalls, stalactite drops,
  cave-ins in mined areas; ground failure where §4 conditions exist.
- **Region-dependent behaviour:** rates and magnitudes come from the saved
  fault map — subduction zones most seismic/hazardous, transforms steady,
  rifts moderate, stable interiors rare and small.

## 4. Secondary hazards (connected systems)

Events propagate through the other simulation systems rather than firing
standalone effects:

| Hazard | Trigger | Path | Consequence (capped) |
|---|---|---|---|
| **Tsunami** | Offshore shallow earthquake Mw≥~7 on thrust/normal faults, or caldera collapse | Wave ring expands across ocean surface; inundates low coastal terrain | Coastal flooding blocks, erosion/damage pass, retreat; radius/speed scaled by magnitude & bathymetry fields |
| **Landslide** | Earthquake shaking, eruption flank collapse, heavy rain on ash slopes | Steep-slope cells near epicentre/flank (slope from height fields) | Mass movement: blocks slide downhill, deposit talus, bury terrain |
| **Avalanche** | Earthquake or eruption shock on snow-loaded steep slopes (season/climate fields) | Snowpack cells on steep high terrain | Snow mass slides downslope, burial/flow damage |
| **Soil liquefaction** | Shaking in saturated sedimentary basins, river deltas, coastlines | Sediment/water-saturated cells within shaking radius | Temporary quick-mud ground behaviour, settlement/cracking, drains as shaking stops |
| **Ashfall** | Explosive eruption, transported by the wind system | Downwind plume deposition (wind vector; placeholder calm until the wind system ships) | Ash layer deposits fading with distance, visibility/contact effects, soil enrichment later |
| **Lahar** | Rain (weather system) on fresh ash slopes, crater-lake breach (eruption/earthquake) | Flow follows valley drainage from the volcano | Mudflow deposits down valleys, burial, damming |

Cross-links are hooks, not instant features: ashfall needs wind, lahars
need rain intensity, avalanches need snow/season fields — each hazard
ships gated on the systems it reads (terrain → climate/seasons/wind order
in the roadmap), and degrades gracefully (e.g. jitter-only ash column)
until then.

## 5. Configuration (per-world gameplay, later phases)

Master toggles + rates, all defaulting on at Realistic and off at
Vanilla-like: `volcanicActivity` (×0–2 eruption supply), `seismicActivity`
(×0–2 stress recharge/event rate), per-hazard toggles (tsunami, landslide,
avalanche, liquefaction, ashfall, lahar), `hazardRadiusScale` and
`maxConcurrentEvents` performance caps. Individual volcano/fault
parameters live in the Advanced tab (pre-creation) for the initial
configuration; runtime state (pressure/stress) is `SavedData`, not config.

## 6. Performance accounting

| System | Cost model |
|---|---|
| Chamber pressure / fault stress | floats updated on slow intervals per registry entry (hundreds max) |
| Eruption flows/surges | hard per-tick block budget, radius caps, flow stops at budget |
| Earthquake consequences | event-centred radius scaled by magnitude; slope/saturation lookups are local cells, sampled once per event |
| Tsunami | surface ring cells only, capped distance, despawns at land |
| Aftershocks/lahars/ash | scheduled event queues, not tick scans |
| Client effects | particles/shake capped, cosmetic only |

## 7. Phase placement

- **Terrain phases:** volcano landforms, deposits, calderas, fault traces,
  registries saved with the world.
- **Gameplay hazard phase (after terrain + basic climate):** chamber/
  stress models, eruptions, earthquakes, then secondary hazards in the
  trigger order above, each gated on its input systems.
