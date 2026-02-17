package com.rivalryandtactics.system.elite;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.util.ModUtils;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class EliteMutationHandler {
    private final ConfigManager configManager;
    private final TraitRegistry traitRegistry;
    private final Map<UUID, EliteData> eliteMobs;
    private final Set<UUID> recentlyChecked;

    public EliteMutationHandler(ConfigManager configManager, TraitRegistry traitRegistry) {
        this.configManager = configManager;
        this.traitRegistry = traitRegistry;
        this.eliteMobs = new ConcurrentHashMap<>();
        this.recentlyChecked = ConcurrentHashMap.newKeySet();
    }

    public boolean tryMutate(MobEntity mob, boolean forced) {
        if (!configManager.getConfig().elite.enabled && !forced) return false;
        if (eliteMobs.containsKey(mob.getUuid())) return false;
        if (recentlyChecked.contains(mob.getUuid())) return false;

        recentlyChecked.add(mob.getUuid());

        double chance = configManager.getConfig().elite.mutationChance;
        if (!forced && Math.random() > chance) return false;

        int traitCount = 1 + (Math.random() < 0.3 ? 1 : 0);
        traitCount = Math.min(traitCount, configManager.getConfig().elite.maxTraits);

        List<String> traits = TraitRegistry.getRandomTraits(traitCount);
        
        EliteData data = new EliteData(mob.getUuid(), traits);
        eliteMobs.put(mob.getUuid(), data);

        applyEliteVisuals(mob, traits);

        if (mob.getWorld() instanceof ServerWorld world) {
            ModUtils.spawnParticles(world, ParticleTypes.SOUL_FIRE_FLAME,
                mob.getX(), mob.getY() + 1, mob.getZ(), 20);
        }

        RivalryAndTactics.LOGGER.debug("Mob {} mutated into Elite with traits: {}", 
            mob.getType().toString(), traits);

        return true;
    }

    private void applyEliteVisuals(MobEntity mob, List<String> traits) {
        StringBuilder nameBuilder = new StringBuilder("✦ Elite ");
        String typeName = mob.getType().getName().getString();
        nameBuilder.append(typeName);

        mob.setCustomName(Text.literal(nameBuilder.toString())
            .formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD));
        mob.setCustomNameVisible(true);

        double multiplier = configManager.getConfig().elite.statBoostMultiplier;
        traitRegistry.applyTraits(mob, traits, multiplier);

        if (!configManager.getConfig().elite.permanentElites) {
            mob.getCommandTags().add("rivalry_temporary_elite");
        }
    }

    public void onMobDamaged(MobEntity mob, float damage, boolean isCritical) {
        if (!configManager.getConfig().elite.enabled) return;
        if (eliteMobs.containsKey(mob.getUuid())) return;

        if (isCritical) {
            tryMutate(mob, false);
        }
    }

    public void onMobDeath(MobEntity mob) {
        EliteData data = eliteMobs.remove(mob.getUuid());
        if (data == null) return;

        if (data.getTraits().contains("shrapnel")) {
            handleShrapnelDeath(mob);
        }
    }

    private void handleShrapnelDeath(MobEntity mob) {
        if (!(mob.getWorld() instanceof ServerWorld world)) return;

        ModUtils.spawnParticles(world, ParticleTypes.EXPLOSION,
            mob.getX(), mob.getY() + 0.5, mob.getZ(), 5);

        List<net.minecraft.entity.LivingEntity> nearby = world.getEntitiesByClass(
            net.minecraft.entity.LivingEntity.class,
            mob.getBoundingBox().expand(3.0),
            e -> e != mob && e.isAlive()
        );

        for (var entity : nearby) {
            entity.damage(world.getDamageSources().explosion(mob, mob), 3.0f);
        }
    }

    public void onMobAttack(MobEntity mob, net.minecraft.entity.LivingEntity target, float damage) {
        EliteData data = eliteMobs.get(mob.getUuid());
        if (data == null) return;

        if (data.getTraits().contains("vampiric")) {
            float healAmount = damage * 0.2f;
            mob.heal(healAmount);
        }

        if (data.getTraits().contains("armorsunder") && target instanceof net.minecraft.entity.player.PlayerEntity player) {
            for (var stack : player.getArmorItems()) {
                if (!stack.isEmpty() && stack.isDamageable()) {
                    stack.damage(2, mob, e -> {});
                }
            }
        }
    }

    public void handleBerserkCheck(MobEntity mob) {
        EliteData data = eliteMobs.get(mob.getUuid());
        if (data == null || !data.getTraits().contains("berserk")) return;

        double healthPercent = ModUtils.getHealthPercentage(mob);
        if (healthPercent < 0.4 && !data.isBerserkActive()) {
            data.setBerserkActive(true);
            var attr = mob.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE);
            if (attr != null) {
                attr.addTemporaryModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(
                    UUID.fromString("b1e2r3s4-a5c6-t7i8-v9e0-d1a2m3a4g5e6"),
                    "Berserk Active Damage",
                    0.5,
                    net.minecraft.entity.attribute.EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                ));
            }

            if (mob.getWorld() instanceof ServerWorld world) {
                ModUtils.spawnParticles(world, ParticleTypes.ANGRY_VILLAGER,
                    mob.getX(), mob.getY() + mob.getHeight(), mob.getZ(), 5);
            }
        }
    }

    public void spawnHunterReinforcement(MobEntity hunter) {
        EliteData data = eliteMobs.get(hunter.getUuid());
        if (data == null || !data.getTraits().contains("hunter")) return;
        if (data.hasSpawnedReinforcement()) return;

        if (!(hunter.getWorld() instanceof ServerWorld world)) return;

        net.minecraft.entity.EntityType<?> type = hunter.getType();
        var reinforcement = type.create(world);
        if (reinforcement instanceof MobEntity mobReinforcement) {
            double offsetX = (Math.random() - 0.5) * 4;
            double offsetZ = (Math.random() - 0.5) * 4;
            mobReinforcement.setPos(hunter.getX() + offsetX, hunter.getY(), hunter.getZ() + offsetZ);
            world.spawnEntity(mobReinforcement);
            data.setSpawnedReinforcement(true);

            ModUtils.spawnParticles(world, ParticleTypes.SMOKE,
                mobReinforcement.getX(), mobReinforcement.getY() + 0.5, mobReinforcement.getZ(), 10);
        }
    }

    public boolean isElite(UUID mobUuid) {
        return eliteMobs.containsKey(mobUuid);
    }

    public Optional<EliteData> getEliteData(UUID mobUuid) {
        return Optional.ofNullable(eliteMobs.get(mobUuid));
    }

    public static class EliteData {
        private final UUID mobUuid;
        private final List<String> traits;
        private final long creationTime;
        private boolean berserkActive;
        private boolean spawnedReinforcement;

        public EliteData(UUID mobUuid, List<String> traits) {
            this.mobUuid = mobUuid;
            this.traits = new ArrayList<>(traits);
            this.creationTime = System.currentTimeMillis();
            this.berserkActive = false;
            this.spawnedReinforcement = false;
        }

        public UUID getMobUuid() {
            return mobUuid;
        }

        public List<String> getTraits() {
            return traits;
        }

        public long getCreationTime() {
            return creationTime;
        }

        public boolean isBerserkActive() {
            return berserkActive;
        }

        public void setBerserkActive(boolean active) {
            this.berserkActive = active;
        }

        public boolean hasSpawnedReinforcement() {
            return spawnedReinforcement;
        }

        public void setSpawnedReinforcement(boolean spawned) {
            this.spawnedReinforcement = spawned;
        }
    }
}
