package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only input handling. No client classes are loaded on a dedicated server. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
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
        while (ImperioClientKeyMappings.OPEN_MASTERY.consumeClick()) {
            if (minecraft.player != null && minecraft.level != null) {
                minecraft.setScreen(new MasteryScreen());
            }
        }
    }
}
