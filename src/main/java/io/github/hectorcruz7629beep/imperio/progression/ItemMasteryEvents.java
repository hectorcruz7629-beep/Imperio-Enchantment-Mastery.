package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-side mastery XP sources for vanilla equipment families. */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ItemMasteryEvents {
    private ItemMasteryEvents() {}

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) return;
        double damage = event.getAmount();
        if (event.getSource().getEntity() instanceof Player attacker
                && event.getSource().getDirectEntity() == attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            if (EquipmentTags.isMeleeWeapon(weapon)) {
                ItemMasteryData.addExperience(weapon, damage * ImperioConfig.COMMON.meleeXpPerDamage.get());
            }
        }
        if (event.getEntity() instanceof Player wearer) {
            double xp = damage * ImperioConfig.COMMON.armorXpPerDamage.get();
            for (ItemStack piece : wearer.getArmorSlots()) {
                if (EquipmentTags.isArmor(piece)) ItemMasteryData.addExperience(piece, xp);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTotemUsed(LivingUseTotemEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer)
                || event.getTotem().isEmpty()) return;
        ItemMasteryData.addExperience(
                event.getTotem(),
                ImperioConfig.COMMON.totemXpPerUse.get()
        );
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack shield = player.getUseItem();
        if (EquipmentTags.isArmor(shield)) {
            ItemMasteryData.addExperience(shield, event.getBlockedDamage() * ImperioConfig.COMMON.armorXpPerDamage.get());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.isCanceled() || !event.hasAmmo() || !(event.getEntity() instanceof ServerPlayer)) return;
        ItemStack bow = event.getBow();
        if (!bow.isEmpty() && (bow.getItem() instanceof BowItem
                || (ImperioConfig.COMMON.tagBasedEquipmentEnabled.get() && bow.is(EquipmentTags.BOWS)))) {
            ItemMasteryData.addExperience(bow, ImperioConfig.COMMON.rangedXpPerShot.get());
        }
    }

    /** Crossbows spawn arrows through EntityJoinLevelEvent instead of ArrowLooseEvent. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCrossbowProjectile(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()
                || !(event.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof ServerPlayer player)) return;

        ItemStack crossbow = player.getMainHandItem();
        if (crossbow.isEmpty() || (!(crossbow.getItem() instanceof CrossbowItem)
                && !(ImperioConfig.COMMON.tagBasedEquipmentEnabled.get() && crossbow.is(EquipmentTags.CROSSBOWS)))) {
            crossbow = player.getOffhandItem();
        }
        if (crossbow.isEmpty() || (!(crossbow.getItem() instanceof CrossbowItem)
                && !(ImperioConfig.COMMON.tagBasedEquipmentEnabled.get() && crossbow.is(EquipmentTags.CROSSBOWS)))) return;

        double xp = ImperioConfig.COMMON.rangedXpPerShot.get();
        if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MULTISHOT, crossbow) > 0) xp /= 3.0D;
        ItemMasteryData.addExperience(crossbow, xp);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTridentReleased(LivingEntityUseItemEvent.Stop event) {
        if (event.getEntity() instanceof ServerPlayer && event.getItem().getItem() instanceof TridentItem) {
            ItemMasteryData.addExperience(event.getItem(), ImperioConfig.COMMON.rangedXpPerShot.get());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFishingCatch(ItemFishedEvent event) {
        if (event.isCanceled() || !(event.getHookEntity().getOwner() instanceof ServerPlayer player)) return;
        ItemStack rod = player.getMainHandItem();
        if (!EquipmentTags.isFishingRod(rod)) rod = player.getOffhandItem();
        if (EquipmentTags.isFishingRod(rod)) ItemMasteryData.addExperience(rod, ImperioConfig.COMMON.fishingXpPerCatch.get());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)) return;
        ItemStack tool = player.getMainHandItem();
        if (EquipmentTags.isTool(tool)) ItemMasteryData.addExperience(tool, ImperioConfig.COMMON.toolXpPerBlock.get());
    }
}
