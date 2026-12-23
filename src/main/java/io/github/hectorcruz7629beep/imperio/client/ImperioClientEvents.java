package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Opens the local preview screen. Unlocking and spending XP are intentionally disabled. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ImperioClientEvents {
    private ImperioClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (ImperioClientKeys.OPEN_SCREEN.consumeClick()
                && minecraft.player != null
                && minecraft.screen == null) {
            ItemStack heldItem = minecraft.player.getMainHandItem().copy();
            ImperioNetwork.requestTreeData();
            minecraft.setScreen(new ImperioEnchantmentScreen(heldItem));
        }
    }
}
