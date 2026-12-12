package io.github.abhinavkumarmauryax.wildheart.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Lifecycle;
import com.mojang.serialization.JsonOps;

import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.client.gui.screens.worldselection.DataPackReloadCookie;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.server.WorldLoader;

import net.neoforged.neoforge.resource.ResourcePackLoader;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;
import io.github.abhinavkumarmauryax.wildheart.client.mixin.CreateWorldScreenAccessor;
import io.github.abhinavkumarmauryax.wildheart.client.profile.ClientProfile;

/**
 * Creation-time hook (AUDIT spike 2 design): on first Create press, writes
 * the per-world generated datapack (custom dimension heights) into the
 * screen's temp datapack dir, writes the syncedconfig override into the new
 * world folder, reloads the world-creation registries through vanilla's own
 * WorldLoader path, then re-invokes creation. Subsequent loads read the pack
 * from the world folder like any datapack; the authoritative profile also
 * lives in SavedData (WorldProfileData).
 */
public final class WildHeartCreateHook {
    private static final Set<Object> APPLIED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final String PACK_ID = "wildheart_generated";

    private WildHeartCreateHook() {
    }

    /** @return true if the caller must cancel this onCreate and let the reload finish first */
    public static boolean prepare(CreateWorldScreen screen) {
        if (APPLIED.contains(screen)) {
            return false;
        }
        try {
            CreateWorldScreenAccessor acc = (CreateWorldScreenAccessor) screen;
            var uiState = acc.wh$uiState();
            ClientProfile profile = ClientProfile.load();
            profile.roundBounds();
            profile.save();

            writeSyncedConfigOverride(uiState.getTargetFolder(), profile);
            Path tempDir = acc.wh$getOrCreateTempDataPackDir();
            if (tempDir == null) {
                return false;
            }
            writeGeneratedPack(tempDir, profile);

            PackRepository repo = acc.wh$tempDataPackRepository();
            if (repo == null) {
                repo = ServerPacksSource.createPackRepository(tempDir, acc.wh$packValidator());
                ResourcePackLoader.populatePackRepository(repo, PackType.SERVER_DATA, false);
                acc.wh$setTempDataPackRepository(repo);
            }
            repo.reload();

            var currentConfig = uiState.getSettings().dataConfiguration();
            List<String> enabled = new ArrayList<>(currentConfig.dataPacks().getEnabled());
            List<String> disabled = new ArrayList<>(currentConfig.dataPacks().getDisabled());
            disabled.remove(PACK_ID);
            if (!enabled.contains(PACK_ID)) {
                enabled.add(PACK_ID);
            }
            repo.setSelected(enabled);
            WorldDataConfiguration newConfig = new WorldDataConfiguration(
                    new DataPackConfig(enabled, disabled), currentConfig.enabledFeatures());

            APPLIED.add(screen);
            Minecraft mc = Minecraft.getInstance();
            var initConfig = CreateWorldScreenAccessor.wh$createDefaultLoadConfig(repo, newConfig);
            WorldLoader.<DataPackReloadCookie, net.minecraft.client.gui.screens.worldselection.WorldCreationContext>load(
                    initConfig,
                    context -> {
                        if (context.datapackWorldRegistries().lookupOrThrow(Registries.WORLD_PRESET).listElements().findAny().isEmpty()) {
                            throw new IllegalStateException("Needs at least one world preset to continue");
                        }
                        if (context.datapackWorldRegistries().lookupOrThrow(Registries.BIOME).listElements().findAny().isEmpty()) {
                            throw new IllegalStateException("Needs at least one biome to continue");
                        }
                        var existingContext = uiState.getSettings();
                        DynamicOps<JsonElement> writeOps = existingContext.worldgenLoadContext().createSerializationContext(JsonOps.INSTANCE);
                        DataResult<JsonElement> encoded = WorldGenSettings.CODEC
                                .encodeStart(writeOps, new WorldGenSettings(existingContext.options(), existingContext.selectedDimensions()))
                                .setLifecycle(Lifecycle.stable());
                        DynamicOps<JsonElement> readOps = context.datapackWorldRegistries().createSerializationContext(JsonOps.INSTANCE);
                        WorldGenSettings settings = encoded
                                .<WorldGenSettings>flatMap(r -> WorldGenSettings.CODEC.parse(readOps, r))
                                .getOrThrow(error -> new IllegalStateException("Error parsing worldgen settings after loading data packs: " + error));
                        return new WorldLoader.DataLoadOutput<>(
                                new DataPackReloadCookie(settings, context.dataConfiguration()), context.datapackDimensions());
                    },
                    (resources, managers, registries, cookie) -> {
                        resources.close();
                        return new net.minecraft.client.gui.screens.worldselection.WorldCreationContext(
                                cookie.worldGenSettings(), registries, managers, cookie.dataConfiguration());
                    },
                    Util.backgroundExecutor(),
                    mc)
                    .thenApply(settings -> {
                        settings.validate();
                        return (net.minecraft.client.gui.screens.worldselection.WorldCreationContext) settings;
                    })
                    .thenAcceptAsync(newSettings -> {
                        uiState.setSettings(newSettings);
                        acc.wh$onCreate();
                    }, mc)
                    .handleAsync((nothing, throwable) -> {
                        if (throwable != null) {
                            WildHeart.LOGGER.error("WildHeart generated-datapack reload failed; returning to create screen", throwable);
                            mc.setScreenAndShow(screen);
                        }
                        return null;
                    }, mc);
            return true;
        } catch (Exception e) {
            WildHeart.LOGGER.error("WildHeart create hook failed, creating world without generated pack", e);
            return false;
        }
    }

    private static void writeSyncedConfigOverride(String targetFolder, ClientProfile p) throws IOException {
        Path dir = Minecraft.getInstance().gameDirectory.toPath()
                .resolve("saves").resolve(targetFolder).resolve("syncedconfig");
        Files.createDirectories(dir);
        String toml = """
                finiteWorld = %s
                worldBorderSize = %d
                lowestY = %d
                highestY = %d
                geologicalYears = %d
                """.formatted(p.finiteWorld, p.worldBorderSize, p.roundedLowestY(), p.roundedHighestY(), p.geologicalYears);
        Files.writeString(dir.resolve("wildheart-synced.toml"), toml);
    }

    private static void writeGeneratedPack(Path tempDir, ClientProfile p) throws IOException {
        Path pack = tempDir.resolve(PACK_ID);
        Files.createDirectories(pack.resolve("data/minecraft/dimension_type"));
        Files.createDirectories(pack.resolve("data/wildheart"));
        Files.writeString(pack.resolve("pack.mcmeta"), """
                {
                  "pack": {
                    "description": "WildHeart generated world settings",
                    "min_format": 121,
                    "max_format": 121
                  }
                }
                """);
        int low = p.roundedLowestY();
        int high = p.roundedHighestY();
        int span = high - low;
        try (InputStream in = WildHeartCreateHook.class.getResourceAsStream("/data/minecraft/dimension_type/overworld.json")) {
            JsonObject dim = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            dim.addProperty("min_y", low);
            dim.addProperty("height", span);
            dim.addProperty("logical_height", span);
            Files.writeString(pack.resolve("data/minecraft/dimension_type/overworld.json"), dim.toString());
        }
        String profileJson = """
                {"preset":"%s","finiteWorld":%s,"worldBorderSize":%d,"lowestY":%d,"highestY":%d,"geologicalYears":%d}
                """.formatted(p.preset, p.finiteWorld, p.worldBorderSize, p.roundedLowestY(), p.roundedHighestY(), p.geologicalYears);
        Files.writeString(pack.resolve("data/wildheart/world_profile.json"), profileJson);
    }
}
