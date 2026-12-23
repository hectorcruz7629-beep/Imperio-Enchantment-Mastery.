package io.github.hectorcruz7629beep.imperio.enchantment;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.fml.ModList;

/** Optional, reflection-only Apotheosis bridge; Imperio remains loadable without Apotheosis. */
public final class ApotheosisSupport {
    private static final String HOOK_CLASS = "dev.shadowsoffire.apotheosis.ench.asm.EnchHooks";

    private ApotheosisSupport() {
    }

    public static int getMaxLevel(Enchantment enchantment, int configuredFallback) {
        int fallback = Math.max(1, Math.max(configuredFallback, enchantment.getMaxLevel()));
        if (!ModList.get().isLoaded("apotheosis")) {
            return fallback;
        }
        try {
            Class<?> hooks = Class.forName(HOOK_CLASS);
            Object value = hooks.getMethod("getMaxLevel", Enchantment.class).invoke(null, enchantment);
            if (value instanceof Number number) {
                return Math.max(fallback, number.intValue());
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // A missing or changed optional API must never prevent the base mod from loading.
        }
        return fallback;
    }
}
