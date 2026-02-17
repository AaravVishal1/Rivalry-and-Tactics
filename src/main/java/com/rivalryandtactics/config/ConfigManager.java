package com.rivalryandtactics.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.rivalryandtactics.RivalryAndTactics;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath;
    private ModConfig config;

    public ConfigManager() {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve("rivalry_and_tactics.json");
        this.config = new ModConfig();
    }

    public void load() {
        if (Files.exists(configPath)) {
            try {
                String json = Files.readString(configPath);
                config = GSON.fromJson(json, ModConfig.class);
                RivalryAndTactics.LOGGER.info("Configuration loaded");
            } catch (IOException e) {
                RivalryAndTactics.LOGGER.error("Failed to load config", e);
                config = new ModConfig();
            }
        } else {
            save();
            RivalryAndTactics.LOGGER.info("Default configuration created");
        }
    }

    public void save() {
        try {
            Files.writeString(configPath, GSON.toJson(config));
        } catch (IOException e) {
            RivalryAndTactics.LOGGER.error("Failed to save config", e);
        }
    }

    public ModConfig getConfig() {
        return config;
    }

    public static class ModConfig {
        public boolean enabled = true;
        public NemesisConfig nemesis = new NemesisConfig();
        public CommanderConfig commander = new CommanderConfig();
        public EliteConfig elite = new EliteConfig();
        public AdaptiveConfig adaptive = new AdaptiveConfig();
        public CommunicationConfig communication = new CommunicationConfig();
        public BalanceConfig balance = new BalanceConfig();
    }

    public static class NemesisConfig {
        public boolean enabled = true;
        public double spawnChance = 0.20;
        public int maxTraits = 5;
        public int patrolSize = 3;
        public int trackingRangeBlocks = 128;
        public int respawnTimerSeconds = 300;
        public boolean respawnEnabled = true;
        public double traitStrengthMultiplier = 1.0;
    }

    public static class CommanderConfig {
        public boolean enabled = true;
        public double spawnChance = 0.15;
        public int orderCooldownTicks = 100;
        public int commandRange = 16;
        public int coordinationLossDurationTicks = 600;
        public double healthBonus = 0.2;
    }

    public static class EliteConfig {
        public boolean enabled = true;
        public double mutationChance = 0.08;
        public int maxTraits = 2;
        public boolean permanentElites = false;
        public int temporaryDurationTicks = 6000;
        public double statBoostMultiplier = 1.0;
    }

    public static class AdaptiveConfig {
        public boolean enabled = true;
        public int memoryBufferSize = 100;
        public int decayRateMinutes = 30;
        public double counterSpawnBias = 0.3;
        public int analysisIntervalTicks = 1200;
    }

    public static class CommunicationConfig {
        public boolean enabled = true;
        public int alertRange = 24;
        public int aggressionBoostDurationTicks = 200;
        public double alertCooldownSeconds = 5.0;
    }

    public static class BalanceConfig {
        public double hardcoreMultiplier = 1.5;
        public int maxNemesisPerPlayer = 3;
        public int maxCommandersPerChunk = 2;
        public boolean decayOnSleep = true;
        public boolean decayOnDimensionChange = true;
        public int nemesisDistanceLimit = 256;
        public int nemesisTimeoutMinutes = 60;
    }
}
