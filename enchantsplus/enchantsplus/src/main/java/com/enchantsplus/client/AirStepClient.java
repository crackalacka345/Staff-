package com.enchantsplus.client;

import com.enchantsplus.AirStep;
import com.enchantsplus.Enchants;
import com.enchantsplus.EnchantsPlus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Detects a second jump-key press in mid-air and applies the extra jump locally. */
@EventBusSubscriber(modid = EnchantsPlus.MODID, value = Dist.CLIENT)
public class AirStepClient {
    private static boolean wasJumpDown;
    private static boolean wasOnGround;
    private static boolean used;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        boolean jumpDown = mc.options.keyJump.isDown() && mc.screen == null;
        boolean onGround = player.onGround();

        if (onGround || player.isInWater() || player.onClimbable()) used = false;

        boolean freshPress = jumpDown && !wasJumpDown;
        // !wasOnGround ignores the normal jump that just left the ground this tick.
        if (freshPress && !onGround && !wasOnGround && !used
                && !player.getAbilities().flying && !player.isFallFlying()
                && !player.isInWater() && !player.onClimbable()
                && Enchants.level(player.level(), player.getItemBySlot(EquipmentSlot.FEET), Enchants.AIR_STEP) > 0) {
            used = true;
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, 0.5, motion.z);
            player.resetFallDistance();
            PacketDistributor.sendToServer(new AirStep());
        }

        wasJumpDown = jumpDown;
        wasOnGround = onGround;
    }
}
