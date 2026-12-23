package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.enchantment.VanillaEnchantmentCatalog;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-authoritative validation and purchase logic for skill-tree nodes. */
public final class SkillTreeProgression {
    private SkillTreeProgression() {
    }

    public static String unlockNode(ServerPlayer player, ResourceLocation treeId, ResourceLocation nodeId) {
        if (player == null) {
            return "message.imperio_enchantment_mastery.unlock.failed";
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.getCount() != 1) {
            return "message.imperio_enchantment_mastery.unlock.invalid_item";
        }

        String category = EquipmentTags.getTreeCategory(stack);
        if (category == null || !treeId.equals(new ResourceLocation("imperio_enchantment_mastery", category))) {
            return "message.imperio_enchantment_mastery.unlock.wrong_tree";
        }

        SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
        if (tree == null) {
            return "message.imperio_enchantment_mastery.unlock.tree_missing";
        }

        JsonObject node = tree.nodes().get(nodeId);
        if (node == null) {
            return "message.imperio_enchantment_mastery.unlock.node_missing";
        }

        if (ItemMasteryData.hasUnlockedNode(stack, nodeId)) {
            return "message.imperio_enchantment_mastery.unlock.already";
        }

        int requiredLevel = node.getAsJsonObject("cost").get("mastery_level").getAsInt();
        long requiredXp = node.getAsJsonObject("cost").get("mastery_xp").getAsLong();
        if (ItemMasteryData.getLevel(stack) < requiredLevel) {
            return "message.imperio_enchantment_mastery.unlock.level";
        }
        if (ItemMasteryData.getExperience(stack) < requiredXp) {
            return "message.imperio_enchantment_mastery.unlock.xp";
        }

        String requirementFailure = checkRequirements(player, stack, node);
        if (requirementFailure != null) {
            return requirementFailure;
        }

        String kind = node.get("kind").getAsString();
        if ("exclusive".equals(kind) || "special".equals(kind)) {
            ResourceLocation group = ResourceLocation.tryParse(node.get("choice_group").getAsString());
            if (group == null) {
                return "message.imperio_enchantment_mastery.unlock.failed";
            }
            String chosen = ItemMasteryData.getChosenChoice(stack, group);
            if (chosen != null && !chosen.equals(nodeId.toString())) {
                return "message.imperio_enchantment_mastery.unlock.choice_locked";
            }
        }

        String effectFailure = applyNodeEffects(stack, node);
        if (effectFailure != null) {
            return effectFailure;
        }

        if (!ItemMasteryData.spendExperience(stack, requiredXp)) {
            return "message.imperio_enchantment_mastery.unlock.xp";
        }

        ItemMasteryData.unlockNode(stack, nodeId);
        if ("exclusive".equals(kind) || "special".equals(kind)) {
            ItemMasteryData.recordChoice(
                    stack,
                    ResourceLocation.tryParse(node.get("choice_group").getAsString()),
                    nodeId
            );
        }

        return "message.imperio_enchantment_mastery.unlock.success";
    }

    private static String checkRequirements(ServerPlayer player, ItemStack stack, JsonObject node) {
        JsonArray requirements = node.has("requirements") ? node.getAsJsonArray("requirements") : new JsonArray();
        for (JsonElement element : requirements) {
            if (!element.isJsonObject()) {
                return "message.imperio_enchantment_mastery.unlock.requirement";
            }

            JsonObject requirement = element.getAsJsonObject();
            String type = requirement.get("type").getAsString();
            switch (type) {
                case "node_unlocked" -> {
                    ResourceLocation required = ResourceLocation.tryParse(requirement.get("node").getAsString());
                    if (required == null || !ItemMasteryData.hasUnlockedNode(stack, required)) {
                        return "message.imperio_enchantment_mastery.unlock.requirement";
                    }
                }
                case "player_level" -> {
                    int level = requirement.has("level") ? requirement.get("level").getAsInt() : 0;
                    if (player.experienceLevel < level) {
                        return "message.imperio_enchantment_mastery.unlock.player_level";
                    }
                }
                case "item" -> {
                    ResourceLocation itemId = ResourceLocation.tryParse(requirement.get("item").getAsString());
                    if (itemId == null || !itemId.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()))) {
                        return "message.imperio_enchantment_mastery.unlock.requirement";
                    }
                }
                case "item_tag" -> {
                    ResourceLocation tagId = ResourceLocation.tryParse(requirement.get("tag").getAsString());
                    if (tagId == null || !stack.is(TagKey.create(Registries.ITEM, tagId))) {
                        return "message.imperio_enchantment_mastery.unlock.requirement";
                    }
                }
                default -> {
                    // Boss/world progression is deliberately locked until its dedicated data system exists.
                    return "message.imperio_enchantment_mastery.unlock.requirement";
                }
            }
        }
        return null;
    }

    private static String applyNodeEffects(ItemStack stack, JsonObject node) {
        JsonArray effects = node.has("effects") ? node.getAsJsonArray("effects") : new JsonArray();
        for (JsonElement element : effects) {
            if (!element.isJsonObject()) {
                return "message.imperio_enchantment_mastery.unlock.effect_unavailable";
            }

            JsonObject effect = element.getAsJsonObject();
            if (!"unlock_enchantment".equals(effect.get("type").getAsString())) {
                return "message.imperio_enchantment_mastery.unlock.effect_unavailable";
            }

            ResourceLocation enchantmentId = ResourceLocation.tryParse(effect.get("enchantment").getAsString());
            Enchantment enchantment = enchantmentId == null
                    ? null
                    : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
            int level = effect.get("level").getAsInt();

            VanillaEnchantmentCatalog.ApplyResult result =
                    VanillaEnchantmentCatalog.applyToItem(stack, enchantment, level);
            if (result != VanillaEnchantmentCatalog.ApplyResult.APPLIED
                    && result != VanillaEnchantmentCatalog.ApplyResult.ALREADY_AT_OR_ABOVE_LEVEL) {
                return "message.imperio_enchantment_mastery.unlock.enchantment_failed";
            }
        }
        return null;
    }
}
