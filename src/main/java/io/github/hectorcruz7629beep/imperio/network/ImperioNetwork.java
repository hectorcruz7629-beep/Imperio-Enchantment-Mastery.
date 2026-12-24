package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Small, versioned channel for tree previews and server-authoritative node unlocks. */
public final class ImperioNetwork {
    private static final String PROTOCOL = "6";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );
    private static boolean registered;

    private ImperioNetwork() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        CHANNEL.registerMessage(
                0,
                RequestTreeDataPacket.class,
                RequestTreeDataPacket::encode,
                RequestTreeDataPacket::decode,
                RequestTreeDataPacket::handle
        );
        CHANNEL.registerMessage(
                1,
                SyncTreeDataPacket.class,
                SyncTreeDataPacket::encode,
                SyncTreeDataPacket::decode,
                SyncTreeDataPacket::handle
        );
        CHANNEL.registerMessage(
                2,
                UnlockNodePacket.class,
                UnlockNodePacket::encode,
                UnlockNodePacket::decode,
                UnlockNodePacket::handle
        );
        CHANNEL.registerMessage(
                3,
                EnchantNodePacket.class,
                EnchantNodePacket::encode,
                EnchantNodePacket::decode,
                EnchantNodePacket::handle
        );
        CHANNEL.registerMessage(
                4,
                RemoveEnchantmentPacket.class,
                RemoveEnchantmentPacket::encode,
                RemoveEnchantmentPacket::decode,
                RemoveEnchantmentPacket::handle
        );

        CHANNEL.registerMessage(
                5,
                SecondJumpPacket.class,
                SecondJumpPacket::encode,
                SecondJumpPacket::decode,
                SecondJumpPacket::handle
        );

        CHANNEL.registerMessage(
                6,
                TacticalReloadPacket.class,
                TacticalReloadPacket::encode,
                TacticalReloadPacket::decode,
                TacticalReloadPacket::handle
        );
    }

    public static void requestTreeData() {
        CHANNEL.sendToServer(new RequestTreeDataPacket());
    }

    public static void requestSecondJump() {
        CHANNEL.sendToServer(new SecondJumpPacket());
    }

    public static void requestTacticalReload() {
        CHANNEL.sendToServer(new TacticalReloadPacket());
    }

    public static void requestUnlock(ResourceLocation treeId, ResourceLocation nodeId) {
        CHANNEL.sendToServer(new UnlockNodePacket(treeId, nodeId));
    }

    public static void requestEnchant(ResourceLocation treeId, ResourceLocation nodeId) {
        CHANNEL.sendToServer(new EnchantNodePacket(treeId, nodeId));
    }

    public static void requestRemoveEnchantment(ResourceLocation treeId, ResourceLocation nodeId) {
        CHANNEL.sendToServer(new RemoveEnchantmentPacket(treeId, nodeId));
    }

    public static void sendTree(ServerPlayer player, ResourceLocation treeId, String json) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncTreeDataPacket(treeId, "loaded", json));
    }

    public static void sendTreeStatus(ServerPlayer player, ResourceLocation treeId, String status) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncTreeDataPacket(treeId, status, ""));
    }
}
