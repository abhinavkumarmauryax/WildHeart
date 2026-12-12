# Design — Agriculture & Domestication

Status: design (confirmed requirement; gameplay layer after terrain/
ecosystems). Vanilla crop farming is replaced by requirements-driven
farming: soil, season, water and nutrients decide what grows where —
the same fields that drive wild ecosystems (ECOSYSTEMS_AND_SOILS).

## 1. Crop suitability (per crop, per field)

Each crop has requirement profiles over the soil/climate fields:
temperature window, moisture window, fertility minimum, drainage class,
salinity tolerance, and season windows (sow/grow/harvest). Growth events
(NeoForge crop-grow hooks — verify 26.3 names at implementation) sample
the cached field values at the crop's position: outside the window growth
pauses; prolonged stress (frost/drought/waterlogged) kills or stunts.
Crops keep vanilla identities where they fit (wheat/temperate grains,
rice-like wetland crops later, desert crops in arid profiles…); custom
crops only where a real staple has no vanilla equivalent.

## 2. Water management

- **Rainfall** (climate fields + weather) is the default supply; soil
  moisture field integrates rain, drainage and evaporation per chunk
  (sampled updates, not per-block ticks).
- **Irrigation:** water adjacency (vanilla farmland hydration generalised
  by moisture field), later irrigation channels/drip blocks; **drainage**
  required for waterlogged-sensitive crops (raised beds/ditches in wet
  climates & floodplains).
- Floodplain recession farming (planting on falling flood levels) emerges
  from the seasonal flood masks (HYDROLOGY).

## 3. Nutrients, rotation & degradation

- **Fertility/nitrogen field** per farmland area: crops consume nutrients
  by type; legume rotation/fallow restores them (rotation bonus tracked
  per-field history in chunk-attached data, sampled — not per plant).
- **Fertilizers:** manure/compost (custom items later), ash (post-eruption
  soils are naturally fertile), bone meal kept as the fast option.
- **Degradation:** continuous cropping without rotation/input depletes
  fertility and risks erosion on slopes; recovery via fallow, legumes,
  fertilization, flood renewal — the depletion/recovery model of
  ECOSYSTEMS §5 applied to fields.

## 4. Domestication & selective breeding

- **Animals:** wild populations (ECOSYSTEMS §3) can be tamed/domesticated
  into husbandry stock; traits (growth rate, yield, temperament, climate
  tolerance) are abstract heritable values stored in entity NBT, selected
  by breeding/feeding choices — no per-tick genetics.
- **Crops:** seed selection — harvesting from high-yield plants biases
  next planting's vigour within the suitability model (bounded, stored as
  item-component data later).
- **Livestock & pasture:** grazing pressure improves pasture grasses at
  light stocking, degrades/compact soils at overstocking; feed crops and
  seasonal pasture movement (with wildlife migration fields) close the loop.

## 5. Performance

Suitability is field sampling on vanilla's existing random-tick growth
events; fertility histories are chunk-level counters updated on harvest/
plant events. No per-plant simulation, no global agriculture tick.
