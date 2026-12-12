package io.github.abhinavkumarmauryax.wildheart.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-world synced settings (ModConfig.Type.SYNCED, 26.3).
 * Values are only readable once the world/config has loaded (never during
 * mod construction or common setup) — see AUDIT spike 3.
 * The generation profile snapshot is stored in WorldProfileData (SavedData);
 * this config is the editable per-world mirror.
 */
public class WildHeartConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue FINITE_WORLD = BUILDER
            .comment("Whether this is a finite WildHeart world (world border enforced)")
            .define("finiteWorld", true);

    public static final ModConfigSpec.IntValue WORLD_BORDER_SIZE = BUILDER
            .comment("World size: full side length of the square world in blocks (border diameter, X and Z)")
            .defineInRange("worldBorderSize", 8000, 4000, 16000);

    public static final ModConfigSpec.IntValue LOWEST_Y = BUILDER
            .comment("Lowest Y boundary input (rounded to nearest 16-block boundary at creation)")
            .defineInRange("lowestY", -750, -2000, 0);

    public static final ModConfigSpec.IntValue HIGHEST_Y = BUILDER
            .comment("Highest Y boundary input (rounded to nearest 16-block boundary at creation)")
            .defineInRange("highestY", 1500, 0, 2000);

    public static final ModConfigSpec.LongValue GEOLOGICAL_YEARS = BUILDER
            .comment("Years of tectonic simulation before creation (actual years)")
            .defineInRange("geologicalYears", 1_000_000_000L, 0L, 10_000_000_000L);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
