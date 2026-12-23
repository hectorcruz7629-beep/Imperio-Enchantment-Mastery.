package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * First executable pass of Imperio's custom enchantment effects.
 *
 * Effects with mechanics that need stamina, dodge APIs, custom projectiles,
 * world structures or entity-specific adapters remain registered and described
 * in the catalogue, but are deliberately not approximated here.
 */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class CustomEnchantmentEffects {
    private static final String ECHO_COUNT = "imperio_echo_verdugo_count";

    private CustomEnchantmentEffects() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }

        LivingEntity target = event.getEntity();
        Entity sourceEntity = event.getSource().getEntity();

        if (sourceEntity instanceof LivingEntity attacker && attacker != target) {
            ItemStack weapon = attacker.getMainHandItem();
            float amount = event.getAmount();
            int level;

            level = level(weapon, "juramento_del_hueco");
            if (level > 0 && attacker.getHealth() <= attacker.getMaxHealth() * 0.30F) {
                amount *= 1.0F + 0.08F * level;
            }

            level = level(weapon, "cazador_de_titanes");
            if (level > 0 && target.getMaxHealth() >= 40.0F) {
                amount *= 1.0F + 0.035F * level;
            }

            int nearby = countNearbyHostiles(target, attacker, 6.0D);
            level = level(weapon, "verdugo_solitario");
            if (level > 0 && nearby == 0) {
                amount *= 1.0F + 0.05F * level;
            }

            level = level(weapon, "segador_de_hordas");
            if (level > 0 && nearby > 0) {
                amount *= 1.0F + Math.min(5, nearby) * 0.025F * level;
            }

            level = Math.max(level(weapon, "luz_del_penitente"),
                    level(weapon, "flecha_del_alba"));
            if (level > 0 && target.getMobType() == MobType.UNDEAD) {
                amount += 0.75F * level;
            }

            level = level(weapon, "umbral_sombrio");
            if (level > 0 && target.level().getMaxLocalRawBrightness(target.blockPosition()) <= 7) {
                amount *= 1.0F + 0.04F * level;
            }

            level = level(weapon, "puñalada_del_olvido");
            if (level > 0 && isBackstab(attacker, target)) {
                amount *= 1.0F + 0.15F * level;
            }

            level = Math.max(level(weapon, "rompecorazas"),
                    level(weapon, "virote_perforacorazas"));
            if (level > 0) {
                amount *= 1.0F + 0.035F * level;
            }

            level = level(weapon, "sentencia");
            if (level > 0 && target.getHealth() <= target.getMaxHealth() * 0.10F) {
                amount *= 1.0F + 0.30F * level;
            }

            level = level(weapon, "primer_virote");
            if (level > 0 && target.getHealth() >= target.getMaxHealth() - 0.01F) {
                amount *= 1.0F + 0.08F * level;
            }

            level = level(weapon, "virote_final");
            if (level > 0 && target.getHealth() <= target.getMaxHealth() * 0.50F) {
                amount *= 1.0F + 0.08F * level;
            }

            level = level(weapon, "cazajefes");
            if (level > 0 && isBoss(target)) {
                amount *= 1.0F + 0.04F * level;
            }

            level = level(weapon, "ofrenda_vital");
            if (level > 0 && attacker.getHealth() > 1.0F + level * 0.5F) {
                attacker.setHealth(attacker.getHealth() - 0.5F * level);
                amount *= 1.0F + 0.12F * level;
            }

            level = level(weapon, "flecha_de_vida");
            if (level > 0 && attacker.getHealth() > 1.0F + level * 0.5F) {
                attacker.setHealth(attacker.getHealth() - 0.5F * level);
                amount *= 1.0F + 0.18F * level;
            }

            level = level(weapon, "virote_de_sangre");
            if (level > 0 && attacker.getHealth() > 1.0F + level * 0.5F) {
                attacker.setHealth(attacker.getHealth() - 0.5F * level);
                amount *= 1.0F + 0.15F * level;
            }

            level = level(weapon, "ojo_maldito");
            if (level > 0 && attacker.distanceTo(target) >= 16.0F) {
                amount *= 1.0F + 0.12F * level;
            } else if (level > 0 && attacker.distanceTo(target) <= 4.0F) {
                amount *= Math.max(0.10F, 1.0F - 0.25F * level);
            }

            level = level(weapon, "retroceso_brutal");
            if (level > 0) {
                amount *= 1.0F + 0.12F * level;
                attacker.knockback(0.35D * level,
                        target.getX() - attacker.getX(),
                        target.getZ() - attacker.getZ());
            }

            level = level(weapon, "eco_del_verdugo");
            if (level > 0) {
                int count = weapon.getOrCreateTag().getInt(ECHO_COUNT) + 1;
                if (count >= 3) {
                    amount *= 1.0F + 0.20F * level;
                    count = 0;
                }
                weapon.getOrCreateTag().putInt(ECHO_COUNT, count);
            }

            level = level(weapon, "marca_del_cazador");
            if (level > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50 + level * 20, 0));
                amount *= 1.0F + 0.025F * level;
            }

            event.setAmount(Math.max(0.0F, amount));
        }

        if (target instanceof ServerPlayer wearer) {
            float amount = event.getAmount();
            int protection = totalArmorLevel(wearer, "piel_de_ceniza");
            if (protection > 0) {
                amount *= Math.max(0.50F, 1.0F - 0.025F * protection);
            }

            protection = totalArmorLevel(wearer, "sello_contra_hechizos");
            if (protection > 0 && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MAGIC)) {
                amount *= Math.max(0.40F, 1.0F - 0.06F * protection);
            }

            protection = totalArmorLevel(wearer, "guardian_del_umbral");
            if (protection > 0 && sourceEntity != null && isBoss(sourceEntity)) {
                amount *= Math.max(0.50F, 1.0F - 0.05F * protection);
            }

            protection = totalArmorLevel(wearer, "baluarte");
            if (protection > 0 && wearer.getDeltaMovement().horizontalDistanceSqr() < 0.0025D) {
                amount *= Math.max(0.55F, 1.0F - 0.05F * protection);
            }

            protection = totalArmorLevel(wearer, "multitud_vana");
            int nearbyAttackers = countNearbyHostiles(wearer, null, 5.0D);
            if (protection > 0 && nearbyAttackers >= 2) {
                amount *= Math.max(0.55F, 1.0F - Math.min(5, nearbyAttackers) * 0.025F * protection);
            }

            protection = totalArmorLevel(wearer, "raices_firmes");
            if (protection > 0 && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)) {
                amount *= Math.max(0.50F, 1.0F - 0.08F * protection);
            }

            protection = totalArmorLevel(wearer, "ultimo_aliento");
            long nextSave = wearer.getPersistentData().getLong("imperio_last_aliento_ready");
            long now = wearer.level().getGameTime();
            if (protection > 0 && wearer.getHealth() - amount <= 0.0F && now >= nextSave) {
                amount = Math.max(0.0F, wearer.getHealth() - 1.0F);
                wearer.getPersistentData().putLong("imperio_last_aliento_ready", now + 1200L);
                wearer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
            }

            protection = totalArmorLevel(wearer, "armadura_hambrienta");
            if (protection > 0 && wearer.getFoodData().getFoodLevel() > 0) {
                amount *= Math.max(0.50F, 1.0F - 0.04F * protection);
                wearer.getFoodData().addExhaustion(0.35F * protection);
            }

            event.setAmount(Math.max(0.0F, amount));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }

        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            int healing = Math.max(level(weapon, "deuda_de_sangre"),
                    level(weapon, "sanguijuela"));
            if (healing > 0) {
                float recovered = Math.min(2.0F * healing, event.getAmount() * 0.12F * healing);
                attacker.heal(recovered);
            }

            int poison = Math.max(level(weapon, "veneno_de_cripta"),
                    Math.max(level(weapon, "flecha_sangrienta"),
                            Math.max(level(weapon, "punta_putrida"), level(weapon, "coral_cortante"))));
            if (poison > 0) {
                event.getEntity().addEffect(new MobEffectInstance(MobEffects.POISON, 30 + poison * 20, 0));
            }

            int slow = Math.max(level(weapon, "escarcha_del_sepulcro"),
                    Math.max(level(weapon, "flecha_ancla"), level(weapon, "punta_invernal")));
            if (slow > 0) {
                event.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        30 + slow * 20, Math.min(2, slow - 1)));
            }

            int fire = Math.max(level(weapon, "brasa_latente"),
                    Math.max(level(weapon, "punta_de_ascua"), level(weapon, "boca_de_fuego")));
            if (fire > 0) {
                event.getEntity().setSecondsOnFire(1 + fire);
            }

            int mark = Math.max(level(weapon, "ojo_de_halcon"), level(weapon, "ojo_del_aguila"));
            if (mark > 0) {
                event.getEntity().addEffect(new MobEffectInstance(MobEffects.GLOWING, 60 + mark * 20, 0));
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            ItemStack weapon = player.getMainHandItem();
            int harvest = level(weapon, "cosecha_de_almas");
            if (harvest > 0) {
                player.giveExperiencePoints(2 * harvest);
            }

            int breath = level(weapon, "aliento_del_guerrero");
            if (breath > 0) {
                player.getFoodData().eat(1 + breath, 0.2F);
            }
        }
    }

    private static int level(ItemStack stack, String id) {
        return ImperioCustomEnchantments.getLevel(stack, id);
    }

    private static int totalArmorLevel(ServerPlayer player, String id) {
        int total = 0;
        for (ItemStack armor : player.getArmorSlots()) {
            total += level(armor, id);
        }
        return total;
    }

    private static boolean isBoss(Entity entity) {
        return entity instanceof EnderDragon || entity instanceof WitherBoss;
    }

    private static boolean isBackstab(LivingEntity attacker, LivingEntity target) {
        if (attacker.distanceToSqr(target) > 36.0D) {
            return false;
        }
        return target.getViewVector(1.0F)
                .dot(attacker.position().subtract(target.position()).normalize()) < -0.45D;
    }

    private static int countNearbyHostiles(LivingEntity center, LivingEntity excluded, double radius) {
        List<LivingEntity> nearby = center.level().getEntitiesOfClass(
                LivingEntity.class,
                center.getBoundingBox().inflate(radius),
                entity -> entity != center
                        && entity != excluded
                        && entity.isAlive()
                        && !entity.isAlliedTo(center)
        );
        return nearby.size();
    }
}
