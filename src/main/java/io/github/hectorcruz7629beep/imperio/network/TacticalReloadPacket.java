package io.github.hectorcruz7629beep.imperio.network;

import io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authoritative dodge and partial crossbow reload. */
public final class TacticalReloadPacket {
    private static final String STATE = "imperio_tactical_reload";

    public TacticalReloadPacket() {
    }

    public static void encode(TacticalReloadPacket packet, net.minecraft.network.FriendlyByteBuf buffer) {
        // The server derives all movement and reload values from the held item.
    }

    public static TacticalReloadPacket decode(net.minecraft.network.FriendlyByteBuf buffer) {
        return new TacticalReloadPacket();
    }

    public static void handle(TacticalReloadPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || player.isSpectator() || player.isPassenger()) return;

            ItemStack crossbow = player.getMainHandItem();
            if (!(crossbow.getItem() instanceof CrossbowItem)) crossbow = player.getOffhandItem();
            if (!(crossbow.getItem() instanceof CrossbowItem crossbowItem)) return;
            int rank = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("tactical_reload"), crossbow);
            if (rank <= 0) return;

            long now = player.level().getGameTime();
            CompoundTag state = player.getPersistentData().getCompound(STATE);
            if (now < state.getLong("next_dodge")) return;
            state.putLong("next_dodge", now + 24L);
            player.getPersistentData().put(STATE, state);

            Vec3 sideways = player.getLookAngle().yRot((float) (Math.PI / 2.0D)).normalize();
            player.setDeltaMovement(player.getDeltaMovement().add(sideways.scale(0.48D + 0.10D * rank)));
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.65F, 1.45F);

            if (CrossbowItem.isCharged(crossbow)
                    || player.getRandom().nextFloat() >= Math.min(0.95F, 0.35F + 0.20F * rank)) return;

            CompoundTag crossbowTag = crossbow.getOrCreateTag();
            ListTag loaded = crossbowTag.getList("ChargedProjectiles", Tag.TAG_COMPOUND);
            if (!loaded.isEmpty()) return;

            ItemStack ammunition = ItemStack.EMPTY;
            for (ItemStack candidate : player.getInventory().items) {
                if (!candidate.isEmpty() && crossbowItem.getAllSupportedProjectiles().test(candidate)) {
                    ammunition = candidate;
                    break;
                }
            }
            if (ammunition.isEmpty()) {
                for (ItemStack candidate : player.getInventory().offhand) {
                    if (!candidate.isEmpty() && crossbowItem.getAllSupportedProjectiles().test(candidate)) {
                        ammunition = candidate;
                        break;
                    }
                }
            }
            if (ammunition.isEmpty() && !player.getAbilities().instabuild) return;

            ItemStack projectile = ammunition.isEmpty()
                    ? new ItemStack(Items.ARROW) : ammunition.copyWithCount(1);
            if (!player.getAbilities().instabuild) ammunition.shrink(1);
            loaded.add(projectile.save(new CompoundTag()));
            crossbowTag.put("ChargedProjectiles", loaded);
            CrossbowItem.setCharged(crossbow, true);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        });
        context.setPacketHandled(true);
    }
}
