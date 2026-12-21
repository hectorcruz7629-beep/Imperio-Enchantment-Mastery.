package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Storage helpers for per-item mastery data.
 *
 * Data is written into a namespaced compound on the ItemStack itself. A UUID
 * distinguishes two otherwise identical pieces of equipment once progression
 * begins, preventing them from merging into the same stack.
 */
public final class ItemMasteryData {
    private static final String ROOT = ImperioEnchantmentMastery.MOD_ID;
    private static final String SCHEMA_KEY = "schema";
    private static final String ITEM_ID_KEY = "item_id";
    private static final String LEVEL_KEY = "level";
    private static final String XP_KEY = "xp";
    private static final String XP_REMAINDER_KEY = "xp_remainder";
    private static final int CURRENT_SCHEMA = 1;

    private ItemMasteryData() {
    }

    /**
     * Assigns a persistent unique identity to a progressed ItemStack.
     * Copies of an ItemStack intentionally retain the same identity, as they
     * represent a copied item record; independently progressed items get
     * different identities.
     */
    public static UUID getOrCreateItemId(ItemStack stack) {
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Cannot assign mastery identity to an empty ItemStack.");
        }

        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        if (!data.hasUUID(ITEM_ID_KEY)) {
            data.putUUID(ITEM_ID_KEY, UUID.randomUUID());
        }
        data.putInt(SCHEMA_KEY, CURRENT_SCHEMA);
        return data.getUUID(ITEM_ID_KEY);
    }

    public static int getLevel(ItemStack stack) {
        CompoundTag data = getData(stack);
        return data == null ? 1 : Math.max(1, data.getInt(LEVEL_KEY));
    }

    /** Experience stored toward the next level, not lifetime accumulated XP. */
    public static long getExperience(ItemStack stack) {
        CompoundTag data = getData(stack);
        return data == null ? 0L : Math.max(0L, data.getLong(XP_KEY));
    }

    /** Fractional XP retained so multipliers below 1.0 do not lose progress. */
    public static double getFractionalExperience(ItemStack stack) {
        CompoundTag data = getData(stack);
        return data == null ? 0.0D : Math.max(0.0D, data.getDouble(XP_REMAINDER_KEY));
    }

    public static long getExperienceRequiredForNextLevel(ItemStack stack) {
        return getExperienceRequiredForLevel(getLevel(stack));
    }

    public static long getExperienceRequiredForLevel(int currentLevel) {
        int safeLevel = Math.max(1, currentLevel);
        return 100L + (long) (safeLevel - 1) * 25L;
    }

    /**
     * Adds action-specific base XP to this exact ItemStack. The global XP
     * multiplier is applied here; fractional results are retained between events.
     *
     * @return true if at least one mastery level was gained.
     */
    public static boolean addExperience(ItemStack stack, double baseAmount) {
        if (stack.isEmpty()
                || stack.getCount() != 1
                || !Double.isFinite(baseAmount)
                || baseAmount <= 0.0D
                || !ImperioConfig.COMMON.itemMasteryEnabled.get()
                || !EquipmentTags.isMasteryEligible(stack)) {
            return false;
        }

        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        getOrCreateItemId(stack);

        double multiplier = ImperioConfig.COMMON.itemXpMultiplier.get();
        double scaledAmount = baseAmount * multiplier + Math.max(0.0D, data.getDouble(XP_REMAINDER_KEY));
        if (!Double.isFinite(scaledAmount)) {
            scaledAmount = Long.MAX_VALUE;
        }

        long amount = scaledAmount >= Long.MAX_VALUE
                ? Long.MAX_VALUE
                : (long) Math.floor(scaledAmount);
        double remainder = scaledAmount >= Long.MAX_VALUE ? 0.0D : scaledAmount - amount;

        int level = Math.max(1, data.contains(LEVEL_KEY) ? data.getInt(LEVEL_KEY) : 1);
        long xp = Math.max(0L, data.getLong(XP_KEY));
        xp += Math.min(amount, Long.MAX_VALUE - xp);

        int maxLevel = ImperioConfig.COMMON.maxItemLevel.get();
        boolean leveledUp = false;

        while (level < maxLevel) {
            long required = getExperienceRequiredForLevel(level);
            if (xp < required) {
                break;
            }
            xp -= required;
            level++;
            leveledUp = true;
        }

        if (level >= maxLevel) {
            xp = 0L;
            remainder = 0.0D;
        }

        data.putInt(SCHEMA_KEY, CURRENT_SCHEMA);
        data.putInt(LEVEL_KEY, level);
        data.putLong(XP_KEY, xp);
        data.putDouble(XP_REMAINDER_KEY, remainder);
        return leveledUp;
    }

    private static CompoundTag getData(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getTagElement(ROOT);
    }
}
