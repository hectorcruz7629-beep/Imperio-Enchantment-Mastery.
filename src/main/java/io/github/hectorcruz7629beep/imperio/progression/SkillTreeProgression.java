package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.enchantment.ApotheosisSupport;
import io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-authoritative, material-based skill-tree unlock and enchantment-rank progression. */
public final class SkillTreeProgression {
    public static int shards(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("ImperioArcaneShards") : 0;
    }

    public static int yieldFor(JsonObject node) {
        return switch(node.has("rarity") ? node.get("rarity").getAsString() : "") {
            case "legendary","special" -> 6;
            case "mythic" -> 8;
            case "epic" -> 4;
            case "rare","uncommon" -> 3;
            default -> 2;
        };
    }

    private static String receipt(ResourceLocation id) { return "ImperioPaid/" + id; }

    private SkillTreeProgression() {
    }

    /**
     * The same node is used for both operations: the first click unlocks the enchantment;
     * later clicks improve both the earned rank and the real enchantment on the held item.
     */
    public static String unlockNode(ServerPlayer player, ResourceLocation treeId, ResourceLocation nodeId) {
        if (player == null) {
            return "message.imperio_enchantment_mastery.unlock.failed";
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.getCount() != 1) {
            return "message.imperio_enchantment_mastery.unlock.invalid_item";
        }

        ResourceLocation selectedTree = SkillTreeReloadListener.ItemProfiles.getTreeId(stack);
        if (selectedTree == null || !treeId.equals(selectedTree)) {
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

        ResourceLocation enchantmentId = node.has("enchantment")
                ? ResourceLocation.tryParse(node.get("enchantment").getAsString())
                : null;
        if (AutomaticEnchantmentCatalog.excluded(enchantmentId)) return "message.imperio_enchantment_mastery.table.incompatible";
        Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (node.has("enchantment") && enchantment == null) {
            return "message.imperio_enchantment_mastery.unlock.enchantment_failed";
        }
        if (enchantment != null && !canApplyToItem(enchantment, stack)) {
            return "message.imperio_enchantment_mastery.table.incompatible";
        }

        boolean unlocked = ItemMasteryData.hasUnlockedNode(stack, nodeId);
        String requirementFailure = checkRequirements(player, stack, node);
        if (requirementFailure != null) {
            return requirementFailure;
        }
        if (!unlocked && enchantment != null) {
            java.util.Map<Enchantment, Integer> existingEnchantments =
                    net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack);
            for (Enchantment existing : existingEnchantments.keySet()) {
                if (existing != enchantment
                        && !ModEnchantments.areCompatible(enchantment, existing)) {
                    return "message.imperio_enchantment_mastery.unlock.incompatible_existing";
                }
            }
        }

        if (!unlocked) {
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

            int initialLevel = node.has("initial_level") ? Math.max(1, node.get("initial_level").getAsInt()) : 0;
            JsonObject costData = node.getAsJsonObject("cost");
            JsonArray cost = costData.getAsJsonArray("materials");
            int experienceCost = MaterialCosts.unlockExperienceLevels(node);
            if (!MaterialCosts.hasExperienceLevels(player, experienceCost)) {
                return "message.imperio_enchantment_mastery.unlock.experience";
            }
            if (!MaterialCosts.hasMaterials(player, cost)) {
                return "message.imperio_enchantment_mastery.unlock.materials";
            }
            if (!MaterialCosts.consumeMaterials(player, cost)) {
                return "message.imperio_enchantment_mastery.unlock.materials";
            }
            MaterialCosts.consumeExperienceLevels(player, experienceCost);

            ItemMasteryData.unlockNode(stack, nodeId);
            if (enchantmentId != null) {
                // Loot and dungeon equipment may already carry this enchantment.
                // Adopt its real rank as the starting point, but never above this
                // node's configured/apotheosis-supported maximum. The node itself
                // still has to be unlocked through the normal prerequisite chain.
                int configuredMaximum = node.has("max_level")
                        ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
                int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
                int existingLevel = net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getItemEnchantmentLevel(enchantment, stack);
                int inheritedRank = Math.min(Math.max(initialLevel, existingLevel), maximum);
                ItemMasteryData.setEnchantmentCap(stack, enchantmentId, inheritedRank);
            }
            player.getInventory().setChanged();
            if ("exclusive".equals(kind) || "special".equals(kind)) {
                ItemMasteryData.recordChoice(stack, ResourceLocation.tryParse(node.get("choice_group").getAsString()), nodeId);
            }
            return "message.imperio_enchantment_mastery.unlock.success";
        }

        if (enchantmentId == null || enchantment == null) {
            return "message.imperio_enchantment_mastery.unlock.maxed";
        }
        if (net.minecraft.world.item.enchantment.EnchantmentHelper
                .getTagEnchantmentLevel(enchantment, stack) <= 0) {
            return "message.imperio_enchantment_mastery.book.table_first";
        }
        int currentRank = Math.max(
                ItemMasteryData.getEnchantmentCap(stack, enchantmentId),
                net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack)
        );
        int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
        int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
        int nextRank = currentRank + 1;
        if (nextRank > maximum) {
            return "message.imperio_enchantment_mastery.unlock.maxed";
        }

        JsonArray upgradeCost = getUpgradeCost(node, nextRank);
        if (upgradeCost == null || upgradeCost.isEmpty()) {
            upgradeCost = MaterialCosts.defaultUpgradeCost(nextRank);
        }
        int upgradeExperienceCost = MaterialCosts.rankExperienceLevels(node, "upgrade_costs", nextRank);
        if (!MaterialCosts.hasExperienceLevels(player, upgradeExperienceCost)) {
            return "message.imperio_enchantment_mastery.unlock.experience";
        }
        int price = 4 * yieldFor(node);
        boolean recycle = !MaterialCosts.hasMaterials(player, upgradeCost);
        if (recycle && shards(stack) < price) {
            return "message.imperio_enchantment_mastery.unlock.materials";
        }
        if (!recycle && !MaterialCosts.consumeMaterials(player, upgradeCost)) {
            return "message.imperio_enchantment_mastery.unlock.materials";
        }
        MaterialCosts.consumeExperienceLevels(player, upgradeExperienceCost);
        if (recycle) stack.getOrCreateTag().putInt("ImperioArcaneShards", shards(stack) - price);
        if (player.isCreative() || stack.getOrCreateTag().getInt(receipt(enchantmentId)) != currentRank)
            stack.getOrCreateTag().remove(receipt(enchantmentId));
        else stack.getOrCreateTag().putInt(receipt(enchantmentId), nextRank);

        // The tree upgrade is the actual upgrade: keep the mastery cap and
        // Minecraft's applied enchantment level in sync on the server.
        ItemMasteryData.setEnchantmentCap(stack, enchantmentId, nextRank);
        java.util.Map<Enchantment, Integer> appliedEnchantments =
                new java.util.HashMap<>(net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getEnchantments(stack));
        appliedEnchantments.put(enchantment, nextRank);
        net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(appliedEnchantments, stack);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return "message.imperio_enchantment_mastery.upgrade.success";
    }

    /**
     * Applies the first real enchantment rank through the custom enchanting-table
     * action. The player must already have unlocked this exact node in the tree.
     * Later rank upgrades are applied directly by the tree; enchanted books may also
     * be used at an anvil when their requested rank has already been earned.
     */
    public static String enchantNodeAtTable(
            ServerPlayer player, ResourceLocation treeId, ResourceLocation nodeId
    ) {
        if (player == null) {
            return "message.imperio_enchantment_mastery.table.failed";
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.getCount() != 1) {
            return "message.imperio_enchantment_mastery.unlock.invalid_item";
        }

        ResourceLocation selectedTree = SkillTreeReloadListener.ItemProfiles.getTreeId(stack);
        if (selectedTree == null || !treeId.equals(selectedTree)) {
            return "message.imperio_enchantment_mastery.unlock.wrong_tree";
        }

        SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
        if (tree == null) {
            return "message.imperio_enchantment_mastery.unlock.tree_missing";
        }

        JsonObject node = tree.nodes().get(nodeId);
        if (node == null || !node.has("enchantment")) {
            return "message.imperio_enchantment_mastery.table.invalid_node";
        }
        if (!ItemMasteryData.hasUnlockedNode(stack, nodeId)) {
            return "message.imperio_enchantment_mastery.book.node_locked";
        }

        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        if (AutomaticEnchantmentCatalog.excluded(enchantmentId)) return "message.imperio_enchantment_mastery.table.incompatible";
        Enchantment enchantment = enchantmentId == null
                ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return "message.imperio_enchantment_mastery.unlock.enchantment_failed";
        }

        int currentLevel = net.minecraft.world.item.enchantment.EnchantmentHelper
                .getTagEnchantmentLevel(enchantment, stack);
        if (currentLevel > 0) {
            return "message.imperio_enchantment_mastery.table.already_applied";
        }

        int initialLevel = node.has("initial_level")
                ? Math.max(1, node.get("initial_level").getAsInt()) : 1;
        int earnedRank = ItemMasteryData.getEnchantmentCap(stack, enchantmentId);
        if (earnedRank < initialLevel) {
            return "message.imperio_enchantment_mastery.book.rank_locked";
        }
        int configuredMaximum = node.has("max_level")
                ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
        int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
        if (initialLevel > maximum) {
            return "message.imperio_enchantment_mastery.unlock.enchantment_failed";
        }

        // Imperio's table is a custom application station, not vanilla's
        // random-enchantment roll. Treasure enchantments such as Mending and
        // Swift Sneak are valid here when the enchantment itself accepts the item.
        if (!canApplyToItem(enchantment, stack)) {
            return "message.imperio_enchantment_mastery.table.incompatible";
        }

        java.util.Map<Enchantment, Integer> currentEnchantments =
                new java.util.HashMap<>(net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getEnchantments(stack));
        for (Enchantment existing : currentEnchantments.keySet()) {
            if (!ModEnchantments.areCompatible(enchantment, existing)) {
                return "message.imperio_enchantment_mastery.table.incompatible";
            }
        }

        JsonArray tableCost = MaterialCosts.rankMaterials(node, "application_costs", initialLevel);
        if (tableCost == null) {
            tableCost = MaterialCosts.defaultApplicationCost();
        }
        int tableExperienceCost = MaterialCosts.rankExperienceLevels(node, "application_costs", initialLevel);
        if (!MaterialCosts.hasExperienceLevels(player, tableExperienceCost)) {
            return "message.imperio_enchantment_mastery.table.experience";
        }
        if (!MaterialCosts.hasMaterials(player, tableCost)) {
            return "message.imperio_enchantment_mastery.table.materials";
        }

        currentEnchantments.put(enchantment, initialLevel);
        net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(currentEnchantments, stack);

        if (!MaterialCosts.consumeMaterials(player, tableCost)) {
            // Roll back the enchantment if the inventory changed before payment.
            currentEnchantments.remove(enchantment);
            net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(currentEnchantments, stack);
            return "message.imperio_enchantment_mastery.table.materials";
        }
        MaterialCosts.consumeExperienceLevels(player, tableExperienceCost);
        stack.getOrCreateTag().remove(receipt(enchantmentId));
        if (!player.isCreative() && (tableCost.size() > 0 || tableExperienceCost > 0))
            stack.getOrCreateTag().putInt(receipt(enchantmentId), initialLevel);

        player.getInventory().setChanged();
        return "message.imperio_enchantment_mastery.table.success";
    }

    /**
     * Removes the enchantment represented by the selected node and resets that
     * node's earned rank, unlock, and exclusive choice. General item mastery and
     * unrelated branches remain untouched.
     */
    public static String removeEnchantment(ServerPlayer player, ResourceLocation treeId, ResourceLocation nodeId) {
        if (player == null) {
            return "message.imperio_enchantment_mastery.remove.failed";
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.getCount() != 1) {
            return "message.imperio_enchantment_mastery.unlock.invalid_item";
        }

        ResourceLocation selectedTree = SkillTreeReloadListener.ItemProfiles.getTreeId(stack);
        if (selectedTree == null || !treeId.equals(selectedTree)) {
            return "message.imperio_enchantment_mastery.unlock.wrong_tree";
        }

        SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
        JsonObject node = tree == null ? null : tree.nodes().get(nodeId);
        if (node == null || !node.has("enchantment")) {
            return "message.imperio_enchantment_mastery.table.invalid_node";
        }

        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null
                ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return "message.imperio_enchantment_mastery.unlock.enchantment_failed";
        }

        // A pre-enchanted item may not have this node unlocked yet; removal
        // must still work so the player can clear externally applied enchantments.

        // A prerequisite cannot be removed while a later unlocked node still
        // depends on it. Remove the dependent enchantments first, from the leaves inward.
        if (hasUnlockedDependentNode(stack, tree, nodeId)) {
            return "message.imperio_enchantment_mastery.remove.dependents";
        }

        java.util.Map<Enchantment, Integer> enchantments =
                new java.util.HashMap<>(net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getEnchantments(stack));
        if (!enchantments.containsKey(enchantment)) {
            return "message.imperio_enchantment_mastery.remove.not_applied";
        }

        int cap = Math.min(node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel(),
                ApotheosisSupport.getMaxLevel(enchantment));
        if (!player.isCreative() && cap > 0 && enchantments.get(enchantment) == cap
                && stack.getOrCreateTag().getInt(receipt(enchantmentId)) == cap) {
            stack.getOrCreateTag().putInt("ImperioArcaneShards", shards(stack) + yieldFor(node));
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("+" + yieldFor(node) + " fragmentos arcanos"), false);
        }
        stack.getOrCreateTag().remove(receipt(enchantmentId));
        enchantments.remove(enchantment);
        net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(enchantments, stack);

        ResourceLocation choiceGroup = node.has("choice_group")
                ? ResourceLocation.tryParse(node.get("choice_group").getAsString()) : null;
        ItemMasteryData.resetEnchantmentProgress(stack, nodeId, enchantmentId, choiceGroup);

        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return "message.imperio_enchantment_mastery.remove.success";
    }

    private static boolean canApplyToItem(Enchantment enchantment, ItemStack stack) {
        // Respect both the enchantment category and Forge's item-specific
        // override so modded equipment can explicitly opt into an enchantment.
        return enchantment.canEnchant(stack) || stack.canApplyAtEnchantingTable(enchantment);
    }

    private static boolean hasUnlockedDependentNode(
            ItemStack stack, SkillTreeDefinition tree, ResourceLocation targetNode
    ) {
        for (java.util.Map.Entry<ResourceLocation, JsonObject> entry : tree.nodes().entrySet()) {
            ResourceLocation candidateId = entry.getKey();
            if (candidateId.equals(targetNode)
                    || !ItemMasteryData.hasUnlockedNode(stack, candidateId)) {
                continue;
            }

            JsonObject candidate = entry.getValue();
            if (!candidate.has("requirements") || !candidate.get("requirements").isJsonArray()) {
                continue;
            }

            for (JsonElement requirementElement : candidate.getAsJsonArray("requirements")) {
                if (!requirementElement.isJsonObject()) continue;
                JsonObject requirement = requirementElement.getAsJsonObject();
                String type = requirement.has("type") ? requirement.get("type").getAsString() : "";
                if ("node_unlocked".equals(type) && requirement.has("node")) {
                    ResourceLocation required = ResourceLocation.tryParse(requirement.get("node").getAsString());
                    if (targetNode.equals(required)) {
                        return true;
                    }
                } else if ("node_unlocked_any".equals(type) && requirement.has("nodes")
                        && requirement.get("nodes").isJsonArray()) {
                    for (JsonElement alternative : requirement.getAsJsonArray("nodes")) {
                        ResourceLocation required = ResourceLocation.tryParse(alternative.getAsString());
                        if (targetNode.equals(required)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public static JsonArray getUpgradeCost(JsonObject node, int targetLevel) {
        if (!node.has("upgrade_costs") || !node.get("upgrade_costs").isJsonArray()) {
            return null;
        }
        for (JsonElement element : node.getAsJsonArray("upgrade_costs")) {
            if (element.isJsonObject()) {
                JsonObject entry = element.getAsJsonObject();
                if (entry.has("level") && entry.get("level").getAsInt() == targetLevel
                        && entry.has("materials") && entry.get("materials").isJsonArray()) {
                    return entry.getAsJsonArray("materials");
                }
            }
        }
        return null;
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
                case "node_unlocked_any" -> {
                    JsonArray alternatives = requirement.getAsJsonArray("nodes");
                    boolean anyUnlocked = false;
                    for (JsonElement alternative : alternatives) {
                        ResourceLocation required = ResourceLocation.tryParse(alternative.getAsString());
                        if (required != null && ItemMasteryData.hasUnlockedNode(stack, required)) {
                            anyUnlocked = true;
                            break;
                        }
                    }
                    if (!anyUnlocked) {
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
                    // Boss/world progression stays locked until its dedicated data system is implemented.
                    return "message.imperio_enchantment_mastery.unlock.requirement";
                }
            }
        }
        return null;
    }
}

