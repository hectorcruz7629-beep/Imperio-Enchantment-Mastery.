package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * Enchanted books apply the real Minecraft enchantment at the anvil, but only
 * after the exact enchantment node and requested rank have been earned in the
 * item's mastery tree. The tree charges its own materials; the anvil does not.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AnvilBookApplicationEvents {
    private AnvilBookApplicationEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if(!left.isEmpty() && !right.isEmpty()){
            for(var candidate:EnchantmentHelper.getEnchantments(right).keySet()){
                if(AutomaticEnchantmentCatalog.excluded(ForgeRegistries.ENCHANTMENTS.getKey(candidate))){
                    event.setCanceled(true);
                    return;
                }
            }
        }
        if (left.isEmpty() || !(right.getItem() instanceof EnchantedBookItem)) {
            return;
        }

        String failureKey = checkBook(event.getPlayer(), left, right);
        if (failureKey != null) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable(failureKey), true);
        }
        // Leave output calculation, XP cost and repair-cost behavior to vanilla
        // (or Apotheosis). No extra material is charged by this event.
    }

    /**
     * Returns null only when every enchantment on the book is already unlocked
     * on this item at the requested rank. The existing enchantment level is
     * deliberately NOT treated as proof of mastery: externally-added or
     * pre-existing enchantments cannot bypass the skill tree.
     */
    private static String checkBook(Player player, ItemStack left, ItemStack book) {
        ResourceLocation treeId = SkillTreeReloadListener.ItemProfiles.getTreeId(left);
        if (treeId == null) {
            return null;
        }

        SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
        if (tree == null) {
            return "message.imperio_enchantment_mastery.book.tree_missing";
        }

        Map<Enchantment, Integer> bookEnchantments = EnchantmentHelper.getEnchantments(book);
        if (bookEnchantments.isEmpty()) {
            return null;
        }

        for (Map.Entry<Enchantment, Integer> entry : bookEnchantments.entrySet()) {
            Enchantment enchantment = entry.getKey();

            for (Enchantment existing : EnchantmentHelper.getEnchantments(left).keySet()) {
                if (existing != enchantment
                        && !io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments
                                .areCompatible(enchantment, existing)) {
                    return "message.imperio_enchantment_mastery.table.incompatible";
                }
            }
            for (Enchantment bookOther : bookEnchantments.keySet()) {
                if (bookOther != enchantment
                        && !io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments
                                .areCompatible(enchantment, bookOther)) {
                    return "message.imperio_enchantment_mastery.table.incompatible";
                }
            }
            ResourceLocation enchantmentId = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
            if (enchantmentId == null) {
                continue;
            }

            int currentLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, left);
            // An anvil is an upgrade station, never the first application path.
            // The enchanting table must place the first real enchantment on the item.
            if (currentLevel <= 0) {
                return "message.imperio_enchantment_mastery.book.table_first";
            }

            int bookLevel = Math.max(1, entry.getValue());
            int targetLevel = currentLevel == bookLevel
                    ? currentLevel + 1
                    : Math.max(currentLevel, bookLevel);
            if (targetLevel <= currentLevel) {
                continue;
            }

            ResourceLocation nodeId = findEnchantmentNode(tree, enchantmentId);
            if (nodeId == null) {
                return "message.imperio_enchantment_mastery.book.tree_missing";
            }

            // A later node cannot be applied until its own node has been
            // unlocked through the server-validated prerequisite chain.
            if (!ItemMasteryData.hasUnlockedNode(left, nodeId)) {
                return "message.imperio_enchantment_mastery.book.node_locked";
            }

            int earnedRank = ItemMasteryData.getEnchantmentCap(left, enchantmentId);
            if (earnedRank < targetLevel) {
                return "message.imperio_enchantment_mastery.book.rank_locked";
            }
        }

        return null;
    }

    private static ResourceLocation findEnchantmentNode(
            SkillTreeDefinition tree, ResourceLocation enchantmentId
    ) {
        for (Map.Entry<ResourceLocation, JsonObject> entry : tree.nodes().entrySet()) {
            JsonObject node = entry.getValue();
            if (node.has("enchantment")
                    && enchantmentId.toString().equals(node.get("enchantment").getAsString())) {
                return entry.getKey();
            }
        }
        return null;
    }
}

