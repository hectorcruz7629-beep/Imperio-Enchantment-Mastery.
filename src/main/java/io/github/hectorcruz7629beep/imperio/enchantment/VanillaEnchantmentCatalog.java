package io.github.hectorcruz7629beep.imperio.enchantment;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Vanilla-first access to the enchantments registered by Minecraft 1.20.1.
 *
 * Imperio does not reimplement vanilla enchantment mechanics. The game remains
 * responsible for damage, protection, mining, fishing, trident, bow and other
 * native effects; Imperio manages progression, visibility and application rules.
 *
 * The registry is queried instead of hardcoding Enchantment instances. This
 * also gives future compatibility adapters one consistent discovery surface.
 */
public final class VanillaEnchantmentCatalog {
    public static final String VANILLA_NAMESPACE = "minecraft";
    public static final int EXPECTED_VANILLA_ENCHANTMENT_COUNT = 39;

    private VanillaEnchantmentCatalog() {
    }

    /**
     * Returns every enchantment whose registry ID belongs to Minecraft.
     * For Forge 1.20.1 this should contain 39 vanilla enchantments.
     */
    public static List<Entry> getAll() {
        return ForgeRegistries.ENCHANTMENTS.getValues().stream()
                .map(enchantment -> {
                    ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
                    return id == null ? null : new Entry(id, enchantment);
                })
                .filter(entry -> entry != null
                        && VANILLA_NAMESPACE.equals(entry.id().getNamespace()))
                .sorted(Comparator.comparing(entry -> entry.id().toString()))
                .toList();
    }

    public static Optional<Entry> find(ResourceLocation id) {
        if (id == null || !VANILLA_NAMESPACE.equals(id.getNamespace())) {
            return Optional.empty();
        }

        Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(id);
        return enchantment == null
                ? Optional.empty()
                : Optional.of(new Entry(id, enchantment));
    }

    /**
     * Preserves Minecraft/Forge item acceptance rules. The item's own
     * canApplyAtEnchantingTable hook is respected, including modded item hooks.
     */
    public static boolean canApplyTo(ItemStack stack, Enchantment enchantment) {
        return stack != null
                && !stack.isEmpty()
                && enchantment != null
                && enchantment.canEnchant(stack)
                && stack.canApplyAtEnchantingTable(enchantment);
    }

    /**
     * Preserves the native mutual-exclusion rules of existing enchantments.
     */
    public static boolean isCompatibleWithCurrentEnchantments(
            ItemStack stack,
            Enchantment candidate
    ) {
        if (stack == null || stack.isEmpty() || candidate == null) {
            return false;
        }

        Map<Enchantment, Integer> current = EnchantmentHelper.getEnchantments(stack);
        for (Enchantment existing : current.keySet()) {
            if (existing != candidate
                    && (!candidate.isCompatibleWith(existing)
                    || !existing.isCompatibleWith(candidate))) {
                return false;
            }
        }
        return true;
    }

    public record Entry(ResourceLocation id, Enchantment enchantment) {
        public int maxLevel() {
            return enchantment.getMaxLevel();
        }

        public boolean isCurse() {
            return enchantment.isCurse();
        }

        public boolean isTreasureOnly() {
            return enchantment.isTreasureOnly();
        }

        public String translationKey() {
            return enchantment.getDescriptionId();
        }
    }
}
