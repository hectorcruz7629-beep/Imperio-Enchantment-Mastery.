package io.github.hectorcruz7629beep.imperio.network;

import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeDefinition;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.ModList;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
            ResourceLocation heldItemId = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
            ImperioEnchantmentMastery.LOGGER.info(
                    "[Imperio] Tree request from {}: heldItem={}, category={}, treeId={}, cachedTrees={}.",
                    player.getGameProfile().getName(),
                    heldItemId,
                    category,
                    treeId,
                    SkillTreeReloadListener.getLoadedTrees().keySet()
            );
            SkillTreeDefinition tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
            if (tree != null) {
                sendLoadedTree(player, treeId, tree, "reload listener cache");
                return;
            }

            ImperioEnchantmentMastery.LOGGER.warn(
                    "[Imperio] Tree '{}' is not in the reload cache. Cached tree IDs: {}. Trying built-in resources.",
                    treeId,
                    SkillTreeReloadListener.getLoadedTrees().keySet()
            );

            tree = loadFallbackTree(player, treeId, category);
            if (tree == null) {
                ImperioEnchantmentMastery.LOGGER.error(
                        "[Imperio] Tree '{}' could not be loaded from the reload cache, server ResourceManager, or mod JAR.",
                        treeId
                );
                ImperioNetwork.sendTreeStatus(player, treeId, "tree_missing");
                return;
            }

            sendLoadedTree(player, treeId, tree, "built-in fallback");
        });
        context.setPacketHandled(true);
    }

    private static SkillTreeDefinition loadFallbackTree(
            ServerPlayer player,
            ResourceLocation treeId,
            String category
    ) {
        ResourceLocation resourceId = new ResourceLocation(
                ImperioEnchantmentMastery.MOD_ID,
                "imperio/skill_trees/" + category + ".json"
        );

        // First respect the active server data-pack stack, including user overrides.
        try {
            var resource = player.getServer().getResourceManager().getResource(resourceId);
            if (resource.isPresent()) {
                try (Reader reader = resource.get().openAsReader()) {
                    SkillTreeDefinition tree = SkillTreeReloadListener.parseTree(
                            treeId,
                            JsonParser.parseReader(reader).getAsJsonObject()
                    );
                    ImperioEnchantmentMastery.LOGGER.info(
                            "[Imperio] Loaded tree '{}' from server ResourceManager fallback ({} nodes).",
                            treeId,
                            tree.nodes().size()
                    );
                    return tree;
                }
            }
            ImperioEnchantmentMastery.LOGGER.debug(
                    "[Imperio] ResourceManager does not expose built-in tree resource '{}'.",
                    resourceId
            );
        } catch (Exception exception) {
            ImperioEnchantmentMastery.LOGGER.warn(
                    "[Imperio] ResourceManager fallback failed for '{}': {}. Trying the bundled JAR copy.",
                    resourceId,
                    exception
            );
        }

        // Resolve the resource through Forge's own mod-file abstraction. This is
        // more reliable than relying on a class-relative resource lookup in SecureJar.
        try {
            var modFileInfo = ModList.get().getModFileById(ImperioEnchantmentMastery.MOD_ID);
            if (modFileInfo != null) {
                Path bundledPath = modFileInfo.getFile().findResource(
                        "data",
                        ImperioEnchantmentMastery.MOD_ID,
                        "imperio",
                        "skill_trees",
                        category + ".json"
                );

                if (Files.isRegularFile(bundledPath)) {
                    try (Reader reader = Files.newBufferedReader(bundledPath, StandardCharsets.UTF_8)) {
                        SkillTreeDefinition tree = SkillTreeReloadListener.parseTree(
                                treeId,
                                JsonParser.parseReader(reader).getAsJsonObject()
                        );
                        ImperioEnchantmentMastery.LOGGER.info(
                                "[Imperio] Loaded tree '{}' from Forge ModFile resource '{}' ({} nodes).",
                                treeId,
                                bundledPath,
                                tree.nodes().size()
                        );
                        return tree;
                    }
                }

                ImperioEnchantmentMastery.LOGGER.warn(
                        "[Imperio] Forge ModFile could not locate bundled tree at '{}'.",
                        bundledPath
                );
            } else {
                ImperioEnchantmentMastery.LOGGER.error(
                        "[Imperio] Forge ModList has no ModFile entry for mod ID '{}'.",
                        ImperioEnchantmentMastery.MOD_ID
                );
            }
        } catch (Exception exception) {
            ImperioEnchantmentMastery.LOGGER.error(
                    "[Imperio] Forge ModFile lookup failed for tree '{}'.",
                    treeId,
                    exception
            );
        }

        // Final class-loader fallback. Keep it separate so its failure is visible
        // after the more explicit Forge ModFile lookup above.
        String classpathPath = "/data/" + ImperioEnchantmentMastery.MOD_ID
                + "/imperio/skill_trees/" + category + ".json";
        try (InputStream stream = ImperioEnchantmentMastery.class.getResourceAsStream(classpathPath)) {
            if (stream == null) {
                ImperioEnchantmentMastery.LOGGER.error(
                        "[Imperio] Bundled tree resource '{}' is missing from the mod JAR.",
                        classpathPath
                );
                return null;
            }

            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                SkillTreeDefinition tree = SkillTreeReloadListener.parseTree(
                        treeId,
                        JsonParser.parseReader(reader).getAsJsonObject()
                );
                ImperioEnchantmentMastery.LOGGER.info(
                        "[Imperio] Loaded tree '{}' directly from the mod JAR fallback ({} nodes).",
                        treeId,
                        tree.nodes().size()
                );
                return tree;
            }
        } catch (Exception exception) {
            ImperioEnchantmentMastery.LOGGER.error(
                    "[Imperio] Bundled JAR fallback failed for '{}': {}",
                    classpathPath,
                    exception
            );
            return null;
        }
    }

    private static void sendLoadedTree(
            ServerPlayer player,
            ResourceLocation treeId,
            SkillTreeDefinition tree,
            String source
    ) {
        ImperioNetwork.sendTree(player, treeId, tree.document().toString());
        ImperioEnchantmentMastery.LOGGER.info(
                "[Imperio] Sent tree '{}' ({} nodes) to {} from {}.",
                treeId,
                tree.nodes().size(),
                player.getGameProfile().getName(),
                source
        );
    }
}
