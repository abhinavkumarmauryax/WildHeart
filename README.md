# WildHeart

![WildHeart logo](logo.png)

WildHeart is a finite-world Earth simulation for Minecraft custom tectonic plates, geology, climate, hydrology, ecosystems and seasons inside the default Overworld, fully customizable before you play.

A Minecraft **26.3** mod for [NeoForge](https://neoforged.net/), by **abhinavkumarmauryax**.

WildHeart simulates Earth's tectonic, geographic, atmospheric, volcanic, cave and
hydrological systems — plus seasons, wind, temperature and hunger — inside an
ordinary vanilla world: **no new world type, no new dimension**, just create a
default world and play. The world is **finite** (default 8000 blocks wide,
minimum 4000) with its plate layout and geography **calculated before
creation**, so realistic features are placed correctly from the first chunk.
It is extremely customizable (starting with a customization screen before
world creation), adds real-world materials missing from Minecraft
(limestone, marble, …), and is built performance-first. Current development
focus is terrain; gameplay systems (seasons, temperature, wind, hunger)
come later.

Design docs: [Vision](docs/VISION.md) · [Architecture](docs/ARCHITECTURE.md) · [Roadmap](docs/ROADMAP.md) · subsystem designs in [docs/design/](docs/design/)

Built on the official NeoForge MDK for 26.3 (ModDevGradle). The example block, item,
creative tab, and config from the template are kept as a starting point — replace or
delete them in `WildHeart.java` as the mod grows.

## Requirements

- Java **25** (JDK) — Minecraft 26.3 and NeoForge 26.3 require it
- IntelliJ IDEA (recommended) or Eclipse, with Gradle support

## Project info

| Property | Value |
| --- | --- |
| Mod ID | `wildheart` |
| Mod name | WildHeart |
| Author | abhinavkumarmauryax |
| Minecraft | 26.3 |
| NeoForge | 26.3.0.119 |
| Java | 25 |
| Base package | `io.github.abhinavkumarmauryax.wildheart` |
| Mod version | 1.0.0 (see `gradle.properties`) |

Most mod identity values live in `gradle.properties` (`mod_id`, `mod_name`,
`mod_version`, `mod_group_id`, `mod_license`) and are expanded into
`META-INF/neoforge.mods.toml` at build time — change them there, not in the
template under `src/main/templates/`. The `@Mod` constant in `WildHeart.java`
must match `mod_id`.

## Commands

```bash
./gradlew build        # build the mod jar into build/libs/
./gradlew runClient    # launch the Minecraft client with this mod
./gradlew runServer    # launch a dedicated server (--nogui)
./gradlew runData      # run data generation into src/generated/resources/
./gradlew runGameTestServer  # run registered game tests, then exit
```

On Windows use `gradlew.bat` instead of `./gradlew`.

The built jar is `build/libs/wildheart-1.0.0.jar`. Drop it into the `mods/`
folder of a NeoForge 26.3 installation to use it.

If dependencies fail to resolve in your IDE, run `./gradlew --refresh-dependencies`
once, then re-import the project. `./gradlew clean` resets build outputs
(it does not affect source code).

## Layout

```
src/main/java/io/github/abhinavkumarmauryax/wildheart/
├── WildHeart.java         # main mod class (@Mod, registries, setup)
├── WildHeartClient.java   # client-only setup (config screen)
└── Config.java            # example NeoForge config spec
src/main/resources/assets/wildheart/lang/en_us.json
src/main/templates/META-INF/neoforge.mods.toml
```

Generated data (from `runData`) goes to `src/generated/resources/` and is
included in the jar automatically.

## License

**All Rights Reserved** — Copyright (c) 2026 abhinavkumarmauryax. See
[LICENSE](LICENSE). Third-party libraries are used as external
dependencies only (never bundled into this mod) and remain under their
own licenses — see [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md).

## Resources

- NeoForged documentation: https://docs.neoforged.net/
- NeoForge downloads: https://neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/
