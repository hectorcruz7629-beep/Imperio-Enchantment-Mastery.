package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authoritative airborne jump request for the Second Jump elytra enchantment. */
public final class SecondJumpPacket {
    private static final String USED_KEY = "imperio_second_jump_used";

    public SecondJumpPacket() {
    }

    public static void encode(SecondJumpPacket packet, FriendlyByteBuf buffer) {
        // This request intentionally carries no client-controlled values.
    }

    public static SecondJumpPacket decode(FriendlyByteBuf buffer) {
        return new SecondJumpPacket();
    }

    public static void handle(SecondJumpPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || player.isSpectator() || player.isPassenger()
                    || player.onGround() || player.isFallFlying()) return;

            ItemStack wings = player.getItemBySlot(EquipmentSlot.CHEST);
            if (!(wings.getItem() instanceof ElytraItem) && !wings.is(EquipmentTags.ELYTRA)) return;
            int rank = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("second_jump"), wings);
            if (rank <= 0) return;

            if (player.getPersistentData().getBoolean(USED_KEY)) return;
            player.getPersistentData().putBoolean(USED_KEY, true);

            Vec3 motion = player.getDeltaMovement();
            double launch = Math.min(0.82D, 0.55D + 0.12D * (rank - 1));
            player.setDeltaMovement(motion.x, Math.max(motion.y, launch), motion.z);
            player.fallDistance = 0.0F;
            player.hurtMarked = true;
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.ARMOR_EQUIP_ELYTRA, SoundSource.PLAYERS, 0.7F, 1.25F);
        });
        context.setPacketHandled(true);
    }
}
