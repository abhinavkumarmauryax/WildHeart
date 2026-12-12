package io.github.abhinavkumarmauryax.wildheart.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;

/**
 * Authoritative per-world generation profile, saved inside the world itself
 * (AUDIT F4). Installed into a static cache on level load so density
 * functions and runtime systems read the world's own saved configuration,
 * independent of later global mod settings or datapack presence.
 */
public class WorldProfileData extends SavedData {
    public static final Codec<WorldProfileData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("border_applied", false).forGetter(d -> d.borderApplied),
            Codec.INT.optionalFieldOf("world_border_size", 8000).forGetter(d -> d.worldBorderSize),
            Codec.DOUBLE.optionalFieldOf("half_size", 4000.0).forGetter(d -> d.halfSize),
            Codec.DOUBLE.optionalFieldOf("equator_offset", 0.0).forGetter(d -> d.equatorOffset),
            Codec.DOUBLE.optionalFieldOf("max_latitude", 60.0).forGetter(d -> d.maxLatitude),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(d -> d.seed)
    ).apply(i, WorldProfileData::new));

    public static final SavedDataType<WorldProfileData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(WildHeart.MODID, "world_profile"),
            WorldProfileData::new, CODEC, DataFixTypes.SAVED_DATA_WANDERING_TRADER);

    private boolean borderApplied;
    private int worldBorderSize;
    private double halfSize;
    private double equatorOffset;
    private double maxLatitude;
    private long seed;

    private static volatile WorldProfileData installed;

    public WorldProfileData() {
        this(false, 8000, 4000.0, 0.0, 60.0, 0L);
    }

    public WorldProfileData(boolean borderApplied, int worldBorderSize, double halfSize,
                            double equatorOffset, double maxLatitude, long seed) {
        this.borderApplied = borderApplied;
        this.worldBorderSize = worldBorderSize;
        this.halfSize = halfSize;
        this.equatorOffset = equatorOffset;
        this.maxLatitude = maxLatitude;
        this.seed = seed;
    }

    public static void install(WorldProfileData data) {
        installed = data;
    }

    public static WorldProfileData installed() {
        return installed;
    }

    public long getSeed() {
        return this.seed;
    }

    public void setSeedIfUnset(long seed) {
        if (this.seed == 0L && seed != 0L) {
            this.seed = seed;
            this.setDirty(true);
        }
    }

    public boolean isBorderApplied() {
        return this.borderApplied;
    }

    public int getWorldBorderSize() {
        return this.worldBorderSize;
    }

    public double getHalfSize() {
        return this.halfSize;
    }

    public double getEquatorOffset() {
        return this.equatorOffset;
    }

    public double getMaxLatitude() {
        return this.maxLatitude;
    }

    public void applyBorder(int size) {
        this.borderApplied = true;
        this.worldBorderSize = size;
        this.halfSize = size / 2.0;
        this.setDirty(true);
    }

    public void setEquatorOffset(double equatorOffset) {
        this.equatorOffset = equatorOffset;
        this.setDirty(true);
    }
}
