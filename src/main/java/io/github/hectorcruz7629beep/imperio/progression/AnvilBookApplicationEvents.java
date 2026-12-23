package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * Enchanted books remain real Minecraft books. This event only gates their use:
 * the target item must have unlocked enough rank and the player must pay the
 * exploration materials defined by the item's datapack tree.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AnvilBookApplicationEvents {
    private AnvilBookApplicationEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.isEmpty() || !(right.getItem() instanceof EnchantedBookItem)) {
            return;
        }

        ApplicationCheck check = checkBook(event.getPlayer(), left, right, null);
        if (check == null) {
            return;
        }
        if (check.failureKey() != null) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable(check.failureKey()), true);
            return;
        }
        if (!MaterialCosts.hasMaterials(event.getPlayer(), check.materials())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(
                    Component.translatable(
                            "message.imperio_enchantment_mastery.book.materials_detail",
                            formatMaterials(check.materials())
                    ),
                    false
            );
        }
        // Do not set an output here. Vanilla or Apotheosis still calculates the
        // real enchanted-book result and keeps its own repair-cost behavior.
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAnvilRepair(AnvilRepairEvent event) {
        if (!(event.getRight().getItem() instanceof EnchantedBookItem)) {
            return;
        }
        ApplicationCheck check = checkBook(event.getEntity(), event.getLeft(), event.getRight(), event.getOutput());
        if (check == null || check.failureKey() != null || check.materials().isEmpty()) {
            return;
        }
        if (!MaterialCosts.consumeMaterials(event.getEntity(), check.materials())) {
            // The preview check normally prevents this. The warning protects against
            // inventory changes between preview and taking the output.
            event.getEntity().displayClientMessage(
                    Component.translatable(
                            "message.imperio_enchantment_mastery.book.materials_detail",
                            formatMaterials(check.materials())
                    ),
                    false
            );
        }
    }

    private static ApplicationCheck checkBook(Player player, ItemStack left, ItemStack book, ItemStack output) {
        String category = EquipmentTags.getTreeCategory(left);
        if (category == null) {
            return null;
        }
        ResourceLocation treeId = new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, category);
        SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
        if (tree == null) {
            return new ApplicationCheck(new JsonArray(), "message.imperio_enchantment_mastery.book.tree_missing");
        }

        Map<Enchantment, Integer> bookEnchantments = EnchantmentHelper.getEnchantments(book);
        if (bookEnchantments.isEmpty()) {
            return null;
        }

        JsonArray requiredMaterials = new JsonArray();
        for (Map.Entry<Enchantment, Integer> entry : bookEnchantments.entrySet()) {
            Enchantment enchantment = entry.getKey();
            ResourceLocation enchantmentId = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
            if (enchantmentId == null) {
                continue;
            }

            int oldLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, left);
            int bookLevel = Math.max(1, entry.getValue());
            int targetLevel = output != null
                    ? EnchantmentHelper.getItemEnchantmentLevel(enchantment, output)
                    : (oldLevel == bookLevel ? oldLevel + 1 : Math.max(oldLevel, bookLevel));
            if (targetLevel <= oldLevel) {
                continue;
            }

            JsonObject node = findEnchantmentNode(tree, enchantmentId);
            if (node == null) {
                return new ApplicationCheck(new JsonArray(), "message.imperio_enchantment_mastery.book.tree_missing");
            }

            int allowedRank = Math.max(oldLevel, ItemMasteryData.getEnchantmentCap(left, enchantmentId));
            if (allowedRank < targetLevel) {
                return new ApplicationCheck(new JsonArray(), "message.imperio_enchantment_mastery.book.rank_locked");
            }

            JsonArray cost = getApplicationCost(node, targetLevel);
            requiredMaterials = MaterialCosts.merge(requiredMaterials, cost);
        }

        return new ApplicationCheck(requiredMaterials, null);
    }

    private static JsonObject findEnchantmentNode(SkillTreeDefinition tree, ResourceLocation enchantmentId) {
        for (JsonObject node : tree.nodes().values()) {
            if (node.has("enchantment") && enchantmentId.toString().equals(node.get("enchantment").getAsString())) {
                return node;
            }
        }
        return null;
    }

    private static String formatMaterials(JsonArray materials) {
        StringBuilder text = new StringBuilder();
        for (MaterialCosts.Requirement requirement : MaterialCosts.read(materials)) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(requirement.count())
                    .append(" × ")
                    .append(new ItemStack(requirement.item()).getHoverName().getString());
        }
        return text.length() == 0 ? "—" : text.toString();
    }

    private static JsonArray getApplicationCost(JsonObject node, int level) {
        if (node.has("application_costs") && node.get("application_costs").isJsonArray()) {
            for (JsonElement element : node.getAsJsonArray("application_costs")) {
                if (element.isJsonObject()) {
                    JsonObject entry = element.getAsJsonObject();
                    if (entry.has("level") && entry.get("level").getAsInt() == level
                            && entry.has("materials") && entry.get("materials").isJsonArray()) {
                        return entry.getAsJsonArray("materials");
                    }
                }
            }
        }
        return MaterialCosts.defaultUpgradeCost(level);
    }

    private record ApplicationCheck(JsonArray materials, String failureKey) {
    }
}
