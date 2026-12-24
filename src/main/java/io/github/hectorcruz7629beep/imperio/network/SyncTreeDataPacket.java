package io.github.hectorcruz7629beep.imperio.network;

import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeClientCache;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sends a validated tree or an explicit status explaining why it is unavailable. */
public final class SyncTreeDataPacket {
    // Compact built-in trees currently reach about 90,000 JSON characters.
    // The default UTF limit (32,767) prevented larger trees from syncing to clients.
    private static final int MAX_TREE_JSON_LENGTH = 262_144;

    private final ResourceLocation treeId;
    private final String status;
    private final String json;

    public SyncTreeDataPacket(ResourceLocation treeId, String status, String json) {
        this.treeId = treeId;
        this.status = status;
        this.json = json;
    }

    public static void encode(SyncTreeDataPacket message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.treeId);
        buffer.writeUtf(message.status, 64);
        buffer.writeUtf(message.json, MAX_TREE_JSON_LENGTH);
    }

    public static SyncTreeDataPacket decode(FriendlyByteBuf buffer) {
        return new SyncTreeDataPacket(
                buffer.readResourceLocation(),
                buffer.readUtf(64),
                buffer.readUtf(MAX_TREE_JSON_LENGTH)
        );
    }

    public static void handle(SyncTreeDataPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            try {
                if ("loaded".equals(message.status)) {
                    SkillTreeClientCache.put(
                            message.treeId,
                            JsonParser.parseString(message.json).getAsJsonObject()
                    );
                } else {
                    SkillTreeClientCache.markUnavailable(message.treeId, message.status);
                }
            } catch (RuntimeException exception) {
                SkillTreeClientCache.markUnavailable(message.treeId, "invalid_data");
            }
        });
        context.setPacketHandled(true);
    }
}
