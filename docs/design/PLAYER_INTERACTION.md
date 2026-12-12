# Design — Individual Customization & Player Interaction

Status: design (confirmed requirements). Two sides of one principle:
**the simulation is inspectable/editable at object level, and player
actions are simulation inputs** — both through the same fields, so edits
and consequences stay consistent with the underlying models.

## 1. Individual-level customization

Beyond global/system settings, players can inspect and configure
individual generated objects through Advanced interfaces. Generated
objects are computed from the seed before creation (plates already are;
the same precompute exposes the rest), listed with summaries, and edited
per object:

| Object | Advanced-tab editor (pre-creation) | Editable properties (examples) |
|---|---|---|
| Tectonic plate | plate list (existing design, CONFIG §3.1) | crust fraction, thickness, density, age, composition, velocity, erosion resistance… |
| River / stream reach | river list (name/order/basin summaries) | flow multiplier, channel width/depth class, dam/barrier preset, name |
| Lake / wetland | lake list | level offset, area class, wetland↔open-water balance |
| Watershed / basin | basin list (outlet, area) | runoff coefficient, flood sensitivity |
| Climate region | region list (zone summaries) | temperature offset, precipitation multiplier (bounded, warned if unphysical) |
| Plant species | species pools per ecoregion | presence/density multiplier, growth-rate factor |
| Animal species | habitat list | population multiplier, migration on/off per species |
| Mineral deposit / ore body | deposit list from process fields (GEOLOGY §4) | richness/grade multiplier, depth bias, on/off per deposit type |

**In-game inspector (later phase):** a dedicated item/tool (and admin
command equivalents) targeting a feature — plate boundary, river basin,
deposit outcrop, volcano, species habitat — opens the same editor over
the synced registry summaries, for existing worlds. Survival players thus
inspect their actual geography, not only creation previews.

**Consistency rules (non-negotiable):**

- Edits are stored as an **override layer** (`SavedData` + baked into the
  generated datapack at creation): deltas on the simulation fields
  (basin flow ×1.5, region temperature −3 °C, deposit grade ×2), sampled
  by generation and runtime identically. Nothing edits blocks behind the
  simulation's back.
- For ungenerated chunks, overrides apply at generation. For generated
  terrain, overrides affect *dynamics* (water levels, spawns, growth,
  deposits discoverable from now on) — they do not retroactively rebuild
  carved terrain, and the UI says so.
- Validation preserves physical consistency: lake levels clamp inside
  their basin spill heights, crust ratios recompute globally (§3.1),
  species multipliers warn outside habitat suitability instead of
  silently thriving/failing. Every override is logged in the world's
  saved configuration (reproducibility, CONFIG §5).

## 2. Player actions as simulation inputs

Ordinary block interactions write into the same regional fields (sampled,
budgeted, deterministic — WORLD_SIMULATION §3 local tier). The world
responds scientifically instead of only changing blocks:

| Action | Simulation input | Consequence (bounded) |
|---|---|---|
| **Excavation** (digging) | Exposure of strata; slope/soil disturbance | Fresh faces weather into soil over time (loaded chunks); below-water-table digging in permeable rock seeps/floods progressively; spoil heaps alter local drainage |
| **Damming** (blocking a channel) | Flow blockage in basin graph (local cells) | Upstream level rises (lake forms, floodplain inundation within saved flood mask), downstream discharge falls; overtopping/breach floods downhill — recomputed on intervals for the affected reach only |
| **Deforestation** | Vegetation density ↓ in region | Erosion rate ↑, soil moisture/nutrient trajectories shift, habitat suitability falls, succession clock resets (ECOSYSTEMS) |
| **Mining** (support removal) | Underground span/stability sampling on break events | Rockfall/cave-in risk in undermined spans (event-sampled), groundwater paths rerouted through workings (flooding), exposed veins become prospectable |
| **Construction** | Impervious area, drainage redirection, loading | Runoff coefficient ↑ on built surfaces (local flood contribution), soil compaction under structures, drainage diverted around foundations — fields updated per chunk on place events |
| **Planting/harvesting/tilling** | Vegetation/soil field deltas | Agriculture model (AGRICULTURE §3–4): nutrients, rotation history, pasture pressure |
| **Fire setting / clearing burns** | Disturbance event | Succession reset, ash nutrient pulse, erosion window until regrowth |

All deltas are **regional field updates** (chunk/region counters), not
per-block physics: effects materialise in loaded chunks inside tick
budgets, and unloaded regions accumulate the same deltas until load
(WORLD_SIMULATION §3). In multiplayer the server applies them authoritatively;
other clients see the resulting blocks/events through normal sync.
