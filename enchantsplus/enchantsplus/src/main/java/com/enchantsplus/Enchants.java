package com.enchantsplus;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

public final class Enchants {
    private Enchants() {}

    // Weapons
    public static final ResourceKey<Enchantment> BERSERKER = key("berserker");
    // Armor
    public static final ResourceKey<Enchantment> SECOND_CHANCE = key("second_chance");
    public static final ResourceKey<Enchantment> THORNS_II = key("thorns_ii");
    public static final ResourceKey<Enchantment> REGENERATION = key("regeneration");
    public static final ResourceKey<Enchantment> FORTRESS = key("fortress");
    public static final ResourceKey<Enchantment> OVERCHARGE = key("overcharge");
    public static final ResourceKey<Enchantment> LAST_STAND = key("last_stand");
    public static final ResourceKey<Enchantment> SOULBOUND = key("soulbound");
    // Boots (windrunner, phantom_walk, springstep are pure attribute enchants in JSON)
    public static final ResourceKey<Enchantment> AIR_STEP = key("air_step");
    public static final ResourceKey<Enchantment> EARTHQUAKE = key("earthquake");
    public static final ResourceKey<Enchantment> FROST_WALKER_III = key("frost_walker_iii");
    // Tools
    public static final ResourceKey<Enchantment> VEIN_MINER = key("vein_miner");
    public static final ResourceKey<Enchantment> MAGNETISM = key("magnetism");
    public static final ResourceKey<Enchantment> EXCAVATOR = key("excavator");
    public static final ResourceKey<Enchantment> LUMBERJACK = key("lumberjack");
    public static final ResourceKey<Enchantment> PROSPECTOR = key("prospector");
    public static final ResourceKey<Enchantment> AUTO_SMELT = key("auto_smelt");

    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT,
                ResourceLocation.fromNamespaceAndPath(EnchantsPlus.MODID, path));
    }

    /** Level of the given enchantment on a stack (0 if none). */
    public static int level(Level world, ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack.isEmpty() || !stack.isEnchanted()) return 0;
        return world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
                .orElse(0);
    }

    /** Sum of the enchantment's levels across all worn armor pieces. */
    public static int armorTotal(LivingEntity entity, ResourceKey<Enchantment> key) {
        int total = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                total += level(entity.level(), entity.getItemBySlot(slot), key);
            }
        }
        return total;
    }
}
