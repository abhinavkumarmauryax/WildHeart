package io.github.abhinavkumarmauryax.wildheart.worldgen.density;

import com.mojang.serialization.MapCodec;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import io.github.abhinavkumarmauryax.wildheart.worldgen.plate.PlateRaster;

/**
 * Marker density function: returns the precomputed plate elevation offset
 * for (x,z) from the raster built from the world's own SavedData profile
 * (AUDIT F4). Returns 0 before a profile is installed (e.g. menu/early
 * registry probes), so vanilla-shaped terrain remains the fallback.
 */
public record PlateElevationFunction() implements DensityFunction {

    public static final MapCodec<PlateElevationFunction> CODEC = MapCodec.unit(new PlateElevationFunction());

    @Override
    public DensitySampler compileSampler(DensityFunction.CompileContext context) {
        return new Sampler();
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        return Interval.of(-1.0F, 1.5F);
    }

    @Override
    public @DensityFunction.Axes int domainAxes() {
        return DensityFunction.AXIS_X | DensityFunction.AXIS_Z;
    }

    @Override
    public MapCodec<PlateElevationFunction> codec() {
        return CODEC;
    }

    public record Sampler() implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            PlateRaster raster = PlateRaster.current();
            return raster == null ? 0.0F : raster.sampleElevation(blockX, blockZ);
        }
    }
}
