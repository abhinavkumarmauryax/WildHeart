#!/usr/bin/env python3
"""Generate WildHeart limestone/marble textures + data/asset JSON (26.3 formats,
derived from templates inside the vanilla 26.3 client jar)."""
import json, math, random, struct, zipfile, zlib, pathlib

ROOT = pathlib.Path('/mnt/Data/WildHeart')
RES = ROOT / 'src/main/resources'
import glob as _glob
_jars = _glob.glob(str(pathlib.Path.home() / '.gradle/caches/neoformruntime/artifacts/minecraft_26.3_client.jar'))
JAR = pathlib.Path(_jars[0])
z = zipfile.ZipFile(JAR)

def write_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n')

def load_jar_json(name):
    return json.loads(z.read(name))

# ---------- PNG writer ----------
def write_png(path, pixels):  # pixels[y][x] = (r,g,b)
    h = len(pixels); w = len(pixels[0])
    raw = b''.join(b'\x00' + b''.join(bytes(p) for p in row) for row in pixels)
    def chunk(tag, data):
        c = struct.pack('>I', len(data)) + tag + data
        return c + struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff)
    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(raw, 9))
    png += chunk(b'IEND', b'')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)

def shade(base, amt):
    return tuple(max(0, min(255, c + amt)) for c in base)

def noise_tex(base, amp, seed):
    rng = random.Random(seed)
    return [[shade(base, rng.randint(-amp, amp)) for _ in range(16)] for _ in range(16)]

def bricks_tex(base, mortar, seed):
    rng = random.Random(seed)
    tints = {}
    rows = []
    for y in range(16):
        row = []
        course = y // 4
        for x in range(16):
            if y % 4 == 3 or ((x + course * 4) % 8) == 7:
                row.append(mortar)
            else:
                key = (course, (x + course * 4) // 8)
                if key not in tints: tints[key] = rng.randint(-7, 7)
                row.append(shade(base, tints[key] + rng.randint(-3, 3)))
        rows.append(row)
    return rows

def marble_tex(base, seed, vein_strength=1.0):
    rng = random.Random(seed)
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            v = math.sin(x * 0.9 + 2.5 * math.sin(y * 0.6 + seed) + seed)
            px = shade(base, rng.randint(-3, 3))
            if v > 0.93:
                px = shade((150, 155, 165), int(rng.randint(-8, 8) * vein_strength))
            elif v > 0.86:
                px = shade((185, 188, 195), rng.randint(-6, 6))
            row.append(px)
        rows.append(row)
    return rows

def chiseled_tex(base_pixels, dark):
    out = [row[:] for row in base_pixels]
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if 5.5 < d < 7.0 or (1 <= x <= 2 or x >= 13 or 1 <= y <= 2 or y >= 13) and (x in (1,2,13,14) or y in (1,2,13,14)):
                out[y][x] = dark
            elif abs(x - 7.5) + abs(y - 7.5) < 3.5:
                out[y][x] = shade(out[y][x], -18)
    return out

texdir = RES / 'assets/wildheart/textures/block'
limestone = noise_tex((186, 176, 150), 10, 42)
for x, y in [(3, 5), (4, 5), (11, 9), (12, 9), (7, 12)]:
    limestone[y][x] = (208, 200, 174)  # fossil flecks
polished_limestone = noise_tex((197, 188, 164), 4, 43)
marble = marble_tex((233, 233, 229), 7)
polished_marble = marble_tex((241, 241, 236), 9, vein_strength=0.7)
textures = {
    'limestone': limestone,
    'polished_limestone': polished_limestone,
    'limestone_bricks': bricks_tex((180, 170, 146), (148, 138, 116), 44),
    'chiseled_limestone': chiseled_tex(polished_limestone, (128, 120, 100)),
    'marble': marble,
    'polished_marble': polished_marble,
    'marble_bricks': bricks_tex((228, 228, 222), (168, 168, 162), 45),
    'chiseled_marble': chiseled_tex(polished_marble, (150, 152, 158)),
}
for name, px in textures.items():
    write_png(texdir / f'{name}.png', px)

# ---------- block registry mapping ----------
# (block name, texture base name, kind cube/stairs/slab)
FAMILIES = {
    'limestone': ['limestone', 'polished_limestone', 'limestone_bricks'],
    'marble': ['marble', 'polished_marble', 'marble_bricks'],
}
blocks = []  # (name, tex, kind, cube_block_for_slab_double)
for fam, variants in FAMILIES.items():
    for v in variants:
        blocks.append((v, v, 'cube', v))
        blocks.append((f'{v}_stairs', v, 'stairs', v))
        blocks.append((f'{v}_slab', v, 'slab', v))
    blocks.append((f'chiseled_{fam}', f'chiseled_{fam}', 'cube', f'chiseled_{fam}'))

oak_stairs_bs = z.read('assets/minecraft/blockstates/oak_stairs.json').decode()
oak_slab_bs = z.read('assets/minecraft/blockstates/oak_slab.json').decode()
slab_loot = z.read('data/minecraft/loot_table/blocks/stone_brick_slab.json').decode()
stone_loot = z.read('data/minecraft/loot_table/blocks/stone.json').decode()
print('tag pickaxe exists:', any(n == 'data/minecraft/tags/block/mineable/pickaxe.json' for n in z.namelist()))

def subst(template, mapping):
    # longest keys first to avoid partial clobbering
    for k in sorted(mapping, key=len, reverse=True):
        template = template.replace(k, mapping[k])
    return template

for name, tex, kind, cube in blocks:
    bs_dir = RES / 'assets/wildheart/blockstates'
    model_dir = RES / 'assets/wildheart/models/block'
    loot_dir = RES / 'data/wildheart/loot_table/blocks'
    if kind == 'cube':
        write_json(bs_dir / f'{name}.json', {"variants": {"": [{"model": f"wildheart:block/{name}"}]}})
        write_json(model_dir / f'{name}.json',
                   {"parent": "minecraft:block/cube_all", "textures": {"all": f"wildheart:block/{tex}"}})
        write_json(loot_dir / f'{name}.json', json.loads(subst(stone_loot, {'minecraft:stone': f'wildheart:{name}'})))
    elif kind == 'stairs':
        s = subst(oak_stairs_bs, {
            'minecraft:block/oak_stairs_inner': f'wildheart:block/{name}_inner',
            'minecraft:block/oak_stairs_outer': f'wildheart:block/{name}_outer',
            'minecraft:block/oak_stairs': f'wildheart:block/{name}',
        })
        write_json(bs_dir / f'{name}.json', json.loads(s))
        for suffix, parent in [('', 'stairs'), ('_inner', 'stairs_inner'), ('_outer', 'stairs_outer')]:
            write_json(model_dir / f'{name}{suffix}.json',
                       {"parent": f"minecraft:block/{parent}",
                        "textures": {"bottom": f"wildheart:block/{tex}", "side": f"wildheart:block/{tex}",
                                     "top": f"wildheart:block/{tex}", "particle": f"wildheart:block/{tex}"}})
        write_json(loot_dir / f'{name}.json', json.loads(subst(stone_loot, {'minecraft:stone': f'wildheart:{name}'})))
    else:  # slab
        s = subst(oak_slab_bs, {
            'minecraft:block/oak_planks': f'wildheart:block/{cube}',
            'minecraft:block/oak_slab_top': f'wildheart:block/{name}_top',
            'minecraft:block/oak_slab': f'wildheart:block/{name}',
        })
        write_json(bs_dir / f'{name}.json', json.loads(s))
        write_json(model_dir / f'{name}.json',
                   {"parent": "minecraft:block/slab",
                    "textures": {"bottom": f"wildheart:block/{tex}", "side": f"wildheart:block/{tex}",
                                 "top": f"wildheart:block/{tex}", "particle": f"wildheart:block/{tex}"}})
        write_json(model_dir / f'{name}_top.json',
                   {"parent": "minecraft:block/slab_top",
                    "textures": {"bottom": f"wildheart:block/{tex}", "side": f"wildheart:block/{tex}",
                                 "top": f"wildheart:block/{tex}", "particle": f"wildheart:block/{tex}"}})
        write_json(loot_dir / f'{name}.json', json.loads(subst(slab_loot, {'minecraft:stone_brick_slab': f'wildheart:{name}'})))
    # item definition (26.x assets/<ns>/items/<name>.json)
    write_json(RES / f'assets/wildheart/items/{name}.json',
               {"model": {"type": "minecraft:model", "model": f"wildheart:block/{name}"}})

# ---------- lang ----------
lang = {
    "itemGroup.wildheart": "WildHeart",
    "gui.wildheart.customize": "Customize (WildHeart)",
    "gui.wildheart.title": "WildHeart World Customization",
    "gui.wildheart.category.basic": "Basic",
    "gui.wildheart.category.geology": "Geology",
    "gui.wildheart.basic.desc": "World seed: %s (from Create World screen)",
    "gui.wildheart.preset": "Preset",
    "gui.wildheart.finiteWorld": "Finite world",
    "gui.wildheart.finiteWorld.desc": "Enforce the world border at the chosen size; the world is a square of that side length.",
    "gui.wildheart.worldBorderSize": "World size (blocks)",
    "gui.wildheart.worldBorderSize.desc": "Full side length of the square world (X and Z extent). Default 8000, minimum 4000.",
    "gui.wildheart.lowestY": "Lowest Y",
    "gui.wildheart.highestY": "Highest Y",
    "gui.wildheart.yBounds.desc": "Entered values round to the nearest 16-block boundary (defaults -750 -> -752, 1500 -> 1504). Range -2000..2000.",
    "gui.wildheart.geologicalYears": "Geological simulation time (years)",
    "gui.wildheart.geologicalYears.desc": "Years of tectonic simulation before creation (plates freeze after). Default 1 billion, max 10 billion.",
}
for name, tex, kind, cube in blocks:
    lang[f'block.wildheart.{name}'] = name.replace('_', ' ').title()
write_json(RES / 'assets/wildheart/lang/en_us.json', lang)

# ---------- tags ----------
all_ids = [f'wildheart:{n}' for n, _, _, _ in blocks]
lime_ids = [f'wildheart:{n}' for n, _, _, _ in blocks if 'limestone' in n]
marble_ids = [f'wildheart:{n}' for n, _, _, _ in blocks if n.startswith('marble') or 'marble' in n]
for base in ['block', 'item']:
    write_json(RES / f'data/minecraft/tags/{base}/mineable/pickaxe.json', {"values": all_ids})
write_json(RES / 'data/minecraft/tags/block/needs_stone_tool.json', {"values": lime_ids})
write_json(RES / 'data/minecraft/tags/block/needs_iron_tool.json', {"values": marble_ids})

# ---------- recipes ----------
def shaped(name, result, count, pattern, key):
    write_json(RES / f'data/wildheart/recipe/{name}.json',
               {"type": "minecraft:crafting_shaped", "pattern": pattern, "key": key,
                "result": {"id": f"wildheart:{result}", "count": count}})
def shapeless(name, result, count, ingredients):
    write_json(RES / f'data/wildheart/recipe/{name}.json',
               {"type": "minecraft:crafting_shapeless", "ingredients": ingredients,
                "result": {"id": f"wildheart:{result}", "count": count}})
def ing(item): return f"wildheart:{item}"  # 26.3 ingredient = plain item id string

for fam in FAMILIES:
    pol, bricks = f'polished_{fam}', f'{fam}_bricks'
    shapeless(pol, pol, 4, [ing(fam)] * 4)
    shapeless(bricks, bricks, 4, [ing(pol)] * 4)
    shaped(f'chiseled_{fam}', f'chiseled_{fam}', 1, ["a", "a"], {"a": ing(f'{pol}_slab')})
    for src in [fam, pol, bricks]:
        shaped(f'{src}_stairs', f'{src}_stairs', 4, ["a  ", "aa ", "aaa"], {"a": ing(src)})
        shaped(f'{src}_slab', f'{src}_slab', 6, ["aaa"], {"a": ing(src)})

# ---------- worldgen features ----------
def ore_feature(block, size):
    # 26.3: flat codec fields at top level (no "config" wrapper), registry dir worldgen/feature/
    tgt=lambda b: {"target": {"predicate_type": "minecraft:block_match", "block": b}, "state": f"wildheart:{block}"}
    return {"type": "minecraft:ore", "size": size, "discard_chance_on_air_exposure": 0.0,
            "targets": [tgt("minecraft:stone"), tgt("minecraft:deepslate")]}
write_json(RES / 'data/wildheart/worldgen/feature/limestone_pockets.json', ore_feature('limestone', 22))
write_json(RES / 'data/wildheart/worldgen/feature/marble_veins.json', ore_feature('marble', 14))
write_json(RES / 'data/wildheart/worldgen/placed_feature/limestone_pockets.json',
           {"feature": "wildheart:limestone_pockets", "placement": [
               {"type": "minecraft:count", "count": 14},
               {"type": "minecraft:in_square"},
               {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
                   "min_inclusive": {"absolute": -24}, "max_inclusive": {"absolute": 44}}},
               {"type": "minecraft:biome"}]})
write_json(RES / 'data/wildheart/worldgen/placed_feature/marble_veins.json',
           {"feature": "wildheart:marble_veins", "placement": [
               {"type": "minecraft:rarity_filter", "chance": 4},
               {"type": "minecraft:in_square"},
               {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                   "min_inclusive": {"absolute": -16}, "max_inclusive": {"absolute": 64}}},
               {"type": "minecraft:biome"}]})

# ---------- Lithostitched worldgen modifiers ----------
mod_dir = RES / 'data/wildheart/lithostitched/worldgen_modifier'
write_json(mod_dir / 'add_limestone_pockets.json',
           {"type": "lithostitched:add_features", "biomes": "#minecraft:is_overworld",
            "features": "wildheart:limestone_pockets", "step": "underground_ores"})
write_json(mod_dir / 'add_marble_veins.json',
           {"type": "lithostitched:add_features", "biomes": "#minecraft:is_mountain",
            "features": "wildheart:marble_veins", "step": "underground_ores"})
write_json(mod_dir / 'amplify_ridges.json',
           {"type": "lithostitched:wrap_noise_router", "priority": 1000, "dimension": "minecraft:overworld", "target": "ridges",
            "wrapper_function": {"type": "minecraft:mul", "left": 1.25,
                                 "right": {"type": "lithostitched:wrapped_marker"}}})
print('blocks:', len(blocks), 'done')
