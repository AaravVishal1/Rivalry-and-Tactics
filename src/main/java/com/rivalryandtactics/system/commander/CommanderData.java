package com.rivalryandtactics.system.commander;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CommanderData {
    private final UUID commanderUuid;
    private final List<UUID> subordinateUuids;
    private CommanderOrder currentOrder;
    private long lastOrderTime;
    private ServerPlayerEntity targetPlayer;
    private boolean isActive;

    public CommanderData(UUID commanderUuid) {
        this.commanderUuid = commanderUuid;
        this.subordinateUuids = new ArrayList<>();
        this.currentOrder = CommanderOrder.NONE;
        this.lastOrderTime = 0;
        this.isActive = true;
    }

    public UUID getCommanderUuid() {
        return commanderUuid;
    }

    public List<UUID> getSubordinateUuids() {
        return subordinateUuids;
    }

    public void addSubordinate(MobEntity mob) {
        if (!subordinateUuids.contains(mob.getUuid())) {
            subordinateUuids.add(mob.getUuid());
        }
    }

    public void removeSubordinate(UUID uuid) {
        subordinateUuids.remove(uuid);
    }

    public CommanderOrder getCurrentOrder() {
        return currentOrder;
    }

    public void setCurrentOrder(CommanderOrder order) {
        this.currentOrder = order;
        this.lastOrderTime = System.currentTimeMillis();
    }

    public long getLastOrderTime() {
        return lastOrderTime;
    }

    public boolean canIssueOrder(int cooldownTicks) {
        long cooldownMs = cooldownTicks * 50L;
        return System.currentTimeMillis() - lastOrderTime >= cooldownMs;
    }

    public ServerPlayerEntity getTargetPlayer() {
        return targetPlayer;
    }

    public void setTargetPlayer(ServerPlayerEntity player) {
        this.targetPlayer = player;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public int getGroupSize() {
        return subordinateUuids.size() + 1;
    }
}
