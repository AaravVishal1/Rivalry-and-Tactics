package com.rivalryandtactics.system.adaptive;

import java.util.EnumMap;
import java.util.Map;

public class PlayerCombatProfile {
    private final Map<CombatBehavior, Integer> behaviorCounts;
    private int totalEvents;
    private long lastUpdateTime;
    private int gearTier;
    private int recentKillCount;

    public PlayerCombatProfile() {
        this.behaviorCounts = new EnumMap<>(CombatBehavior.class);
        for (CombatBehavior behavior : CombatBehavior.values()) {
            behaviorCounts.put(behavior, 0);
        }
        this.totalEvents = 0;
        this.lastUpdateTime = System.currentTimeMillis();
        this.gearTier = 0;
        this.recentKillCount = 0;
    }

    public void recordBehavior(CombatBehavior behavior) {
        behaviorCounts.merge(behavior, 1, Integer::sum);
        totalEvents++;
        lastUpdateTime = System.currentTimeMillis();
    }

    public double getBehaviorFrequency(CombatBehavior behavior) {
        if (totalEvents == 0) return 0.0;
        return (double) behaviorCounts.getOrDefault(behavior, 0) / totalEvents;
    }

    public CombatBehavior getDominantBehavior() {
        CombatBehavior dominant = CombatBehavior.MELEE_DOMINANT;
        int maxCount = 0;
        
        for (Map.Entry<CombatBehavior, Integer> entry : behaviorCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                dominant = entry.getKey();
            }
        }
        return dominant;
    }

    public void decay(double factor) {
        for (CombatBehavior behavior : CombatBehavior.values()) {
            int current = behaviorCounts.get(behavior);
            behaviorCounts.put(behavior, (int) (current * factor));
        }
        totalEvents = (int) (totalEvents * factor);
        recentKillCount = (int) (recentKillCount * factor);
    }

    public void reset() {
        for (CombatBehavior behavior : CombatBehavior.values()) {
            behaviorCounts.put(behavior, 0);
        }
        totalEvents = 0;
    }

    public int getTotalEvents() {
        return totalEvents;
    }

    public long getLastUpdateTime() {
        return lastUpdateTime;
    }

    public int getGearTier() {
        return gearTier;
    }

    public void setGearTier(int gearTier) {
        this.gearTier = gearTier;
    }

    public int getRecentKillCount() {
        return recentKillCount;
    }

    public void incrementKillCount() {
        this.recentKillCount++;
        this.lastUpdateTime = System.currentTimeMillis();
    }

    public Map<CombatBehavior, Integer> getBehaviorCounts() {
        return new EnumMap<>(behaviorCounts);
    }
}
