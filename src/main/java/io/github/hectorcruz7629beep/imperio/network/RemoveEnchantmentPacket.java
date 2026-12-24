package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.progression.SkillTreeProgression;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Requests removal of one selected enchantment from the held item. */
public final class RemoveEnchantmentPacket {
    private final ResourceLocation treeId;
    private final ResourceLocation nodeId;

    public RemoveEnchantmentPacket(ResourceLocation treeId, ResourceLocation nodeId) {
        this.treeId = treeId;
        this.nodeId = nodeId;
    }

    public static void encode(RemoveEnchantmentPacket message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.treeId);
        buffer.writeResourceLocation(message.nodeId);
    }

    public static RemoveEnchantmentPacket decode(FriendlyByteBuf buffer) {
        return new RemoveEnchantmentPacket(buffer.readResourceLocation(), buffer.readResourceLocation());
    }

    public static void handle(
            RemoveEnchantmentPacket message, Supplier<NetworkEvent.Context> contextSupplier
    ) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            String result = SkillTreeProgression.removeEnchantment(player, message.treeId, message.nodeId);
            player.displayClientMessage(Component.translatable(result), true);
        });
        context.setPacketHandled(true);
    }
}
