package io.github.hectorcruz7629beep.imperio.enchantment;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.fml.ModList;

/** Optional, reflection-only Apotheosis bridge; Imperio remains loadable without Apotheosis. */
public final class ApotheosisSupport {
    private static final String HOOK_CLASS = "dev.shadowsoffire.apotheosis.ench.asm.EnchHooks";

    private ApotheosisSupport() {
    }

    /**
     * Returns the effective game maximum. Without Apotheosis the native
     * enchantment maximum is authoritative. With Apotheosis, its own hook
     * supplies the configured maximum, including its disabled-module fallback.
     */
    public static int getMaxLevel(Enchantment enchantment) {
        int nativeMaximum = Math.max(1, enchantment.getMaxLevel());
        if (!ModList.get().isLoaded("apotheosis")) {
            return nativeMaximum;
        }
        try {
            Class<?> hooks = Class.forName(HOOK_CLASS);
            Object value = hooks.getMethod("getMaxLevel", Enchantment.class).invoke(null, enchantment);
            if (value instanceof Number number && number.intValue() >= 1) {
                return number.intValue();
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // A missing or changed optional API must never prevent the base mod from loading.
        }
        return nativeMaximum;
    }
}
