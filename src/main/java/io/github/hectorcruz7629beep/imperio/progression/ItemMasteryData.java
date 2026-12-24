package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import java.util.HashSet;
import java.util.Set;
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
    private static final int CURRENT_SCHEMA = 2;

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

    /** Current unspent mastery XP carried by this item. */
    public static boolean spendExperience(ItemStack stack, long amount) {
        if (stack.isEmpty() || amount < 0L) {
            return false;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null) {
            return amount == 0L;
        }
        long current = Math.max(0L, data.getLong(XP_KEY));
        if (current < amount) {
            return false;
        }
        data.putLong(XP_KEY, current - amount);
        return true;
    }

    public static boolean hasUnlockedNode(ItemStack stack, ResourceLocation nodeId) {
        if (stack.isEmpty() || nodeId == null) {
            return false;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null) {
            return false;
        }
        ListTag nodes = data.getList("unlocked_nodes", Tag.TAG_STRING);
        for (int index = 0; index < nodes.size(); index++) {
            if (nodeId.toString().equals(nodes.getString(index))) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> getUnlockedNodes(ItemStack stack) {
        Set<String> unlocked = new HashSet<>();
        if (stack.isEmpty()) {
            return unlocked;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null) {
            return unlocked;
        }
        ListTag nodes = data.getList("unlocked_nodes", Tag.TAG_STRING);
        for (int index = 0; index < nodes.size(); index++) {
            unlocked.add(nodes.getString(index));
        }
        return Set.copyOf(unlocked);
    }

    public static void unlockNode(ItemStack stack, ResourceLocation nodeId) {
        if (stack.isEmpty() || nodeId == null) {
            return;
        }
        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        ListTag nodes = data.getList("unlocked_nodes", Tag.TAG_STRING);
        String id = nodeId.toString();
        for (int index = 0; index < nodes.size(); index++) {
            if (id.equals(nodes.getString(index))) {
                return;
            }
        }
        nodes.add(StringTag.valueOf(id));
        data.put("unlocked_nodes", nodes);
        getOrCreateItemId(stack);
    }

    public static String getChosenChoice(ItemStack stack, ResourceLocation groupId) {
        if (stack.isEmpty() || groupId == null) {
            return null;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null || !data.contains("choice_groups", Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag choices = data.getCompound("choice_groups");
        return choices.contains(groupId.toString(), Tag.TAG_STRING)
                ? choices.getString(groupId.toString())
                : null;
    }

    /** Removes one node's progression without touching the item's general mastery XP. */
    public static void resetEnchantmentProgress(
            ItemStack stack, ResourceLocation nodeId, ResourceLocation enchantmentId,
            ResourceLocation choiceGroupId
    ) {
        if (stack.isEmpty() || nodeId == null) {
            return;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null) {
            return;
        }

        ListTag nodes = data.getList("unlocked_nodes", Tag.TAG_STRING);
        ListTag remaining = new ListTag();
        for (int index = 0; index < nodes.size(); index++) {
            String value = nodes.getString(index);
            if (!nodeId.toString().equals(value)) {
                remaining.add(StringTag.valueOf(value));
            }
        }
        data.put("unlocked_nodes", remaining);

        if (enchantmentId != null && data.contains("enchantment_caps", Tag.TAG_COMPOUND)) {
            CompoundTag caps = data.getCompound("enchantment_caps");
            caps.remove(enchantmentId.toString());
            data.put("enchantment_caps", caps);
        }

        if (choiceGroupId != null && data.contains("choice_groups", Tag.TAG_COMPOUND)) {
            CompoundTag choices = data.getCompound("choice_groups");
            if (nodeId.toString().equals(choices.getString(choiceGroupId.toString()))) {
                choices.remove(choiceGroupId.toString());
                data.put("choice_groups", choices);
            }
        }
    }

    public static void recordChoice(ItemStack stack, ResourceLocation groupId, ResourceLocation nodeId) {
        if (stack.isEmpty() || groupId == null || nodeId == null) {
            return;
        }
        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        CompoundTag choices = data.getCompound("choice_groups");
        choices.putString(groupId.toString(), nodeId.toString());
        data.put("choice_groups", choices);
        getOrCreateItemId(stack);
    }

    /** Highest enchantment rank this item has earned through its mastery tree. */
    public static int getEnchantmentCap(ItemStack stack, ResourceLocation enchantmentId) {
        if (stack.isEmpty() || enchantmentId == null) {
            return 0;
        }
        CompoundTag data = stack.getTagElement(ROOT);
        if (data == null || !data.contains("enchantment_caps", Tag.TAG_COMPOUND)) {
            return 0;
        }
        CompoundTag caps = data.getCompound("enchantment_caps");
        return Math.max(0, caps.getInt(enchantmentId.toString()));
    }

    /** Stores the item's earned rank; this never applies the real enchantment. */
    public static void setEnchantmentCap(ItemStack stack, ResourceLocation enchantmentId, int level) {
        if (stack.isEmpty() || enchantmentId == null || level < 0) {
            return;
        }
        CompoundTag data = stack.getOrCreateTagElement(ROOT);
        CompoundTag caps = data.getCompound("enchantment_caps");
        if (level == 0) {
            caps.remove(enchantmentId.toString());
        } else {
            caps.putInt(enchantmentId.toString(), level);
        }
        data.put("enchantment_caps", caps);
        getOrCreateItemId(stack);
    }

    private static CompoundTag getData(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getTagElement(ROOT);
    }
}
