package com.enchantsplus;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Client -> server packet sent when the player uses their extra mid-air jump. */
public record AirStep() implements CustomPacketPayload {
    public static final Type<AirStep> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EnchantsPlus.MODID, "air_step"));
    public static final StreamCodec<ByteBuf, AirStep> CODEC = StreamCodec.unit(new AirStep());

    /** Players who already used their air jump since last touching the ground. */
    public static final Set<UUID> USED = new HashSet<>();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AirStep payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            int lvl = Enchants.level(player.level(), player.getItemBySlot(EquipmentSlot.FEET), Enchants.AIR_STEP);
            if (lvl <= 0 || player.onGround() || player.isInWater() || player.onClimbable()
                    || player.getAbilities().flying || player.isFallFlying()) return;
            if (!USED.add(player.getUUID())) return;

            player.resetFallDistance();
            ServerLevel level = player.serverLevel();
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.6f);
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 8, 0.25, 0.05, 0.25, 0.02);
        });
    }

    @EventBusSubscriber(modid = EnchantsPlus.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("1");
            registrar.playToServer(TYPE, CODEC, AirStep::handle);
        }
    }
}
