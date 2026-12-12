package io.github.abhinavkumarmauryax.wildheart.client.profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.minecraft.client.Minecraft;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;

/**
 * Client-side customization profile (config/wildheart/profile.json).
 * Applied to a new world at creation (syncedconfig override + generated
 * datapack); afterwards the world's own saved profile is authoritative.
 */
public class ClientProfile {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public String preset = "earthlike";
    public boolean finiteWorld = true;
    public int worldBorderSize = 8000;
    public int lowestY = -750;
    public int highestY = 1500;
    public long geologicalYears = 1_000_000_000L;

    public int roundedLowestY() {
        return round16(this.lowestY);
    }

    public int roundedHighestY() {
        return round16(this.highestY);
    }

    public void roundBounds() {
        this.lowestY = roundedLowestY();
        this.highestY = roundedHighestY();
    }

    public static int round16(int v) {
        return (int) (Math.round(v / 16.0) * 16);
    }

    /** Scenario presets: adjust the headline dimensions/history values. */
    public void applyPreset(String id) {
        this.preset = id;
        switch (id) {
            case "performance" -> {
                this.worldBorderSize = 4000;
                this.lowestY = -256;
                this.highestY = 512;
                this.geologicalYears = 100_000_000L;
            }
            case "tectonic" -> {
                this.worldBorderSize = 8000;
                this.lowestY = -750;
                this.highestY = 1500;
                this.geologicalYears = 10_000_000_000L;
            }
            case "vanilla" -> this.finiteWorld = false;
            default -> { // earthlike / tropical / arid / cold: B2 adjusts dims only;
                         // climate deltas arrive with the climate fields (B4)
                this.finiteWorld = true;
                this.worldBorderSize = 8000;
                this.lowestY = -750;
                this.highestY = 1500;
                this.geologicalYears = 1_000_000_000L;
            }
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/wildheart/profile.json");
    }

    public static ClientProfile load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                ClientProfile p = GSON.fromJson(Files.readString(f), ClientProfile.class);
                if (p != null) {
                    return p;
                }
            }
        } catch (IOException e) {
            WildHeart.LOGGER.warn("Failed to read WildHeart profile {}: {}", f, e.toString());
        }
        return new ClientProfile();
    }

    public void save() {
        roundBounds();
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(this));
        } catch (IOException e) {
            WildHeart.LOGGER.warn("Failed to save WildHeart profile {}: {}", f, e.toString());
        }
    }
}
