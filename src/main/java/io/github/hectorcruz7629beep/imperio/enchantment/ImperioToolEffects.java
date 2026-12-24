package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Server-side implementation of Imperio's tool enchantments.
 *
 * Area operations are bounded and protected against recursive break events.
 * Ores are data-driven through the imperio_enchantment_mastery:ores block tag,
 * so modpack datapacks can extend the vein-mining catalogue without Java hooks.
 */
@Mod.EventBusSubscriber(modid = ImperioEnchantmentMastery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImperioToolEffects {
    private static final String STATE = "imperio_tool_effects";
    private static final String MULTI_BREAK_GUARD = "imperio_tool_multi_break";
    private static final TagKey<net.minecraft.world.level.block.Block> ORES =
            TagKey.create(Registries.BLOCK, new net.minecraft.resources.ResourceLocation(
                    ImperioEnchantmentMastery.MOD_ID, "ores"
            ));
    private static final int MAX_VEIN_BLOCKS = 16;
    private static final int MAX_TREE_LOGS = 48;
    private static final int MAX_AREA_BLOCKS = 9;
    private static final int MAX_COLUMN_BLOCKS = 8;

    private ImperioToolEffects() {
    }

    private static int level(ItemStack stack, String id) {
        if (stack.isEmpty()) return 0;
        net.minecraft.world.item.enchantment.Enchantment enchantment = ModEnchantments.get(id);
        return enchantment == null ? 0
                : net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    private static boolean has(ItemStack stack, String id) {
        return level(stack, id) > 0;
    }

    private static boolean canBreak(Player player, ServerLevel level, BlockPos pos, ItemStack tool) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F
                && player.hasCorrectToolForDrops(state)
                && !state.getBlock().equals(Blocks.BEDROCK)
                && !state.getBlock().equals(Blocks.END_PORTAL_FRAME);
    }

    private static void dropBonus(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemEntity drop = new ItemEntity(level,
                pos.getX() + 0.5D, pos.getY() + 0.35D, pos.getZ() + 0.5D, stack.copy());
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }

    private static void damageTool(Player player, ItemStack tool, int amount) {
        if (amount <= 0 || tool.isEmpty() || player.getAbilities().instabuild) return;
        tool.hurtAndBreak(amount, player,
                entity -> entity.broadcastBreakEvent(net.minecraft.world.entity.EquipmentSlot.MAINHAND));
    }

    private static List<BlockPos> connectedOres(ServerLevel level, Player player, BlockPos origin) {
        List<BlockPos> found = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        BlockState initial = level.getBlockState(origin);
        if (!initial.is(ORES)) return found;

        queue.add(origin.immutable());
        visited.add(origin.immutable());
        while (!queue.isEmpty() && found.size() < MAX_VEIN_BLOCKS) {
            BlockPos current = queue.removeFirst();
            BlockState state = level.getBlockState(current);
            if (!state.is(ORES) || !canBreak(player, level, current, player.getMainHandItem())) continue;
            found.add(current);
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                if (visited.add(next.immutable()) && level.getBlockState(next).is(ORES)) {
                    queue.addLast(next.immutable());
                }
            }
        }
        return found;
    }

    private static List<BlockPos> connectedLogs(ServerLevel level, Player player, BlockPos origin) {
        List<BlockPos> found = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        if (!level.getBlockState(origin).is(BlockTags.LOGS)) return found;

        queue.add(origin.immutable());
        visited.add(origin.immutable());
        while (!queue.isEmpty() && found.size() < MAX_TREE_LOGS) {
            BlockPos current = queue.removeFirst();
            if (!level.getBlockState(current).is(BlockTags.LOGS)) continue;
            found.add(current);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos next = current.offset(dx, dy, dz);
                        if (visited.add(next.immutable()) && level.getBlockState(next).is(BlockTags.LOGS)) {
                            queue.addLast(next.immutable());
                        }
                    }
                }
            }
        }
        return found;
    }

    private static List<BlockPos> area3x3(Player player, BlockPos center) {
        List<BlockPos> positions = new ArrayList<>();
        Direction facing = player.getDirection();
        boolean alongZ = facing.getAxis() == Direction.Axis.X;
        for (int a = -1; a <= 1; a++) {
            for (int y = -1; y <= 1; y++) {
                BlockPos pos = alongZ
                        ? center.offset(0, y, a)
                        : center.offset(a, y, 0);
                positions.add(pos);
            }
        }
        return positions;
    }

    private static boolean breakMany(ServerLevel level, Player player, List<BlockPos> positions) {
        if (positions.size() <= 1) return false;
        CompoundTag persistent = player.getPersistentData();
        if (persistent.getBoolean(MULTI_BREAK_GUARD)) return false;

        List<BlockPos> ordered = positions.stream().distinct()
                .sorted(Comparator.comparingInt((BlockPos candidate) -> candidate.getY()).reversed())
                .toList();
        persistent.putBoolean(MULTI_BREAK_GUARD, true);
        try {
            for (BlockPos pos : ordered) {
                if (canBreak(player, level, pos, player.getMainHandItem())) {
                    ItemStack tool = player.getMainHandItem();
                    BlockState state = level.getBlockState(pos);
                    int condemned = level(tool, "condemned_pickaxe");
                    if (condemned > 0 && state.is(ORES) && player.getHealth() > 1.0F) {
                        player.hurt(player.damageSources().magic(),
                                Math.min(player.getHealth() - 1.0F, 0.25F * condemned));
                    }
                    int devouring = level(tool, "devouring_pick");
                    if (devouring > 0 && state.is(ORES)) damageTool(player, tool, devouring);
                    if (has(tool, "cursed_greed")) damageTool(player, tool, 2);
                    level.destroyBlock(pos, true, player);
                }
            }
        } finally {
            persistent.remove(MULTI_BREAK_GUARD);
        }
        return true;
    }

    private static void tryReplantTree(ServerLevel level, Player player, BlockPos base) {
        ItemStack tool = player.getMainHandItem();
        if (!has(tool, "faithful_sapling") && !has(tool, "convergence_forest_keeper")) return;
        BlockPos plantPos = base.immutable();
        if (!level.getBlockState(plantPos).isAir()) return;
        BlockPos soilPos = plantPos.below();
        if (!level.getBlockState(soilPos).isSolid()) return;

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) continue;
            BlockState sapling = blockItem.getBlock().defaultBlockState();
            if (!sapling.is(BlockTags.SAPLINGS) || !sapling.canSurvive(level, plantPos)) continue;
            if (level.setBlock(plantPos, sapling, 3)) {
                stack.shrink(1);
                player.getInventory().setChanged();
                return;
            }
        }
    }

    private static ItemStack cropYield(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.WHEAT) return new ItemStack(Items.WHEAT);
        if (block == Blocks.CARROTS) return new ItemStack(Items.CARROT);
        if (block == Blocks.POTATOES) return new ItemStack(Items.POTATO);
        if (block == Blocks.BEETROOTS) return new ItemStack(Items.BEETROOT);
        return ItemStack.EMPTY;
    }

    private static ItemStack cropSeed(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.WHEAT) return new ItemStack(Items.WHEAT_SEEDS);
        if (block == Blocks.CARROTS) return new ItemStack(Items.CARROT);
        if (block == Blocks.POTATOES) return new ItemStack(Items.POTATO);
        if (block == Blocks.BEETROOTS) return new ItemStack(Items.BEETROOT_SEEDS);
        return ItemStack.EMPTY;
    }

    private static void tryReplantCrop(ServerLevel level, Player player, CropBlock crop, BlockPos pos, BlockState harvestedState) {
        if (!has(player.getMainHandItem(), "eternal_planting")) return;
        ItemStack seed = cropSeed(harvestedState);
        if (seed.isEmpty()) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inventoryStack = player.getInventory().getItem(i);
            if (!inventoryStack.isEmpty() && inventoryStack.is(seed.getItem())) {
                inventoryStack.shrink(1);
                level.setBlock(pos, crop.getStateForAge(0), 3);
                player.getInventory().setChanged();
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity().level().isClientSide) return;
        Player player = event.getEntity();
        ItemStack tool = player.getMainHandItem();
        float speed = event.getNewSpeed();

        int pulse = level(tool, "mine_pulse");
        if (pulse > 0 && player.getPersistentData().getLong("imperio_last_mine_tick")
                >= player.level().getGameTime() - 20L) {
            speed *= 1.0F + 0.05F * pulse;
        }

        int deepBreaker = level(tool, "abyssal_breaker");
        if (deepBreaker > 0 && event.getState().getBlock().defaultBlockState().is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                && event.getPosition().map(pos -> pos.getY() < 0).orElse(false)) {
            speed *= 1.0F + 0.08F * deepBreaker;
        }

        int condemned = level(tool, "condemned_pickaxe");
        if (condemned > 0) speed *= 1.0F + 0.15F * condemned;
        int devouring = level(tool, "devouring_pick");
        int prospector = level(tool, "convergence_igneous_prospector");
        if (devouring > 0 && event.getState().is(ORES)) speed *= 1.0F + 0.12F * devouring;
        if (prospector > 0 && event.getState().is(ORES)) speed *= 1.0F + 0.06F * prospector;

        int minersVein = level(tool, "miners_vein");
        if (minersVein > 0 && event.getState().is(ORES)) speed *= 1.0F + 0.05F * minersVein;

        int abyssWarning = level(tool, "abyss_warning");
        if (abyssWarning > 0 && event.getPosition().isPresent()) {
            BlockPos target = event.getPosition().get();
            Direction forward = player.getDirection();
            boolean lavaAhead = false;
            for (int step = 1; step <= abyssWarning + 1; step++) {
                BlockPos probe = target.relative(forward, step);
                if (player.level().getBlockState(probe).getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
                    lavaAhead = true;
                    break;
                }
            }
            long lastAlert = player.getPersistentData().getLong("imperio_abyss_warning_tick");
            if (lavaAhead && player.level().getGameTime() - lastAlert >= 60L) {
                player.displayClientMessage(Component.literal("¡Cuidado! Se detectó lava detrás del bloque."), true);
                player.getPersistentData().putLong("imperio_abyss_warning_tick", player.level().getGameTime());
            }
        }

        event.setNewSpeed(speed);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (event.isCanceled() || player == null
                || !(event.getLevel() instanceof ServerLevel level)
                || player.getPersistentData().getBoolean(MULTI_BREAK_GUARD)) return;

        ItemStack tool = player.getMainHandItem();
        int prospector = level(tool, "convergence_igneous_prospector");
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        CompoundTag persistent = player.getPersistentData();
        persistent.putLong("imperio_tool_break_tick", level.getGameTime());
        persistent.putInt("imperio_tool_break_x", pos.getX());
        persistent.putInt("imperio_tool_break_y", pos.getY());
        persistent.putInt("imperio_tool_break_z", pos.getZ());

        if (has(tool, "miners_vein") && state.is(ORES)) {
            List<BlockPos> vein = connectedOres(level, player, pos);
            if (vein.size() > 1 && breakMany(level, player, vein)) {
                event.setCanceled(true);
                persistent.putLong("imperio_last_mine_tick", level.getGameTime());
                return;
            }
        }

        if (has(tool, "crypt_digger") && (tool.getItem() instanceof net.minecraft.world.item.PickaxeItem
                || tool.getItem() instanceof net.minecraft.world.item.ShovelItem
                || tool.is(EquipmentTags.PICKAXES) || tool.is(EquipmentTags.SHOVELS))) {
            List<BlockPos> area = area3x3(player, pos).stream()
                    .filter(target -> canBreak(player, level, target, tool)).toList();
            if (area.size() > 1 && breakMany(level, player, area)) {
                event.setCanceled(true);
                persistent.putLong("imperio_last_mine_tick", level.getGameTime());
                return;
            }
        }

        if ((has(tool, "ancient_felling") || has(tool, "ravenous_axe"))
                && state.is(BlockTags.LOGS)) {
            List<BlockPos> tree = connectedLogs(level, player, pos);
            if (tree.size() > 1 && breakMany(level, player, tree)) {
                event.setCanceled(true);
                tryReplantTree(level, player, pos);
                if (has(tool, "convergence_forest_keeper")) {
                    ItemStack bonusLog = new ItemStack(state.getBlock().asItem());
                    if (!bonusLog.isEmpty()) dropBonus(level, pos, bonusLog);
                }
                int warWoodcutter = level(tool, "war_woodcutter");
                if (warWoodcutter > 0) {
                    player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.ABSORPTION, 80, 0));
                }
                int livingSap = level(tool, "living_sap");
                if (livingSap > 0) {
                    player.getFoodData().setSaturation(Math.min(20.0F,
                            player.getFoodData().getSaturationLevel() + 0.25F * livingSap));
                }
                int carpenter = level(tool, "wandering_carpenter");
                if (carpenter > 0 && player.getRandom().nextFloat() < 0.08F * carpenter) {
                    dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
                }
                if (has(tool, "ravenous_axe")) {
                    int ravenousRank = level(tool, "ravenous_axe");
                    if (player.getRandom().nextFloat() < 0.08F * ravenousRank) {
                        dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
                    }
                    damageTool(player, tool, 1 + ravenousRank);
                    player.getFoodData().addExhaustion(0.12F * ravenousRank);
                }
                return;
            }
        }

        if (has(tool, "no_collapse")
                && (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL))) {
            List<BlockPos> column = new ArrayList<>();
            for (int y = 0; y < MAX_COLUMN_BLOCKS; y++) {
                BlockPos above = pos.above(y);
                if (level.getBlockState(above).getBlock() != state.getBlock()) break;
                column.add(above);
            }
            if (column.size() > 1 && breakMany(level, player, column)) {
                event.setCanceled(true);
                return;
            }
        }

        if ((has(tool, "field_reaper") || has(tool, "eternal_planting"))
                && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            List<BlockPos> crops = has(tool, "field_reaper")
                    ? area3x3(player, pos).stream()
                            .filter(p -> level.getBlockState(p).getBlock() instanceof CropBlock candidate
                                    && candidate.isMaxAge(level.getBlockState(p)))
                            .toList()
                    : List.of(pos.immutable());
            if (!crops.isEmpty()) {
                event.setCanceled(true);
                persistent.putBoolean(MULTI_BREAK_GUARD, true);
                try {
                    for (BlockPos cropPos : crops) {
                        BlockState cropState = level.getBlockState(cropPos);
                        if (cropState.getBlock() instanceof CropBlock candidate) {
                            level.destroyBlock(cropPos, true, player);
                            if (has(tool, "harvest_tithe")
                                    && player.getRandom().nextFloat() < 0.10F * level(tool, "harvest_tithe")) {
                                ItemStack extraCrop = cropYield(cropState);
                                if (!extraCrop.isEmpty()) dropBonus(level, cropPos, extraCrop);
                            }
                            tryReplantCrop(level, player, candidate, cropPos, cropState);
                        }
                    }
                } finally {
                    persistent.remove(MULTI_BREAK_GUARD);
                }
                return;
            }
        }

        if (has(tool, "condemned_pickaxe") && player.getHealth() > 1.0F
                && (tool.getItem() instanceof PickaxeItem || tool.is(EquipmentTags.PICKAXES))) {
            player.hurt(player.damageSources().magic(),
                    Math.min(player.getHealth() - 1.0F, 0.25F * level(tool, "condemned_pickaxe")));
        }

        if (has(tool, "ravenous_axe") && state.is(BlockTags.LOGS)) {
            int ravenousRank = level(tool, "ravenous_axe");
            if (player.getRandom().nextFloat() < 0.08F * ravenousRank) {
                dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
            }
            damageTool(player, tool, 2);
            player.getFoodData().addExhaustion(0.10F * ravenousRank);
        }

        if (has(tool, "wandering_carpenter") && state.is(BlockTags.LOGS)
                && player.getRandom().nextFloat() < 0.08F * level(tool, "wandering_carpenter")) {
            dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
        }

        if (has(tool, "living_sap") && state.is(BlockTags.LOGS)) {
            player.getFoodData().setSaturation(Math.min(20.0F,
                    player.getFoodData().getSaturationLevel() + 0.15F * level(tool, "living_sap")));
        }

        int devouringPick = level(tool, "devouring_pick");
        if (devouringPick > 0 && state.is(ORES)) damageTool(player, tool, devouringPick);
        if (prospector > 0 && state.is(ORES)) damageTool(player, tool, 1);
        if (has(tool, "harvest_tithe") && state.getBlock() instanceof CropBlock
                && ((CropBlock) state.getBlock()).isMaxAge(state)
                && player.getRandom().nextFloat() < 0.10F * level(tool, "harvest_tithe")) {
            ItemStack extraCrop = cropYield(state);
            if (!extraCrop.isEmpty()) dropBonus(level, pos, extraCrop);
        }

        if (has(tool, "war_woodcutter") && state.is(BlockTags.LOGS)) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.ABSORPTION, 80, 0));
        }

        if ((has(tool, "gravedigger") || has(tool, "ash_sieve"))) {
            if (state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRAVEL)
                    || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) {
                int grave = level(tool, "gravedigger");
                int sieve = level(tool, "ash_sieve");
                if (grave > 0 && player.getRandom().nextFloat() < 0.025F * grave) {
                    dropBonus(level, pos, new ItemStack(player.getRandom().nextBoolean() ? Items.BONE : Items.IRON_NUGGET));
                }
                if (sieve > 0 && (state.is(Blocks.GRAVEL) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND))
                        && player.getRandom().nextFloat() < 0.08F * sieve) {
                    dropBonus(level, pos, new ItemStack(player.getRandom().nextBoolean() ? Items.FLINT : Items.GOLD_NUGGET));
                }
            }
        }

        if (has(tool, "herbalist_hand") && tool.getItem() instanceof net.minecraft.world.item.ShearsItem
                && state.is(BlockTags.FLOWERS)
                && player.getRandom().nextFloat() < 0.15F * level(tool, "herbalist_hand")) {
            dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
        }

        if (has(tool, "cursed_greed")) {
            int greed = level(tool, "cursed_greed");
            if (player.getRandom().nextFloat() < 0.10F + 0.08F * greed) {
                dropBonus(level, pos, new ItemStack(state.getBlock().asItem()));
            }
            // The pact triples wear: vanilla applies one durability point, Imperio adds two more.
            damageTool(player, tool, 2);
        }

        if (has(tool, "bonfire_temper")) {
            int temper = level(tool, "bonfire_temper");
            if (temper > 0 && nearHeatSource(level, pos, 4)
                    && player.getRandom().nextFloat() < 0.04F * temper && tool.isDamageableItem()) {
                tool.setDamageValue(Math.max(0, tool.getDamageValue() - 1));
            }
        }

        persistent.putLong("imperio_last_mine_tick", level.getGameTime());
    }

    private static boolean nearHeatSource(ServerLevel level, BlockPos pos, int radius) {
        for (BlockPos candidate : BlockPos.betweenClosed(
                pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))) {
            BlockState state = level.getBlockState(candidate);
            if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                    || state.is(Blocks.LAVA) || state.is(Blocks.CAMPFIRE)
                    || state.is(Blocks.SOUL_CAMPFIRE)) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onCropGrowth(BlockEvent.CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        if (!(event.getState().getBlock() instanceof CropBlock)) return;
        Player farmer = level.getNearestPlayer(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8.0D, false);
        if (farmer == null) return;
        int blessing = level(farmer.getMainHandItem(), "blessed_soil");
        if (blessing <= 0 || !(farmer.getMainHandItem().getItem() instanceof net.minecraft.world.item.HoeItem)) return;
        if (level.random.nextFloat() < 0.08F * blessing) event.setResult(Event.Result.ALLOW);
    }

    @SubscribeEvent
    public static void onFishCatch(ItemFishedEvent event) {
        if (event.isCanceled() || !(event.getHookEntity().getOwner() instanceof Player player)
                || player.level().isClientSide) return;
        ItemStack rod = player.getMainHandItem();
        if (!(rod.getItem() instanceof net.minecraft.world.item.FishingRodItem)) rod = player.getOffhandItem();
        int fisher = level(rod, "void_fisher");
        int patience = level(rod, "drowned_patience");
        if (patience > 0) event.damageRodBy(Math.max(0, event.getRodDamage() - patience));
        if (fisher > 0 && player.getRandom().nextFloat() < 0.025F * fisher) {
            dropBonus((ServerLevel) player.level(), player.blockPosition(),
                    new ItemStack(player.getRandom().nextBoolean() ? Items.NAUTILUS_SHELL : Items.PRISMARINE_CRYSTALS));
        }
    }

    @SubscribeEvent
    public static void onXpPickup(PlayerXpEvent.PickupXp event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        ItemStack tool = player.getMainHandItem();
        int repair = level(tool, "grateful_steel");
        if (repair <= 0 || !tool.isDamageableItem() || tool.getDamageValue() <= 0) return;
        int repairAmount = Math.min(tool.getDamageValue(), Math.max(1, event.getOrb().getValue() * repair / 2));
        tool.setDamageValue(tool.getDamageValue() - repairAmount);
    }

    @SubscribeEvent
    public static void onItemEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ItemEntity itemEntity)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        Player player = level.getNearestPlayer(itemEntity, 2.5D);
        if (player == null) return;

        long lastBreak = player.getPersistentData().getLong("imperio_tool_break_tick");
        if (level.getGameTime() - lastBreak > 3L) return;
        ItemStack tool = player.getMainHandItem();
        if (tool.isEmpty()) return;

        int smelt = level(tool, "inner_forge");
        if (smelt > 0) {
            SimpleContainer container = new SimpleContainer(1);
            container.setItem(0, itemEntity.getItem().copy());
            Optional<SmeltingRecipe> recipe = level.getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, container, level);
            if (recipe.isPresent()) {
                ItemStack result = recipe.get().assemble(container, level.registryAccess());
                if (!result.isEmpty()) {
                    // The convergence joins vein extraction with smelting; it must not duplicate drops.
                    result.setCount(Math.min(result.getMaxStackSize(),
                            result.getCount() * itemEntity.getItem().getCount()));
                    itemEntity.setItem(result);
                }
            }
        }

        int pocket = level(tool, "soul_pocket");
        if (pocket > 0) {
            ItemStack copy = itemEntity.getItem().copy();
            player.getInventory().add(copy);
            if (copy.isEmpty()) {
                itemEntity.discard();
            } else {
                itemEntity.setItem(copy);
            }
        }
    }

    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !has(player.getMainHandItem(), "soul_pocket")) return;
        // The join-event suction handles fresh block drops. This hook covers
        // older nearby drops when the player already has Soul Pocket equipped.
        ItemStack copy = event.getItem().getItem().copy();
        player.getInventory().add(copy);
        if (copy.isEmpty()) {
            event.getItem().discard();
            event.setCanceled(true);
        } else {
            event.getItem().setItem(copy);
        }
    }

    @SubscribeEvent
    public static void onPlayerUtilityTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        ItemStack tool = player.getMainHandItem();
        int stoneHearing = level(tool, "stone_hearing");
        if (stoneHearing <= 0 || !player.isShiftKeyDown()
                || !((tool.getItem() instanceof PickaxeItem || tool.is(EquipmentTags.PICKAXES)))) return;
        long now = player.level().getGameTime();
        long last = player.getPersistentData().getLong("imperio_stone_hearing_tick");
        if (now - last < 40L || !(player.level() instanceof ServerLevel serverLevel)) return;
        player.getPersistentData().putLong("imperio_stone_hearing_tick", now);

        int shown = 0;
        BlockPos origin = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-5, -3, -5), origin.offset(5, 3, 5))) {
            if (!serverLevel.getBlockState(pos).is(ORES)) continue;
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                    3, 0.15D, 0.15D, 0.15D, 0.0D);
            shown++;
            if (shown >= 8) break;
        }
    }

    @SubscribeEvent
    public static void onFishingHookTick(LivingEvent.LivingTickEvent event) {
        LivingEntity hookedEntity = event.getEntity();
        if (hookedEntity.level().isClientSide || hookedEntity.tickCount % 5 != 0
                || !(hookedEntity.level() instanceof ServerLevel serverLevel)) return;
        for (FishingHook hook : serverLevel.getEntitiesOfClass(
                FishingHook.class, hookedEntity.getBoundingBox().inflate(6.0D),
                candidate -> candidate.getHookedIn() == hookedEntity)) {
            Player owner = hook.getPlayerOwner();
            if (owner == null || !owner.isAlive()) continue;
            ItemStack rod = owner.getMainHandItem();
            if (!EquipmentTags.isFishingRod(rod)) rod = owner.getOffhandItem();
            int rank = level(rod, "hunter_hook");
            if (rank <= 0 || hookedEntity.getBbHeight() > 2.0F || hookedEntity.getMaxHealth() >= 100.0F) continue;
            Vec3 towardOwner = owner.position().subtract(hookedEntity.position()).normalize();
            hookedEntity.setDeltaMovement(hookedEntity.getDeltaMovement().add(towardOwner.scale(0.08D * rank)));
            hookedEntity.hurtMarked = true;
        }
    }

    @SubscribeEvent
    public static void onPilgrimPath(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !(player.level() instanceof ServerLevel serverLevel)) return;
        ItemStack shovel = event.getItemStack();
        int rank = level(shovel, "pilgrim_path");
        if (rank <= 0 || !(shovel.getItem() instanceof net.minecraft.world.item.ShovelItem)
                || event.getLevel().getBlockState(event.getPos()).isAir()) return;

        BlockPos center = event.getPos();
        int changed = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = serverLevel.getBlockState(pos);
                if (!(state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                        || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL))) continue;
                BlockState pathState = Blocks.DIRT_PATH.defaultBlockState();
                if (pathState.canSurvive(serverLevel, pos) && serverLevel.setBlock(pos, pathState, 3)) changed++;
            }
        }
        if (changed > 0) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static Block woolBlock(net.minecraft.world.item.DyeColor color) {
        return switch (color) {
            case WHITE -> Blocks.WHITE_WOOL;
            case ORANGE -> Blocks.ORANGE_WOOL;
            case MAGENTA -> Blocks.MAGENTA_WOOL;
            case LIGHT_BLUE -> Blocks.LIGHT_BLUE_WOOL;
            case YELLOW -> Blocks.YELLOW_WOOL;
            case LIME -> Blocks.LIME_WOOL;
            case PINK -> Blocks.PINK_WOOL;
            case GRAY -> Blocks.GRAY_WOOL;
            case LIGHT_GRAY -> Blocks.LIGHT_GRAY_WOOL;
            case CYAN -> Blocks.CYAN_WOOL;
            case PURPLE -> Blocks.PURPLE_WOOL;
            case BLUE -> Blocks.BLUE_WOOL;
            case BROWN -> Blocks.BROWN_WOOL;
            case GREEN -> Blocks.GREEN_WOOL;
            case RED -> Blocks.RED_WOOL;
            case BLACK -> Blocks.BLACK_WOOL;
        };
    }

    @SubscribeEvent
    public static void onShearSheep(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Sheep sheep) || event.getEntity().level().isClientSide) return;
        ItemStack shears = event.getItemStack();
        int bonus = level(shears, "generous_shearing");
        if (bonus <= 0 || sheep.isSheared() || !sheep.readyForShearing()) return;
        int count = Math.max(1, bonus / 2);
        for (int i = 0; i < count; i++) {
            dropBonus((ServerLevel) sheep.level(), sheep.blockPosition(),
                    new ItemStack(woolBlock(sheep.getColor())));
        }
    }
}
