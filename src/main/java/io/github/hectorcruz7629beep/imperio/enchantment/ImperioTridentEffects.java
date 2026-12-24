package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;

/**
 * Server-side trident enchantment effects. The enchantment snapshot is stored
 * on the thrown trident so the thrown weapon retains the effects it had at launch.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImperioTridentEffects {
    private static final String PENDING = "imperio_pending_trident";
    private static final String PROJECTILE = "imperio_trident_enchantments";
    private static final UUID PHALANX_REACH_MODIFIER = UUID.fromString("87f34208-4b10-4f97-a5b8-5a9dd50e6d20");

    private ImperioTridentEffects() {
    }

    private static CompoundTag capture(ItemStack trident, Player player) {
        CompoundTag snapshot = new CompoundTag();
        CompoundTag levels = new CompoundTag();
        for (Map.Entry<String, net.minecraftforge.registries.RegistryObject<Enchantment>> entry
                : ModEnchantments.ALL.entrySet()) {
            int rank = EnchantmentHelper.getItemEnchantmentLevel(entry.getValue().get(), trident);
            if (rank > 0) levels.putInt(entry.getKey(), rank);
        }
        snapshot.put("levels", levels);
        snapshot.putLong("tick", player.level().getGameTime());
        snapshot.putDouble("launch_x", player.getX());
        snapshot.putDouble("launch_y", player.getY());
        snapshot.putDouble("launch_z", player.getZ());
        return snapshot;
    }

    private static int level(CompoundTag snapshot, String id) {
        return snapshot.getCompound("levels").getInt(id);
    }

    private static boolean bossLike(LivingEntity entity) {
        return entity.getMaxHealth() >= 100.0F;
    }

    private static void pullNearby(Player player, LivingEntity center, double radius, double strength) {
        for (LivingEntity other : center.level().getEntitiesOfClass(
                LivingEntity.class, center.getBoundingBox().inflate(radius),
                candidate -> candidate != center && candidate != player && candidate.isAlive())) {
            Vec3 towardCenter = center.position().subtract(other.position()).normalize();
            other.setDeltaMovement(other.getDeltaMovement().add(towardCenter.scale(strength)));
            other.hurtMarked = true;
        }
    }

    private static void splashDamage(Player player, LivingEntity center, float amount, double radius) {
        for (LivingEntity other : center.level().getEntitiesOfClass(
                LivingEntity.class, center.getBoundingBox().inflate(radius),
                candidate -> candidate != center && candidate != player && candidate.isAlive())) {
            other.hurt(player.damageSources().magic(), amount);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTridentUseStop(LivingEntityUseItemEvent.Stop event) {
        if (event.getEntity().level().isClientSide
                || !(event.getEntity() instanceof Player player)
                || !(event.getItem().getItem() instanceof TridentItem)) return;
        player.getPersistentData().put(PENDING, capture(event.getItem(), player));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onThrownTridentJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()
                || !(event.getEntity() instanceof ThrownTrident trident)
                || !(trident.getOwner() instanceof Player player)) return;

        CompoundTag pending = player.getPersistentData().getCompound(PENDING);
        long now = player.level().getGameTime();
        CompoundTag snapshot;
        if (!pending.isEmpty() && now - pending.getLong("tick") <= 4L) {
            snapshot = pending.copy();
        } else {
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof TridentItem)) held = player.getOffhandItem();
            if (!(held.getItem() instanceof TridentItem)) return;
            snapshot = capture(held, player);
        }
        trident.getPersistentData().put(PROJECTILE, snapshot);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTridentHit(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getDirectEntity() instanceof ThrownTrident trident)
                || !(trident.getOwner() instanceof Player attacker)) return;

        CompoundTag snapshot = trident.getPersistentData().getCompound(PROJECTILE);
        if (snapshot.isEmpty()) return;

        LivingEntity target = event.getEntity();
        float damage = event.getAmount();
        boolean wetTarget = target.isInWater();

        int drownedSpear = level(snapshot, "drowned_spear");
        if (drownedSpear > 0 && wetTarget) damage *= 1.0F + 0.08F * drownedSpear;

        int deepPressure = level(snapshot, "deep_pressure");
        if (deepPressure > 0 && target.blockPosition().getY() <= 30) {
            damage *= 1.0F + 0.04F * deepPressure;
        }

        int seaHunter = level(snapshot, "sea_monster_hunter");
        if (seaHunter > 0 && (wetTarget || bossLike(target))) {
            damage *= 1.0F + 0.07F * seaHunter + 0.005F * seaHunter * (seaHunter - 1);
        }

        int stormEye = level(snapshot, "storm_eye");
        if (stormEye > 0 && attacker.level().isThundering()) {
            damage *= 1.0F + 0.08F * stormEye;
        }

        int drownedVow = level(snapshot, "drowned_vow");
        if (drownedVow > 0) {
            damage *= attacker.isInWater() ? 1.0F + 0.16F * drownedVow : 0.80F;
        }

        int saltyThirst = level(snapshot, "salty_thirst");
        if (saltyThirst > 0 && attacker.getFoodData().getFoodLevel() > 0) {
            attacker.getFoodData().addExhaustion(0.20F * saltyThirst);
            damage *= 1.0F + 0.09F * saltyThirst;
        }

        int pitSalt = level(snapshot, "pit_salt");
        if (pitSalt > 0) {
            damage *= wetTarget ? 1.0F + 0.12F * pitSalt : 0.75F;
        }

        int charged = level(snapshot, "charged_throw");
        if (charged > 0) {
            double speed = trident.getDeltaMovement().length();
            damage *= 1.0F + (float) Math.min(0.35D, speed * 0.075D * charged);
        }

        int debt = level(snapshot, "abyssal_debt");
        if (debt > 0) damage *= 1.0F + 0.08F * debt;

        int coralEdge = level(snapshot, "coral_edge");
        if (coralEdge > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 30 + 15 * coralEdge, 0));
        }

        int medusa = level(snapshot, "medusa_sting");
        if (medusa > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 50 + 20 * medusa, Math.min(1, medusa - 1)));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    bossLike(target) ? 10 : 25 + 10 * medusa, bossLike(target) ? 0 : 3));
        }

        int pitFrost = level(snapshot, "pit_frost");
        if (pitFrost > 0 && wetTarget) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 + 15 * pitFrost, 1));
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(), target.getTicksFrozen() + 30 * pitFrost));
        }

        int blackTide = level(snapshot, "black_tide");
        if (blackTide > 0) {
            for (LivingEntity other : target.level().getEntitiesOfClass(
                    LivingEntity.class, target.getBoundingBox().inflate(2.0D + blackTide),
                    candidate -> candidate != target && candidate != attacker && candidate.isAlive())) {
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 + 15 * blackTide, 0));
            }
        }

        int whirlpool = level(snapshot, "abyssal_whirlpool");
        if (whirlpool > 0) pullNearby(attacker, target, 3.0D + whirlpool, 0.15D + 0.05D * whirlpool);

        int chain = level(snapshot, "briny_chain");
        if (chain > 0) splashDamage(attacker, target, damage * (0.10F * chain), 3.0D + chain);

        int geyser = level(snapshot, "geyser");
        if (geyser > 0) {
            target.setDeltaMovement(target.getDeltaMovement().add(0.0D, 0.35D + 0.15D * geyser, 0.0D));
            target.hurtMarked = true;
        }

        int cuttingReturn = level(snapshot, "cutting_return");
        if (cuttingReturn > 0) damage *= 1.0F + 0.08F * cuttingReturn;

        int leviathan = level(snapshot, "leviathan_rush");
        if (leviathan > 0 && (attacker.isInWater() || attacker.level().isRainingAt(attacker.blockPosition()))) {
            attacker.setDeltaMovement(attacker.getDeltaMovement().add(
                    attacker.getLookAngle().scale(0.15D * leviathan)));
            attacker.hurtMarked = true;
        }

        int dancingSpear = level(snapshot, "dancing_spear");
        if (dancingSpear > 0 && attacker.isInWater()) {
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, Math.min(1, dancingSpear - 1)));
        }

        int warGills = level(snapshot, "war_gills");
        if (warGills > 0 && attacker.isUnderWater()) {
            attacker.setAirSupply(Math.min(attacker.getMaxAirSupply(),
                    attacker.getAirSupply() + 15 * warGills));
        }

        int shipwreck = level(snapshot, "shipwreck_blessing");
        if (shipwreck > 0 && attacker.isInWater()) {
            attacker.heal(0.4F * shipwreck);
        }

        int arponero = level(snapshot, "harpooner");
        if (arponero > 0 && !bossLike(target) && target.getBbHeight() <= 2.0F) {
            Vec3 toward = attacker.position().subtract(target.position()).normalize();
            target.setDeltaMovement(target.getDeltaMovement().add(toward.scale(0.12D * arponero)));
            target.hurtMarked = true;
        }

        int siren = level(snapshot, "siren_song");
        if (siren > 0) {
            pullNearby(attacker, target, 4.0D + siren, 0.22D + 0.06D * siren);
            for (LivingEntity other : target.level().getEntitiesOfClass(
                    LivingEntity.class, target.getBoundingBox().inflate(4.0D),
                    candidate -> candidate != target && candidate != attacker && candidate.isAlive())) {
                other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
        }

        int abyssalVortex = level(snapshot, "convergence_abyssal_vortex");
        if (abyssalVortex > 0) {
            pullNearby(attacker, target, 6.0D, 0.38D);
            for (LivingEntity other : target.level().getEntitiesOfClass(
                    LivingEntity.class, target.getBoundingBox().inflate(6.0D),
                    candidate -> candidate != target && candidate != attacker && candidate.isAlive())) {
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
            }
        }

        int harborFog = level(snapshot, "harbor_fog");
        if (harborFog > 0) {
            for (LivingEntity other : target.level().getEntitiesOfClass(
                    LivingEntity.class, target.getBoundingBox().inflate(3.0D + harborFog),
                    candidate -> candidate != target && candidate != attacker && candidate.isAlive())) {
                other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 25 + 10 * harborFog, 0));
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25 + 10 * harborFog, 0));
            }
        }

        int lightningRod = level(snapshot, "lightning_rod");
        if (lightningRod > 0) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(attacker.level());
            if (bolt != null) {
                bolt.moveTo(target.getX(), target.getY(), target.getZ());
                attacker.level().addFreshEntity(bolt);
            }
        }

        int light = level(snapshot, "penitent_light");
        if (light > 0 && target.getMobType() == MobType.UNDEAD) damage *= 1.0F + 0.08F * light;

        event.setAmount(Math.max(0.0F, damage));
    }

    @SubscribeEvent
    public static void onTridentBlockImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide
                || !(event.getProjectile() instanceof ThrownTrident trident)
                || !(trident.getOwner() instanceof Player player)
                || !(event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult)) return;
        CompoundTag snapshot = trident.getPersistentData().getCompound(PROJECTILE);
        if (snapshot.isEmpty()) return;
        Vec3 location = event.getRayTraceResult().getLocation();

        int lightningRod = level(snapshot, "lightning_rod");
        if (lightningRod > 0) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(player.level());
            if (bolt != null) {
                bolt.moveTo(location.x, location.y, location.z);
                player.level().addFreshEntity(bolt);
            }
        }

        int returnPearl = level(snapshot, "return_pearl");
        if (returnPearl > 0 && player.distanceToSqr(location) <= 48.0D * 48.0D) {
            player.teleportTo(location.x, location.y + 1.0D, location.z);
            player.fallDistance = 0.0F;
        }
    }

    @SubscribeEvent
    public static void onTridentMelee(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getEntity() instanceof Player player)
                || event.getSource().getDirectEntity() != player) return;
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof TridentItem)) return;
        int sweep = EnchantmentHelper.getItemEnchantmentLevel(
                ModEnchantments.get("tide_sweep"), held);
        if (sweep > 0) splashDamage(player, event.getEntity(), event.getAmount() * (0.10F * sweep), 2.0D + sweep);
    }

    @SubscribeEvent
    public static void onPlayerTridentTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof TridentItem)) held = player.getOffhandItem();
        boolean holdingTrident = held.getItem() instanceof TridentItem;
        long now = player.level().getGameTime();

        AttributeInstance reach = player.getAttribute(ForgeMod.ENTITY_REACH.get());
        if (reach != null) {
            int phalanx = holdingTrident
                    ? EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("phalanx"), held) : 0;
            AttributeModifier existing = reach.getModifier(PHALANX_REACH_MODIFIER);
            if (phalanx <= 0) {
                if (existing != null) reach.removeModifier(PHALANX_REACH_MODIFIER);
            } else {
                double amount = 0.35D + 0.20D * phalanx;
                if (existing == null || Math.abs(existing.getAmount() - amount) > 0.0001D) {
                    reach.removeModifier(PHALANX_REACH_MODIFIER);
                    reach.addTransientModifier(new AttributeModifier(PHALANX_REACH_MODIFIER,
                            "Imperio Phalanx reach", amount, AttributeModifier.Operation.ADDITION));
                }
            }
        }
        if (!holdingTrident) return;

        int abyssHeir = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("abyss_heir"), held);
        if (abyssHeir > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40, 0, true, false));
            if (player.isOnFire() && now % 20L == 0L) {
                player.hurt(player.damageSources().onFire(), 0.5F * abyssHeir);
            }
        }

        int dolphinLeap = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("dolphin_leap"), held);
        CompoundTag state = player.getPersistentData().getCompound("imperio_dolphin_leap");
        boolean wasWet = state.getBoolean("was_wet");
        boolean wet = player.isInWater();
        if (dolphinLeap > 0 && wasWet && !wet && !player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0.0D, 0.25D * dolphinLeap, 0.0D));
            player.hurtMarked = true;
        }
        state.putBoolean("was_wet", wet);
        player.getPersistentData().put("imperio_dolphin_leap", state);

        int captainsAnchor = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("captains_anchor"), held);
        if (captainsAnchor > 0 && player.isSprinting()) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 0, true, false));
        }

        int waterWall = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.get("water_wall"), held);
        if (waterWall > 0 && player.isInWater() && player.isBlocking() && now % 5L == 0L) {
            double radius = 3.0D + 0.5D * waterWall;
            for (LivingEntity enemy : player.level().getEntitiesOfClass(
                    LivingEntity.class, player.getBoundingBox().inflate(radius),
                    entity -> entity != player && entity.isAlive() && entity instanceof Enemy)) {
                Vec3 away = enemy.position().subtract(player.position()).normalize();
                enemy.setDeltaMovement(enemy.getDeltaMovement().add(away.scale(0.16D + 0.08D * waterWall)));
                enemy.hurtMarked = true;
                enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 0));
            }
        }

    }

    @SubscribeEvent
    public static void onTridentKill(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getDirectEntity() instanceof ThrownTrident trident)
                || !(trident.getOwner() instanceof Player attacker)) return;
        CompoundTag snapshot = trident.getPersistentData().getCompound(PROJECTILE);
        int blessing = level(snapshot, "shipwreck_blessing");
        if (blessing > 0 && attacker.isInWater()) attacker.heal(1.0F * blessing);
    }
}
