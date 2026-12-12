# WildHeart — Vision

WildHeart is a Minecraft **26.3 / NeoForge** mod that simulates Earth's natural
systems inside an ordinary vanilla Minecraft world — realistic in spirit, but
not a literal replica of Earth.

You create a normal world, on the default Overworld, exactly as you would in
vanilla. WildHeart silently replaces how that world is generated and played:

- **Tectonics & geography** — continents, mountain ranges, plate-boundary-like
  ridges, erosion, plains, deserts, tundra, and other landforms shaped by
  layered noise fields (plate, continental, erosion, ridge, temperature,
  humidity, weirdness) instead of vanilla's terrain alone.
- **Atmosphere & climate** — temperature, humidity, wind, weather, altitude
  and latitude-like effects that vary by place and by season.
- **Volcanoes** — volcanic landforms and, later, eruption events (ash, lava
  flows, particle columns) at geologically plausible locations.
- **Caves** — cave systems shaped by rock type and hydrology, not just
  vanilla cheese/spaghetti noise.
- **Hydrology** — oceans, rivers, lakes, aquifers, beaches and riverbeds
  driven by sea level, erosion and rainfall/climate fields.
- **Earth materials** — real-world substances missing from Minecraft
  (e.g. **limestone**, **marble**, and the other fundamental rocks, soils and
  minerals that make up Earth's crust), generated where geology puts them and
  usable in building, crafting and progression.
- **Biomes & vegetation** — overhauled vanilla biomes (not new dimensions):
  climate-driven biome placement, suitable trees/plants per climate, seasonal
  foliage, crop behaviour tied to temperature and season.
- **Seasons** — a full seasonal cycle with real gameplay effects: temperature
  shifts, snowfall/rain patterns, foliage colour, crop growth, water
  freezing, and a **custom day–night cycle whose length varies by season**.
- **Survival gameplay** — wind, temperature (hypothermia/heat), hunger (and
  related survival pressures) that respond to season, biome, altitude,
  weather, activity and equipment.
- **New progression** — early-game progression reworked around materials and
  environment: what you can make and where you can live depends on local
  geology and climate.
- **Extreme customizability** — every system above is tunable. The main entry
  point is a **customization screen shown before world creation**, containing
  all world-generation and gameplay settings, so a player sets up their world
  exactly how they like it and then just plays. Settings also remain editable
  later (in-game config) where they don't affect already-generated terrain.
- **Performance first** — none of the above may compromise performance.
  World generation stays data-driven (density functions), gameplay systems
  run on slow sampling intervals with caching, and Java mixins are avoided
  in hot paths wherever possible.

## Established requirements (binding)

1. **Earth simulation** — oceans, continents, tectonics, geography, atmosphere,
   volcanism, caves, hydrology, and other natural systems. Tectonics are
   simulated over a configurable span of geological time (`geologicalYears`,
   a numeric input in **actual years** — millions/billions supported,
   slider 0–10 billion, **default 1 billion years** — in the customization
   menu; initial plate arrangement defaults to **Domain-Warped Fractal
   Noise** (flood-fill, perturbed-Voronoi and particle-convection methods
   follow later), and **every value derives reproducibly from the world
   seed**)
   **before world creation**; plate movement then **stops permanently** —
   geography is fixed history once the world exists, never changing during
   gameplay. (Volcanic eruptions and earthquakes are the exception that
   proves the rule: plates stay stationary, but magma systems and fault
   stress keep operating during gameplay from the saved geological
   configuration, including secondary hazards — tsunamis, landslides,
   avalanches, liquefaction, ashfall, lahars.) **All other Earth systems keep
   evolving after creation** — river erosion/sedimentation, lake and
   groundwater levels, vegetation and ecological succession, soil
   development, glacier movement and snow, seasonal and long-term climate
   variation, wildlife populations and migration — and **player actions
   feed directly into that simulation** (excavation exposes strata and
   groundwater, dams reroute rivers, deforestation drives erosion and
   habitat loss, mining undermines stability, construction alters
   drainage), while individual generated objects (plates, rivers/basins,
   climate regions, species, deposits) remain inspectable and editable
   through Advanced interfaces with edits kept consistent with the
   underlying simulation — through a multi-scale
   simulation (local detailed / regional simplified / global lightweight /
   inactive time-accumulated catch-up) implemented over hierarchical 2D
   grids and a staged, dependency-driven generation pipeline
   ([WORLD_SIMULATION.md](design/WORLD_SIMULATION.md)). **Multiplayer and
   dedicated servers are fully supported, server-authoritatively:**
   weather, seasons, time and all environmental simulation run only on the
   server from the shared saved state; clients receive throttled snapshots
   and deltas and never calculate conflicting world states. Plates carry realistic geological properties (continental/
   oceanic crust, thickness and density, age, composition, elevation,
   movement direction/velocity) plus Minecraft-simulation traits, and those
   properties determine interactions and landforms. The resulting geological
   configuration is **saved with the world**. Players control tectonics at
   high level on the main customization screen (continental:oceanic ratio —
   default **35:65** — distribution, activity, years passed) while WildHeart
   calculates per-plate properties automatically; individual plates are
   editable only under an **Advanced tab**, never on the main screen.
2. **Independent world generation** — custom terrain, biomes, trees,
   geological composition, and world-generation rules (WildHeart's own rules,
   generated inside the default world — see constraint 1 below).
3. **Custom content** — blocks, items, and materials representing real-world
   substances missing from Minecraft (limestone, marble, …).
4. **Gameplay simulation — later.** Wind, hunger, temperature, seasons and
   seasonal effects are designed (see `docs/design/`) but **deferred**:
   current development focus is **terrain only**.
5. **Customization** — extensive pre-world-creation configuration through a
   customization button placed **next to the world-type button** on the
   Create World screen.
6. **Finite world, calculated up front.** The world is finite (its size is the
   world border). Because WildHeart simulates real-world features, everything
   — plate layout, continents, climate fields, volcano positions — is
   **calculated before the world is created** and baked into that world's
   generated datapack, rather than improvised chunk-by-chunk from noise
   alone. The customization screen has a **text input for world size**:
   default **8000**, minimum **4000**. The size is the **full side length of
   a square world on both axes** — the vanilla world border's X and Z extent
   (1:1): an 8000 world has an **8000 × 8000** boundary
   (x ∈ [−4000, 4000], z ∈ [−4000, 4000]). Plate count scales with
   world area from a minimum of **13 plates at 4000** wide (see
   [GEOLOGY_AND_MATERIALS.md](design/GEOLOGY_AND_MATERIALS.md)).
7. **Adjustable vertical dimension.** The world's height is configurable in
   the customization menu, with the **upper and lower Y boundaries set
   independently**: permitted input range −2000 (lowest) to +2000 (highest),
   maximum total span 4000 blocks (Minecraft's own hard limits, verified in
   26.3 sources, are −2032…+2032 with 16-block multiples). Defaults: highest
   Y **1500**, lowest Y **−750**, automatically **rounded to the nearest
   16-block-aligned boundaries** the engine requires — **+1504 / −752**
   effective (span 2256; upper boundary exclusive, so the highest usable
   block is Y=1503).
8. **Modular, deterministic, pausable.** WildHeart is a collection of
   independent modules with defined interfaces (core engine, geology/
   tectonics, terrain/hydrology, climate/atmosphere, ecosystems, survival/
   gameplay, civilization/NPCs, materials/progression, rendering/UI/config);
   **every major system is independently configurable and disableable**
   wherever technically possible, with dependencies handled safely so
   disabling one system degrades gracefully instead of breaking others.
   Simulation is **deterministic wherever practical** (same seed + saved
   state + configuration + inputs ⇒ same results — reproducibility, debug,
   save recovery). **All simulation pauses when the world is unloaded** —
   seasons, weather, ecosystems and every other system advance only while
   the world is loaded, with no wall-clock catch-up. The sky is a physically
   informed environmental system (scattering colours, typed moving clouds,
   star visibility by atmosphere/light pollution, haze/fog, changing
   illumination, weather-dependent appearance) within the 2D model — no 3D
   planetary simulation.

## Hard constraints

1. **No new world type and no new dimension.** The player creates a default
   vanilla Overworld. WildHeart modifies the existing default world preset /
   Overworld generation, keeping vanilla structures, biomes IDs and datapack
   compatibility working wherever possible.
2. **Performance is a feature.** Every system must justify its tick/worldgen
   cost. Budgets and rules are defined in [ARCHITECTURE.md](ARCHITECTURE.md).
3. **Customizable before creation.** The pre-creation customization screen is
   the primary configuration surface — not buried config files. Its button
   sits **next to the world-type button** on the Create World screen,
   organised into nine categories — Basic, Geology, Geography, Climate,
   Ecology, Physics, Gameplay, Simulation, Advanced — with detailed
   subcategories and per-object controls wherever needed
   (CONFIG_AND_PRESETS §2.1). Other mods extend WildHeart through an
   official **Addon API** (custom materials, species/ecosystems, physics
   and world-generation contributions, machines/progression hooks,
   alternative algorithms) under documented stability/versioning rules,
   keeping the core independent (ADDON_API.md).
4. **Terrain first.** Gameplay simulation (wind, hunger, temperature, seasons)
   is deferred until terrain/worldgen is in place; designing it now, building
   it later.
5. **Scientific plausibility first.** WildHeart uses physically grounded
   geological models and documented approximations (seafloor depth–age
   relations, isostatic elevation from crust thickness/density, slab-pull
   scaling, erosional equilibrium, realistic boundary/fault mechanics).
   Performance optimisations must preserve geological consistency: terrain,
   rocks, caves and ores all sample the *same* simulated fields — no
   disconnected per-chunk fakery where it would contradict the geology.
6. **Finite & precomputed.** A WildHeart world has a fixed size (world border,
   default 8000, min 4000). Its plate layout and derived fields are fully
   calculated at creation time from the seed + settings and stored in that
   world's generated datapack; generation then samples precomputed fields
   instead of inventing geography on the fly.
7. **Realistic, not Earth.** Systems are Earth-*like* (physics/geology/climate
   inspired), tuned for Minecraft scale and fun, never a 1:1 Earth map.

## Non-goals (for now)

- No Nether/End overhaul (ragged later, if ever — the Overworld is the focus).
- No literal Earth continent shapes.
- No dependence on unstable libraries (see dependency policy in
  [ARCHITECTURE.md](ARCHITECTURE.md)).
