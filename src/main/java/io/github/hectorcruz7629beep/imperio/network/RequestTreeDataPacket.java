package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client asks for the tree matching the item currently held in its main hand. */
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
                return;
            }

            ResourceLocation treeId = new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, category);
            var tree = SkillTreeReloadListener.getLoadedTrees().get(treeId);
            if (tree != null) {
                ImperioNetwork.sendTree(player, treeId, tree.document().toString());
            }
        });
        context.setPacketHandled(true);
    }
}
