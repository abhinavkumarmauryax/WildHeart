# WildHeart — a living Earth in a finite Minecraft world

**WildHeart rebuilds the default Overworld as a simulated planet.** Create a vanilla world — but before generation begins, WildHeart has calculated its geological history. Continents, oceans, ranges, volcanoes, rivers, caves and climates are the *result* of simulated tectonics, erosion and hydrology over up to ten billion years. No new world type or dimension.

## A finite, precomputed planet

Every world is finite and square — 8,000 × 8,000 blocks by default (minimum 4,000), by world border. The world seed generates its plates reproducibly (domain-warped layout: minimum 13 plates at 4k, ~52 at default size). Each plate has realistic crust type, thickness, density, age, composition and Earth-like velocity. Over your chosen span (default one billion years) plates drift, collide and subduct — ranges, trenches, rifts, arcs and hotspot chains emerge. Then plates freeze forever — your geography is finished history, saved with the world.

## Geology you can read

Rock follows history, not random painting. Basins accumulate limestone, sandstone and shale; granite forms continental roots; basalt floors the oceans; boundary heat turns limestone to marble. WildHeart adds missing earth materials (limestone and marble first) — and will place ores where geology puts them: coal in swamps, copper at arc intrusions, gold along faults, diamonds in ancient cores.

## Climate, water and life — derived

Temperature falls with latitude and altitude. Prevailing winds carry moisture inland, raining on slopes and leaving rain shadows; ocean gyres warm some coasts, chill others. Climate drives drainage, soils and ecosystems in turn. Later: seasons, survival, farming, eruptions, earthquakes and hazards.

## Customizable, reproducible, yours

A **Customize** button sits beside the world-type button on the Create World screen: nine categories (Basic, Geology, Geography, Climate, Ecology, Physics, Gameplay, Simulation, Advanced), presets from Earth-like to Performance, and per-object editing of plates, rivers, regions, species and deposits. World size, height bounds and geological years are yours to set; crust defaults to 35% continental. Every world saves its seed and exact settings with itself — share seed + profile and anyone can rebuild the planet.

## Performance & multiplayer

Systems are modular and independently disableable, degrading gracefully. Simulation is deterministic, pauses on unload, and runs in tiers (detailed near players, simplified far away). Servers are authoritative with throttled sync — one consistent planet for everyone.

## Requirements & status

Minecraft **26.3** · NeoForge **26.3.0.119+** · Java **25** · external libraries: **Lithostitched**, **TerraBlender**, **YACL**. In active development, terrain-first: finite worlds, materials, latitude climate and customization are playable right now; plates, DEM terrain and drainage are next. Builds: https://github.com/abhinavkumarmauryax/WildHeart
