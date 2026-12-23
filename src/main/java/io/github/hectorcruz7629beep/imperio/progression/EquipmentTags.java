package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Public item tags used to classify vanilla and modded equipment.
 * Datapacks can add external item IDs to these tags without a Java integration.
 */
public final class EquipmentTags {
    public static final TagKey<Item> SWORDS = create("weapons/swords");
    public static final TagKey<Item> HEAVY_WEAPONS = create("weapons/heavy");
    public static final TagKey<Item> TRIDENTS = create("weapons/tridents");
    public static final TagKey<Item> BOWS = create("weapons/bows");
    public static final TagKey<Item> CROSSBOWS = create("weapons/crossbows");

    public static final TagKey<Item> HELMETS = create("armor/helmets");
    public static final TagKey<Item> CHESTPLATES = create("armor/chestplates");
    public static final TagKey<Item> LEGGINGS = create("armor/leggings");
    public static final TagKey<Item> BOOTS = create("armor/boots");
    public static final TagKey<Item> ELYTRA = create("armor/elytra");
    public static final TagKey<Item> SHIELDS = create("armor/shields");

    public static final TagKey<Item> PICKAXES = create("tools/pickaxes");
    public static final TagKey<Item> AXES = create("tools/axes");
    public static final TagKey<Item> SHOVELS = create("tools/shovels");
    public static final TagKey<Item> HOES = create("tools/hoes");
    public static final TagKey<Item> SHEARS = create("tools/shears");
    public static final TagKey<Item> FISHING_RODS = create("tools/fishing_rods");

    private EquipmentTags() {
    }

    private static TagKey<Item> create(String path) {
        return TagKey.create(
                Registries.ITEM,
                new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, path)
        );
    }

    private static boolean tagsEnabled() {
        return ImperioConfig.COMMON.tagBasedEquipmentEnabled.get();
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        return !stack.isEmpty() && tagsEnabled()
                && (stack.is(SWORDS)
                || stack.is(HEAVY_WEAPONS)
                || stack.is(TRIDENTS)
                || stack.is(AXES));
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        return !stack.isEmpty() && tagsEnabled()
                && (stack.is(BOWS) || stack.is(CROSSBOWS));
    }

    public static boolean isFishingRod(ItemStack stack) {
        return !stack.isEmpty() && tagsEnabled() && stack.is(FISHING_RODS);
    }

    public static boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && tagsEnabled()
                && (stack.is(PICKAXES)
                || stack.is(AXES)
                || stack.is(SHOVELS)
                || stack.is(HOES)
                || stack.is(SHEARS)
                || stack.is(FISHING_RODS));
    }

    public static boolean isArmor(ItemStack stack) {
        return !stack.isEmpty() && tagsEnabled()
                && (stack.is(HELMETS)
                || stack.is(CHESTPLATES)
                || stack.is(LEGGINGS)
                || stack.is(BOOTS)
                || stack.is(ELYTRA)
                || stack.is(SHIELDS));
    }

    /** Returns the built-in skill-tree family associated with an item. */
    public static String getTreeCategory(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !tagsEnabled()) {
            return null;
        }
        if (stack.is(SWORDS) || stack.is(HEAVY_WEAPONS) || stack.is(TRIDENTS)) {
            return "sword";
        }
        if (stack.is(BOWS) || stack.is(CROSSBOWS)) {
            return "bow";
        }
        if (stack.is(HELMETS) || stack.is(CHESTPLATES) || stack.is(LEGGINGS)
                || stack.is(BOOTS) || stack.is(ELYTRA) || stack.is(SHIELDS)) {
            return "armor";
        }
        if (stack.is(PICKAXES) || stack.is(AXES) || stack.is(SHOVELS)
                || stack.is(HOES) || stack.is(SHEARS) || stack.is(FISHING_RODS)) {
            return "tool";
        }
        return null;
    }

    public static boolean isMasteryEligible(ItemStack stack) {
        return isMeleeWeapon(stack) || isRangedWeapon(stack) || isTool(stack) || isArmor(stack);
    }
}
