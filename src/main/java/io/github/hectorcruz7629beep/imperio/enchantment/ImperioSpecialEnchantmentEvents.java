package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-side combat effects for Imperio's two first legendary enchantments. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ImperioSpecialEnchantmentEvents {
    private static final String DATA_KEY = "imperio_special_enchantments";
    private static final String TARGET_KEY = "void_echo_target";
    private static final String COUNT_KEY = "void_echo_count";
    private static final String TICK_KEY = "void_echo_last_tick";

    private ImperioSpecialEnchantmentEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getEntity() instanceof Player attacker)
                || event.getSource().getDirectEntity() != attacker) {
            return;
        }

        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }

        int echoLevel = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.VOID_ECHO.get(), weapon);
        int executionerLevel = EnchantmentHelper.getItemEnchantmentLevel(
                ModEnchantments.EXECUTIONERS_MARK.get(), weapon
        );

        if (echoLevel > 0) {
            applyVoidEcho(event, attacker, echoLevel);
        }

        if (executionerLevel > 0) {
            float maximumHealth = event.getEntity().getMaxHealth();
            if (maximumHealth > 0.0F && event.getEntity().getHealth() <= maximumHealth * 0.25F) {
                event.setAmount(event.getAmount() * (1.0F + 0.25F * executionerLevel));
            }
        }
    }

    private static void applyVoidEcho(LivingHurtEvent event, Player attacker, int level) {
        CompoundTag root = attacker.getPersistentData().getCompound(DATA_KEY);
        String targetId = event.getEntity().getStringUUID();
        long now = attacker.level().getGameTime();

        String previousTarget = root.getString(TARGET_KEY);
        long previousTick = root.getLong(TICK_KEY);
        int hits = root.getInt(COUNT_KEY);

        if (!targetId.equals(previousTarget) || now - previousTick > 80L) {
            hits = 0;
        }

        hits++;
        if (hits >= 3) {
            event.setAmount(event.getAmount() * (1.0F + 0.25F * level));
            hits = 0;
        }

        root.putString(TARGET_KEY, targetId);
        root.putLong(TICK_KEY, now);
        root.putInt(COUNT_KEY, hits);
        attacker.getPersistentData().put(DATA_KEY, root);
    }
}
