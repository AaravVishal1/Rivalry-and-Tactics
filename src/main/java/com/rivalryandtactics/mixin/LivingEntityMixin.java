package com.rivalryandtactics.mixin;

import com.rivalryandtactics.RivalryAndTactics;
import com.rivalryandtactics.system.elite.EliteMutationHandler;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "damage", at = @At("HEAD"))
    private void onDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        
        if (self.getWorld().isClient) return;
        if (!(self instanceof MobEntity mob)) return;

        RivalryAndTactics instance = RivalryAndTactics.getInstance();
        if (instance == null) return;

        boolean isCritical = source.getAttacker() instanceof ServerPlayerEntity player && 
            player.fallDistance > 0.0f && !player.isOnGround() && !player.hasVehicle();

        EliteMutationHandler eliteHandler = instance.getEliteMutationHandler();
        if (eliteHandler != null) {
            eliteHandler.onMobDamaged(mob, amount, isCritical);
        }
    }

    @Inject(method = "onDeath", at = @At("HEAD"))
    private void onDeath(DamageSource damageSource, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        
        if (self.getWorld().isClient) return;
        if (!(self instanceof MobEntity mob)) return;

        RivalryAndTactics instance = RivalryAndTactics.getInstance();
        if (instance == null) return;

        EliteMutationHandler eliteHandler = instance.getEliteMutationHandler();
        if (eliteHandler != null) {
            eliteHandler.onMobDeath(mob);
        }
    }

    @Inject(method = "applyDamage", at = @At("TAIL"))
    private void afterApplyDamage(DamageSource source, float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        
        if (self.getWorld().isClient) return;

        if (source.getAttacker() instanceof MobEntity attacker) {
            RivalryAndTactics instance = RivalryAndTactics.getInstance();
            if (instance == null) return;

            EliteMutationHandler eliteHandler = instance.getEliteMutationHandler();
            if (eliteHandler != null && eliteHandler.isElite(attacker.getUuid())) {
                eliteHandler.onMobAttack(attacker, self, amount);
            }
        }
    }
}
