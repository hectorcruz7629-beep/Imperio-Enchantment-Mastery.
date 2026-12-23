package io.github.hectorcruz7629beep.imperio.menu;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeReloadListener;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

/**
 * Replaces the vanilla enchanting-table opening with Imperio's mastery workstation.
 * Both logical sides cancel vanilla's screen; the server opens the synchronized menu.
 */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class MasteryTableInteraction {
    private MasteryTableInteraction() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickEnchantingTable(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().getBlockState(event.getPos()).is(Blocks.ENCHANTING_TABLE)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (event.getLevel().isClientSide
                || !(event.getEntity() instanceof ServerPlayer player)
                || player.isSpectator()) {
            return;
        }

        var tablePosition = event.getPos();
        byte[] treePayload = SkillTreeReloadListener.createClientPayload();

        NetworkHooks.openScreen(
                player,
                new SimpleMenuProvider(
                        (containerId, inventory, serverPlayer) ->
                                new MasteryMenu(containerId, inventory, tablePosition),
                        Component.translatable("screen.imperio_enchantment_mastery.title")
                ),
                buffer -> {
                    buffer.writeBlockPos(tablePosition);
                    buffer.writeByteArray(treePayload);
                }
        );
    }
}
