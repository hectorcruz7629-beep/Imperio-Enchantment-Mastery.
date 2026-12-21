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

    /**
     * Applies or upgrades an enchantment using Minecraft's native enchantment
     * storage. Callers must verify the player's node unlock before invoking it.
     */
    public static ApplyResult applyToItem(ItemStack stack, Enchantment enchantment, int level) {
        if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
            return ApplyResult.INVALID_ITEM_STACK;
        }
        if (enchantment == null || level < 1 || level > enchantment.getMaxLevel()) {
            return ApplyResult.INVALID_LEVEL;
        }
        if (!canApplyTo(stack, enchantment)) {
            return ApplyResult.NOT_ALLOWED_ON_ITEM;
        }

        Map<Enchantment, Integer> current = EnchantmentHelper.getEnchantments(stack);
        int existingLevel = current.getOrDefault(enchantment, 0);
        if (existingLevel >= level) {
            return ApplyResult.ALREADY_AT_OR_ABOVE_LEVEL;
        }

        for (Enchantment existing : current.keySet()) {
            if (existing != enchantment
                    && (!enchantment.isCompatibleWith(existing)
                    || !existing.isCompatibleWith(enchantment))) {
                return ApplyResult.INCOMPATIBLE_WITH_EXISTING_ENCHANTMENT;
            }
        }

        current.put(enchantment, level);
        EnchantmentHelper.setEnchantments(current, stack);
        return ApplyResult.APPLIED;
    }

    public enum ApplyResult {
        APPLIED,
        INVALID_ITEM_STACK,
        INVALID_LEVEL,
        NOT_ALLOWED_ON_ITEM,
        ALREADY_AT_OR_ABOVE_LEVEL,
        INCOMPATIBLE_WITH_EXISTING_ENCHANTMENT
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
