package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.menu.ImperioMenus;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterMenuScreensEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only registration for the screen opened by the enchanting table menu. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class ImperioClientMenuScreens {
    private ImperioClientMenuScreens() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ImperioMenus.MASTERY.get(), MasteryScreen::new);
    }
}
