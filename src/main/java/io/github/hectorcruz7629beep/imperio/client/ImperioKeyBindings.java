package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Configurable client key for the Second Jump elytra enchantment. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class ImperioKeyBindings {
    public static final KeyMapping SECOND_JUMP = new KeyMapping(
            "key.imperio_enchantment_mastery.second_jump",
            GLFW.GLFW_KEY_SPACE,
            "key.categories.movement"
    );

    public static final KeyMapping DODGE = new KeyMapping(
            "key.imperio_enchantment_mastery.dodge",
            GLFW.GLFW_KEY_LEFT_ALT,
            "key.categories.movement"
    );

    private ImperioKeyBindings() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(SECOND_JUMP);
        event.register(DODGE);
    }
}
