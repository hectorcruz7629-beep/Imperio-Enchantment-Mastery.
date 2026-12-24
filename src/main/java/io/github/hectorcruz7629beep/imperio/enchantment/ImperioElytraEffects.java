package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/** Server-side movement, defense and elemental trail effects for elytra enchantments. */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImperioElytraEffects {
    private static final String STATE = "imperio_elytra_effects";

    private ImperioElytraEffects() {
    }

    private static ItemStack elytra(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty()) return ItemStack.EMPTY;
        return chest.getItem() instanceof ElytraItem || chest.is(EquipmentTags.ELYTRA)
                ? chest : ItemStack.EMPTY;
    }

    private static int level(ItemStack stack, String id) {
        if (stack.isEmpty()) return 0;
        Enchantment enchantment = ModEnchantments.get(id);
        return enchantment == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    private static boolean ready(CompoundTag state, String key, long now) {
        return state.getLong(key) <= now;
    }

    private static void setCooldown(CompoundTag state, String key, long now, int ticks) {
        state.putLong(key, now + ticks);
    }

    private static void trailDamage(Player player, ItemStack wings, String enchantment, long now) {
        int rank = level(wings, enchantment);
        if (rank <= 0) return;

        double radius = 2.0D + rank * 0.35D;
        for (LivingEntity target : player.level().getEntitiesOfClass(
                LivingEntity.class, player.getBoundingBox().inflate(radius),
                entity -> entity != player && entity.isAlive() && entity instanceof Enemy)) {
            switch (enchantment) {
                case "burning_trail" -> target.setSecondsOnFire(1 + rank);
                case "frozen_trail" -> target.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN, 25 + rank * 10, 0));
                case "toxic_trail" -> target.addEffect(new MobEffectInstance(
                        MobEffects.POISON, 25 + rank * 10, 0));
                default -> {
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        if (player.onGround()) player.getPersistentData().putBoolean("imperio_second_jump_used", false);
        ItemStack wings = elytra(player);
        if (wings.isEmpty()) return;

        long now = player.level().getGameTime();
        CompoundTag state = player.getPersistentData().getCompound(STATE);
        boolean flying = player.isFallFlying();

        int refuge = level(wings, "feather_shelter");
        if (!flying && refuge > 0 && player.fallDistance >= 10.0F && !player.onGround()
                && ready(state, "feather_shelter", now)) {
            player.startFallFlying();
            setCooldown(state, "feather_shelter", now, 200);
        }

        if (flying) {
            int updraft = level(wings, "updraft");
            if (updraft > 0 && (player.isOnFire() || player.isInLava())) {
                player.setDeltaMovement(player.getDeltaMovement().add(0.0D, 0.04D * updraft, 0.0D));
                player.hurtMarked = true;
            }

            int endlessGlide = level(wings, "endless_glide");
            int currentMastery = level(wings, "convergence_current_mastery");
            if ((endlessGlide > 0 || currentMastery > 0) && player.getDeltaMovement().y < -0.08D) {
                double factor = 0.05D * endlessGlide + 0.08D * currentMastery;
                player.setDeltaMovement(player.getDeltaMovement().x,
                        Math.min(-0.02D, player.getDeltaMovement().y + factor), player.getDeltaMovement().z);
                player.hurtMarked = true;
            }

            int ashBoost = level(wings, "ash_boost");
            int ashWings = level(wings, "ash_wings");
            if ((ashBoost > 0 || ashWings > 0) && player.isSprinting()
                    && ready(state, "ash_boost", now) && player.getFoodData().getFoodLevel() > 0) {
                float saturationCost = 0.25F * ashBoost + 0.38F * ashWings;
                player.getFoodData().addExhaustion(saturationCost);
                double boostPower = 0.25D + 0.10D * ashBoost + 0.12D * ashWings;
                player.setDeltaMovement(player.getDeltaMovement().add(player.getLookAngle().scale(boostPower)));
                player.hurtMarked = true;
                setCooldown(state, "ash_boost", now, Math.max(30, 50 - 3 * ashWings));
            }

            int aerialDodge = level(wings, "aerial_dodge");
            if (aerialDodge > 0 && player.isShiftKeyDown() && ready(state, "aerial_dodge", now)) {
                Vec3 side = player.getLookAngle().yRot((float) (Math.PI / 2.0D)).normalize();
                player.setDeltaMovement(player.getDeltaMovement().add(side.scale(0.25D + 0.12D * aerialDodge)));
                player.hurtMarked = true;
                setCooldown(state, "aerial_dodge", now, 35);
            }

            int stormTail = level(wings, "storm_tail");
            if (stormTail > 0 && player.level().isRainingAt(player.blockPosition())) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, Math.min(1, stormTail - 1), true, false));
            }

            int tightTurn = level(wings, "tight_turn");
            if (tightTurn > 0 && now % 5L == 0L) {
                Vec3 velocity = player.getDeltaMovement();
                Vec3 desired = player.getLookAngle().multiply(velocity.horizontalDistance(), 0.0D,
                        velocity.horizontalDistance());
                Vec3 steered = velocity.add(desired.subtract(velocity).scale(0.025D * tightTurn));
                player.setDeltaMovement(steered);
                player.hurtMarked = true;
            }

            int nightChild = level(wings, "night_child");
            long dayTime = player.level().getDayTime() % 24000L;
            boolean night = dayTime >= 13000L && dayTime <= 23000L;
            if (nightChild > 0 && night) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, Math.min(1, nightChild - 1), true, false));
            }

            int dyingEscape = level(wings, "dying_escape");
            if (dyingEscape > 0 && player.getHealth() <= player.getMaxHealth() * 0.25F
                    && ready(state, "dying_escape", now)) {
                player.setDeltaMovement(player.getDeltaMovement().add(player.getLookAngle().scale(0.18D * dyingEscape)));
                player.hurtMarked = true;
                setCooldown(state, "dying_escape", now, 120);
            }

            int icarus = level(wings, "icarus");
            if (icarus > 0 && player.getY() >= 192.0D) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, Math.min(1, icarus - 1), true, false));
                if (now % 40L == 0L) player.hurt(player.damageSources().onFire(), 0.5F * icarus);
            }

            int bloodFlight = level(wings, "blood_flight");
            if (bloodFlight > 0 && player.isSprinting() && ready(state, "blood_flight", now)
                    && player.getHealth() > 1.0F) {
                player.hurt(player.damageSources().magic(),
                        Math.min(player.getHealth() - 1.0F, 0.4F * bloodFlight));
                player.setDeltaMovement(player.getDeltaMovement().add(player.getLookAngle().scale(0.18D * bloodFlight)));
                player.hurtMarked = true;
                setCooldown(state, "blood_flight", now, 70);
            }

            int garGoyle = level(wings, "gargoyle_pact");
            if (garGoyle > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, Math.min(1, garGoyle - 1), true, false));
            }

            int boneWings = level(wings, "bone_wings");
            if (boneWings > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 0, true, false));
            }

            int silentFlight = level(wings, "silent_flight");
            if (silentFlight > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 25, 0, true, false));
            }

            int dawnAngel = level(wings, "dawn_angel");
            boolean day = dayTime < 12000L;
            if (dawnAngel > 0 && day && now % 40L == 0L) player.heal(0.25F * dawnAngel);

            int eagleEye = level(wings, "eagle_eye");
            if (eagleEye > 0 && now % 10L == 0L) {
                for (LivingEntity target : player.level().getEntitiesOfClass(
                        LivingEntity.class, player.getBoundingBox().inflate(14.0D),
                        entity -> entity != player && entity instanceof Enemy && entity.isAlive())) {
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 25, 0, true, false));
                }
            }

            int vulture = level(wings, "vulture_claw");
            if (vulture > 0 && now % 10L == 0L) {
                for (LivingEntity target : player.level().getEntitiesOfClass(
                        LivingEntity.class, player.getBoundingBox().inflate(1.8D),
                        entity -> entity != player && entity.isAlive() && entity.getBbHeight() <= 1.2F)) {
                    target.setDeltaMovement(target.getDeltaMovement().add(0.0D, 0.10D * vulture, 0.0D));
                    target.hurtMarked = true;
                }
            }

            if (now % 20L == 0L) {
                trailDamage(player, wings, "burning_trail", now);
                trailDamage(player, wings, "frozen_trail", now);
                trailDamage(player, wings, "toxic_trail", now);
            }
        } else {
            int gargoyle = level(wings, "gargoyle_pact");
            if (gargoyle > 0) {
                state.putBoolean("gargoyle_grounded", true);
            }
        }

        int ravenWings = level(wings, "raven_wings");
        if (ravenWings > 0 && now % 20L == 0L && wings.getDamageValue() > 0) {
            // Small automatic repair represents the enchantment's reduced wear.
            if (wings.getDamageValue() > 0 && player.getRandom().nextInt(100) < 3 * ravenWings) {
                wings.setDamageValue(Math.max(0, wings.getDamageValue() - 1));
            }
        }
        saveState(player, state);
    }

    private static void saveState(Player player, CompoundTag state) {
        player.getPersistentData().put(STATE, state);
    }

    @SubscribeEvent
    public static void onElytraFall(LivingFallEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof Player player)) return;
        ItemStack wings = elytra(player);
        if (wings.isEmpty()) return;
        int impact = level(wings, "falling_impact");
        if (impact <= 0 || event.getDistance() < 5.0F) return;
        float damage = Math.min(10.0F, event.getDistance() * (0.35F * impact));
        for (LivingEntity target : player.level().getEntitiesOfClass(
                LivingEntity.class, player.getBoundingBox().inflate(3.0D + impact),
                entity -> entity != player && entity.isAlive())) {
            target.hurt(player.damageSources().magic(), damage);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25 + impact * 8, 0));
        }
    }

    @SubscribeEvent
    public static void onElytraDamage(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof Player player)) return;
        ItemStack wings = elytra(player);
        if (wings.isEmpty()) return;

        float damage = event.getAmount();
        boolean flying = player.isFallFlying();

        int lead = level(wings, "lead_feathers");
        if (lead > 0 && (event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypes.FLY_INTO_WALL))) {
            damage *= 1.0F - 0.08F * lead;
        }

        int softLanding = level(wings, "soft_landing");
        if (softLanding > 0 && event.getSource().is(DamageTypeTags.IS_FALL)) {
            damage *= 1.0F - 0.10F * softLanding;
        }

        int windShield = level(wings, "wind_shield");
        if (windShield > 0 && flying && event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
            damage *= 1.0F - 0.05F * windShield;
        }

        int warWings = level(wings, "war_wings");
        if (warWings > 0 && flying) damage *= 1.0F - 0.04F * warWings;

        int foldedMantle = level(wings, "folded_mantle");
        if (foldedMantle > 0 && !flying) damage *= 1.0F - 0.04F * foldedMantle;

        int gargoyle = level(wings, "gargoyle_pact");
        if (gargoyle > 0 && !flying) damage *= 1.0F - 0.08F * gargoyle;

        int icarus = level(wings, "icarus");
        if (icarus > 0 && flying && player.getY() >= 192.0D
                && event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
            damage *= 1.0F - 0.03F * icarus;
        }

        event.setAmount(Math.max(0.0F, damage));
    }
}
