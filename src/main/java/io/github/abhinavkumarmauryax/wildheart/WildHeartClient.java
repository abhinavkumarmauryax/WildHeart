package io.github.abhinavkumarmauryax.wildheart;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

// Client-only setup. The YACL customization screens (Mods menu + pre-creation
// button next to the world-type button) register here in Build 2.
@Mod(value = WildHeart.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = WildHeart.MODID, value = Dist.CLIENT)
public class WildHeartClient {
    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        WildHeart.LOGGER.info("WildHeart client setup");
    }
}
