package com.enchantsplus;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Regeneration and Soulbound. */
@EventBusSubscriber(modid = EnchantsPlus.MODID)
public class ArmorHandler {
    /** Worn armor (by armor-list index) that survives the player's death. */
    private static final Map<UUID, Map<Integer, ItemStack>> KEPT = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int total = Enchants.armorTotal(player, Enchants.REGENERATION);
        if (total <= 0 || player.getHealth() >= player.getMaxHealth()) return;
        int interval = Math.max(20, 200 / total);
        if (player.tickCount % interval == 0) {
            player.heal(1f);
        }
    }

    // ---- Soulbound ----

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        Map<Integer, ItemStack> saved = new HashMap<>();
        NonNullList<ItemStack> armor = player.getInventory().armor;
        for (int i = 0; i < armor.size(); i++) {
            if (Enchants.level(player.level(), armor.get(i), Enchants.SOULBOUND) > 0) {
                saved.put(i, armor.get(i).copy());
            }
        }
        if (!saved.isEmpty()) KEPT.put(player.getUUID(), saved);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Map<Integer, ItemStack> saved = KEPT.get(player.getUUID());
        if (saved == null) return;
        // Remove exactly one matching drop per saved piece so they don't get duplicated.
        for (ItemStack keep : saved.values()) {
            Iterator<ItemEntity> it = event.getDrops().iterator();
            while (it.hasNext()) {
                if (ItemStack.matches(it.next().getItem(), keep)) {
                    it.remove();
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        Map<Integer, ItemStack> saved = KEPT.remove(event.getEntity().getUUID());
        if (saved == null) return;
        NonNullList<ItemStack> armor = event.getEntity().getInventory().armor;
        saved.forEach((slot, stack) -> armor.set(slot, stack));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        KEPT.remove(event.getEntity().getUUID());
    }
}
