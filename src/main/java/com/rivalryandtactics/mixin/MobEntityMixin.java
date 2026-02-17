package com.rivalryandtactics.mixin;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.system.communication.MobCommunicationSystem;
import com.rivalryandtactics.system.elite.EliteMutationHandler;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin {

    @Inject(method = "setTarget", at = @At("HEAD"))
    private void onSetTarget(LivingEntity target, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        
        if (target instanceof ServerPlayerEntity player && !self.getWorld().isClient) {
            RivalryAndTactics instance = RivalryAndTactics.getInstance();
            if (instance != null) {
                MobCommunicationSystem commSystem = instance.getMobCommunicationSystem();
                if (commSystem != null) {
                    commSystem.onMobDetectPlayer(self, player);
                }
            }
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        
        if (self.getWorld().isClient) return;
        if (self.getWorld().getTime() % 20 != 0) return;

        RivalryAndTactics instance = RivalryAndTactics.getInstance();
        if (instance == null) return;

        EliteMutationHandler eliteHandler = instance.getEliteMutationHandler();
        if (eliteHandler != null && eliteHandler.isElite(self.getUuid())) {
            eliteHandler.handleBerserkCheck(self);

            if (self.getTarget() != null && self.getHealth() < self.getMaxHealth() * 0.5) {
                eliteHandler.spawnHunterReinforcement(self);
            }
        }
    }
}
