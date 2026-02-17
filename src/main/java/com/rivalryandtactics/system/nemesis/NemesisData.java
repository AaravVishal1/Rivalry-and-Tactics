package com.rivalryandtactics.system.nemesis;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class NemesisData {
    private final UUID mobUuid;
    private final UUID playerUuid;
    private final String mobType;
    private final String generatedName;
    private int killCount;
    private final List<String> traits;
    private BlockPos lastKnownPlayerPos;
    private String lastKnownDimension;
    private long creationTime;
    private long lastSeenTime;
    private boolean isActive;

    public NemesisData(UUID mobUuid, UUID playerUuid, String mobType, String generatedName) {
        this.mobUuid = mobUuid;
        this.playerUuid = playerUuid;
        this.mobType = mobType;
        this.generatedName = generatedName;
        this.killCount = 1;
        this.traits = new ArrayList<>();
        this.creationTime = System.currentTimeMillis();
        this.lastSeenTime = System.currentTimeMillis();
        this.isActive = true;
    }

    public NemesisData(NbtCompound nbt) {
        this.mobUuid = nbt.getUuid("MobUuid");
        this.playerUuid = nbt.getUuid("PlayerUuid");
        this.mobType = nbt.getString("MobType");
        this.generatedName = nbt.getString("GeneratedName");
        this.killCount = nbt.getInt("KillCount");
        this.traits = new ArrayList<>();
        NbtList traitList = nbt.getList("Traits", 8);
        for (int i = 0; i < traitList.size(); i++) {
            this.traits.add(traitList.getString(i));
        }
        if (nbt.contains("LastKnownX")) {
            this.lastKnownPlayerPos = new BlockPos(
                nbt.getInt("LastKnownX"),
                nbt.getInt("LastKnownY"),
                nbt.getInt("LastKnownZ")
            );
            this.lastKnownDimension = nbt.getString("LastKnownDimension");
        }
        this.creationTime = nbt.getLong("CreationTime");
        this.lastSeenTime = nbt.getLong("LastSeenTime");
        this.isActive = nbt.getBoolean("IsActive");
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putUuid("MobUuid", mobUuid);
        nbt.putUuid("PlayerUuid", playerUuid);
        nbt.putString("MobType", mobType);
        nbt.putString("GeneratedName", generatedName);
        nbt.putInt("KillCount", killCount);
        
        NbtList traitList = new NbtList();
        for (String trait : traits) {
            traitList.add(NbtString.of(trait));
        }
        nbt.put("Traits", traitList);
        
        if (lastKnownPlayerPos != null) {
            nbt.putInt("LastKnownX", lastKnownPlayerPos.getX());
            nbt.putInt("LastKnownY", lastKnownPlayerPos.getY());
            nbt.putInt("LastKnownZ", lastKnownPlayerPos.getZ());
            nbt.putString("LastKnownDimension", lastKnownDimension != null ? lastKnownDimension : "");
        }
        nbt.putLong("CreationTime", creationTime);
        nbt.putLong("LastSeenTime", lastSeenTime);
        nbt.putBoolean("IsActive", isActive);
        return nbt;
    }

    public UUID getMobUuid() {
        return mobUuid;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getMobType() {
        return mobType;
    }

    public String getGeneratedName() {
        return generatedName;
    }

    public int getKillCount() {
        return killCount;
    }

    public void incrementKillCount() {
        this.killCount++;
        this.lastSeenTime = System.currentTimeMillis();
    }

    public List<String> getTraits() {
        return traits;
    }

    public void addTrait(String trait) {
        if (!traits.contains(trait)) {
            traits.add(trait);
        }
    }

    public BlockPos getLastKnownPlayerPos() {
        return lastKnownPlayerPos;
    }

    public void setLastKnownPlayerPos(BlockPos pos, String dimension) {
        this.lastKnownPlayerPos = pos;
        this.lastKnownDimension = dimension;
        this.lastSeenTime = System.currentTimeMillis();
    }

    public String getLastKnownDimension() {
        return lastKnownDimension;
    }

    public long getCreationTime() {
        return creationTime;
    }

    public long getLastSeenTime() {
        return lastSeenTime;
    }

    public void updateLastSeen() {
        this.lastSeenTime = System.currentTimeMillis();
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public int getThreatLevel() {
        return killCount + traits.size();
    }
}
