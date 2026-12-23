package io.github.hectorcruz7629beep.imperio.network;

import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeClientCache;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sends the validated datapack tree document from server to client. */
public final class SyncTreeDataPacket {
    private final ResourceLocation treeId;
    private final String json;

    public SyncTreeDataPacket(ResourceLocation treeId, String json) {
        this.treeId = treeId;
        this.json = json;
    }

    public static void encode(SyncTreeDataPacket message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.treeId);
        buffer.writeUtf(message.json, 32767);
    }

    public static SyncTreeDataPacket decode(FriendlyByteBuf buffer) {
        return new SyncTreeDataPacket(buffer.readResourceLocation(), buffer.readUtf(32767));
    }

    public static void handle(SyncTreeDataPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            try {
                SkillTreeClientCache.put(
                        message.treeId,
                        JsonParser.parseString(message.json).getAsJsonObject()
                );
            } catch (RuntimeException ignored) {
                // An invalid client payload is discarded; the authoritative server copy remains untouched.
            }
        });
        context.setPacketHandled(true);
    }
}
