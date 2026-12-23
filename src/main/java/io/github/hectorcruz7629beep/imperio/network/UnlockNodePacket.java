package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.progression.SkillTreeProgression;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Requests a node unlock; all requirements and costs are revalidated on the server. */
public final class UnlockNodePacket {
    private final ResourceLocation treeId;
    private final ResourceLocation nodeId;

    public UnlockNodePacket(ResourceLocation treeId, ResourceLocation nodeId) {
        this.treeId = treeId;
        this.nodeId = nodeId;
    }

    public static void encode(UnlockNodePacket message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.treeId);
        buffer.writeResourceLocation(message.nodeId);
    }

    public static UnlockNodePacket decode(FriendlyByteBuf buffer) {
        return new UnlockNodePacket(buffer.readResourceLocation(), buffer.readResourceLocation());
    }

    public static void handle(UnlockNodePacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            String result = SkillTreeProgression.unlockNode(player, message.treeId, message.nodeId);
            player.displayClientMessage(Component.translatable(result), true);
        });
        context.setPacketHandled(true);
    }
}
