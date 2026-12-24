package io.github.hectorcruz7629beep.imperio.client;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeClientCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Replaces the vanilla enchanting-table screen with Imperio's progression interface. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ImperioClientEvents {
    private ImperioClientEvents() {
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof EnchantmentScreen)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        ItemStack heldItem = minecraft.player.getMainHandItem().copy();
        // Do not replace the vanilla table for an empty hand or a non-equipment
        // item (for example the table block itself). Imperio's tree is for the
        // actual compatible item held by the player.
        if (heldItem.isEmpty() || !EquipmentTags.isMasteryEligible(heldItem)) {
            return;
        }

        SkillTreeClientCache.beginRequest();
        ImperioNetwork.requestTreeData();
        event.setNewScreen(new ImperioEnchantmentScreen(heldItem));
    }
}
