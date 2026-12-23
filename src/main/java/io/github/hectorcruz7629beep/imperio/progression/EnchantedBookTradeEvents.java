package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Keeps normal enchanted-book villager trades as a late-game source.
 * Books obtained from mobs, loot or other mods are still subject to the
 * same material requirements when applied at an anvil.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EnchantedBookTradeEvents {
    private EnchantedBookTradeEvents() {
    }

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.LIBRARIAN) {
            return;
        }

        for (int level = 1; level <= 4; level++) {
            List<VillagerTrades.ItemListing> trades = event.getTrades().get(level);
            if (trades == null) {
                continue;
            }

            trades.removeIf(EnchantedBookTradeEvents::isVanillaEnchantedBookTrade);
        }
    }

    private static boolean isVanillaEnchantedBookTrade(VillagerTrades.ItemListing listing) {
        String className = listing.getClass().getName();
        return className.contains("VillagerTrades$EnchantBookForEmeralds")
                || className.endsWith("EnchantBookForEmeralds");
    }
}
