package com.enchantsplus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Frost Walker III, Earthquake, and the server side of Air Step.
 * (Windrunner, Phantom Walk and Springstep are attribute enchants defined purely in JSON.)
 */
@EventBusSubscriber(modid = EnchantsPlus.MODID)
public class BootsHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        if (player.onGround()) AirStep.USED.remove(player.getUUID());

        // Frost Walker III
        int lvl = Enchants.level(player.level(), player.getItemBySlot(EquipmentSlot.FEET), Enchants.FROST_WALKER_III);
        if (lvl > 0 && player.onGround() && player.tickCount % 2 == 0) {
            freezeWater(player.serverLevel(), player, 3 + 2 * lvl);
        }
    }

    private static void freezeWater(ServerLevel level, Player player, int radius) {
        BlockState frosted = Blocks.FROSTED_ICE.defaultBlockState();
        BlockPos origin = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -1, -radius), origin.offset(radius, -1, radius))) {
            int dx = pos.getX() - origin.getX();
            int dz = pos.getZ() - origin.getZ();
            if (dx * dx + dz * dz > radius * radius) continue;
            if (!level.getBlockState(pos.above()).isAir()) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) == 0
                    && level.isUnobstructed(frosted, pos, CollisionContext.empty())) {
                BlockPos fixed = pos.immutable();
                level.setBlockAndUpdate(fixed, frosted);
                level.scheduleTick(fixed, Blocks.FROSTED_ICE, Mth.nextInt(player.getRandom(), 60, 120));
            }
        }
    }

    /** Earthquake: hard landings damage and knock back nearby entities. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        float distance = event.getDistance();
        if (distance < 3f) return;

        int lvl = Enchants.level(level, entity.getItemBySlot(EquipmentSlot.FEET), Enchants.EARTHQUAKE);
        if (lvl <= 0) return;

        double radius = 2 + lvl;
        float damage = Math.min(20f, (distance - 2f) * 0.5f * lvl);
        DamageSource source = entity instanceof Player p ? level.damageSources().playerAttack(p)
                : level.damageSources().mobAttack(entity);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, entity.getBoundingBox().inflate(radius, 1, radius),
                t -> t != entity && t.isAlive())) {
            if (target instanceof TamableAnimal pet && pet.isOwnedBy(entity)) continue;
            target.hurt(source, damage);
            target.knockback(0.8, entity.getX() - target.getX(), entity.getZ() - target.getZ());
        }

        BlockState ground = level.getBlockState(entity.blockPosition().below());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    entity.getX(), entity.getY() + 0.1, entity.getZ(), 40 + 10 * lvl, radius / 2, 0.1, radius / 2, 0.15);
        }
        level.playSound(null, entity.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 0.6f);
    }
}
