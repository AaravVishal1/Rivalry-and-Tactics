package com.rivalryandtactics.system.commander;

public enum CommanderOrder {
    CHARGE,
    HOLD_POSITION,
    FLANK,
    FALLBACK,
    FOCUS_FIRE,
    NONE;

    public static CommanderOrder evaluateSituation(double commanderHealthPercent, double distanceToTarget, int groupSize) {
        if (commanderHealthPercent < 0.25) {
            return FALLBACK;
        }
        
        if (commanderHealthPercent < 0.5 && groupSize < 2) {
            return HOLD_POSITION;
        }
        
        if (distanceToTarget > 20 && groupSize >= 3) {
            return FLANK;
        }
        
        if (distanceToTarget < 10 && groupSize >= 2) {
            return FOCUS_FIRE;
        }
        
        if (distanceToTarget > 8 && commanderHealthPercent > 0.6) {
            return CHARGE;
        }
        
        return HOLD_POSITION;
    }
}
