package com.rivalryandtactics.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class ModUtils {
    private static final String[] NAME_PREFIXES = {
        "Krag", "Vorn", "Gruk", "Thax", "Zorn", "Mork", "Skal", "Brak", "Drek", "Fang",
        "Gorr", "Hask", "Jex", "Krull", "Lurk", "Nix", "Pox", "Razor", "Skarn", "Thorn",
        "Urg", "Vex", "Wrak", "Xul", "Yog", "Zek", "Ash", "Blitz", "Crag", "Doom"
    };

    private static final String[] NAME_SUFFIXES = {
        "the Bitter", "the Cruel", "Bonecrusher", "Shadowbane", "the Relentless",
        "Doomhowl", "the Merciless", "Skullsplitter", "the Vile", "Deathbringer",
        "the Fearsome", "Bloodfang", "the Wicked", "Soulrender", "the Grim",
        "Painbringer", "the Savage", "Nightstalker", "the Cursed", "Venomtooth"
    };

    public static String generateNemesisName() {
        String prefix = NAME_PREFIXES[(int) (Math.random() * NAME_PREFIXES.length)];
        String suffix = NAME_SUFFIXES[(int) (Math.random() * NAME_SUFFIXES.length)];
        return prefix + " " + suffix;
    }

    public static void sendActionBar(ServerPlayerEntity player, String message, Formatting color) {
        player.sendMessage(Text.literal(message).formatted(color), true);
    }

    public static void sendChatMessage(ServerPlayerEntity player, String message, Formatting color) {
        player.sendMessage(Text.literal(message).formatted(color), false);
    }

    public static void spawnParticles(ServerWorld world, ParticleEffect particle, double x, double y, double z, int count) {
        world.spawnParticles(particle, x, y, z, count, 0.5, 0.5, 0.5, 0.02);
    }

    public static List<MobEntity> getNearbyMobs(ServerWorld world, BlockPos center, double range) {
        Box box = new Box(center).expand(range);
        return world.getEntitiesByClass(MobEntity.class, box, entity -> entity.isAlive());
    }

    public static List<MobEntity> getNearbyMobsOfType(ServerWorld world, BlockPos center, double range, Class<? extends MobEntity> mobClass) {
        Box box = new Box(center).expand(range);
        return world.getEntitiesByClass(MobEntity.class, box, 
            entity -> entity.isAlive() && mobClass.isInstance(entity));
    }

    public static Optional<MobEntity> findEntityByUUID(ServerWorld world, UUID uuid) {
        for (Entity entity : world.iterateEntities()) {
            if (entity.getUuid().equals(uuid) && entity instanceof MobEntity mob) {
                return Optional.of(mob);
            }
        }
        return Optional.empty();
    }

    public static double getHealthPercentage(LivingEntity entity) {
        return entity.getHealth() / entity.getMaxHealth();
    }

    public static boolean isHostileMob(Entity entity) {
        return entity instanceof net.minecraft.entity.mob.HostileEntity;
    }

    public static NbtCompound createLocationNbt(BlockPos pos, String dimension) {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("x", pos.getX());
        nbt.putInt("y", pos.getY());
        nbt.putInt("z", pos.getZ());
        nbt.putString("dimension", dimension);
        return nbt;
    }

    public static BlockPos getPositionFromNbt(NbtCompound nbt) {
        return new BlockPos(nbt.getInt("x"), nbt.getInt("y"), nbt.getInt("z"));
    }

    public static String getDimensionFromNbt(NbtCompound nbt) {
        return nbt.getString("dimension");
    }

    public static int calculateGearTier(ServerPlayerEntity player) {
        int tier = 0;
        for (var stack : player.getArmorItems()) {
            if (!stack.isEmpty()) {
                String item = stack.getItem().toString().toLowerCase();
                if (item.contains("netherite")) tier += 4;
                else if (item.contains("diamond")) tier += 3;
                else if (item.contains("iron")) tier += 2;
                else if (item.contains("gold") || item.contains("chain")) tier += 1;
            }
        }
        var mainHand = player.getMainHandStack();
        if (!mainHand.isEmpty()) {
            String item = mainHand.getItem().toString().toLowerCase();
            if (item.contains("netherite")) tier += 4;
            else if (item.contains("diamond")) tier += 3;
            else if (item.contains("iron")) tier += 2;
        }
        return tier;
    }
}
