package com.rivalryandtactics.system.nemesis;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.system.elite.TraitRegistry;
import com.rivalryandtactics.util.ModUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class NemesisManager {
    private final ConfigManager configManager;
    private final Map<UUID, List<NemesisData>> playerNemeses;
    private final Map<UUID, NemesisData> activeMobNemeses;
    private MinecraftServer server;
    private File saveFile;

    public NemesisManager(ConfigManager configManager) {
        this.configManager = configManager;
        this.playerNemeses = new ConcurrentHashMap<>();
        this.activeMobNemeses = new ConcurrentHashMap<>();
        registerEvents();
    }

    private void registerEvents() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!configManager.getConfig().nemesis.enabled) return;
            
            Entity attacker = damageSource.getAttacker();
            if (entity instanceof ServerPlayerEntity player && attacker instanceof MobEntity mob) {
                handlePlayerDeath(player, mob);
            }
            
            if (entity instanceof MobEntity mob && activeMobNemeses.containsKey(mob.getUuid())) {
                handleNemesisDeath(mob, damageSource.getAttacker());
            }
        });
    }

    public void initialize(MinecraftServer server) {
        this.server = server;
        this.saveFile = server.getSavePath(WorldSavePath.ROOT).resolve("rivalry_nemesis_data.dat").toFile();
        load();
    }

    private void handlePlayerDeath(ServerPlayerEntity player, MobEntity killer) {
        double chance = configManager.getConfig().nemesis.spawnChance;
        if (Math.random() > chance) return;

        int maxNemesis = configManager.getConfig().balance.maxNemesisPerPlayer;
        List<NemesisData> existing = playerNemeses.getOrDefault(player.getUuid(), new ArrayList<>());
        
        NemesisData existingNemesis = findNemesisByMob(player.getUuid(), killer.getUuid());
        if (existingNemesis != null) {
            existingNemesis.incrementKillCount();
            existingNemesis.setLastKnownPlayerPos(player.getBlockPos(), 
                player.getWorld().getRegistryKey().getValue().toString());
            
            if (existingNemesis.getTraits().size() < configManager.getConfig().nemesis.maxTraits) {
                String newTrait = TraitRegistry.getRandomTraitId();
                if (newTrait != null) {
                    existingNemesis.addTrait(newTrait);
                    applyTraitsToMob(killer, existingNemesis);
                    ModUtils.sendChatMessage(player, 
                        "⚔ " + existingNemesis.getGeneratedName() + " grows stronger! (Kill #" + existingNemesis.getKillCount() + ")", 
                        Formatting.DARK_RED);
                }
            }
            return;
        }

        if (existing.size() >= maxNemesis) {
            existing.stream()
                .min(Comparator.comparingInt(NemesisData::getThreatLevel))
                .ifPresent(weakest -> {
                    existing.remove(weakest);
                    activeMobNemeses.remove(weakest.getMobUuid());
                });
        }

        String mobType = killer.getType().toString();
        String name = ModUtils.generateNemesisName();
        NemesisData nemesis = new NemesisData(killer.getUuid(), player.getUuid(), mobType, name);
        nemesis.setLastKnownPlayerPos(player.getBlockPos(), 
            player.getWorld().getRegistryKey().getValue().toString());
        
        existing.add(nemesis);
        playerNemeses.put(player.getUuid(), existing);
        activeMobNemeses.put(killer.getUuid(), nemesis);

        applyNemesisVisuals(killer, nemesis);

        ModUtils.sendChatMessage(player, 
            "☠ A new Nemesis rises: " + name + "!", 
            Formatting.DARK_RED);
        ModUtils.sendActionBar(player, 
            "Nemesis: " + name + " remembers your death...", 
            Formatting.RED);
    }

    private void handleNemesisDeath(MobEntity nemesisMob, Entity killer) {
        NemesisData nemesis = activeMobNemeses.remove(nemesisMob.getUuid());
        if (nemesis == null) return;

        nemesis.setActive(false);
        
        if (killer instanceof ServerPlayerEntity player && player.getUuid().equals(nemesis.getPlayerUuid())) {
            int xpReward = 50 + (nemesis.getThreatLevel() * 25);
            player.addExperience(xpReward);
            
            ModUtils.sendChatMessage(player, 
                "✓ You have defeated " + nemesis.getGeneratedName() + "! (+" + xpReward + " XP)", 
                Formatting.GOLD);
            
            ServerWorld world = (ServerWorld) nemesisMob.getWorld();
            ModUtils.spawnParticles(world, ParticleTypes.TOTEM_OF_UNDYING, 
                nemesisMob.getX(), nemesisMob.getY() + 1, nemesisMob.getZ(), 30);
        }

        if (configManager.getConfig().nemesis.respawnEnabled) {
            scheduleSuccessorNemesis(nemesis);
        }
    }

    private void scheduleSuccessorNemesis(NemesisData deadNemesis) {
    }

    public void applyNemesisVisuals(MobEntity mob, NemesisData nemesis) {
        mob.setCustomName(Text.literal(nemesis.getGeneratedName())
            .formatted(Formatting.DARK_RED, Formatting.BOLD));
        mob.setCustomNameVisible(true);
        
        mob.setPersistent();

        var healthAttr = mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (healthAttr != null) {
            double bonus = 1.0 + (nemesis.getKillCount() * 0.1);
            healthAttr.setBaseValue(healthAttr.getBaseValue() * bonus);
            mob.setHealth(mob.getMaxHealth());
        }

        var damageAttr = mob.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (damageAttr != null) {
            double bonus = 1.0 + (nemesis.getKillCount() * 0.05);
            damageAttr.setBaseValue(damageAttr.getBaseValue() * bonus);
        }

        applyTraitsToMob(mob, nemesis);
    }

    private void applyTraitsToMob(MobEntity mob, NemesisData nemesis) {
        TraitRegistry registry = RivalryAndTactics.getInstance().getTraitRegistry();
        for (String traitId : nemesis.getTraits()) {
            registry.applyTrait(mob, traitId, configManager.getConfig().nemesis.traitStrengthMultiplier);
        }
    }

    public void tick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            List<NemesisData> nemeses = playerNemeses.get(player.getUuid());
            if (nemeses == null) continue;

            for (NemesisData nemesis : nemeses) {
                if (!nemesis.isActive()) continue;
                
                nemesis.setLastKnownPlayerPos(player.getBlockPos(),
                    player.getWorld().getRegistryKey().getValue().toString());

                ServerWorld world = (ServerWorld) player.getWorld();
                ModUtils.findEntityByUUID(world, nemesis.getMobUuid()).ifPresent(mob -> {
                    double distance = mob.squaredDistanceTo(player);
                    if (distance < 64 * 64 && distance > 16 * 16) {
                        mob.getNavigation().startMovingTo(player, 1.2);
                    }
                    
                    if (world.getTime() % 40 == 0) {
                        ModUtils.spawnParticles(world, ParticleTypes.ANGRY_VILLAGER,
                            mob.getX(), mob.getY() + mob.getHeight() + 0.5, mob.getZ(), 1);
                    }
                });
            }
        }
    }

    private NemesisData findNemesisByMob(UUID playerUuid, UUID mobUuid) {
        List<NemesisData> nemeses = playerNemeses.get(playerUuid);
        if (nemeses == null) return null;
        return nemeses.stream()
            .filter(n -> n.getMobUuid().equals(mobUuid))
            .findFirst()
            .orElse(null);
    }

    public Optional<NemesisData> getNemesisForMob(UUID mobUuid) {
        return Optional.ofNullable(activeMobNemeses.get(mobUuid));
    }

    public List<NemesisData> getPlayerNemeses(UUID playerUuid) {
        return playerNemeses.getOrDefault(playerUuid, new ArrayList<>());
    }

    public boolean isNemesis(UUID mobUuid) {
        return activeMobNemeses.containsKey(mobUuid);
    }

    public void load() {
        if (saveFile == null || !saveFile.exists()) return;
        
        try {
            NbtCompound root = NbtIo.readCompressed(saveFile);
            NbtList playerList = root.getList("Players", 10);
            
            for (int i = 0; i < playerList.size(); i++) {
                NbtCompound playerNbt = playerList.getCompound(i);
                UUID playerUuid = playerNbt.getUuid("PlayerUuid");
                NbtList nemesisList = playerNbt.getList("Nemeses", 10);
                
                List<NemesisData> nemeses = new ArrayList<>();
                for (int j = 0; j < nemesisList.size(); j++) {
                    NemesisData nemesis = new NemesisData(nemesisList.getCompound(j));
                    nemeses.add(nemesis);
                    if (nemesis.isActive()) {
                        activeMobNemeses.put(nemesis.getMobUuid(), nemesis);
                    }
                }
                playerNemeses.put(playerUuid, nemeses);
            }
            RivalryAndTactics.LOGGER.info("Loaded nemesis data for {} players", playerNemeses.size());
        } catch (IOException e) {
            RivalryAndTactics.LOGGER.error("Failed to load nemesis data", e);
        }
    }

    public void save() {
        if (saveFile == null) return;
        
        try {
            NbtCompound root = new NbtCompound();
            NbtList playerList = new NbtList();
            
            for (Map.Entry<UUID, List<NemesisData>> entry : playerNemeses.entrySet()) {
                NbtCompound playerNbt = new NbtCompound();
                playerNbt.putUuid("PlayerUuid", entry.getKey());
                
                NbtList nemesisList = new NbtList();
                for (NemesisData nemesis : entry.getValue()) {
                    nemesisList.add(nemesis.toNbt());
                }
                playerNbt.put("Nemeses", nemesisList);
                playerList.add(playerNbt);
            }
            
            root.put("Players", playerList);
            NbtIo.writeCompressed(root, saveFile);
            RivalryAndTactics.LOGGER.info("Saved nemesis data");
        } catch (IOException e) {
            RivalryAndTactics.LOGGER.error("Failed to save nemesis data", e);
        }
    }
}
