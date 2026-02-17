package com.rivalryandtactics.system.commander;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.config.ConfigManager;
import com.rivalryandtactics.util.ModUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CommanderManager {
    private static final UUID COMMANDER_HEALTH_MODIFIER = UUID.fromString("a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d");
    
    private final ConfigManager configManager;
    private final Map<UUID, CommanderData> commanders;
    private final Map<UUID, UUID> mobToCommander;
    private final Set<UUID> recentlyLostCoordination;
    private MinecraftServer server;

    public CommanderManager(ConfigManager configManager) {
        this.configManager = configManager;
        this.commanders = new ConcurrentHashMap<>();
        this.mobToCommander = new ConcurrentHashMap<>();
        this.recentlyLostCoordination = ConcurrentHashMap.newKeySet();
        registerEvents();
    }

    private void registerEvents() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!configManager.getConfig().commander.enabled) return;
            if (!(entity instanceof HostileEntity mob)) return;
            
            tryPromoteToCommander(mob);
        });
    }

    public void initialize(MinecraftServer server) {
        this.server = server;
    }

    private void tryPromoteToCommander(MobEntity mob) {
        if (commanders.containsKey(mob.getUuid())) return;
        if (mobToCommander.containsKey(mob.getUuid())) return;

        double chance = configManager.getConfig().commander.spawnChance;
        if (Math.random() > chance) return;

        ServerWorld world = (ServerWorld) mob.getWorld();
        int commandRange = configManager.getConfig().commander.commandRange;
        
        List<MobEntity> nearbyMobs = ModUtils.getNearbyMobs(world, mob.getBlockPos(), commandRange);
        nearbyMobs.removeIf(m -> m.getUuid().equals(mob.getUuid()));
        nearbyMobs.removeIf(m -> commanders.containsKey(m.getUuid()));
        nearbyMobs.removeIf(m -> !m.getType().equals(mob.getType()));
        
        if (nearbyMobs.size() < 2) return;

        MobEntity bestCandidate = mob;
        for (MobEntity candidate : nearbyMobs) {
            if (candidate.getHealth() > bestCandidate.getHealth()) {
                bestCandidate = candidate;
            }
        }

        promoteToCommander(bestCandidate, nearbyMobs);
    }

    private void promoteToCommander(MobEntity commander, List<MobEntity> subordinates) {
        CommanderData data = new CommanderData(commander.getUuid());
        
        for (MobEntity sub : subordinates) {
            if (!sub.getUuid().equals(commander.getUuid())) {
                data.addSubordinate(sub);
                mobToCommander.put(sub.getUuid(), commander.getUuid());
            }
        }

        commanders.put(commander.getUuid(), data);
        applyCommanderVisuals(commander);

        RivalryAndTactics.LOGGER.debug("Commander promoted with {} subordinates", subordinates.size());
    }

    private void applyCommanderVisuals(MobEntity commander) {
        commander.setCustomName(Text.literal("★ Commander")
            .formatted(Formatting.GOLD, Formatting.BOLD));
        commander.setCustomNameVisible(true);

        var healthAttr = commander.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (healthAttr != null) {
            double bonus = configManager.getConfig().commander.healthBonus;
            healthAttr.addTemporaryModifier(new EntityAttributeModifier(
                COMMANDER_HEALTH_MODIFIER,
                "Commander Health Bonus",
                bonus,
                EntityAttributeModifier.Operation.MULTIPLY_TOTAL
            ));
            commander.setHealth(commander.getMaxHealth());
        }
    }

    public void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, CommanderData>> iterator = commanders.entrySet().iterator();
        
        while (iterator.hasNext()) {
            Map.Entry<UUID, CommanderData> entry = iterator.next();
            CommanderData data = entry.getValue();
            
            if (!data.isActive()) {
                cleanupCommander(data);
                iterator.remove();
                continue;
            }

            MobEntity commander = findCommanderEntity(data.getCommanderUuid());
            if (commander == null || !commander.isAlive()) {
                handleCommanderDeath(data);
                iterator.remove();
                continue;
            }

            updateCommanderBehavior(commander, data);
        }

        cleanupLostCoordination();
    }

    private MobEntity findCommanderEntity(UUID uuid) {
        if (server == null) return null;
        for (ServerWorld world : server.getWorlds()) {
            Optional<MobEntity> mob = ModUtils.findEntityByUUID(world, uuid);
            if (mob.isPresent()) return mob.get();
        }
        return null;
    }

    private void updateCommanderBehavior(MobEntity commander, CommanderData data) {
        ServerWorld world = (ServerWorld) commander.getWorld();
        int commandRange = configManager.getConfig().commander.commandRange;

        PlayerEntity player = world.getClosestPlayer(
            commander.getX(), commander.getY(), commander.getZ(), 
            commandRange * 2, false
        );
        ServerPlayerEntity nearestPlayer = player instanceof ServerPlayerEntity ? (ServerPlayerEntity) player : null;

        if (nearestPlayer == null) return;

        data.setTargetPlayer(nearestPlayer);

        if (!data.canIssueOrder(configManager.getConfig().commander.orderCooldownTicks)) {
            return;
        }

        double healthPercent = ModUtils.getHealthPercentage(commander);
        double distance = commander.distanceTo(nearestPlayer);
        int groupSize = countAliveSubordinates(data, world);

        CommanderOrder newOrder = CommanderOrder.evaluateSituation(healthPercent, distance, groupSize);
        
        if (newOrder != data.getCurrentOrder()) {
            data.setCurrentOrder(newOrder);
            issueOrder(commander, data, newOrder, nearestPlayer, world);
        }
    }

    private int countAliveSubordinates(CommanderData data, ServerWorld world) {
        int count = 0;
        Iterator<UUID> iterator = data.getSubordinateUuids().iterator();
        while (iterator.hasNext()) {
            UUID uuid = iterator.next();
            Optional<MobEntity> mob = ModUtils.findEntityByUUID(world, uuid);
            if (mob.isPresent() && mob.get().isAlive()) {
                count++;
            } else {
                iterator.remove();
                mobToCommander.remove(uuid);
            }
        }
        return count;
    }

    private void issueOrder(MobEntity commander, CommanderData data, CommanderOrder order, 
                           ServerPlayerEntity target, ServerWorld world) {
        ModUtils.spawnParticles(world, ParticleTypes.FLASH,
            commander.getX(), commander.getY() + commander.getHeight() + 0.5, commander.getZ(), 1);

        for (UUID subUuid : data.getSubordinateUuids()) {
            ModUtils.findEntityByUUID(world, subUuid).ifPresent(sub -> {
                executeOrder(sub, order, target, commander);
            });
        }

        executeOrder(commander, order, target, commander);
    }

    private void executeOrder(MobEntity mob, CommanderOrder order, ServerPlayerEntity target, MobEntity commander) {
        switch (order) {
            case CHARGE -> {
                mob.setTarget(target);
                mob.getNavigation().startMovingTo(target, 1.4);
            }
            case HOLD_POSITION -> {
                mob.getNavigation().stop();
                mob.setTarget(target);
            }
            case FLANK -> {
                Vec3d flankPos = calculateFlankPosition(mob, target);
                mob.getNavigation().startMovingTo(flankPos.x, flankPos.y, flankPos.z, 1.2);
                mob.setTarget(target);
            }
            case FALLBACK -> {
                Vec3d retreatPos = calculateRetreatPosition(mob, target);
                mob.getNavigation().startMovingTo(retreatPos.x, retreatPos.y, retreatPos.z, 1.3);
            }
            case FOCUS_FIRE -> {
                mob.setTarget(target);
                mob.getNavigation().startMovingTo(target, 1.1);
            }
            case NONE -> {
            }
        }
    }

    private Vec3d calculateFlankPosition(MobEntity mob, ServerPlayerEntity target) {
        Vec3d toTarget = target.getPos().subtract(mob.getPos()).normalize();
        Vec3d perpendicular = new Vec3d(-toTarget.z, 0, toTarget.x);
        
        double offset = Math.random() > 0.5 ? 8 : -8;
        return target.getPos().add(perpendicular.multiply(offset));
    }

    private Vec3d calculateRetreatPosition(MobEntity mob, ServerPlayerEntity target) {
        Vec3d awayFromTarget = mob.getPos().subtract(target.getPos()).normalize();
        return mob.getPos().add(awayFromTarget.multiply(10));
    }

    private void handleCommanderDeath(CommanderData data) {
        data.setActive(false);

        for (UUID subUuid : data.getSubordinateUuids()) {
            recentlyLostCoordination.add(subUuid);
            mobToCommander.remove(subUuid);
        }

        if (server != null) {
            for (ServerWorld world : server.getWorlds()) {
                for (UUID subUuid : data.getSubordinateUuids()) {
                    ModUtils.findEntityByUUID(world, subUuid).ifPresent(mob -> {
                        mob.getNavigation().stop();
                    });
                }
            }
        }

        RivalryAndTactics.LOGGER.debug("Commander died, {} subordinates lost coordination", 
            data.getSubordinateUuids().size());
    }

    private void cleanupCommander(CommanderData data) {
        for (UUID subUuid : data.getSubordinateUuids()) {
            mobToCommander.remove(subUuid);
        }
    }

    private void cleanupLostCoordination() {
    }

    public boolean isCommander(UUID mobUuid) {
        return commanders.containsKey(mobUuid);
    }

    public boolean hasCommander(UUID mobUuid) {
        return mobToCommander.containsKey(mobUuid);
    }

    public boolean hasLostCoordination(UUID mobUuid) {
        return recentlyLostCoordination.contains(mobUuid);
    }

    public Optional<CommanderData> getCommanderData(UUID commanderUuid) {
        return Optional.ofNullable(commanders.get(commanderUuid));
    }

    public Optional<CommanderOrder> getCurrentOrder(UUID mobUuid) {
        UUID commanderUuid = mobToCommander.get(mobUuid);
        if (commanderUuid == null) return Optional.empty();
        
        CommanderData data = commanders.get(commanderUuid);
        if (data == null) return Optional.empty();
        
        return Optional.of(data.getCurrentOrder());
    }
}
