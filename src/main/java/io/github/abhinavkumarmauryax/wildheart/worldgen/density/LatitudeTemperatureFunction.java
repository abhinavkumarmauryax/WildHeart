package io.github.abhinavkumarmauryax.wildheart.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Adds a latitude-based temperature adjustment: warmest at the equator line
 * (z = equatorOffset), cooling symmetrically toward the world edges.
 * Wrapped onto the noise-router {@code temperature} field (AUDIT F2), it
 * steers vanilla MultiNoise biome placement by latitude while keeping
 * TerraBlender/Lithostitched compatibility.
 * Value range: +amplitude/2 at the equator to -amplitude/2 at the edges.
 */
public record LatitudeTemperatureFunction(double halfSize, double equatorOffset, double amplitude)
        implements DensityFunction {

    public static final MapCodec<LatitudeTemperatureFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.fieldOf("half_size").forGetter(LatitudeTemperatureFunction::halfSize),
            Codec.DOUBLE.fieldOf("equator_offset").forGetter(LatitudeTemperatureFunction::equatorOffset),
            Codec.DOUBLE.fieldOf("amplitude").forGetter(LatitudeTemperatureFunction::amplitude)
    ).apply(i, LatitudeTemperatureFunction::new));

    @Override
    public DensitySampler compileSampler(DensityFunction.CompileContext context) {
        return new Sampler(this);
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        float half = (float) (this.amplitude / 2.0);
        return Interval.of(-half, half);
    }

    @Override
    public @DensityFunction.Axes int domainAxes() {
        return DensityFunction.AXIS_Z;
    }

    @Override
    public MapCodec<LatitudeTemperatureFunction> codec() {
        return CODEC;
    }

    public record Sampler(LatitudeTemperatureFunction function) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            double t = Math.abs(blockZ - this.function.equatorOffset) / this.function.halfSize;
            double clamped = Math.min(t, 1.0);
            return (float) (this.function.amplitude * (0.5 - clamped));
        }
    }
}
