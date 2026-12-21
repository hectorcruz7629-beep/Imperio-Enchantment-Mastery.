package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side XP sources for the first mastery milestone.
 *
 * XP is awarded to the actual stack participating in the action. Each item's
 * NBT mastery record is independent from every other copy of the same item type.
 */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ItemMasteryEvents {
    private ItemMasteryEvents() {
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }

        long experience = Math.max(1L, (long) Math.ceil(event.getAmount()));

        // Direct melee damage awards mastery to the weapon held at the time.
        if (event.getSource().getEntity() instanceof Player attacker
                && event.getSource().getDirectEntity() == attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            if (EquipmentTags.isMeleeWeapon(weapon)) {
                ItemMasteryData.addExperience(weapon, experience);
            }
        }

        // Each tagged armor piece gains mastery when its wearer takes damage.
        if (event.getEntity() instanceof Player wearer) {
            for (ItemStack armorPiece : wearer.getArmorSlots()) {
                if (EquipmentTags.isArmor(armorPiece)) {
                    ItemMasteryData.addExperience(armorPiece, experience);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.isCanceled()
                || !event.hasAmmo()
                || !(event.getEntity() instanceof ServerPlayer)) {
            return;
        }

        ItemStack bow = event.getBow();
        if (EquipmentTags.isRangedWeapon(bow)) {
            // The Forge event covers the vanilla bow/crossbow release path.
            ItemMasteryData.addExperience(bow, 1L);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }

        ItemStack tool = player.getMainHandItem();
        if (EquipmentTags.isTool(tool)) {
            ItemMasteryData.addExperience(tool, 1L);
        }
    }
}
