package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/**
 * First gameplay batch for Imperio's catalogue.
 *
 * This class intentionally implements reusable server-side combat, defense,
 * food-saturation and pact mechanics. Enchantments whose behavior depends on
 * arrows, crossbows, tridents, elytra, mining, farming or fishing are handled
 * by their own follow-up event systems.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImperioCatalogEffects {
    private static final String DATA = "imperio_catalog_effects";
    private static final String RECUSION_GUARD = "imperio_catalog_secondary_hit";
    private static final String MARTYR_GUARD = "imperio_martyr_transfer";
    private static final String PHANTOM_STEP_MOMENTUM = "phantom_step_damage_momentum";
    private static final String PHANTOM_STEP_MOMENTUM_TICK = "phantom_step_momentum_tick";
    private static final float PHANTOM_STEP_MOMENTUM_DECAY_PER_TICK = 0.10F;
    private static final float PHANTOM_STEP_CHANCE_PER_DAMAGE = 0.005F;
    private static final float PHANTOM_STEP_MAX_MOMENTUM = 80.0F;
    private static final long PHANTOM_STEP_COOLDOWN_TICKS = 30L;
    private static final UUID CROW_DANCE_MODIFIER =
            UUID.fromString("2c1f71a3-0d93-4f44-aab5-65d90a9b7d12");

    private ImperioCatalogEffects() {
    }

    private static int level(ItemStack stack, String id) {
        Enchantment enchantment = ModEnchantments.get(id);
        return enchantment == null || stack.isEmpty()
                ? 0 : EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    private static int armorLevel(Player player, String id) {
        int maximum = 0;
        for (ItemStack piece : player.getArmorSlots()) {
            maximum = Math.max(maximum, level(piece, id));
        }
        return maximum;
    }

    private static CompoundTag data(Entity entity) {
        return entity.getPersistentData().getCompound(DATA);
    }

    private static void save(Entity entity, CompoundTag tag) {
        entity.getPersistentData().put(DATA, tag);
    }

    private static boolean isBossLike(LivingEntity target) {
        // Vanilla has no universal boss marker across mods. The health threshold
        // is a safe fallback; integrations can refine this through datapacks later.
        return target.getMaxHealth() >= 100.0F;
    }

    private static int nearbyEnemies(LivingEntity center, double radius) {
        return center.level().getEntitiesOfClass(
                LivingEntity.class,
                center.getBoundingBox().inflate(radius),
                entity -> entity != center && entity.isAlive() && entity instanceof Enemy
        ).size();
    }

    private static void addMagicDamage(Player attacker, LivingEntity target, float amount) {
        if (amount <= 0.0F || !target.isAlive()) return;
        target.hurt(attacker.damageSources().magic(), amount);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) return;

        LivingEntity victim = event.getEntity();
        if (event.getSource().getEntity() instanceof Player attacker
                && event.getSource().getDirectEntity() == attacker) {
            applyMeleeEffects(event, attacker, victim);
        }

        if (victim instanceof Player player) {
            applyArmorEffects(event, player);
        }
    }

    /**
     * Records the real damage a player deals while wearing Paso Fantasma.
     * Momentum decays over time, so sustained combat raises the dodge chance
     * without leaving it permanently charged outside combat.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDamageDealt(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) return;
        if (!(event.getSource().getEntity() instanceof Player attacker)
                || attacker == event.getEntity()
                || armorLevel(attacker, "phantom_step") <= 0) {
            return;
        }

        long now = attacker.level().getGameTime();
        CompoundTag state = data(attacker);
        float momentum = state.getFloat(PHANTOM_STEP_MOMENTUM);
        long previousTick = state.getLong(PHANTOM_STEP_MOMENTUM_TICK);
        if (previousTick > 0L && now > previousTick) {
            momentum = Math.max(0.0F, momentum
                    - (now - previousTick) * PHANTOM_STEP_MOMENTUM_DECAY_PER_TICK);
        }

        momentum = Math.min(PHANTOM_STEP_MAX_MOMENTUM, momentum + event.getAmount());
        state.putFloat(PHANTOM_STEP_MOMENTUM, momentum);
        state.putLong(PHANTOM_STEP_MOMENTUM_TICK, now);
        save(attacker, state);
    }

    /**
     * Paso Fantasma has a binary result: a successful roll cancels the whole hit.
     * Its chance grows with damage dealt recently and is capped by enchantment rank.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPhantomStepDodge(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getEntity() instanceof Player player)
                || event.getAmount() <= 0.0F
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        int rank = armorLevel(player, "phantom_step");
        if (rank <= 0) return;

        long now = player.level().getGameTime();
        CompoundTag state = data(player);
        if (now < state.getLong("phantom_step_ready")) return;

        float momentum = state.getFloat(PHANTOM_STEP_MOMENTUM);
        long previousTick = state.getLong(PHANTOM_STEP_MOMENTUM_TICK);
        if (previousTick > 0L && now > previousTick) {
            momentum = Math.max(0.0F, momentum
                    - (now - previousTick) * PHANTOM_STEP_MOMENTUM_DECAY_PER_TICK);
        }
        momentum = Math.min(PHANTOM_STEP_MAX_MOMENTUM, momentum);

        float baseChance = 0.05F * Math.min(3, rank);
        float rankCap = switch (Math.min(3, rank)) {
            case 1 -> 0.25F;
            case 2 -> 0.40F;
            default -> 0.55F;
        };
        float chance = Math.min(rankCap,
                baseChance + momentum * PHANTOM_STEP_CHANCE_PER_DAMAGE);

        // One roll every 1.5 seconds, whether it succeeds or fails.
        state.putLong("phantom_step_ready", now + PHANTOM_STEP_COOLDOWN_TICKS);
        state.putFloat(PHANTOM_STEP_MOMENTUM, momentum);
        state.putLong(PHANTOM_STEP_MOMENTUM_TICK, now);

        if (player.getRandom().nextFloat() < chance) {
            // A successful dodge spends part of the stored combat momentum.
            state.putFloat(PHANTOM_STEP_MOMENTUM, momentum * 0.35F);
            // Preserve the synergy with Paso del Duelista / Contraataque Espectral.
            state.putLong("phantom_ready_until", now + 60L);
            save(player, state);
            event.setCanceled(true);
            return;
        }

        save(player, state);
    }

    private static void applyMeleeEffects(LivingHurtEvent event, Player attacker, LivingEntity target) {
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) return;

        CompoundTag state = data(attacker);
        long now = attacker.level().getGameTime();
        String targetId = target.getStringUUID();
        float damage = event.getAmount();

        int voidEcho = level(weapon, "void_echo");
        if (voidEcho > 0) {
            boolean sameSequence = targetId.equals(state.getString("void_echo_target"))
                    && now - state.getLong("void_echo_tick") <= 80L;
            int hits = sameSequence ? state.getInt("void_echo_hits") + 1 : 1;
            if (hits >= 3) {
                damage *= 1.25F;
                hits = 0;
            }
            state.putString("void_echo_target", targetId);
            state.putInt("void_echo_hits", hits);
            state.putLong("void_echo_tick", now);
        }

        int executionersMark = level(weapon, "executioners_mark");
        if (executionersMark > 0 && target.getHealth() <= target.getMaxHealth() * 0.25F) {
            damage *= 1.25F;
        }

        int debtorEdge = level(weapon, "debtor_edge");
        if (debtorEdge > 0) {
            boolean sameTarget = targetId.equals(state.getString("debtor_edge_target"))
                    && now - state.getLong("debtor_edge_tick") <= 60L;
            int combo = sameTarget ? Math.min(8, state.getInt("debtor_edge_combo") + 1) : 1;
            damage *= 1.0F + 0.025F * debtorEdge * combo;
            state.putString("debtor_edge_target", targetId);
            state.putInt("debtor_edge_combo", combo);
            state.putLong("debtor_edge_tick", now);
            if (combo % 3 == 0) attacker.getFoodData().addExhaustion(0.12F * debtorEdge);
        }

        int butcherOath = level(weapon, "butcher_oath");
        if (butcherOath > 0) {
            boolean marked = targetId.equals(state.getString("butcher_oath_target"))
                    && now <= state.getLong("butcher_oath_expires");
            if (marked) {
                damage *= 1.0F + 0.08F * butcherOath;
            } else {
                damage *= 0.90F;
                state.putString("butcher_oath_target", targetId);
                state.putLong("butcher_oath_expires", now + 120L);
            }
        }

        int brittleSteel = level(weapon, "brittle_steel");
        int targetArmor = target.getArmorValue();
        if (brittleSteel > 0 && targetArmor > 0) {
            damage *= 1.0F + Math.min(0.20F, targetArmor * 0.0125F * brittleSteel);
            if (weapon.isDamageableItem() && now - state.getLong("brittle_steel_wear_tick") >= 20L) {
                weapon.hurtAndBreak(1, attacker,
                        entity -> entity.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
                state.putLong("brittle_steel_wear_tick", now);
            }
        }

        int stockStrike = level(weapon, "stock_strike");
        if (stockStrike > 0 && weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 18 + 8 * stockStrike, 1));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 18 + 8 * stockStrike, 0));
            net.minecraft.world.phys.Vec3 recoil = target.position().subtract(attacker.position()).normalize();
            target.setDeltaMovement(target.getDeltaMovement().add(recoil.scale(0.10D * stockStrike)));
            target.hurtMarked = true;
        }

        ItemStack wings = attacker.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        int hawkDive = level(wings, "hawk_dive");
        if (hawkDive > 0 && attacker.isFallFlying() && attacker.getDeltaMovement().y < -0.15D) {
            damage *= 1.0F + 0.07F * hawkDive;
        }

        int bloodDebt = level(weapon, "blood_debt");
        if (bloodDebt > 0) {
            long lastDamageTick = state.getLong("blood_debt_tick");
            float recentDamage = state.getFloat("blood_debt_damage");
            if (now - lastDamageTick <= 100L && recentDamage > 0.0F) {
                float restore = Math.min(recentDamage * (0.12F * bloodDebt), 1.5F * bloodDebt);
                attacker.heal(restore);
                state.putFloat("blood_debt_damage", Math.max(0.0F, recentDamage - restore * 2.0F));
            }
        }

        int hollowOath = level(weapon, "hollow_oath");
        if (hollowOath > 0 && attacker.getHealth() <= attacker.getMaxHealth() * 0.30F) {
            damage *= 1.0F + 0.08F * hollowOath;
        }

        int hunterMark = level(weapon, "hunter_mark");
        if (hunterMark > 0) {
            String markedTarget = state.getString("hunter_mark_target");
            long markExpires = state.getLong("hunter_mark_expires");
            if (targetId.equals(markedTarget) && now <= markExpires) {
                damage *= 1.0F + 0.06F * hunterMark;
            }
            state.putString("hunter_mark_target", targetId);
            state.putLong("hunter_mark_expires", now + 100L);
        }

        int titanHunter = level(weapon, "titan_hunter");
        if (titanHunter > 0 && target.getMaxHealth() >= 80.0F) {
            damage *= 1.0F + 0.05F * titanHunter + 0.01F * titanHunter * (titanHunter - 1);
        }
        int colossusHunter = level(weapon, "convergence_colossus_hunter");
        if (colossusHunter > 0 && target.getMaxHealth() >= 80.0F
                && targetId.equals(state.getString("hunter_mark_target"))
                && now <= state.getLong("hunter_mark_expires")) {
            damage *= 1.0F + 0.25F * colossusHunter;
        }

        int loneExecutioner = level(weapon, "lone_executioner");
        if (loneExecutioner > 0 && nearbyEnemies(target, 8.0D) == 0) {
            damage *= 1.0F + 0.05F * loneExecutioner;
        }

        int hordeReaper = level(weapon, "horde_reaper");
        if (hordeReaper > 0) {
            int enemies = Math.min(6, nearbyEnemies(target, 8.0D));
            if (enemies > 0) damage *= 1.0F + 0.025F * hordeReaper * enemies;
        }

        int penitentLight = level(weapon, "penitent_light");
        if (penitentLight > 0 && target.getMobType() == MobType.UNDEAD) {
            damage *= 1.0F + 0.08F * penitentLight;
        }

        int shadowThreshold = level(weapon, "shadow_threshold");
        if (shadowThreshold > 0
                && target.level().getMaxLocalRawBrightness(target.blockPosition()) <= 4) {
            damage *= 1.0F + 0.05F * shadowThreshold;
        }

        int backstab = level(weapon, "oblivion_backstab");
        if (backstab > 0) {
            net.minecraft.world.phys.Vec3 toAttacker = attacker.position().subtract(target.position()).normalize();
            if (target.getLookAngle().dot(toAttacker) < -0.35D) {
                damage *= 1.0F + 0.12F * backstab;
            }
        }

        int armorBreaker = level(weapon, "armor_breaker");
        if (armorBreaker > 0 && target.getAttribute(Attributes.ARMOR) != null) {
            double armor = target.getAttributeValue(Attributes.ARMOR);
            if (armor > 0.0D) {
                damage *= 1.0F + Math.min(0.24F, (float) (armor * 0.004D * armorBreaker));
            }
        }

        int sentence = level(weapon, "sentence");
        if (sentence > 0 && !isBossLike(target)
                && target.getHealth() <= target.getMaxHealth() * 0.15F) {
            damage *= 1.0F + 0.15F * sentence;
        }
        int crimsonHarvester = level(weapon, "convergence_crimson_harvester");
        if (crimsonHarvester > 0 && !isBossLike(target)
                && target.getHealth() <= target.getMaxHealth() * 0.15F
                && state.getInt("crimson_bleed_" + targetId) > 0) {
            damage *= 1.0F + 0.25F * crimsonHarvester;
        }

        int patientEdge = level(weapon, "patient_edge");
        if (patientEdge > 0) {
            long previous = state.getLong("patient_edge_tick");
            if (previous == 0L || now - previous >= 60L) {
                damage *= 1.0F + 0.12F * patientEdge;
            }
        }

        int crowDance = level(weapon, "crow_dance");
        if (crowDance > 0) {
            int streak = state.getInt("crow_dance_streak");
            if (!targetId.equals(state.getString("crow_dance_target")) || now - state.getLong("crow_dance_tick") > 40L) {
                streak = 0;
            }
            streak = Math.min(5, streak + 1);
            damage *= 1.0F + 0.02F * crowDance * (streak - 1);
            AttributeInstance attackSpeed = attacker.getAttribute(Attributes.ATTACK_SPEED);
            if (attackSpeed != null) {
                attackSpeed.removeModifier(CROW_DANCE_MODIFIER);
                attackSpeed.addTransientModifier(new AttributeModifier(
                        CROW_DANCE_MODIFIER,
                        "Imperio: Danza de Cuervos",
                        0.04D * crowDance * streak,
                        AttributeModifier.Operation.MULTIPLY_BASE
                ));
                state.putLong("crow_dance_speed_until", now + 40L);
            }
            state.putInt("crow_dance_streak", streak);
            state.putString("crow_dance_target", targetId);
            state.putLong("crow_dance_tick", now);
        }

        int duelistStep = level(weapon, "duelist_step");
        int phantomCounter = level(weapon, "convergence_phantom_counter");
        if ((duelistStep > 0 || phantomCounter > 0) && state.getLong("phantom_ready_until") >= now) {
            damage *= 1.0F + 0.10F * duelistStep + 0.08F * phantomCounter;
            state.remove("phantom_ready_until");
        }

        int counteredge = level(weapon, "counteredge");
        if (counteredge > 0 && state.getLong("counteredge_ready_until") >= now) {
            damage *= 1.0F + 0.12F * counteredge;
            state.remove("counteredge_ready_until");
        }
        if (state.getLong("contained_rage_ready_until") >= now) {
            int rageLevel = armorLevel(attacker, "contained_rage");
            damage *= 1.0F + 0.06F * rageLevel;
            state.remove("contained_rage_ready_until");
        }
        if (state.getLong("phantom_counter_ready_until") >= now) {
            int phantomCounterLevel = armorLevel(attacker, "convergence_phantom_counter");
            damage *= 1.0F + 0.08F * phantomCounterLevel;
            state.remove("phantom_counter_ready_until");
        }

        int giantWeight = level(weapon, "giant_weight");
        if (giantWeight > 0) {
            damage *= 1.0F + 0.08F * giantWeight;
            target.knockback(0.20D * giantWeight,
                    attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
        }

        int crystalEdge = level(weapon, "crystal_edge");
        if (crystalEdge > 0) {
            damage *= 1.0F + 0.18F * crystalEdge;
            weapon.hurtAndBreak(3 * crystalEdge, attacker,
                    entity -> entity.broadcastBreakEvent(net.minecraft.world.entity.EquipmentSlot.MAINHAND));
        }

        int vitalOffering = level(weapon, "vital_offering");
        if (vitalOffering > 0 && attacker.getHealth() > 1.0F) {
            float cost = Math.min(attacker.getHealth() - 1.0F, 0.5F * vitalOffering);
            if (cost > 0.0F) {
                attacker.hurt(attacker.damageSources().magic(), cost);
                damage *= 1.0F + 0.12F * vitalOffering;
            }
        }

        int weaponHunger = level(weapon, "weapon_hunger");
        if (weaponHunger > 0) {
            int kills = state.getInt("weapon_hunger_kills");
            damage *= 1.0F + Math.min(0.35F, kills * 0.0075F * weaponHunger);
        }

        int stancebreaker = level(weapon, "stancebreaker");
        if (stancebreaker > 0) {
            int hits = state.getInt("stancebreaker_hits");
            if (!targetId.equals(state.getString("stancebreaker_target"))
                    || now - state.getLong("stancebreaker_tick") > 60L) {
                hits = 0;
            }
            hits++;
            int requiredHits = Math.max(2, 5 - stancebreaker);
            if (hits >= requiredHits) {
                boolean boss = isBossLike(target);
                int stunDuration = boss
                        ? Math.min(21, 12 + 3 * (stancebreaker - 1))
                        : Math.min(59, 35 + 8 * (stancebreaker - 1));
                int amplifier = Math.min(1, (stancebreaker - 1) / 2);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        stunDuration, amplifier));
                hits = 0;
            }
            state.putInt("stancebreaker_hits", hits);
            state.putString("stancebreaker_target", targetId);
            state.putLong("stancebreaker_tick", now);
        }

        int executionersEcho = level(weapon, "executioners_echo");
        if (executionersEcho > 0) {
            int hits = state.getInt("executioners_echo_hits");
            if (!targetId.equals(state.getString("executioners_echo_target")) || now - state.getLong("executioners_echo_tick") > 60L) {
                hits = 0;
            }
            hits++;
            if (hits >= 3 && !state.getBoolean(RECUSION_GUARD)) {
                float echoDamage = damage * (0.15F * executionersEcho);
                int resonantBreak = level(weapon, "convergence_resonant_break");
                if (resonantBreak > 0 && state.getInt("stancebreaker_hits") >= 2) {
                    echoDamage += damage * 0.25F * resonantBreak;
                }
                state.putBoolean(RECUSION_GUARD, true);
                save(attacker, state);
                addMagicDamage(attacker, target, echoDamage);
                state = data(attacker);
                state.remove(RECUSION_GUARD);
                hits = 0;
            }
            state.putInt("executioners_echo_hits", hits);
            state.putString("executioners_echo_target", targetId);
            state.putLong("executioners_echo_tick", now);
        }

        int latentEmber = level(weapon, "latent_ember");
        if (latentEmber > 0) {
            int hits = state.getInt("latent_ember_hits");
            if (!targetId.equals(state.getString("latent_ember_target")) || now - state.getLong("latent_ember_tick") > 80L) hits = 0;
            hits++;
            if (hits >= 5) {
                target.setSecondsOnFire(2 + latentEmber);
                hits = 0;
            }
            state.putInt("latent_ember_hits", hits);
            state.putString("latent_ember_target", targetId);
            state.putLong("latent_ember_tick", now);
        }

        int graveFrost = level(weapon, "grave_frost");
        if (graveFrost > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20 + 10 * graveFrost,
                    Math.min(1, (graveFrost - 1) / 2)));
        }

        int cryptVenom = level(weapon, "crypt_venom");
        if (cryptVenom > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 30 + 15 * cryptVenom,
                    cryptVenom >= 3 ? 1 : 0));
        }

        int crimsonBleed = level(weapon, "crimson_bleed");
        if (crimsonBleed > 0 && target.getMaxHealth() > 0.0F) {
            int stacks = state.getInt("crimson_bleed_" + targetId);
            stacks = Math.min(4, stacks + 1);
            if (stacks >= 4) {
                float bleed = Math.min(target.getMaxHealth() * 0.08F, target.getMaxHealth() * 0.015F * crimsonBleed);
                addMagicDamage(attacker, target, bleed);
                stacks = 0;
            }
            state.putInt("crimson_bleed_" + targetId, stacks);
        }

        int funeralBell = level(weapon, "funeral_bell");
        if (funeralBell > 0 && target.getMaxHealth() >= 80.0F) {
            int hits = state.getInt("funeral_bell_" + targetId) + 1;
            if (hits >= 10) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 0));
                hits = 0;
            }
            state.putInt("funeral_bell_" + targetId, hits);
        }

        int lastOath = level(weapon, "last_oath");
        if (lastOath > 0 && attacker.getHealth() <= 2.0F
                && now - state.getLong("last_oath_used") >= 1200L) {
            damage *= 2.0F;
            state.putLong("last_oath_used", now);
        }

        int seismicWave = level(weapon, "seismic_wave");
        if (seismicWave > 0 && attacker.fallDistance >= 2.5F
                && now - state.getLong("seismic_wave_tick") >= 40L) {
            state.putLong("seismic_wave_tick", now);
            List<LivingEntity> nearby = target.level().getEntitiesOfClass(
                    LivingEntity.class, target.getBoundingBox().inflate(2.5D),
                    entity -> entity != target && entity != attacker && entity.isAlive()
            );
            float splash = damage * (0.08F * seismicWave);
            for (LivingEntity other : nearby) addMagicDamage(attacker, other, splash);
        }

        state.putLong("patient_edge_tick", now);
        state.putLong("last_combat_tick", now);
        save(attacker, state);
        event.setAmount(damage);
    }

    @SubscribeEvent
    public static void onPlayerKnockback(LivingKnockBackEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof Player player)) return;
        int ironWill = armorLevel(player, "iron_will");
        if (ironWill <= 0) return;
        long lastCombat = data(player).getLong("last_combat_tick");
        if (player.level().getGameTime() - lastCombat > 40L) return;
        event.setStrength(event.getStrength() * Math.max(0.25F, 1.0F - 0.12F * ironWill));
    }

    private static void applyArmorEffects(LivingHurtEvent event, Player player) {
        CompoundTag state = data(player);
        long now = player.level().getGameTime();
        float damage = event.getAmount();

        int ashSkin = armorLevel(player, "ash_skin");
        if (ashSkin > 0 && state.getLong("ash_skin_ready") <= now) {
            damage *= 1.0F - 0.04F * ashSkin;
            state.putLong("ash_skin_ready", now + 40L);
        }

        int spellSeal = armorLevel(player, "spell_seal");
        if (spellSeal > 0 && (event.getSource().is(DamageTypes.MAGIC) || event.getSource().is(DamageTypes.INDIRECT_MAGIC))) {
            damage *= 1.0F - 0.04F * spellSeal;
        }

        int thresholdGuardian = armorLevel(player, "threshold_guardian");
        if (thresholdGuardian > 0 && event.getSource().getEntity() instanceof LivingEntity source
                && isBossLike(source)) {
            damage *= 1.0F - 0.03F * thresholdGuardian;
        }

        int multitude = armorLevel(player, "hollow_multitude");
        if (multitude > 0) {
            int enemies = Math.min(6, nearbyEnemies(player, 6.0D));
            damage *= 1.0F - Math.min(0.30F, 0.025F * multitude * enemies);
        }

        int steadfast = armorLevel(player, "steadfast_roots");
        if (steadfast > 0 && (event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypeTags.IS_EXPLOSION))) {
            damage *= 1.0F - 0.10F * steadfast;
        }

        int bulwark = armorLevel(player, "bulwark");
        if (bulwark > 0 && player.getDeltaMovement().horizontalDistanceSqr() <= 0.0025D) {
            damage *= 1.0F - 0.04F * bulwark;
        }

        int colossus = armorLevel(player, "colossus_cuirass");
        if (colossus > 0) damage *= 1.0F - 0.045F * colossus;

        int livingBastion = armorLevel(player, "convergence_living_bastion");
        if (livingBastion > 0 && player.getDeltaMovement().horizontalDistanceSqr() <= 0.0025D) {
            damage *= 1.0F - 0.035F * livingBastion;
        }

        int crimsonOath = armorLevel(player, "crimson_oath");
        if (crimsonOath > 0 && player.getHealth() <= player.getMaxHealth() * 0.30F) {
            damage *= 1.0F - 0.04F * crimsonOath;
        }

        int anchorGreaves = armorLevel(player, "anchor_greaves");
        if (anchorGreaves > 0 && (event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                || event.getSource().is(DamageTypeTags.IS_PROJECTILE))) {
            damage *= 1.0F - 0.035F * anchorGreaves;
        }

        int meteorFall = armorLevel(player, "meteor_fall");
        if (meteorFall > 0 && event.getSource().is(DamageTypeTags.IS_FALL)
                && player.fallDistance >= 5.0F && now - state.getLong("meteor_fall_tick") >= 60L) {
            state.putLong("meteor_fall_tick", now);
            float splash = Math.min(8.0F, player.fallDistance * (0.35F * meteorFall));
            for (LivingEntity target : player.level().getEntitiesOfClass(
                    LivingEntity.class, player.getBoundingBox().inflate(3.0D + meteorFall),
                    entity -> entity != player && entity.isAlive())) {
                target.hurt(player.damageSources().magic(), splash);
            }
        }

        int bloodThorns = armorLevel(player, "blood_thorns");
        if (bloodThorns > 0 && event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != player) {
            damage *= 1.0F + 0.04F * bloodThorns;
            attacker.hurt(player.damageSources().magic(), 0.5F * bloodThorns);
        }

        int hungryArmor = armorLevel(player, "hungry_armor");
        if (hungryArmor > 0) damage *= 1.0F - 0.015F * hungryArmor;

        int oathWeight = armorLevel(player, "oath_weight");
        if (oathWeight > 0) damage *= 1.0F - 0.025F * oathWeight;

        int pilgrimShackles = armorLevel(player, "pilgrim_shackles");
        if (pilgrimShackles > 0) damage *= 1.0F - 0.025F * pilgrimShackles;

        int containedRage = armorLevel(player, "contained_rage");
        if (containedRage > 0) {
            state.putLong("contained_rage_ready_until", now + 60L);
        }
        int phantomCounter = armorLevel(player, "convergence_phantom_counter");
        if (phantomCounter > 0 && state.getLong("phantom_ready_until") >= now) {
            state.putLong("phantom_counter_ready_until", now + 60L);
        }

        int martyrBurden = armorLevel(player, "martyr_burden");
        if (martyrBurden > 0 && !player.getPersistentData().getBoolean(MARTYR_GUARD)) {
            Player protector = player.level().getEntitiesOfClass(
                    Player.class, player.getBoundingBox().inflate(8.0D),
                    candidate -> candidate != player && candidate.isAlive()
                            && armorLevel(candidate, "martyr_burden") > 0
            ).stream().findFirst().orElse(null);
            if (protector != null) {
                int protectorLevel = armorLevel(protector, "martyr_burden");
                float transferred = damage * (0.08F * protectorLevel);
                damage -= transferred;
                protector.getPersistentData().putBoolean(MARTYR_GUARD, true);
                protector.hurt(protector.damageSources().magic(), transferred);
                protector.getPersistentData().remove(MARTYR_GUARD);
            }
        }

        int warriorBreath = 0; // Weapon enchantments are handled on kill, not here.
        state.putLong("last_damage_tick", now);
        state.putFloat("last_damage_amount", event.getAmount());
        state.putLong("blood_debt_tick", now);
        state.putFloat("blood_debt_damage", Math.min(100.0F, event.getAmount()));
        save(player, state);
        event.setAmount(Math.max(0.0F, damage));
    }

    private static boolean nearWarmBlock(BlockPos origin, net.minecraft.world.level.Level level) {
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-3, -2, -3), origin.offset(3, 2, 3))) {
            if (level.getBlockState(pos).is(Blocks.FIRE) || level.getBlockState(pos).is(Blocks.SOUL_FIRE)
                    || level.getBlockState(pos).is(Blocks.LAVA) || level.getBlockState(pos).is(Blocks.CAMPFIRE)
                    || level.getBlockState(pos).is(Blocks.SOUL_CAMPFIRE)) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof Player player)) return;
        ItemStack shield = event.getEntity().getUseItem();
        int guard = level(shield, "perfect_guard");
        if (guard > 0 && event.getDamageSource().getEntity() instanceof LivingEntity attacker) {
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15 + 5 * guard, 0));
        }
        if (event.getBlockedDamage() > 0.0F) {
            CompoundTag state = data(player);
            state.putLong("counteredge_ready_until", player.level().getGameTime() + 50L);
            save(player, state);
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof Player player)) return;
        int chalice = armorLevel(player, "overflowing_chalice");
        if (chalice > 0) event.setAmount(event.getAmount() * (1.0F + 0.08F * chalice));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        LivingEntity victim = event.getEntity();

        if (victim instanceof Player player) {
            CompoundTag deathState = data(player);
            deathState.putInt("weapon_hunger_kills", 0);
            save(player, deathState);
            int lastBreath = armorLevel(player, "last_breath");
            CompoundTag state = data(player);
            long now = player.level().getGameTime();
            if (lastBreath > 0 && state.getLong("last_breath_ready") <= now) {
                event.setCanceled(true);
                player.setHealth(1.0F);
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
                state.putLong("last_breath_ready", now + 24000L);
                save(player, state);
                return;
            }
        }

        if (event.getSource().getEntity() instanceof Player killer) {
            ItemStack weapon = killer.getMainHandItem();
            CompoundTag state = data(killer);
            int soulHarvest = level(weapon, "soul_harvest");
            if (soulHarvest > 0) killer.giveExperiencePoints(1 + soulHarvest * 2);
            int breath = level(weapon, "warrior_breath");
            if (breath > 0) {
                float saturation = killer.getFoodData().getSaturationLevel();
                killer.getFoodData().setSaturation(Math.min(20.0F, saturation + 0.5F * breath));
            }
            if (level(weapon, "weapon_hunger") > 0) {
                state.putInt("weapon_hunger_kills", state.getInt("weapon_hunger_kills") + 1);
            }
            int shield = armorLevel(killer, "soul_shield");
            if (shield > 0) killer.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, Math.min(2, shield - 1)));
            save(killer, state);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        long now = player.level().getGameTime();
        if (now % 20L != 0L) return;

        int hungryArmor = armorLevel(player, "hungry_armor");
        int oathWeight = armorLevel(player, "oath_weight");
        int pilgrimShackles = armorLevel(player, "pilgrim_shackles");
        int knightLung = armorLevel(player, "knight_lung");
        int secondWind = armorLevel(player, "second_wind");

        if (knightLung > 0) {
            float exhaustion = player.getFoodData().getExhaustionLevel();
            player.getFoodData().setExhaustion(Math.max(0.0F, exhaustion - 0.04F * knightLung));
        }
        if (secondWind > 0 && player.getFoodData().getSaturationLevel() <= 0.0F) {
            float exhaustion = player.getFoodData().getExhaustionLevel();
            player.getFoodData().setExhaustion(Math.max(0.0F, exhaustion - 0.08F * secondWind));
        }
        if (hungryArmor > 0) player.getFoodData().addExhaustion(0.10F * hungryArmor);
        if (oathWeight > 0) player.getFoodData().addExhaustion(0.05F * oathWeight);
        if (pilgrimShackles > 0) player.getFoodData().addExhaustion(0.03F * pilgrimShackles);

        int bonfireHeart = armorLevel(player, "bonfire_heart");
        if (bonfireHeart > 0 && nearWarmBlock(player.blockPosition(), player.level())) {
            if (now % 40L == 0L) player.heal(0.20F * bonfireHeart);
        }

        CompoundTag state = data(player);
        int wandererMantle = armorLevel(player, "wanderer_mantle");
        if (wandererMantle > 0 && now - state.getLong("last_combat_tick") > 100L
                && nearbyEnemies(player, 8.0D) == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, true, false));
        }

        int augurHelm = armorLevel(player, "augur_helm");
        int watchfulEye = armorLevel(player, "watchful_eye");
        int sentinelYoke = armorLevel(player, "sentinel_yoke");
        if ((augurHelm > 0 || watchfulEye > 0 || sentinelYoke > 0) && now % 10L == 0L) {
            double radius = 8.0D + 2.0D * Math.max(augurHelm, Math.max(watchfulEye, sentinelYoke));
            for (LivingEntity target : player.level().getEntitiesOfClass(
                    LivingEntity.class, player.getBoundingBox().inflate(radius),
                    entity -> entity != player && entity instanceof Enemy && entity.isAlive())) {
                if (sentinelYoke > 0 || augurHelm > 0 || target.getLastHurtByMob() == player) {
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 25, 0, true, false));
                }
            }
        }

        int coldBlood = armorLevel(player, "cold_blood");
        int livingAntidote = armorLevel(player, "living_antidote");
        int cauterized = armorLevel(player, "cauterized_flesh");
        int calmMind = armorLevel(player, "calm_mind");
        int unbreakableKnee = armorLevel(player, "unbreakable_knee");
        if (coldBlood > 0 && player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && now % 20L == 0L) {
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
        if (livingAntidote > 0 && player.hasEffect(MobEffects.POISON) && now % 20L == 0L) {
            player.removeEffect(MobEffects.POISON);
        }
        if (cauterized > 0 && player.isOnFire()) player.clearFire();
        if (calmMind > 0 && now % 20L == 0L) {
            player.removeEffect(MobEffects.WEAKNESS);
            if (calmMind >= 2) player.removeEffect(MobEffects.DIG_SLOWDOWN);
            if (calmMind >= 3) player.removeEffect(MobEffects.CONFUSION);
        }
        if (unbreakableKnee > 0 && player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }

        int penance = armorLevel(player, "penance_aura");
        if (penance > 0) {
            List<LivingEntity> undead = player.level().getEntitiesOfClass(
                    LivingEntity.class, player.getBoundingBox().inflate(4.0D),
                    entity -> entity != player && entity.isAlive() && entity.getMobType() == MobType.UNDEAD
            );
            for (LivingEntity enemy : undead) enemy.hurt(player.damageSources().magic(), 0.5F * penance);
        }

        int cryptVision = armorLevel(player, "crypt_vision");
        if (cryptVision > 0 && player.getHealth() <= player.getMaxHealth() * 0.30F) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 60, 0, true, false));
        }

        if (state.getLong("crow_dance_speed_until") > 0L
                && now > state.getLong("crow_dance_speed_until")) {
            AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
            if (attackSpeed != null) attackSpeed.removeModifier(CROW_DANCE_MODIFIER);
            state.remove("crow_dance_speed_until");
        }
        int pilgrim = armorLevel(player, "pilgrim");
        if (pilgrim > 0 && now - state.getLong("last_combat_tick") > 100L) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false));
        }
        int stalker = armorLevel(player, "stalker_boots");
        if (stalker > 0 && player.isShiftKeyDown()) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, Math.min(1, stalker - 1), true, false));
        }
        save(player, state);
    }
}
