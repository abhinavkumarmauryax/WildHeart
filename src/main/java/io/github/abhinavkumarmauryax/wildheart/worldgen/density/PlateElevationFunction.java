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
        return Interval.of(-0.25F, 0.55F);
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
            if (raster == null) {
                return 0.0F;
            }
            // Fade with altitude (Gaussian around sea level): the offset must
            // only shift the surface near sea level, never make density
            // positive hundreds of blocks up (floating-slab bug, B3.1 fix).
            double dy = blockY - 63.0;
            double fade = Math.exp(-(dy * dy) / (2.0 * 250.0 * 250.0));
            double v = raster.sampleElevation(blockX, blockZ) * fade;
            double clamped = Math.max(-0.25, Math.min(0.55, v));
            return (float) clamped;
        }
    }
}
