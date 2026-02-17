package com.rivalryandtactics.system.elite;

import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.*;
import java.util.function.BiConsumer;

public class TraitRegistry {
    private static final Map<String, Trait> TRAITS = new LinkedHashMap<>();
    private static final List<String> TRAIT_IDS = new ArrayList<>();

    static {
        registerTrait(new Trait("berserk", "Berserk", Formatting.RED,
            "Increased damage when below 40% HP",
            (mob, multiplier) -> {
                var attr = mob.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
                if (attr != null) {
                    attr.addTemporaryModifier(new EntityAttributeModifier(
                        UUID.fromString("b1e2r3s4-e5r6-k7t8-r9a0-i1t2b3e4r5s6"),
                        "Berserk Damage",
                        0.3 * multiplier,
                        EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                    ));
                }
            }
        ));

        registerTrait(new Trait("stonehide", "Stonehide", Formatting.GRAY,
            "Reduced incoming damage",
            (mob, multiplier) -> {
                var attr = mob.getAttributeInstance(EntityAttributes.GENERIC_ARMOR);
                if (attr != null) {
                    attr.addTemporaryModifier(new EntityAttributeModifier(
                        UUID.fromString("s1t2o3n4-e5h6-i7d8-e9t0-r1a2i3t4s5h6"),
                        "Stonehide Armor",
                        4.0 * multiplier,
                        EntityAttributeModifier.Operation.ADDITION
                    ));
                }
            }
        ));

        registerTrait(new Trait("swift", "Swift", Formatting.AQUA,
            "Increased movement speed",
            (mob, multiplier) -> {
                var attr = mob.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
                if (attr != null) {
                    attr.addTemporaryModifier(new EntityAttributeModifier(
                        UUID.fromString("s1w2i3f4-t5t6-r7a8-i9t0-s1p2e3e4d5m6"),
                        "Swift Speed",
                        0.15 * multiplier,
                        EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                    ));
                }
            }
        ));

        registerTrait(new Trait("armorsunder", "Armorsunder", Formatting.DARK_GRAY,
            "Attacks reduce armor durability faster",
            (mob, multiplier) -> {
                mob.getCommandTags().add("rivalry_armorsunder");
            }
        ));

        registerTrait(new Trait("hunter", "Hunter", Formatting.DARK_GREEN,
            "Can summon reinforcements",
            (mob, multiplier) -> {
                mob.getCommandTags().add("rivalry_hunter");
            }
        ));

        registerTrait(new Trait("shrapnel", "Shrapnel", Formatting.GOLD,
            "Deals AoE damage on death",
            (mob, multiplier) -> {
                mob.getCommandTags().add("rivalry_shrapnel");
            }
        ));

        registerTrait(new Trait("vampiric", "Vampiric", Formatting.DARK_RED,
            "Heals on dealing damage",
            (mob, multiplier) -> {
                mob.getCommandTags().add("rivalry_vampiric");
            }
        ));

        registerTrait(new Trait("resilient", "Resilient", Formatting.GREEN,
            "Increased max health",
            (mob, multiplier) -> {
                var attr = mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
                if (attr != null) {
                    attr.addTemporaryModifier(new EntityAttributeModifier(
                        UUID.fromString("r1e2s3i4-l5i6-e7n8-t9h0-e1a2l3t4h5b6"),
                        "Resilient Health",
                        0.25 * multiplier,
                        EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                    ));
                    mob.setHealth(mob.getMaxHealth());
                }
            }
        ));

        registerTrait(new Trait("aggressive", "Aggressive", Formatting.DARK_PURPLE,
            "Increased attack speed and knockback resistance",
            (mob, multiplier) -> {
                var attr = mob.getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE);
                if (attr != null) {
                    attr.addTemporaryModifier(new EntityAttributeModifier(
                        UUID.fromString("a1g2g3r4-e5s6-s7i8-v9e0-k1n2o3c4k5r6"),
                        "Aggressive Knockback Resist",
                        0.3 * multiplier,
                        EntityAttributeModifier.Operation.ADDITION
                    ));
                }
            }
        ));

        registerTrait(new Trait("elusive", "Elusive", Formatting.LIGHT_PURPLE,
            "Harder to hit, faster when fleeing",
            (mob, multiplier) -> {
                mob.getCommandTags().add("rivalry_elusive");
            }
        ));
    }

    private static void registerTrait(Trait trait) {
        TRAITS.put(trait.id(), trait);
        TRAIT_IDS.add(trait.id());
    }

    public static String getRandomTraitId() {
        if (TRAIT_IDS.isEmpty()) return null;
        return TRAIT_IDS.get(new Random().nextInt(TRAIT_IDS.size()));
    }

    public static List<String> getRandomTraits(int count) {
        List<String> available = new ArrayList<>(TRAIT_IDS);
        Collections.shuffle(available);
        return available.subList(0, Math.min(count, available.size()));
    }

    public void applyTrait(MobEntity mob, String traitId, double multiplier) {
        Trait trait = TRAITS.get(traitId);
        if (trait == null) return;

        trait.applier().accept(mob, multiplier);

        if (mob.getCustomName() != null) {
            String currentName = mob.getCustomName().getString();
            if (!currentName.contains("[" + trait.displayName() + "]")) {
                mob.setCustomName(Text.literal(currentName + " [" + trait.displayName() + "]")
                    .formatted(trait.color()));
            }
        }

        if (mob.getWorld() instanceof ServerWorld world) {
            ParticleEffect particle = getTraitParticle(traitId);
            world.spawnParticles(particle, mob.getX(), mob.getY() + 1, mob.getZ(), 10, 0.5, 0.5, 0.5, 0.02);
        }
    }

    public void applyTraits(MobEntity mob, List<String> traitIds, double multiplier) {
        for (String traitId : traitIds) {
            applyTrait(mob, traitId, multiplier);
        }
    }

    private ParticleEffect getTraitParticle(String traitId) {
        return switch (traitId) {
            case "berserk" -> ParticleTypes.ANGRY_VILLAGER;
            case "stonehide" -> ParticleTypes.ASH;
            case "swift" -> ParticleTypes.CLOUD;
            case "vampiric" -> ParticleTypes.DAMAGE_INDICATOR;
            case "shrapnel" -> ParticleTypes.FLAME;
            case "hunter" -> ParticleTypes.HAPPY_VILLAGER;
            default -> ParticleTypes.ENCHANT;
        };
    }

    public Optional<Trait> getTrait(String id) {
        return Optional.ofNullable(TRAITS.get(id));
    }

    public Collection<Trait> getAllTraits() {
        return TRAITS.values();
    }

    public record Trait(
        String id,
        String displayName,
        Formatting color,
        String description,
        BiConsumer<MobEntity, Double> applier
    ) {}
}
