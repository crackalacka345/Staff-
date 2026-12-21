package com.enchantsplus;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

/** Berserker, Last Stand, Second Chance, Thorns II+, Overcharge, Fortress. */
@EventBusSubscriber(modid = EnchantsPlus.MODID)
public class CombatHandler {
    private static final String SECOND_CHANCE_TAG = "enchantsplus_second_chance_ready_at";

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource source = event.getSource();

        // Berserker: more melee damage the lower the attacker's health is.
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            int lvl = Enchants.level(attacker.level(), attacker.getMainHandItem(), Enchants.BERSERKER);
            if (lvl > 0) {
                float missing = 1f - attacker.getHealth() / attacker.getMaxHealth();
                event.setAmount(event.getAmount() * (1f + 0.35f * lvl * missing));
            }
        }

        // Last Stand: damage reduction when 3+ hostile mobs are nearby.
        int lastStand = Enchants.armorTotal(victim, Enchants.LAST_STAND);
        if (lastStand > 0) {
            int enemies = victim.level().getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(6),
                    m -> m != victim && m instanceof Enemy && m.isAlive()).size();
            if (enemies >= 3) {
                float reduction = Math.min(0.6f, 0.02f * lastStand * (enemies - 1));
                event.setAmount(event.getAmount() * (1f - reduction));
            }
        }
    }

    /** Second Chance: runs after armor/enchant reductions so we know if the hit is really fatal. */
    @SubscribeEvent
    public static void onDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        float effectiveHealth = player.getHealth() + player.getAbsorptionAmount();
        if (event.getNewDamage() < effectiveHealth) return;

        int total = Enchants.armorTotal(player, Enchants.SECOND_CHANCE);
        if (total <= 0) return;

        long now = player.level().getGameTime();
        if (now < player.getPersistentData().getLong(SECOND_CHANCE_TAG)) return;
        if (player.getRandom().nextFloat() >= Math.min(0.75f, 0.1f * total)) return;

        event.setNewDamage(Math.max(0f, effectiveHealth - 1f));
        player.getPersistentData().putLong(SECOND_CHANCE_TAG, now + 1200); // 60s cooldown

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.2f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(),
                30, 0.4, 0.6, 0.4, 0.3);
        player.displayClientMessage(Component.literal("Second Chance!"), true);
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getNewDamage() <= 0) return;
        DamageSource source = event.getSource();

        // Overcharge: brief speed boost after being hurt.
        int overcharge = Enchants.armorTotal(victim, Enchants.OVERCHARGE);
        if (overcharge > 0) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                    Math.min(200, 60 + 20 * overcharge), Math.min(2, overcharge / 3), false, false, true));
        }

        // Thorns II+: stronger reflect, melee only, never re-triggers on thorns damage.
        int thorns = Enchants.armorTotal(victim, Enchants.THORNS_II);
        if (thorns > 0 && !source.is(DamageTypes.THORNS)
                && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            float damage = Math.min(20f, 1f + 1.5f * thorns);
            attacker.hurt(victim.damageSources().thorns(victim), damage);
        }
    }

    /** Fortress: less knockback taken. */
    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent event) {
        int total = Enchants.armorTotal(event.getEntity(), Enchants.FORTRESS);
        if (total > 0) {
            event.setStrength(event.getStrength() * Math.max(0.2f, 1f - 0.1f * total));
        }
    }
}
