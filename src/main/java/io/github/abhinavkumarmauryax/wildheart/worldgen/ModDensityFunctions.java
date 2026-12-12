package io.github.abhinavkumarmauryax.wildheart.worldgen;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;
import io.github.abhinavkumarmauryax.wildheart.worldgen.density.LatitudeTemperatureFunction;
import io.github.abhinavkumarmauryax.wildheart.worldgen.density.PlateElevationFunction;

public class ModDensityFunctions {
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, WildHeart.MODID);

    public static final DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<LatitudeTemperatureFunction>> LATITUDE_TEMPERATURE =
            DENSITY_FUNCTION_TYPES.register("latitude_temperature", () -> LatitudeTemperatureFunction.CODEC);

    public static final DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<PlateElevationFunction>> PLATE_ELEVATION =
            DENSITY_FUNCTION_TYPES.register("plate_elevation", () -> PlateElevationFunction.CODEC);
}
