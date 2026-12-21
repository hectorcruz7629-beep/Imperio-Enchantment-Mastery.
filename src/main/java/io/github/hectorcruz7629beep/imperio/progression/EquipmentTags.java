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
    public static final TagKey<Item> BOWS = create("weapons/bows");
    public static final TagKey<Item> CROSSBOWS = create("weapons/crossbows");

    public static final TagKey<Item> HELMETS = create("armor/helmets");
    public static final TagKey<Item> CHESTPLATES = create("armor/chestplates");
    public static final TagKey<Item> LEGGINGS = create("armor/leggings");
    public static final TagKey<Item> BOOTS = create("armor/boots");

    public static final TagKey<Item> PICKAXES = create("tools/pickaxes");
    public static final TagKey<Item> AXES = create("tools/axes");
    public static final TagKey<Item> SHOVELS = create("tools/shovels");
    public static final TagKey<Item> HOES = create("tools/hoes");

    private EquipmentTags() {
    }

    private static TagKey<Item> create(String path) {
        return TagKey.create(
                Registries.ITEM,
                new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, path)
        );
    }

    /**
     * True when the stack belongs to an Imperio equipment category tag.
     * The tag-based switch is controlled by the common server configuration.
     */
    public static boolean isMasteryEligible(ItemStack stack) {
        if (stack.isEmpty() || !ImperioConfig.COMMON.tagBasedEquipmentEnabled.get()) {
            return false;
        }

        return stack.is(SWORDS)
                || stack.is(HEAVY_WEAPONS)
                || stack.is(BOWS)
                || stack.is(CROSSBOWS)
                || stack.is(HELMETS)
                || stack.is(CHESTPLATES)
                || stack.is(LEGGINGS)
                || stack.is(BOOTS)
                || stack.is(PICKAXES)
                || stack.is(AXES)
                || stack.is(SHOVELS)
                || stack.is(HOES);
    }
}
