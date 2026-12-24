package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Public item tags used to classify vanilla and modded equipment.
 * Datapacks can add external item IDs to these tags without a Java integration.
 * Built-in Minecraft item classes are also recognized as a safe fallback.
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

    // Common Forge tags provide a safe classification fallback for modded gear.
    public static final TagKey<Item> FORGE_SWORDS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/swords"));
    public static final TagKey<Item> FORGE_AXES = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/axes"));
    public static final TagKey<Item> FORGE_PICKAXES = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/pickaxes"));
    public static final TagKey<Item> FORGE_SHOVELS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/shovels"));
    public static final TagKey<Item> FORGE_HOES = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/hoes"));
    public static final TagKey<Item> FORGE_SHEARS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/shears"));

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
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return (tagsEnabled() && (stack.is(SWORDS) || stack.is(FORGE_SWORDS)
                || stack.is(HEAVY_WEAPONS) || stack.is(TRIDENTS)
                || stack.is(AXES) || stack.is(FORGE_AXES)))
                || stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem;
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return (tagsEnabled() && (stack.is(BOWS) || stack.is(CROSSBOWS)))
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem;
    }

    public static boolean isFishingRod(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && stack.is(FISHING_RODS))
                || stack.getItem() instanceof FishingRodItem);
    }

    public static boolean isTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return (tagsEnabled() && (stack.is(PICKAXES) || stack.is(FORGE_PICKAXES)
                || stack.is(AXES) || stack.is(FORGE_AXES) || stack.is(SHOVELS)
                || stack.is(FORGE_SHOVELS) || stack.is(HOES) || stack.is(FORGE_HOES)
                || stack.is(SHEARS) || stack.is(FORGE_SHEARS) || stack.is(FISHING_RODS)))
                || stack.getItem() instanceof PickaxeItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof ShovelItem
                || stack.getItem() instanceof HoeItem
                || stack.getItem() instanceof ShearsItem
                || stack.getItem() instanceof FishingRodItem;
    }

    public static boolean isArmor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return (tagsEnabled() && (stack.is(HELMETS) || stack.is(CHESTPLATES) || stack.is(LEGGINGS)
                || stack.is(BOOTS) || stack.is(ELYTRA) || stack.is(SHIELDS)))
                || stack.getItem() instanceof ArmorItem
                || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof ElytraItem;
    }

    /** Returns the built-in skill-tree family associated with an item. */
    public static String getTreeCategory(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }

        if ((tagsEnabled() && stack.is(TRIDENTS)) || stack.getItem() instanceof TridentItem) {
            return "trident";
        }

        // Specific equipment families are resolved before generic weapon/tool tags.
        // This prevents a vanilla axe from inheriting the sword or fishing-rod tree.
        if ((tagsEnabled() && stack.is(CROSSBOWS)) || stack.getItem() instanceof CrossbowItem) {
            return "crossbow";
        }
        if ((tagsEnabled() && stack.is(BOWS)) || stack.getItem() instanceof BowItem) {
            return "bow";
        }
        if ((tagsEnabled() && (stack.is(AXES) || stack.is(FORGE_AXES))) || stack.getItem() instanceof AxeItem) {
            return "axe";
        }
        if ((tagsEnabled() && (stack.is(SWORDS) || stack.is(FORGE_SWORDS))) || stack.getItem() instanceof SwordItem) {
            return "sword";
        }

        if ((tagsEnabled() && (stack.is(PICKAXES) || stack.is(FORGE_PICKAXES))) || stack.getItem() instanceof PickaxeItem) {
            return "pickaxe";
        }
        if ((tagsEnabled() && (stack.is(SHOVELS) || stack.is(FORGE_SHOVELS))) || stack.getItem() instanceof ShovelItem) {
            return "shovel";
        }
        if ((tagsEnabled() && (stack.is(HOES) || stack.is(FORGE_HOES))) || stack.getItem() instanceof HoeItem) {
            return "hoe";
        }
        if ((tagsEnabled() && (stack.is(SHEARS) || stack.is(FORGE_SHEARS))) || stack.getItem() instanceof ShearsItem) {
            return "shears";
        }
        if ((tagsEnabled() && stack.is(FISHING_RODS)) || stack.getItem() instanceof FishingRodItem) {
            return "fishing_rod";
        }

        if ((tagsEnabled() && stack.is(ELYTRA)) || stack.getItem() instanceof ElytraItem) {
            return "elytra";
        }
        if (tagsEnabled() && (stack.is(HELMETS) || stack.is(CHESTPLATES) || stack.is(LEGGINGS)
                || stack.is(BOOTS) || stack.is(SHIELDS))) {
            return "armor";
        }
        if (stack.getItem() instanceof ArmorItem || stack.getItem() instanceof ShieldItem) {
            return "armor";
        }

        // Curios accessories are a separate equipment family. They are resolved
        // only after ordinary gear so armor-like items keep their armor tree.
        if (isCuriosItem(stack)) {
            return "curios";
        }

        // Mo' Enchants supports Angel's Blessing on Totems of Undying. The
        // design catalog places that progression under the Armor family.
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            return "armor";
        }

        // Curios accessories are a separate equipment family. Resolve them
        // after ordinary equipment so armor-like items retain their armor tree.
        if (isCuriosItem(stack)) {
            return "curios";
        }

        // Backward-compatible catch-all for modded heavy tools that have not
        // declared a more specific datapack item profile or tag.
        if (tagsEnabled() && stack.is(HEAVY_WEAPONS)) {
            return "sword";
        }
        return null;
    }

    /** True for an item registered in any Curios equipment-slot item tag. */
    public static boolean isCuriosItem(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getTags().anyMatch(tag -> "curios".equals(tag.location().getNamespace()));
    }

    /** Detects Curios-slot items without creating a hard dependency on Curios classes. */
    public static boolean isCuriosItem(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getTags().anyMatch(tag -> "curios".equals(tag.location().getNamespace()));
    }

    public static boolean isSword(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(SWORDS) || stack.is(FORGE_SWORDS)))
                || stack.getItem() instanceof SwordItem);
    }

    public static boolean isAxe(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(AXES) || stack.is(FORGE_AXES)))
                || stack.getItem() instanceof AxeItem);
    }

    public static boolean isPickaxe(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(PICKAXES) || stack.is(FORGE_PICKAXES)))
                || stack.getItem() instanceof PickaxeItem);
    }

    public static boolean isShovel(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(SHOVELS) || stack.is(FORGE_SHOVELS)))
                || stack.getItem() instanceof ShovelItem);
    }

    public static boolean isHoe(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(HOES) || stack.is(FORGE_HOES)))
                || stack.getItem() instanceof HoeItem);
    }

    public static boolean isShears(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && ((tagsEnabled() && (stack.is(SHEARS) || stack.is(FORGE_SHEARS)))
                || stack.getItem() instanceof ShearsItem);
    }

    public static boolean isMasteryEligible(ItemStack stack) {
        return isMeleeWeapon(stack) || isRangedWeapon(stack) || isTool(stack)
                || isArmor(stack) || isCuriosItem(stack)
                || (stack != null && !stack.isEmpty() && stack.is(Items.TOTEM_OF_UNDYING));
    }
}
