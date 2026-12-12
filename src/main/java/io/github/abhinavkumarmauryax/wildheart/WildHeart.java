package io.github.abhinavkumarmauryax.wildheart;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import io.github.abhinavkumarmauryax.wildheart.config.WildHeartConfig;
import io.github.abhinavkumarmauryax.wildheart.registry.ModBlocks;
import io.github.abhinavkumarmauryax.wildheart.world.WorldProfileData;
import io.github.abhinavkumarmauryax.wildheart.worldgen.ModDensityFunctions;
import io.github.abhinavkumarmauryax.wildheart.worldgen.plate.PlateRaster;

/**
 * WildHeart — finite-world Earth simulation inside the default vanilla
 * Overworld (Minecraft 26.3 / NeoForge). See docs/VISION.md, docs/PLAN.md.
 */
@Mod(WildHeart.MODID)
public class WildHeart {
    public static final String MODID = "wildheart";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WildHeart(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.ITEMS.register(modEventBus);
        ModBlocks.CREATIVE_MODE_TABS.register(modEventBus);
        ModDensityFunctions.DENSITY_FUNCTION_TYPES.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SYNCED, WildHeartConfig.SPEC);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WildHeart::onServerStarted);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WildHeart::onLevelLoad);
    }

    /**
     * Install the world's saved profile as soon as the overworld loads so
     * chunk generation (incl. spawn chunks) samples the correct plate raster.
     */
    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel overworld && overworld.dimension() == Level.OVERWORLD) {
            WorldProfileData profile = overworld.getDataStorage().computeIfAbsent(WorldProfileData.TYPE);
            profile.setSeedIfUnset(overworld.getSeed());
            WorldProfileData.install(profile);
            PlateRaster.current(); // builds + logs the raster on first access
        }
    }

    /** Deterministic land-seeking spawn for finite worlds (AUDIT F5). */
    private static void findLandSpawn(ServerLevel level, WorldProfileData profile) {
        int half = profile.getWorldBorderSize() / 2 - 300;
        if (half <= 0) {
            return;
        }
        java.util.Random rng = new java.util.Random(level.getSeed() ^ 0x5EEDL);
        int sea = level.getSeaLevel();
        int tries = 0;
        for (int radius = 0; radius < half && tries < 400; radius += 48) {
            int angles = Math.max(8, radius / 24);
            for (int a = 0; a < angles && tries < 400; a++) {
                double ang = (a / (double) angles) * Math.PI * 2.0 + rng.nextDouble() * 0.3;
                int x = (int) Math.round(Math.cos(ang) * radius) + rng.nextInt(33) - 16;
                int z = (int) Math.round(Math.sin(ang) * radius) + rng.nextInt(33) - 16;
                tries++;
                level.getChunk(x >> 4, z >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
                int h = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                if (h <= sea) {
                    continue;
                }
                BlockPos pos = new BlockPos(x, h, z);
                if (level.getBiome(pos).is(BiomeTags.IS_OCEAN)) {
                    continue;
                }
                BlockPos spawn = new BlockPos(x, h + 1, z);
                ((WritableLevelData) level.getLevelData()).setSpawn(
                        LevelData.RespawnData.of(Level.OVERWORLD, spawn, 0.0F, 0.0F));
                LOGGER.info("WildHeart land spawn chosen at {} (radius {}, try {})", spawn, radius, tries);
                return;
            }
        }
        LOGGER.warn("WildHeart: no land spawn found within border; keeping vanilla spawn (tried {})", tries);
    }

    /**
     * SYNCED config values are only readable from world-load time onward
     * (spike-verified), so the profile/border are applied here, before any
     * player joins. The profile is then authoritative in SavedData.
     */
    private static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            return;
        }
        WorldProfileData profile = overworld.getDataStorage().computeIfAbsent(WorldProfileData.TYPE);
        WorldProfileData.install(profile);

        if (!profile.isBorderApplied() && WildHeartConfig.FINITE_WORLD.get()) {
            int size = WildHeartConfig.WORLD_BORDER_SIZE.get();
            var border = overworld.getWorldBorder();
            border.setCenter(0, 0);
            border.setSize(size);
            findLandSpawn(overworld, profile);
            profile.applyBorder(size);
            LOGGER.info("WildHeart finite world: border {}x{} centred at 0,0 (profile saved with world)",
                    size, size);
        } else {
            LOGGER.info("WildHeart profile loaded from world data (border size {}, applied={})",
                    profile.getWorldBorderSize(), profile.isBorderApplied());
        }
    }
}
