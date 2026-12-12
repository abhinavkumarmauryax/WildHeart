package io.github.abhinavkumarmauryax.wildheart;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import io.github.abhinavkumarmauryax.wildheart.config.WildHeartConfig;
import io.github.abhinavkumarmauryax.wildheart.registry.ModBlocks;
import io.github.abhinavkumarmauryax.wildheart.world.WorldProfileData;
import io.github.abhinavkumarmauryax.wildheart.worldgen.ModDensityFunctions;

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
            profile.applyBorder(size);
            LOGGER.info("WildHeart finite world: border {}x{} centred at 0,0 (profile saved with world)",
                    size, size);
        } else {
            LOGGER.info("WildHeart profile loaded from world data (border size {}, applied={})",
                    profile.getWorldBorderSize(), profile.isBorderApplied());
        }
    }
}
