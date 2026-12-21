package com.enchantsplus;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(EnchantsPlus.MODID)
public class EnchantsPlus {
    public static final String MODID = "enchantsplus";

    public EnchantsPlus(IEventBus modBus) {
        // Enchantments are data-driven (see data/enchantsplus/enchantment).
        // All behaviour is attached through the event handler classes in this package.
    }
}
