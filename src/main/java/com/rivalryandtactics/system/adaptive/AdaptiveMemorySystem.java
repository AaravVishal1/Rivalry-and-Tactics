package com.rivalryandtactics.system.adaptive;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.util.ModUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class AdaptiveMemorySystem {
    private final ConfigManager configManager;
    private final Map<UUID, PlayerCombatProfile> playerProfiles;
    private MinecraftServer server;
    private File saveFile;
    private long lastDecayTime;

    public AdaptiveMemorySystem(ConfigManager configManager) {
        this.configManager = configManager;
        this.playerProfiles = new ConcurrentHashMap<>();
        this.lastDecayTime = System.currentTimeMillis();
        registerEvents();
    }

    private void registerEvents() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!configManager.getConfig().adaptive.enabled) return;
            
            if (entity instanceof MobEntity) {
                Entity attacker = damageSource.getAttacker();
                if (attacker instanceof ServerPlayerEntity player) {
                    recordMobKill(player, (MobEntity) entity, damageSource);
                }
            }
        });
    }

    public void initialize(MinecraftServer server) {
        this.server = server;
        this.saveFile = server.getSavePath(WorldSavePath.ROOT).resolve("rivalry_adaptive_data.dat").toFile();
        load();
    }

    private void recordMobKill(ServerPlayerEntity player, MobEntity mob, DamageSource source) {
        PlayerCombatProfile profile = getOrCreateProfile(player.getUuid());
        profile.incrementKillCount();
        profile.setGearTier(ModUtils.calculateGearTier(player));

        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();

        if (source.getSource() instanceof ProjectileEntity || 
            mainHand.getItem() instanceof BowItem || 
            mainHand.getItem() instanceof CrossbowItem) {
            profile.recordBehavior(CombatBehavior.RANGED_WEAPON);
        }

        if (offHand.getItem() instanceof ShieldItem || player.isBlocking()) {
            profile.recordBehavior(CombatBehavior.SHIELD_USAGE);
        }

        if (mob.isOnFire() || source.getName().contains("fire") || 
            EnchantmentHelper.getLevel(Enchantments.FIRE_ASPECT, mainHand) > 0) {
            profile.recordBehavior(CombatBehavior.FIRE_USAGE);
        }

        if (player.getY() > mob.getY() + 2) {
            profile.recordBehavior(CombatBehavior.HIGH_GROUND);
        }

        if (!(source.getSource() instanceof ProjectileEntity)) {
            profile.recordBehavior(CombatBehavior.MELEE_DOMINANT);
        }

        if (source.getName().contains("crit") || player.fallDistance > 0) {
            profile.recordBehavior(CombatBehavior.CRITICAL_HITS);
        }
    }

    public void recordShieldBlock(ServerPlayerEntity player) {
        if (!configManager.getConfig().adaptive.enabled) return;
        PlayerCombatProfile profile = getOrCreateProfile(player.getUuid());
        profile.recordBehavior(CombatBehavior.SHIELD_USAGE);
    }

    public void recordEvasion(ServerPlayerEntity player) {
        if (!configManager.getConfig().adaptive.enabled) return;
        PlayerCombatProfile profile = getOrCreateProfile(player.getUuid());
        profile.recordBehavior(CombatBehavior.EVASIVE);
    }

    public void tick(MinecraftServer server) {
        long currentTime = System.currentTimeMillis();
        int decayRateMinutes = configManager.getConfig().adaptive.decayRateMinutes;
        long decayIntervalMs = decayRateMinutes * 60 * 1000L;

        if (currentTime - lastDecayTime >= decayIntervalMs) {
            decayAllProfiles();
            lastDecayTime = currentTime;
        }
    }

    private void decayAllProfiles() {
        for (PlayerCombatProfile profile : playerProfiles.values()) {
            profile.decay(0.9);
        }
        RivalryAndTactics.LOGGER.debug("Decayed all combat profiles");
    }

    public CounterSpawnBias calculateCounterBias(UUID playerUuid) {
        PlayerCombatProfile profile = playerProfiles.get(playerUuid);
        if (profile == null || profile.getTotalEvents() < 10) {
            return new CounterSpawnBias();
        }

        CounterSpawnBias bias = new CounterSpawnBias();
        double biasStrength = configManager.getConfig().adaptive.counterSpawnBias;

        if (profile.getBehaviorFrequency(CombatBehavior.SHIELD_USAGE) > 0.3) {
            bias.shieldBreakerBias = biasStrength;
        }

        if (profile.getBehaviorFrequency(CombatBehavior.RANGED_WEAPON) > 0.4) {
            bias.rushingMobBias = biasStrength;
        }

        if (profile.getBehaviorFrequency(CombatBehavior.MELEE_DOMINANT) > 0.5) {
            bias.rangedMobBias = biasStrength;
        }

        if (profile.getBehaviorFrequency(CombatBehavior.FIRE_USAGE) > 0.2) {
            bias.fireResistantBias = biasStrength;
        }

        if (profile.getBehaviorFrequency(CombatBehavior.HIGH_GROUND) > 0.3) {
            bias.flankingBias = biasStrength;
        }

        return bias;
    }

    public PlayerCombatProfile getOrCreateProfile(UUID playerUuid) {
        return playerProfiles.computeIfAbsent(playerUuid, k -> new PlayerCombatProfile());
    }

    public Optional<PlayerCombatProfile> getProfile(UUID playerUuid) {
        return Optional.ofNullable(playerProfiles.get(playerUuid));
    }

    public void onPlayerSleep(ServerPlayerEntity player) {
        if (configManager.getConfig().balance.decayOnSleep) {
            PlayerCombatProfile profile = playerProfiles.get(player.getUuid());
            if (profile != null) {
                profile.decay(0.7);
                RivalryAndTactics.LOGGER.debug("Player {} slept, decayed combat profile", player.getName().getString());
            }
        }
    }

    public void onDimensionChange(ServerPlayerEntity player) {
        if (configManager.getConfig().balance.decayOnDimensionChange) {
            PlayerCombatProfile profile = playerProfiles.get(player.getUuid());
            if (profile != null) {
                profile.decay(0.5);
                RivalryAndTactics.LOGGER.debug("Player {} changed dimension, decayed combat profile", player.getName().getString());
            }
        }
    }

    public void load() {
        if (saveFile == null || !saveFile.exists()) return;

        try {
            NbtCompound root = NbtIo.readCompressed(saveFile);
            for (String key : root.getKeys()) {
                UUID playerUuid = UUID.fromString(key);
                NbtCompound profileNbt = root.getCompound(key);
                PlayerCombatProfile profile = new PlayerCombatProfile();
                
                for (CombatBehavior behavior : CombatBehavior.values()) {
                    if (profileNbt.contains(behavior.name())) {
                        int count = profileNbt.getInt(behavior.name());
                        for (int i = 0; i < count; i++) {
                            profile.recordBehavior(behavior);
                        }
                    }
                }
                profile.setGearTier(profileNbt.getInt("GearTier"));
                playerProfiles.put(playerUuid, profile);
            }
            RivalryAndTactics.LOGGER.info("Loaded adaptive memory for {} players", playerProfiles.size());
        } catch (IOException e) {
            RivalryAndTactics.LOGGER.error("Failed to load adaptive memory", e);
        }
    }

    public void save() {
        if (saveFile == null) return;

        try {
            NbtCompound root = new NbtCompound();
            for (Map.Entry<UUID, PlayerCombatProfile> entry : playerProfiles.entrySet()) {
                NbtCompound profileNbt = new NbtCompound();
                PlayerCombatProfile profile = entry.getValue();
                
                for (Map.Entry<CombatBehavior, Integer> behaviorEntry : profile.getBehaviorCounts().entrySet()) {
                    profileNbt.putInt(behaviorEntry.getKey().name(), behaviorEntry.getValue());
                }
                profileNbt.putInt("GearTier", profile.getGearTier());
                root.put(entry.getKey().toString(), profileNbt);
            }
            NbtIo.writeCompressed(root, saveFile);
            RivalryAndTactics.LOGGER.info("Saved adaptive memory");
        } catch (IOException e) {
            RivalryAndTactics.LOGGER.error("Failed to save adaptive memory", e);
        }
    }

    public static class CounterSpawnBias {
        public double shieldBreakerBias = 0.0;
        public double rushingMobBias = 0.0;
        public double rangedMobBias = 0.0;
        public double fireResistantBias = 0.0;
        public double flankingBias = 0.0;

        public boolean hasAnyBias() {
            return shieldBreakerBias > 0 || rushingMobBias > 0 || 
                   rangedMobBias > 0 || fireResistantBias > 0 || flankingBias > 0;
        }
    }
}
