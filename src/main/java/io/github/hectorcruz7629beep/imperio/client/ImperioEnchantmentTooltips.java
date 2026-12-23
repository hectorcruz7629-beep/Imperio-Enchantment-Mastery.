package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.enchantment.ImperioCustomEnchantments;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Adds short catalogue descriptions below Imperio's registered enchantment names. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ImperioEnchantmentTooltips {
    private ImperioEnchantmentTooltips() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        var enchantments = EnchantmentHelper.getEnchantments(event.getItemStack());
        for (ImperioCustomEnchantments.Registered entry : ImperioCustomEnchantments.registered()) {
            if (!entry.enchantment().isPresent()) {
                continue;
            }
            int level = enchantments.getOrDefault(entry.enchantment().get(), 0);
            if (level <= 0) {
                continue;
            }

            String key = "enchantment." + ImperioEnchantmentMastery.MOD_ID
                    + "." + entry.definition().id() + ".desc";
            event.getToolTip().add(Component.translatable(key)
                    .withStyle(style -> style.withColor(0xFFB9A4D8)));
        }
    }
}
