# Design — Oceans & Marine Ecosystems

Status: design (confirmed requirement). Bathymetry/currents/fields are
precomputed with hydrology (stage 4/5); marine life placement is
generation-time; migration/population behaviour is gameplay-layer later,
sampled from the same fields. Oceans are environments, not water filler.

## 1. Physical ocean fields (precomputed)

| Field | Derived from | Drives |
|---|---|---|
| Bathymetry (seafloor topography) | plate type/age (young ridges shallow → old abyssal deep, trenches deepest), hotspots (seamounts/islands), sediment thickness near coasts/river mouths | depth zones, light, habitat |
| Temperature (surface + depth) | latitude, altitude—depth profile, currents (warm/cold), season | ecosystems, ice at poles/cold coasts, density |
| Salinity | evaporation − precipitation balance, river inflow (plume freshening at deltas), restricted-basin exchange | density, ecosystems |
| Density | temperature + salinity (abstract equation of state) | stratification, upwelling zones, deep circulation (simplified) |
| Currents | wind-driven gyres (CLIMATE §7) + density gradients | nutrient transport, larval dispersal, drift gameplay later |
| Tides | tidal range by basin resonance class (oceanic / shelf / enclosed), phase from the calendar clock | coastal water levels, tidal flats (materialised only in loaded coastal chunks, budgeted) |

## 2. Coastal processes

Wave-energy field (fetch × prevailing wind) drives coastal erosion vs
deposition: cliffs on high-energy rocky coasts, beaches/dunes/barriers
where sediment supply (HYDROLOGY) meets low energy, **deltas** at river
mouths, tidal flats and marshes in low-energy tidal basins. Coastline
geometry is precomputed geography; ongoing erosion/deposition is the
bounded local materialisation of WORLD_SIMULATION §3 (loaded chunks only).

## 3. Marine ecosystems & biodiversity

Habitat classification per ocean cell from depth/light, temperature,
salinity, nutrients (upwelling + river plumes), substrate (rock/sand/mud
from geology+sediment), current exposure:

- **Coral reefs** — warm (≥~20 °C), shallow sunlit, clear low-sediment
  water: reef structures (custom coral blocks later; vanilla corals
  retuned into this niche first).
- **Kelp forests** — cold nutrient-rich currents (eastern boundary/
  upwelling coasts), rocky substrate.
- **Seagrass beds / tidal marshes** — shallow sheltered, sediment flats.
- **Pelagic zones** — open-ocean surface/midwater habitats (plankton
  fields as the resource base; fish schools at fronts/confluences).
- **Deep sea** — aphotic depths: hydrothermal-vent communities at ridge/
  hotspot fields, cold seeps, abyssal plains fauna pools (later content).
- **Estuaries** — salinity gradients at river mouths: nursery habitat
  with freshening plumes.

Biodiversity follows habitat connectivity: currents disperse larvae
between suitable cells (precomputed connectivity), so isolated basins
evolve distinct assemblages — spawn tables sample habitat, not biome name.

## 4. Behaviour over time (gameplay layer, later)

- **Fish populations:** per-region stocks with reproduction (habitat ×
  season), harvesting pressure (fishing depletes locally), recovery —
  same renewable-resource model as land (ECOSYSTEMS §5).
- **Migration:** seasonal movements along currents/temperature gradients
  (e.g. to spawning estuaries, following cold nutrient water), elevational
  daily shifts in deep zones (abstracted).
- **Tides in gameplay:** water-level offset in loaded coastal chunks by
  tidal phase/height field; boats/buoyancy hooks later.

## 5. Performance

Fields are raster precompute; generation places habitat features by
sampling them. Populations/migration are interval-sampled counters per
region — no per-fish or per-block ocean simulation.
