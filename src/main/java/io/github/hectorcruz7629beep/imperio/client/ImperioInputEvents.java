package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Sends a server-validated request when the airborne Second Jump key is pressed. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ImperioInputEvents {
    private ImperioInputEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;

        while (ImperioKeyBindings.SECOND_JUMP.consumeClick()) {
            var player = minecraft.player;
            if (player.onGround() || player.isFallFlying()) continue;
            ItemStack wings = player.getItemBySlot(EquipmentSlot.CHEST);
            if (!(wings.getItem() instanceof ElytraItem) && !wings.is(EquipmentTags.ELYTRA)) continue;
            if (EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("second_jump"), wings) <= 0) continue;
            ImperioNetwork.requestSecondJump();
        }

        while (ImperioKeyBindings.DODGE.consumeClick()) {
            var player = minecraft.player;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof CrossbowItem)) held = player.getOffhandItem();
            if (!(held.getItem() instanceof CrossbowItem)) continue;
            if (EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("tactical_reload"), held) <= 0) continue;
            ImperioNetwork.requestTacticalReload();
        }
    }
}
