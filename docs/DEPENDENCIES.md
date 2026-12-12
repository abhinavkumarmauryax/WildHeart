# WildHeart — Third-Party Dependencies: Requirements & Policy

Status: planning (checked against the actual 26.3 NeoForge jars, Dec 2026).
**No library is integrated into WildHeart's code or jar.** Libraries are
declared external dependencies: anyone downloading WildHeart also downloads
them separately from their authors. This is deliberate — it avoids bundling
other authors' code into an All Rights Reserved mod (which would drag their
licences, redistribution rules and update cycles into ours), and it keeps
every library independently updatable by the user.

How they will be wired when implementation resumes:

- `build.gradle`: `compileOnly` + `localRuntime` (ModDevGradle's dev-runtime
  configuration) via Modrinth Maven (`https://api.modrinth.com/maven`).
  **Never** `jarJar`, implementation-shading, or copying jars into `libs/`.
- `neoforge.mods.toml` (template): one `[[dependencies.wildheart]]` entry per
  library with the version ranges below, so the game refuses to load with a
  clear "missing mod" message instead of crashing mysteriously.

## Verified requirements (from each jar's own `neoforge.mods.toml`)

| Library | Mod ID | Version (NeoForge 26.3 build) | Licence (declared in jar) | Its own requirements |
|---|---|---|---|---|
| Lithostitched | `lithostitched` | 2.0.8 | MIT | NeoForge `[26.3.0.20,)` BOTH; Minecraft `[26.3, 26.4)` BOTH |
| TerraBlender | `terrablender` | 26.3.0.0.9 | LGPLv3 | NeoForge `[26.3,)` BOTH |
| YetAnotherConfigLib (YACL) | `yet_another_config_lib_v3` | 3.9.7+26.3-neoforge | LGPL-3.0-or-later | none declared |

Notes from verification:

- **Our NeoForge pin (26.3.0.119) satisfies all of the above.**
- YACL's later "3.9.12 for 26.3" file is actually built for 26.4 — **3.9.7 is
  the correct 26.3 build to pin** (minimum version `[3.9.7,)`).
- YACL's mod ID is `yet_another_config_lib_v3` (not `yet_another_config_lib`).

## How WildHeart will declare them (side matters)

| Library | WildHeart declaration | Why |
|---|---|---|
| Lithostitched | required, `side=BOTH`, `[2.0.8,)` | Worldgen modifiers/density types affect world generation — client and server worlds must agree exactly, or generated terrain differs between them |
| TerraBlender | required, `side=BOTH`, `[26.3.0.0,)` | Same reason: biome placement is part of worldgen; a missing copy on either side = different/missing biomes, broken saves |
| YACL | required, `side=CLIENT`, `[3.9.7,)` | Screens are client-only. Dedicated servers/joiners without the config UI still run the world. Corollary: YACL classes must only be referenced from client-side code, guarded so a server without YACL never classes-loads them |

## Licence consequences of "external dependency" (the point of the policy)

- **WildHeart stays cleanly All Rights Reserved** (`mod_license` in
  `gradle.properties` + `LICENSE`): nobody needs our licence terms to use
  Lithostitched/TerraBlender/YACL — they get those jars from their authors
  under MIT / LGPLv3 / LGPL-3.0-or-later respectively.
- If we *bundled* (jar-in-jar/shaded) an LGPL library, we'd inherit
  obligations to offer its corresponding source and allow replacement —
  precisely the later-stage friction this policy avoids. External,
  unmodified jars linked as normal mods don't create that.
- MIT (Lithostitched) would permit bundling with attribution, but we still
  won't: one uniform rule ("nothing embedded") is easier to police than
  per-library exceptions.
- We will keep a short credits/notices list (this file) naming each library,
  its author/source and licence — good practice regardless.

## Later-issue risks to plan around (not showstoppers)

1. **Version lockstep.** Each library ships per-Minecraft-version builds.
   When Minecraft moves (26.4+) or NeoForge updates, WildHeart can only move
   when its libraries do. Mitigation: our code touches libraries as little
   as possible — Lithostitched via **JSON data only** (no Java API), YACL
   only in screen builders, TerraBlender API only if biome placement needs
   it. Data-only usage survives most library updates untouched.
2. **API churn.** TerraBlender is in `26.3.0.0.x` builds (pre-1.0-style
   numbering); its Java API may shift between builds. YACL 3.x builder API
   is comparatively stable but screen code should stay isolated in
   `client/screen/`. Pin minimum versions, and bump deliberately with tests.
3. **World-consistency.** Because Lithostitched/TerraBlender shape worldgen,
   a world created with them must be rejoined with the same versions
   (the `[min,)` ranges let users update freely; major library changes are
   the user's/datapack's responsibility, same as any datapack).
4. **User friction.** Three extra downloads is a real cost. Mitigations:
   exact versions + links on the download page/README, required-dependency
   errors from NeoForge naming the missing mod, and keeping the list to
   these three. (Fabric API is *not* involved — these are NeoForge builds.)
5. **Deferred libraries.** WorldWeaver/BCLib remain excluded for now
   (unstable/unofficial NeoForge builds; see ARCHITECTURE §5). If ever
   adopted, they go through this same checklist first.

## Deferred / excluded

WorldWeaver and BCLib: not dependencies. Revisit only with an official,
stable NeoForge 26.3+ build and a completed copy of this checklist.
