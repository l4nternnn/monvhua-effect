package com.kuilunfuzhe.monvhua.features.evil_eyes.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

record WallEyeSettings(int maxPairs, int pairLifetimeSeconds, int generationIntervalTicks,
                       int generationMinDistance, int generationMaxDistance, int pairMinDistance,
                       int pairMaxDistance, int detectionRadius, int detectionIntervalTicks, int moveCooldownTicks) {
    private static final WallEyeSettings DEFAULTS = new WallEyeSettings(2, 180, 100, 16, 48, 12, 32, 16, 5, 10);

    static WallEyeSettings load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("monvhua-wall-eyes.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, gson.toJson(DEFAULTS));
                return DEFAULTS;
            }
            WallEyeSettings settings = gson.fromJson(Files.readString(file), WallEyeSettings.class);
            if (settings != null && settings.valid()) return settings;
            LoggerFactory.getLogger(WallEyeSettings.class).warn("Invalid wall eye settings in {}, using defaults", file);
        } catch (IOException | JsonParseException exception) {
            LoggerFactory.getLogger(WallEyeSettings.class).warn("Could not load wall eye settings from {}", file, exception);
        }
        return DEFAULTS;
    }

    private boolean valid() {
        return maxPairs >= 1 && maxPairs <= 4 && pairLifetimeSeconds >= 10 && pairLifetimeSeconds <= 600
                && generationIntervalTicks >= 20 && generationIntervalTicks <= 1200
                && generationMinDistance >= 4 && generationMinDistance < generationMaxDistance && generationMaxDistance <= 56
                && pairMinDistance >= 4 && pairMinDistance < pairMaxDistance && pairMaxDistance <= 48
                && detectionRadius >= 4 && detectionRadius <= 24
                && detectionIntervalTicks >= 2 && detectionIntervalTicks <= 20
                && moveCooldownTicks >= detectionIntervalTicks && moveCooldownTicks <= 80;
    }
}
