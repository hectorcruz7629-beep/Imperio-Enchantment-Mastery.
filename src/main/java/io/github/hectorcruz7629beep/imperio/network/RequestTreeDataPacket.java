package io.github.hectorcruz7629beep.imperio.network;

import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeDefinition;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.io.Reader;
import java.util.function.Supplier;

/** Client asks for the server-authoritative tree matching the held item. */
public final class RequestTreeDataPacket {
    public static void encode(RequestTreeDataPacket message, FriendlyByteBuf buffer) {
    }

    public static RequestTreeDataPacket decode(FriendlyByteBuf buffer) {
        return new RequestTreeDataPacket();
    }

    public static void handle(RequestTreeDataPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }

            String category = EquipmentTags.getTreeCategory(player.getMainHandItem());
            if (category == null) {
                ImperioEnchantmentMastery.LOGGER.warn(
                        "[Imperio] Tree request rejected: unsupported held item '{}'.",
                        player.getMainHandItem()
                );
                ImperioNetwork.sendTreeStatus(
                        player,
                        new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, "unknown"),
                        "unsupported_item"
                );
                return;
            }

            ResourceLocation treeId = new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, category);
            SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);

            // Fallback: read the built-in JSON straight from the server resource manager
            // if the normal reload listener has not populated its cache.
            if (tree == null) {
                ResourceLocation resourceId = new ResourceLocation(
                        ImperioEnchantmentMastery.MOD_ID,
                        "imperio/skill_trees/" + category + ".json"
                );
                try {
                    var resource = player.getServer().getResourceManager().getResource(resourceId);
                    if (resource.isPresent()) {
                        try (Reader reader = resource.get().openAsReader()) {
                            tree = SkillTreeReloadListener.parseTree(
                                    treeId,
                                    JsonParser.parseReader(reader).getAsJsonObject()
                            );
                        }
                    }
                } catch (Exception exception) {
                    ImperioEnchantmentMastery.LOGGER.error(
                            "[Imperio] Failed to read built-in tree '{}' directly: {}",
                            resourceId,
                            exception.getMessage()
                    );
                }
            }

            if (tree == null) {
                ImperioEnchantmentMastery.LOGGER.error(
                        "[Imperio] Tree '{}' was requested but could not be loaded. Loaded trees: {}",
                        treeId,
                        SkillTreeReloadListener.getLoadedTrees().keySet()
                );
                ImperioNetwork.sendTreeStatus(player, treeId, "tree_missing");
                return;
            }

            ImperioNetwork.sendTree(player, treeId, tree.document().toString());
            ImperioEnchantmentMastery.LOGGER.debug(
                    "[Imperio] Sent tree '{}' ({} nodes) to {}.",
                    treeId,
                    tree.nodes().size(),
                    player.getGameProfile().getName()
            );
        });
        context.setPacketHandled(true);
    }
}
