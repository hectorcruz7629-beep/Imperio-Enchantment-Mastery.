package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;

/**
 * Projectile effects for Imperio bows and crossbows.
 *
 * Enchantment levels and shot conditions are copied onto each projectile at
 * spawn time. This prevents weapon swaps after firing from changing the shot's
 * behavior and keeps Multishot projectiles independently traceable.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImperioProjectileEffects {
    private static final String PENDING_SHOT = "imperio_pending_ranged_shot";
    private static final String PROJECTILE_DATA = "imperio_projectile_enchantments";
    private static final String BLEED_DATA = "imperio_projectile_bleed";
    private static final String RICOCHET_GUARD = "imperio_ricochet_guard";
    private static final String HAWKEYE_MARK = "imperio_hawkeye_mark";
    private static final String DECOY_FIELD = "imperio_decoy_field";
    private static final String DECOY_LURE = "imperio_decoy_lure";
    private static final String RAIN_CYCLE = "imperio_rain_of_judgment_cycle";

    private ImperioProjectileEffects() {
    }

    private static boolean isBow(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof BowItem || stack.is(EquipmentTags.BOWS));
    }

    private static boolean isCrossbow(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof CrossbowItem || stack.is(EquipmentTags.CROSSBOWS));
    }

    private static CompoundTag captureShot(ItemStack weapon, Player shooter, String family, int charge) {
        CompoundTag snapshot = new CompoundTag();
        CompoundTag levels = new CompoundTag();
        for (Map.Entry<String, net.minecraftforge.registries.RegistryObject<Enchantment>> entry
                : ModEnchantments.ALL.entrySet()) {
            int rank = net.minecraft.world.item.enchantment.EnchantmentHelper
                    .getItemEnchantmentLevel(entry.getValue().get(), weapon);
            if (rank > 0) levels.putInt(entry.getKey(), rank);
        }
        snapshot.put("levels", levels);
        snapshot.putString("family", family);
        snapshot.putInt("charge", Math.max(0, charge));
        snapshot.putBoolean("sneaking", shooter.isShiftKeyDown());
        snapshot.putLong("tick", shooter.level().getGameTime());
        snapshot.putDouble("shooter_x", shooter.getX());
        snapshot.putDouble("shooter_y", shooter.getY());
        snapshot.putDouble("shooter_z", shooter.getZ());
        return snapshot;
    }

    private static int level(CompoundTag snapshot, String id) {
        return snapshot.getCompound("levels").getInt(id);
    }

    private static int level(ItemStack stack, String id) {
        Enchantment enchantment = ModEnchantments.get(id);
        return enchantment == null || stack.isEmpty()
                ? 0 : EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.isCanceled() || !event.hasAmmo() || event.getEntity().level().isClientSide) return;
        Player shooter = event.getEntity();
        ItemStack weapon = event.getBow();
        String family;
        if (isCrossbow(weapon)) {
            family = "crossbow";
        } else if (isBow(weapon)) {
            family = "bow";
        } else {
            return;
        }
        if ("bow".equals(family)) {
            int lightString = level(weapon, "light_string");
            int thornString = level(weapon, "thorn_string");
            if (lightString > 0 || thornString > 0) {
                event.setCharge(event.getCharge() + 2 * lightString + 2 * thornString);
            }
            if (thornString > 0) {
                weapon.hurtAndBreak(thornString, shooter,
                        entity -> entity.broadcastBreakEvent(shooter.getUsedItemHand()));
            }
        }

        CompoundTag snapshot = captureShot(weapon, shooter, family, event.getCharge());
        if ("bow".equals(family)) {
            int rainRank = level(weapon, "rain_of_judgment");
            if (rainRank > 0 && event.getCharge() >= 20) {
                // One extra arrow on a predictable cycle: rank I every 5 full draws,
                // rank II every 4, and rank III every 3. Never spawns a volley.
                int interval = Math.max(3, 6 - Math.min(3, rainRank));
                int count = weapon.getOrCreateTag().getInt(RAIN_CYCLE) + 1;
                if (count >= interval) {
                    snapshot.putBoolean("rain_bonus_arrow", true);
                    count = 0;
                }
                weapon.getOrCreateTag().putInt(RAIN_CYCLE, count);
            }
        }
        shooter.getPersistentData().put(PENDING_SHOT, snapshot);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onProjectileJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()
                || !(event.getEntity() instanceof AbstractArrow projectile)
                || !(projectile.getOwner() instanceof Player shooter)) return;

        ItemStack hand = shooter.getMainHandItem();
        if (!isBow(hand) && !isCrossbow(hand)) hand = shooter.getOffhandItem();

        CompoundTag pending = shooter.getPersistentData().getCompound(PENDING_SHOT);
        long now = shooter.level().getGameTime();
        CompoundTag snapshot;
        if (!pending.isEmpty() && now - pending.getLong("tick") <= 3L) {
            snapshot = pending.copy();
        } else if (isCrossbow(hand)) {
            snapshot = captureShot(hand, shooter, "crossbow", 20);
        } else if (isBow(hand)) {
            snapshot = captureShot(hand, shooter, "bow", 20);
        } else {
            return;
        }

        boolean spawnRainArrow = snapshot.getBoolean("rain_bonus_arrow");
        projectile.getPersistentData().put(PROJECTILE_DATA, snapshot);

        if (spawnRainArrow) {
            // Clear the pending flag before spawning so the second projectile
            // cannot recursively create a third arrow from the same shot.
            CompoundTag safePending = shooter.getPersistentData().getCompound(PENDING_SHOT).copy();
            safePending.putBoolean("rain_bonus_arrow", false);
            shooter.getPersistentData().put(PENDING_SHOT, safePending);
            snapshot.putBoolean("rain_bonus_arrow", false);
            projectile.getPersistentData().put(PROJECTILE_DATA, snapshot);
            spawnRainBonusArrow(projectile, shooter, snapshot);
        }
    }

    private static void spawnRainBonusArrow(
            AbstractArrow original, Player shooter, CompoundTag shotSnapshot
    ) {
        // A normal arrow is used for the bonus projectile. Its velocity, base
        // damage and Imperio shot snapshot are copied without calling the
        // protected AbstractArrow#getPickupItem method.
        AbstractArrow extra = new Arrow(shooter.level(), shooter);
        extra.setOwner(shooter);
        extra.setPos(original.getX(), original.getY(), original.getZ());
        extra.setBaseDamage(original.getBaseDamage());
        Vec3 velocity = original.getDeltaMovement();
        if (velocity.lengthSqr() > 1.0E-6D) {
            Vec3 spread = velocity.normalize().add(
                    shooter.getRandom().triangle(0.0D, 0.025D),
                    shooter.getRandom().triangle(0.0D, 0.025D),
                    shooter.getRandom().triangle(0.0D, 0.025D)
            ).normalize().scale(velocity.length());
            extra.setDeltaMovement(spread);
        }

        CompoundTag extraSnapshot = shotSnapshot.copy();
        extraSnapshot.putBoolean("rain_bonus_arrow", false);
        extra.getPersistentData().put(PROJECTILE_DATA, extraSnapshot);
        shooter.level().addFreshEntity(extra);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onProjectileHit(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getDirectEntity() instanceof AbstractArrow projectile)
                || !(projectile.getOwner() instanceof Player shooter)) return;

        CompoundTag shot = projectile.getPersistentData().getCompound(PROJECTILE_DATA);
        if (shot.isEmpty()) return;

        LivingEntity target = event.getEntity();
        float damage = event.getAmount();
        boolean bow = "bow".equals(shot.getString("family"));
        boolean crossbow = "crossbow".equals(shot.getString("family"));
        double distance = shooter.distanceTo(target);

        if (bow) {
            int watchman = level(shot, "watchman_shot");
            if (watchman > 0) {
                damage *= 1.0F + (float) Math.min(0.45D, distance / 100.0D * watchman);
            }

            int heldBreath = level(shot, "held_breath");
            if (heldBreath > 0 && shot.getBoolean("sneaking")) {
                damage *= 1.0F + 0.04F * heldBreath;
            }

            int hawkeye = level(shot, "hawkeye");
            if (hawkeye > 0) {
                long now = shooter.level().getGameTime();
                CompoundTag mark = target.getPersistentData().getCompound(HAWKEYE_MARK);
                boolean markedByThisShooter = mark.hasUUID("owner")
                        && shooter.getUUID().equals(mark.getUUID("owner"))
                        && now <= mark.getLong("expires");
                if (markedByThisShooter) {
                    damage *= 1.0F + 0.06F * hawkeye;
                }
                mark.putUUID("owner", shooter.getUUID());
                mark.putLong("expires", now + 100L + 40L * hawkeye);
                mark.putInt("rank", hawkeye);
                target.getPersistentData().put(HAWKEYE_MARK, mark);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING,
                        100 + 40 * hawkeye, 0, true, true));
            }
            int executionPoint = level(shot, "convergence_execution_point");
            if (executionPoint > 0 && hawkeye > 0 && level(shot, "watchman_shot") > 0 && distance >= 12.0D) {
                damage *= 1.0F + 0.25F * executionPoint;
            }

            int anchor = level(shot, "anchor_arrow");
            if (anchor > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30 + 20 * anchor, 0));
            }
            int vineSnare = level(shot, "vine_snare");
            int thornPrison = level(shot, "convergence_thorn_prison");
            if (vineSnare > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        isBossLike(target) ? 20 : 45 + 15 * vineSnare, isBossLike(target) ? 0 : 2));
            }
            if (thornPrison > 0 && anchor > 0 && vineSnare > 0 && !isBossLike(target)) {
                target.setDeltaMovement(target.getDeltaMovement().scale(0.15D));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                target.hurtMarked = true;
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 3));
            }

            int wingHunter = level(shot, "wing_hunter");
            if (wingHunter > 0 && (target.isFallFlying() || !target.onGround())) {
                damage *= 1.0F + 0.08F * wingHunter;
            }
            ItemStack wings = shooter.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
            int skyArcher = level(wings, "sky_archer");
            if (skyArcher > 0 && shooter.isFallFlying()) {
                damage *= 1.0F + 0.08F * skyArcher;
            }

            int knockdown = level(shot, "knockdown");
            if (knockdown > 0 && !target.onGround()) {
                target.setDeltaMovement(target.getDeltaMovement().add(0.0D, -0.22D * knockdown, 0.0D));
                target.hurtMarked = true;
            }

            int bloodArrow = level(shot, "blood_arrow");
            if (bloodArrow > 0) applyBleed(target, shooter, bloodArrow);

            // Rain of Judgment creates one additional arrow at release on its
            // full-draw cycle; it is intentionally not an area-damage effect.

            int ricochet = level(shot, "ricochet_arrow");
            if (ricochet > 0) chainDamage(shooter, target, damage * (0.16F * ricochet), 3.0D + ricochet);

            int distantStagger = level(shot, "distant_stagger");
            if (distantStagger > 0) {
                // Long-range shots gain damage steadily up to 40 blocks.
                float distanceBonus = (float) Math.min(
                        0.24D, (distance / 40.0D) * 0.08D * distantStagger
                );
                damage *= 1.0F + distanceBonus;
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        25 + 10 * distantStagger, Math.min(1, distantStagger - 1)));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30 + 10 * distantStagger, 0));
            }

            int lantern = level(shot, "lantern");
            if (lantern > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80 + 40 * lantern, 0));
                if (shooter.level() instanceof net.minecraft.server.level.ServerLevel server) {
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            target.getX(), target.getY() + 0.8D, target.getZ(),
                            8 * lantern, 0.35D, 0.45D, 0.35D, 0.01D);
                }
            }

            int thunderstring = level(shot, "thunderstring");
            if (thunderstring > 0 && shot.getInt("charge") >= 18) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(shooter.level());
                if (bolt != null) {
                    bolt.moveTo(target.getX(), target.getY(), target.getZ());
                    shooter.level().addFreshEntity(bolt);
                }
            }

            int loyalQuiver = level(shot, "loyal_quiver");
            if (loyalQuiver > 0 && shooter.getRandom().nextFloat() < 0.12F * loyalQuiver) {
                shooter.getInventory().add(new ItemStack(Items.ARROW));
            }

            int lifebloodArrow = level(shot, "lifeblood_arrow");
            if (lifebloodArrow > 0 && shooter.getHealth() > 1.0F) {
                float cost = Math.min(shooter.getHealth() - 1.0F, 0.45F * lifebloodArrow);
                shooter.hurt(shooter.damageSources().magic(), cost);
                damage *= 1.0F + 0.14F * lifebloodArrow;
            }

            int emberTip = level(shot, "ember_tip");
            if (emberTip > 0) target.setSecondsOnFire(2 + emberTip);

            int winterTip = level(shot, "winter_tip");
            if (winterTip > 0) target.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN, 40 + 20 * winterTip, Math.min(1, winterTip - 1)));

            int rottenTip = level(shot, "rotten_tip");
            if (rottenTip > 0) target.addEffect(new MobEffectInstance(
                    MobEffects.POISON, 40 + 20 * rottenTip, rottenTip >= 3 ? 1 : 0));

            int dawnArrow = level(shot, "dawn_arrow");
            if (dawnArrow > 0 && target.getMobType() == net.minecraft.world.entity.MobType.UNDEAD) {
                damage *= 1.0F + 0.08F * dawnArrow;
            }

            int twinShadow = level(shot, "twin_shadow");
            if (twinShadow > 0) {
                damage *= 1.0F + 0.10F * twinShadow;
            }

            int archerStreak = level(shot, "archer_streak");
            if (archerStreak > 0) {
                CompoundTag state = shooter.getPersistentData().getCompound("imperio_archer_streak");
                long tick = shooter.level().getGameTime();
                int streak = state.getInt("streak");
                if (tick - state.getLong("last_tick") > 100L) streak = 0;
                streak = Math.min(5, streak + 1);
                damage *= 1.0F + 0.025F * archerStreak * (streak - 1);
                state.putInt("streak", streak);
                state.putLong("last_tick", tick);
                shooter.getPersistentData().put("imperio_archer_streak", state);
            }

            int headshot = level(shot, "headshot");
            if (headshot > 0 && projectile.getY() >= target.getY() + target.getBbHeight() * 0.72D) {
                damage *= 1.0F + 0.08F * headshot;
            }

            int retreat = level(shot, "retreat");
            if (retreat > 0 && distance <= 5.0D) {
                Vec3 away = shooter.position().subtract(target.position()).normalize();
                shooter.setDeltaMovement(shooter.getDeltaMovement().add(away.scale(0.15D * retreat)));
                shooter.hurtMarked = true;
            }

            int breathThief = level(shot, "breath_thief");
            if (breathThief > 0) {
                shooter.getFoodData().setSaturation(Math.min(20.0F,
                        shooter.getFoodData().getSaturationLevel() + 0.15F * breathThief));
            }

            int leech = level(shot, "leech");
            if (leech > 0 && distance >= 8.0D) shooter.heal(0.35F * leech);

            int deadlyPatience = level(shot, "deadly_patience");
            if (deadlyPatience > 0) {
                float charge = Math.min(1.0F, shot.getInt("charge") / 20.0F);
                damage *= 1.0F + charge * 0.12F * deadlyPatience;
            }

            int heavyArrow = level(shot, "heavy_arrow");
            if (heavyArrow > 0) damage *= 1.0F + 0.15F * heavyArrow;

            int cursedEye = level(shot, "cursed_eye");
            if (cursedEye > 0) {
                double factor = Math.max(0.05D, Math.min(1.0D, distance / 24.0D));
                damage *= 1.0F + (float) (factor * 0.18D * cursedEye) - (float) ((1.0D - factor) * 0.25D);
            }

            int archerOffering = level(shot, "archer_offering");
            if (archerOffering > 0 && shooter.getHealth() > 1.0F) {
                shooter.hurt(shooter.damageSources().magic(), Math.min(shooter.getHealth() - 1.0F, 0.5F * archerOffering));
                damage *= 1.0F + 0.12F * archerOffering;
            }
        }

        if (crossbow) {
            int siegeScope = level(shot, "siege_scope");
            if (siegeScope > 0 && shot.getBoolean("sneaking")) {
                damage *= 1.0F + 0.07F * siegeScope;
            }

            int piercing = level(shot, "armor_piercing_bolt");
            if (piercing > 0 && target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) != null) {
                damage *= 1.0F + Math.min(0.30F,
                        (float) (target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                                * 0.004D * piercing));
            }

            int firstBolt = level(shot, "first_bolt");
            if (firstBolt > 0 && target.getHealth() >= target.getMaxHealth() * 0.98F) {
                damage *= 1.0F + 0.08F * firstBolt;
            }

            int finalBolt = level(shot, "final_bolt");
            if (finalBolt > 0 && target.getHealth() <= target.getMaxHealth() * 0.35F) {
                damage *= 1.0F + 0.08F * finalBolt;
            }

            int titanDestroyer = level(shot, "convergence_titan_destroyer");
            if (titanDestroyer > 0 && level(shot, "boss_hunter") > 0
                    && level(shot, "armor_piercing_bolt") > 0 && target.getMaxHealth() >= 80.0F) {
                damage *= 1.0F + 0.25F * titanDestroyer;
            }

            int bossHunter = level(shot, "boss_hunter");
            if (bossHunter > 0 && target.getMaxHealth() >= 80.0F) {
                CompoundTag state = shooter.getPersistentData().getCompound("imperio_crossbow_boss_hunter");
                String id = target.getStringUUID();
                int stacks = id.equals(state.getString("target")) ? state.getInt("stacks") : 0;
                stacks = Math.min(5, stacks + 1);
                damage *= 1.0F + 0.035F * bossHunter * (stacks - 1);
                state.putString("target", id);
                state.putInt("stacks", stacks);
                state.putLong("tick", shooter.level().getGameTime());
                shooter.getPersistentData().put("imperio_crossbow_boss_hunter", state);
            }

            int shrapnel = level(shot, "shrapnel");
            if (shrapnel > 0 && distance <= 5.0D) {
                damage *= 1.0F + 0.10F * shrapnel;
                areaDamage(shooter, target, damage * 0.12F * shrapnel, 2.0D);
            }

            int explosive = level(shot, "explosive_bolt");
            if (explosive > 0) {
                areaDamage(shooter, target, damage * (0.18F + 0.05F * explosive), 2.0D + explosive);
            }

            int brimstoneChamber = level(shot, "brimstone_chamber");
            if (brimstoneChamber > 0) {
                target.setSecondsOnFire(3 + 2 * brimstoneChamber);
                double radius = 2.0D + 0.6D * brimstoneChamber;
                areaDamage(shooter, target, damage * (0.10F + 0.04F * brimstoneChamber), radius);
                for (LivingEntity nearby : target.level().getEntitiesOfClass(
                        LivingEntity.class, target.getBoundingBox().inflate(radius),
                        entity -> entity != target && entity != shooter && entity.isAlive())) {
                    nearby.setSecondsOnFire(2 + brimstoneChamber);
                }
            }

            int overload = level(shot, "overload");
            if (overload > 0) damage *= 1.0F + 0.18F * overload;

            int tripleBurst = level(shot, "triple_burst");
            if (tripleBurst > 0) {
                areaDamage(shooter, target, damage * (0.08F * tripleBurst), 1.5D + tripleBurst);
            }

            int parapet = level(shot, "parapet");
            if (parapet > 0) shooter.getPersistentData().putLong("imperio_parapet_until",
                    shooter.level().getGameTime() + 35L);

            int armorerSaver = level(shot, "armorer_saver");
            if (armorerSaver > 0 && shooter.getRandom().nextFloat() < 0.10F * armorerSaver) {
                shooter.getInventory().add(new ItemStack(Items.ARROW));
            }

            int fireMouth = level(shot, "fire_mouth");
            if (fireMouth > 0) {
                target.setSecondsOnFire(3 + fireMouth);
                areaDamage(shooter, target, damage * 0.08F * fireMouth, 1.5D + fireMouth * 0.3D);
            }

            int galvanic = level(shot, "galvanic_charge");
            if (galvanic > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0));
                chainDamage(shooter, target, damage * 0.18F * galvanic, 3.0D + galvanic);
            }

            int chainHarpoon = level(shot, "chain_harpoon");
            if (chainHarpoon > 0) {
                pullTarget(shooter, target, 0.20D + 0.08D * chainHarpoon);
            }

            int stakeNail = level(shot, "stake_nail");
            if (stakeNail > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50 + 20 * stakeNail, 3));
                if (!isBossLike(target)) target.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 128));
            }

            int grillete = level(shot, "shackle");
            if (grillete > 0) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, Math.min(2, grillete - 1)));

            int corrosion = level(shot, "corrosion");
            if (corrosion > 0 && target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) != null) {
                float armor = (float) target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                damage *= 1.0F + Math.min(0.22F, armor * 0.003F * corrosion);
            }

            int soporific = level(shot, "soporific");
            if (soporific > 0) target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60 + 30 * soporific, 0));

            int silence = level(shot, "silence");
            if (silence > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50 + 20 * silence, 0));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50 + 20 * silence, 0));
                target.getPersistentData().putLong("imperio_silenced_until",
                        target.level().getGameTime() + 50L + 20L * silence);
            }

            int runicBolt = level(shot, "runic_bolt");
            if (runicBolt > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
                CompoundTag state = target.getPersistentData().getCompound("imperio_runic_mark");
                state.putLong("expires", target.level().getGameTime() + 60L);
                state.putUUID("owner", shooter.getUUID());
                state.putFloat("damage", Math.max(1.0F, damage * (0.20F + 0.08F * runicBolt)));
                target.getPersistentData().put("imperio_runic_mark", state);
            }

            int impactEcho = level(shot, "impact_echo");
            if (impactEcho > 0) {
                target.hurt(shooter.damageSources().magic(), damage * (0.10F * impactEcho));
            }

            int vertical = level(shot, "vertical_judgment");
            if (vertical > 0 && shooter.getY() > target.getY() + 2.0D) {
                damage *= 1.0F + 0.08F * vertical;
            }

            int banner = level(shot, "banner");
            if (banner > 0) {
                CompoundTag mark = target.getPersistentData().getCompound("imperio_banner_mark");
                mark.putUUID("owner", shooter.getUUID());
                mark.putLong("expires", target.level().getGameTime() + 100L);
                mark.putInt("level", banner);
                target.getPersistentData().put("imperio_banner_mark", mark);
            }

            int brutalRecoil = level(shot, "brutal_recoil");
            if (brutalRecoil > 0) {
                Vec3 away = shooter.position().subtract(target.position()).normalize();
                shooter.setDeltaMovement(shooter.getDeltaMovement().add(away.scale(0.15D * brutalRecoil)));
                shooter.hurtMarked = true;
            }

            int bloodBolt = level(shot, "blood_bolt");
            if (bloodBolt > 0 && shooter.getHealth() > 1.0F) {
                shooter.hurt(shooter.damageSources().magic(),
                        Math.min(shooter.getHealth() - 1.0F, 0.5F * bloodBolt));
            }

            int roulette = level(shot, "condemned_roulette");
            if (roulette > 0) {
                damage *= shooter.getRandom().nextBoolean() ? 2.0F : 0.15F;
            }
        }

        event.setAmount(Math.max(0.0F, damage));
    }

    /**
     * Señuelo is triggered by the projectile collision itself, not by damage.
     * This covers both block impacts and direct entity hits (including targets
     * that are immune to damage or otherwise do not fire LivingHurtEvent).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDecoyProjectileImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide
                || !(event.getProjectile() instanceof AbstractArrow projectile)
                || !(projectile.getOwner() instanceof Player shooter)) {
            return;
        }

        CompoundTag shot = projectile.getPersistentData().getCompound(PROJECTILE_DATA);
        if (shot.isEmpty() || shot.getBoolean("decoy_activated")) return;

        int rank = level(shot, "decoy");
        if (rank <= 0) return;

        LivingEntity focusTarget = null;
        if (event.getRayTraceResult() instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof LivingEntity livingTarget
                && livingTarget != shooter && livingTarget.isAlive()) {
            focusTarget = livingTarget;
        }

        Vec3 impactPosition = focusTarget != null
                ? focusTarget.position()
                : event.getRayTraceResult().getLocation();
        activateDecoyField(shooter, impactPosition, rank, focusTarget);

        shot.putBoolean("decoy_activated", true);
        projectile.getPersistentData().put(PROJECTILE_DATA, shot);
    }

    @SubscribeEvent
    public static void onCrossbowBlockImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide
                || !(event.getProjectile() instanceof AbstractArrow projectile)
                || !(projectile.getOwner() instanceof Player shooter)
                || !(event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult)) return;

        CompoundTag shot = projectile.getPersistentData().getCompound(PROJECTILE_DATA);
        if (shot.isEmpty() || !"crossbow".equals(shot.getString("family"))) return;
        int climberHook = level(shot, "climber_hook");
        if (climberHook <= 0) return;

        Vec3 anchor = event.getRayTraceResult().getLocation();
        if (shooter.distanceToSqr(anchor) > 64.0D * 64.0D) return;
        Vec3 pull = anchor.subtract(shooter.position()).normalize();
        double strength = Math.min(0.65D, 0.22D + 0.12D * climberHook);
        shooter.setDeltaMovement(shooter.getDeltaMovement().add(pull.scale(strength)));
        shooter.fallDistance = 0.0F;
        shooter.hurtMarked = true;
    }

    @SubscribeEvent
    public static void onCrossbowKill(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getDirectEntity() instanceof AbstractArrow projectile)
                || !(projectile.getOwner() instanceof Player shooter)) return;

        CompoundTag shot = projectile.getPersistentData().getCompound(PROJECTILE_DATA);
        if (!"crossbow".equals(shot.getString("family"))) return;
        int rank = level(shot, "executioner_reload");
        if (rank <= 0 || shooter.getRandom().nextFloat() >= Math.min(1.0F, 0.40F + 0.20F * rank)) return;

        ItemStack crossbow = shooter.getMainHandItem();
        if (!(crossbow.getItem() instanceof CrossbowItem)) crossbow = shooter.getOffhandItem();
        if (!(crossbow.getItem() instanceof CrossbowItem crossbowItem) || CrossbowItem.isCharged(crossbow)) return;

        CompoundTag crossbowTag = crossbow.getOrCreateTag();
        ListTag chargedProjectiles = crossbowTag.getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        if (!chargedProjectiles.isEmpty()) return;

        ItemStack ammunition = ItemStack.EMPTY;
        for (ItemStack candidate : shooter.getInventory().items) {
            if (!candidate.isEmpty() && crossbowItem.getAllSupportedProjectiles().test(candidate)) {
                ammunition = candidate;
                break;
            }
        }
        if (ammunition.isEmpty()) {
            for (ItemStack candidate : shooter.getInventory().offhand) {
                if (!candidate.isEmpty() && crossbowItem.getAllSupportedProjectiles().test(candidate)) {
                    ammunition = candidate;
                    break;
                }
            }
        }
        if (ammunition.isEmpty() && !shooter.getAbilities().instabuild) return;

        ItemStack loadedProjectile = ammunition.isEmpty()
                ? new ItemStack(Items.ARROW) : ammunition.copyWithCount(1);
        if (!shooter.getAbilities().instabuild) ammunition.shrink(1);

        chargedProjectiles.add(loadedProjectile.save(new CompoundTag()));
        crossbowTag.put("ChargedProjectiles", chargedProjectiles);
        CrossbowItem.setCharged(crossbow, true);
        shooter.getInventory().setChanged();
        shooter.containerMenu.broadcastChanges();
    }

    private static void activateDecoyField(
            Player shooter, Vec3 position, int rank, LivingEntity focusTarget
    ) {
        CompoundTag previousField = shooter.getPersistentData().getCompound(DECOY_FIELD);
        if (!previousField.isEmpty()) {
            clearDecoyField(shooter, previousField);
        }

        CompoundTag field = new CompoundTag();
        field.putDouble("x", position.x);
        field.putDouble("y", position.y);
        field.putDouble("z", position.z);
        field.putDouble("radius", 7.0D + 2.0D * rank);
        field.putLong("expires", shooter.level().getGameTime() + 80L + 40L * rank);
        field.putInt("rank", rank);
        if (focusTarget != null && focusTarget.isAlive() && focusTarget.level() == shooter.level()) {
            field.putUUID("focus_target", focusTarget.getUUID());
        }
        shooter.getPersistentData().put(DECOY_FIELD, field);
        updateDecoyField(shooter, field, shooter.level().getGameTime());
    }

    private static void updateDecoyField(Player owner, CompoundTag field, long now) {
        double x = field.getDouble("x");
        double y = field.getDouble("y");
        double z = field.getDouble("z");
        double radius = field.getDouble("radius");
        int rank = Math.max(1, field.getInt("rank"));
        AABB area = new AABB(x - radius, y - radius, z - radius,
                x + radius, y + radius, z + radius);

        LivingEntity focusTarget = null;
        if (field.hasUUID("focus_target")) {
            java.util.UUID focusId = field.getUUID("focus_target");
            focusTarget = owner.level().getEntitiesOfClass(
                    LivingEntity.class, area.inflate(1.0D),
                    candidate -> candidate.isAlive() && focusId.equals(candidate.getUUID())
            ).stream().findFirst().orElse(null);
        }

        final LivingEntity decoyFocusTarget = focusTarget;
        java.util.List<Mob> hostiles = owner.level().getEntitiesOfClass(
                Mob.class, area,
                mob -> mob.isAlive() && mob instanceof Enemy
        );

        for (Mob mob : hostiles) {
            if (mob == decoyFocusTarget) continue;

            CompoundTag lure = mob.getPersistentData().getCompound(DECOY_LURE);
            lure.putUUID("owner", owner.getUUID());
            lure.putLong("expires", field.getLong("expires"));
            mob.getPersistentData().put(DECOY_LURE, lure);
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 12, 0, true, false));

            // A direct entity hit has a clear victim: keep every hostile that
            // can attack it focused on that victim, instead of asking each mob
            // to pick a random nearby rival or the player who fired the arrow.
            if (focusTarget != null && mob.canAttack(focusTarget)) {
                if (mob.getTarget() != focusTarget) {
                    // Feed the normal retaliation goal as well as setting the
                    // active target, so target selectors do not immediately
                    // discard the forced encounter.
                    mob.setLastHurtByMob(focusTarget);
                    mob.setTarget(focusTarget);
                }
                lure.putUUID("target", focusTarget.getUUID());
                mob.getPersistentData().put(DECOY_LURE, lure);
                continue;
            }

            // A block/ground impact has no victim. In that case the field draws
            // hostiles to its center and makes compatible, different mob types
            // fight each other when they meet there.
            Mob rival = hostiles.stream()
                    .filter(other -> other != mob
                            && other != decoyFocusTarget
                            && other.getType() != mob.getType()
                            && mob.canAttack(other))
                    .min((a, b) -> Double.compare(mob.distanceToSqr(a), mob.distanceToSqr(b)))
                    .orElse(null);
            if (rival != null) {
                if (mob.getTarget() != rival) {
                    mob.setLastHurtByMob(rival);
                    mob.setTarget(rival);
                }
                lure.putUUID("target", rival.getUUID());
                mob.getPersistentData().put(DECOY_LURE, lure);
            } else if (mob.getTarget() == null || mob.getTarget() == owner) {
                mob.getNavigation().moveTo(x, y, z, 1.0D + 0.08D * rank);
            }
        }

        if (owner.level() instanceof net.minecraft.server.level.ServerLevel server
                && now % 10L == 0L) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                    x, y + 0.35D, z, 3 + rank, 0.25D, 0.2D, 0.25D, 0.01D);
        }
    }

    private static void clearDecoyField(Player owner, CompoundTag field) {
        double x = field.getDouble("x");
        double y = field.getDouble("y");
        double z = field.getDouble("z");
        double radius = field.getDouble("radius");
        AABB area = new AABB(x - radius, y - radius, z - radius,
                x + radius, y + radius, z + radius).inflate(24.0D);
        java.util.UUID focusId = field.hasUUID("focus_target")
                ? field.getUUID("focus_target") : null;

        for (Mob mob : owner.level().getEntitiesOfClass(Mob.class, area, candidate -> true)) {
            CompoundTag lure = mob.getPersistentData().getCompound(DECOY_LURE);
            if (!lure.hasUUID("owner") || !owner.getUUID().equals(lure.getUUID("owner"))) {
                continue;
            }

            LivingEntity target = mob.getTarget();
            boolean wasAssignedTarget = lure.hasUUID("target")
                    && (target != null && lure.getUUID("target").equals(target.getUUID())
                    || mob.getLastHurtByMob() != null
                    && lure.getUUID("target").equals(mob.getLastHurtByMob().getUUID()));
            boolean wasFocusedTarget = focusId != null && target != null
                    && focusId.equals(target.getUUID());
            boolean wasPartOfThisField = target instanceof Mob other
                    && other.getPersistentData().getCompound(DECOY_LURE).hasUUID("owner")
                    && owner.getUUID().equals(
                            other.getPersistentData().getCompound(DECOY_LURE).getUUID("owner"));
            if (wasAssignedTarget && mob.getLastHurtByMob() != null
                    && lure.getUUID("target").equals(mob.getLastHurtByMob().getUUID())) {
                mob.setLastHurtByMob(null);
            }
            if (wasAssignedTarget || wasFocusedTarget || wasPartOfThisField) {
                mob.setTarget(null);
            }
            mob.getPersistentData().remove(DECOY_LURE);
        }
    }

    private static void applyBleed(LivingEntity target, Player shooter, int level) {
        CompoundTag bleed = target.getPersistentData().getCompound(BLEED_DATA);
        bleed.putInt("stacks", Math.min(4, bleed.getInt("stacks") + level));
        bleed.putLong("expires", target.level().getGameTime() + 100L);
        bleed.putUUID("owner", shooter.getUUID());
        target.getPersistentData().put(BLEED_DATA, bleed);
    }

    private static void areaDamage(Player shooter, LivingEntity center, float damage, double radius) {
        for (LivingEntity other : center.level().getEntitiesOfClass(
                LivingEntity.class, center.getBoundingBox().inflate(radius),
                entity -> entity != center && entity != shooter && entity.isAlive())) {
            other.hurt(shooter.damageSources().magic(), damage);
        }
    }

    private static void chainDamage(Player shooter, LivingEntity first, float damage, double radius) {
        LivingEntity next = first.level().getEntitiesOfClass(
                LivingEntity.class, first.getBoundingBox().inflate(radius),
                entity -> entity != first && entity != shooter && entity.isAlive()
        ).stream().min((a,b) -> Double.compare(a.distanceToSqr(first), b.distanceToSqr(first))).orElse(null);
        if (next != null) {
            next.hurt(shooter.damageSources().magic(), damage);
            next.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0));
        }
    }

    private static void pullTarget(Player shooter, LivingEntity target, double strength) {
        Vec3 towardShooter = shooter.position().subtract(target.position()).normalize();
        target.setDeltaMovement(target.getDeltaMovement().add(towardShooter.scale(strength)).add(0.0D, 0.10D, 0.0D));
        target.hurtMarked = true;
    }

    private static boolean isBossLike(LivingEntity target) {
        return target.getMaxHealth() >= 100.0F;
    }

    @SubscribeEvent
    public static void onMarkedTargetTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        long now = entity.level().getGameTime();

        CompoundTag bleed = entity.getPersistentData().getCompound(BLEED_DATA);
        if (!bleed.isEmpty()) {
            if (now > bleed.getLong("expires") || !bleed.hasUUID("owner")) {
                entity.getPersistentData().remove(BLEED_DATA);
            } else if (now % 20L == 0L) {
                Player owner = entity.level() instanceof net.minecraft.server.level.ServerLevel server
                        ? server.getPlayerByUUID(bleed.getUUID("owner")) : null;
                if (owner != null && owner.isAlive()) {
                    entity.hurt(owner.damageSources().magic(), Math.max(0.5F, bleed.getInt("stacks") * 0.25F));
                }
            }
        }

        CompoundTag runic = entity.getPersistentData().getCompound("imperio_runic_mark");
        if (!runic.isEmpty() && now >= runic.getLong("expires")) {
            if (runic.hasUUID("owner")) {
                Player owner = entity.level() instanceof net.minecraft.server.level.ServerLevel server
                        ? server.getPlayerByUUID(runic.getUUID("owner")) : null;
                if (owner != null && owner.isAlive()) {
                    float damage = runic.getFloat("damage");
                    entity.hurt(owner.damageSources().magic(), damage);
                    areaDamage(owner, entity, damage * 0.35F, 2.5D);
                }
            }
            entity.getPersistentData().remove("imperio_runic_mark");
        }

        CompoundTag hawkeye = entity.getPersistentData().getCompound(HAWKEYE_MARK);
        if (!hawkeye.isEmpty() && now > hawkeye.getLong("expires")) {
            entity.getPersistentData().remove(HAWKEYE_MARK);
        }

        if (entity instanceof Player player) {
            CompoundTag decoyField = player.getPersistentData().getCompound(DECOY_FIELD);
            if (!decoyField.isEmpty()) {
                if (now >= decoyField.getLong("expires")) {
                    clearDecoyField(player, decoyField);
                    player.getPersistentData().remove(DECOY_FIELD);
                } else if (now % 5L == 0L) {
                    updateDecoyField(player, decoyField, now);
                }
            }
        }
    }
}
