package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Storage helpers for per-item mastery data.
 *
 * Data is written into a namespaced compound on the ItemStack itself, so normal
 * stack copying, saving and item transfer preserve the item's own progression.
 */
public final class ItemMasteryData {
    private static final String ROOT = ImperioEnchantmentMastery.MOD_ID;
    private static final String SCHEMA_KEY = "schema";
    private static final String LEVEL_KEY = "level";
    private static final String XP_KEY = "xp";
    private static final int CURRENT_SCHEMA = 1;

    private ItemMasteryData() {
    }

    public static int getLevel(ItemStack stack) {
        CompoundTag data = getData(stack);
        return data == null ? 1 : Math.max(1, data.getInt(LEVEL_KEY));
    }

    /**
     * Experience stored toward the next level, not lifetime accumulated XP.
     */
    public static long getExperience(ItemStack stack) {
        CompoundTag data = getData(stack);
        return data == null ? 0L : Math.max(0L, data.getLong(XP_KEY));
    }

    public static long getExperienceRequiredForNextLevel(ItemStack stack) {
        return getExperienceRequiredForLevel(getLevel(stack));
    }

    public static long getExperienceRequiredForLevel(int currentLevel) {
        int safeLevel = Math.max(1, currentLevel);
        return 100L + (long) (safeLevel - 1) * 25L;
    }

    /**
     * Adds mastery XP to this exact item. The caller decides when XP is earned;
     * server-side gameplay events will be added in a later milestone.
     *
     * @return true if at least one mastery level was gained.
     */
    public static boolean addExperience(ItemStack stack, long amount) {
        if (stack.isEmpty()
                || amount <= 0L
                || !ImperioConfig.COMMON.itemMasteryEnabled.get()
                || !EquipmentTags.isMasteryEligible(stack)) {
            return false;
        }

        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        int level = Math.max(1, data.contains(LEVEL_KEY) ? data.getInt(LEVEL_KEY) : 1);
        long xp = Math.max(0L, data.getLong(XP_KEY));
        long safeAmount = Math.min(amount, Long.MAX_VALUE - xp);
        xp += safeAmount;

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
        }

        data.putInt(SCHEMA_KEY, CURRENT_SCHEMA);
        data.putInt(LEVEL_KEY, level);
        data.putLong(XP_KEY, xp);
        return leveledUp;
    }

    private static CompoundTag getData(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return stack.getTagElement(ROOT);
    }
}
