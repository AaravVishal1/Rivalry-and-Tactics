package com.rivalryandtactics.system.communication;

import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.util.ModUtils;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class MobCommunicationSystem {
    private final ConfigManager configManager;
    private final Map<UUID, Long> alertCooldowns;
    private final Map<UUID, AlertData> activeAlerts;

    public MobCommunicationSystem(ConfigManager configManager) {
        this.configManager = configManager;
        this.alertCooldowns = new ConcurrentHashMap<>();
        this.activeAlerts = new ConcurrentHashMap<>();
    }

    public void onMobDetectPlayer(MobEntity mob, ServerPlayerEntity player) {
        if (!configManager.getConfig().communication.enabled) return;
        if (!(mob instanceof HostileEntity)) return;

        UUID mobUuid = mob.getUuid();
        long currentTime = System.currentTimeMillis();
        long cooldownMs = (long) (configManager.getConfig().communication.alertCooldownSeconds * 1000);

        Long lastAlert = alertCooldowns.get(mobUuid);
        if (lastAlert != null && currentTime - lastAlert < cooldownMs) {
            return;
        }

        alertCooldowns.put(mobUuid, currentTime);
        emitAlert(mob, player);
    }

    private void emitAlert(MobEntity alerter, ServerPlayerEntity target) {
        if (!(alerter.getWorld() instanceof ServerWorld world)) return;

        int alertRange = configManager.getConfig().communication.alertRange;
        BlockPos alertPos = alerter.getBlockPos();

        ModUtils.spawnParticles(world, ParticleTypes.ANGRY_VILLAGER,
            alerter.getX(), alerter.getY() + alerter.getHeight() + 0.5, alerter.getZ(), 3);

        List<MobEntity> nearbyMobs = ModUtils.getNearbyMobs(world, alertPos, alertRange);
        nearbyMobs.removeIf(m -> m.getUuid().equals(alerter.getUuid()));
        nearbyMobs.removeIf(m -> !(m instanceof HostileEntity));

        int boostDuration = configManager.getConfig().communication.aggressionBoostDurationTicks;

        for (MobEntity mob : nearbyMobs) {
            applyAlertEffect(mob, target, boostDuration);
        }

        AlertData alert = new AlertData(alerter.getUuid(), target.getUuid(), alertPos, 
            System.currentTimeMillis() + (boostDuration * 50L));
        activeAlerts.put(alerter.getUuid(), alert);
    }

    private void applyAlertEffect(MobEntity mob, ServerPlayerEntity target, int durationTicks) {
        if (mob.getTarget() == null) {
            mob.setTarget(target);
        }

        mob.getCommandTags().add("rivalry_alerted");

        mob.getNavigation().startMovingTo(target, 1.15);
    }

    public void cleanupExpiredAlerts() {
        long currentTime = System.currentTimeMillis();
        activeAlerts.entrySet().removeIf(entry -> entry.getValue().expirationTime() < currentTime);
    }

    public boolean isMobAlerted(UUID mobUuid) {
        AlertData alert = activeAlerts.get(mobUuid);
        if (alert == null) return false;
        return alert.expirationTime() > System.currentTimeMillis();
    }

    public Optional<UUID> getAlertTarget(UUID mobUuid) {
        AlertData alert = activeAlerts.get(mobUuid);
        if (alert == null || alert.expirationTime() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(alert.targetPlayerUuid());
    }

    public record AlertData(
        UUID alerterUuid,
        UUID targetPlayerUuid,
        BlockPos alertPosition,
        long expirationTime
    ) {}
}
