package com.rivalryandtactics.mixin;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.system.adaptive.AdaptiveMemorySystem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {

    @Inject(method = "wakeUp(ZZ)V", at = @At("HEAD"))
    private void onWakeUp(boolean skipSleepTimer, boolean updateSleepingPlayers, CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;

        RivalryAndTactics instance = RivalryAndTactics.getInstance();
        if (instance == null) return;

        AdaptiveMemorySystem adaptiveSystem = instance.getAdaptiveMemorySystem();
        if (adaptiveSystem != null) {
            adaptiveSystem.onPlayerSleep(self);
        }
    }

    @Inject(method = "moveToWorld", at = @At("HEAD"))
    private void onChangeDimension(ServerWorld destination, CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;

        RivalryAndTactics instance = RivalryAndTactics.getInstance();
        if (instance == null) return;

        AdaptiveMemorySystem adaptiveSystem = instance.getAdaptiveMemorySystem();
        if (adaptiveSystem != null) {
            adaptiveSystem.onDimensionChange(self);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;

        if (self.getServer() == null) return;
        if (self.getServer().getTicks() % 100 != 0) return;

        if (self.isBlocking()) {
            RivalryAndTactics instance = RivalryAndTactics.getInstance();
            if (instance != null) {
                AdaptiveMemorySystem adaptiveSystem = instance.getAdaptiveMemorySystem();
                if (adaptiveSystem != null) {
                    adaptiveSystem.recordShieldBlock(self);
                }
            }
        }
    }
}
