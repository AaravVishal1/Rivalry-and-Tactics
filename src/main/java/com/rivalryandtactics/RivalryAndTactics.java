package com.rivalryandtactics;

import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.system.adaptive.AdaptiveMemorySystem;
import com.rivalryandtactics.system.commander.CommanderManager;
import com.rivalryandtactics.system.communication.MobCommunicationSystem;
import com.rivalryandtactics.system.elite.EliteMutationHandler;
import com.rivalryandtactics.system.elite.TraitRegistry;
import com.rivalryandtactics.system.nemesis.NemesisManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RivalryAndTactics implements ModInitializer {
    public static final String MOD_ID = "rivalry_and_tactics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static RivalryAndTactics instance;
    private ConfigManager configManager;
    private NemesisManager nemesisManager;
    private CommanderManager commanderManager;
    private AdaptiveMemorySystem adaptiveMemorySystem;
    private EliteMutationHandler eliteMutationHandler;
    private MobCommunicationSystem mobCommunicationSystem;
    private TraitRegistry traitRegistry;
    private MinecraftServer server;

    @Override
    public void onInitialize() {
        instance = this;
        LOGGER.info("Rivalry & Tactics initializing...");

        configManager = new ConfigManager();
        configManager.load();

        traitRegistry = new TraitRegistry();
        nemesisManager = new NemesisManager(configManager);
        commanderManager = new CommanderManager(configManager);
        adaptiveMemorySystem = new AdaptiveMemorySystem(configManager);
        eliteMutationHandler = new EliteMutationHandler(configManager, traitRegistry);
        mobCommunicationSystem = new MobCommunicationSystem(configManager);

        registerEvents();

        LOGGER.info("Rivalry & Tactics initialized successfully!");
    }

    private void registerEvents() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            this.server = server;
            nemesisManager.initialize(server);
            commanderManager.initialize(server);
            adaptiveMemorySystem.initialize(server);
            LOGGER.info("Rivalry & Tactics server systems initialized");
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            nemesisManager.save();
            adaptiveMemorySystem.save();
            LOGGER.info("Rivalry & Tactics data saved");
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 == 0) {
                nemesisManager.tick(server);
                commanderManager.tick(server);
            }
            if (server.getTicks() % 100 == 0) {
                adaptiveMemorySystem.tick(server);
            }
        });
    }

    public static RivalryAndTactics getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public NemesisManager getNemesisManager() {
        return nemesisManager;
    }

    public CommanderManager getCommanderManager() {
        return commanderManager;
    }

    public AdaptiveMemorySystem getAdaptiveMemorySystem() {
        return adaptiveMemorySystem;
    }

    public EliteMutationHandler getEliteMutationHandler() {
        return eliteMutationHandler;
    }

    public MobCommunicationSystem getMobCommunicationSystem() {
        return mobCommunicationSystem;
    }

    public TraitRegistry getTraitRegistry() {
        return traitRegistry;
    }

    public MinecraftServer getServer() {
        return server;
    }
}
