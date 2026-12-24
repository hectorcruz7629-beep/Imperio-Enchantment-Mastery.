package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registered catalogue of Imperio enchantments.
 *
 * The registry defines identity, maximum rank, compatible equipment profile and
 * curse status. Actual gameplay effects are handled by the dedicated event
 * systems; registering an enchantment does not by itself implement its effect.
 */
public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ImperioEnchantmentMastery.MOD_ID);

    public static final Map<String, RegistryObject<Enchantment>> ALL = new LinkedHashMap<>();
    public static final int CATALOG_ENTRY_COUNT = 243;

    private static final String[] CATALOG = {
            "blood_debt|3|SWORD_AXE|false",
            "hollow_oath|3|SWORD_AXE|false",
            "stancebreaker|4|SWORD_AXE|false",
            "executioners_echo|3|SWORD|false",
            "weapon_hunger|5|SWORD_AXE|true",
            "funeral_bell|1|SWORD_AXE|false",
            "patient_edge|3|SWORD_AXE|false",
            "crow_dance|3|SWORD|false",
            "sentence|3|SWORD_AXE|false",
            "latent_ember|3|SWORD_AXE|false",
            "grave_frost|3|SWORD_AXE|false",
            "crypt_venom|3|SWORD_AXE|false",
            "crimson_bleed|4|SWORD_AXE|false",
            "titan_hunter|5|SWORD_AXE|false",
            "lone_executioner|3|SWORD_AXE|false",
            "horde_reaper|3|SWORD_AXE|false",
            "penitent_light|3|SWORD_AXE|false",
            "shadow_threshold|3|SWORD_AXE|false",
            "oblivion_backstab|3|SWORD|false",
            "giant_weight|3|AXE|true",
            "crystal_edge|3|SWORD|true",
            "vital_offering|3|SWORD_AXE|true",
            "soul_harvest|3|SWORD_AXE|false",
            "warrior_breath|3|SWORD_AXE|false",
            "counteredge|3|SWORD_AXE|false",
            "duelist_step|3|SWORD_AXE|false",
            "hunter_mark|2|SWORD_AXE|false",
            "armor_breaker|4|AXE|false",
            "seismic_wave|3|SWORD_AXE|false",
            "last_oath|1|SWORD_AXE|true",
            "ash_skin|4|ARMOR|false",
            "iron_will|3|CHEST|false",
            "last_breath|1|CHEST|false",
            "bonfire_heart|3|CHEST|false",
            "wanderer_mantle|3|CHEST|false",
            "blood_thorns|3|CHEST|true",
            "knight_lung|4|ARMOR|false",
            "second_wind|3|ARMOR|false",
            "bulwark|3|CHEST|false",
            "phantom_step|3|BOOTS|false",
            "pilgrim|3|BOOTS|false",
            "steadfast_roots|2|BOOTS|false",
            "spell_seal|4|CHEST|false",
            "cold_blood|3|LEGS|false",
            "living_antidote|3|LEGS|false",
            "cauterized_flesh|3|CHEST|false",
            "calm_mind|3|HELMET|false",
            "threshold_guardian|3|CHEST|false",
            "hollow_multitude|3|CHEST|false",
            "contained_rage|3|CHEST|false",
            "penance_aura|3|CHEST|false",
            "soul_shield|3|CHEST|false",
            "unbreakable_knee|3|LEGS|false",
            "watchful_eye|1|HELMET|false",
            "crypt_vision|1|HELMET|false",
            "stalker_boots|3|BOOTS|false",
            "meteor_fall|3|BOOTS|false",
            "overflowing_chalice|3|CHEST|false",
            "martyr_burden|3|CHEST|true",
            "hungry_armor|3|ARMOR|true",
            "colossus_cuirass|4|CHEST|false",
            "augur_helm|2|HELMET|false",
            "perfect_guard|3|SHIELD|false",
            "anchor_greaves|3|LEGS|false",
            "watchman_shot|5|BOW|false",
            "held_breath|3|BOW|false",
            "anchor_arrow|3|BOW|false",
            "rain_of_judgment|3|BOW|false",
            "hawkeye|2|BOW|false",
            "light_string|3|BOW|false",
            "wing_hunter|4|BOW|false",
            "knockdown|3|BOW|false",
            "blood_arrow|3|BOW|false",
            "ember_tip|3|BOW|false",
            "winter_tip|3|BOW|false",
            "rotten_tip|3|BOW|false",
            "dawn_arrow|3|BOW|false",
            "twin_shadow|2|BOW|false",
            "archer_streak|5|BOW|false",
            "headshot|3|BOW|false",
            "retreat|3|BOW|false",
            "thunderstring|3|BOW|false",
            "ricochet_arrow|3|BOW|false",
            "vine_snare|2|BOW|false",
            "breath_thief|3|BOW|false",
            "leech|3|BOW|false",
            "decoy|2|BOW|false",
            "lantern|1|BOW|false",
            "loyal_quiver|3|BOW|false",
            "distant_stagger|3|BOW|false",
            "deadly_patience|3|BOW|false",
            "heavy_arrow|3|BOW|true",
            "lifeblood_arrow|3|BOW|true",
            "cursed_eye|3|BOW|true",
            "armor_piercing_bolt|4|CROSSBOW|false",
            "explosive_bolt|3|CROSSBOW|false",
            "chain_harpoon|3|CROSSBOW|false",
            "climber_hook|2|CROSSBOW|false",
            "stake_nail|2|CROSSBOW|false",
            "shrapnel|3|CROSSBOW|false",
            "triple_burst|3|CROSSBOW|false",
            "tactical_reload|3|CROSSBOW|false",
            "executioner_reload|3|CROSSBOW|false",
            "first_bolt|3|CROSSBOW|false",
            "final_bolt|3|CROSSBOW|false",
            "boss_hunter|4|CROSSBOW|false",
            "fire_mouth|3|CROSSBOW|false",
            "galvanic_charge|3|CROSSBOW|false",
            "runic_bolt|3|CROSSBOW|false",
            "silence|2|CROSSBOW|false",
            "shackle|3|CROSSBOW|false",
            "corrosion|3|CROSSBOW|false",
            "soporific|2|CROSSBOW|false",
            "banner|2|CROSSBOW|false",
            "stock_strike|3|CROSSBOW|false",
            "parapet|3|CROSSBOW|false",
            "siege_scope|3|CROSSBOW|false",
            "brutal_recoil|3|CROSSBOW|true",
            "overload|3|CROSSBOW|true",
            "blood_bolt|3|CROSSBOW|true",
            "condemned_roulette|1|CROSSBOW|true",
            "impact_echo|3|CROSSBOW|false",
            "armorer_saver|3|CROSSBOW|false",
            "vertical_judgment|3|CROSSBOW|false",
            "black_tide|3|TRIDENT|false",
            "abyssal_whirlpool|3|TRIDENT|false",
            "drowned_spear|3|TRIDENT|false",
            "briny_chain|3|TRIDENT|false",
            "geyser|3|TRIDENT|false",
            "return_pearl|2|TRIDENT|false",
            "cutting_return|3|TRIDENT|false",
            "captains_anchor|3|TRIDENT|false",
            "leviathan_rush|3|TRIDENT|false",
            "dancing_spear|3|TRIDENT|false",
            "war_gills|3|TRIDENT|false",
            "shipwreck_blessing|3|TRIDENT|false",
            "storm_eye|3|TRIDENT|false",
            "lightning_rod|2|TRIDENT|false",
            "harbor_fog|2|TRIDENT|false",
            "coral_edge|3|TRIDENT|false",
            "medusa_sting|3|TRIDENT|false",
            "pit_frost|3|TRIDENT|false",
            "deep_pressure|4|TRIDENT|false",
            "sea_monster_hunter|5|TRIDENT|false",
            "harpooner|3|TRIDENT|false",
            "water_wall|2|TRIDENT|false",
            "charged_throw|3|TRIDENT|false",
            "dolphin_leap|2|TRIDENT|false",
            "phalanx|3|TRIDENT|false",
            "tide_sweep|3|TRIDENT|false",
            "drowned_vow|3|TRIDENT|true",
            "salty_thirst|3|TRIDENT|true",
            "siren_song|2|TRIDENT|true",
            "abyss_heir|1|TRIDENT|true",
            "raven_wings|3|ELYTRA|false",
            "updraft|3|ELYTRA|false",
            "ash_boost|3|ELYTRA|false",
            "aerial_dodge|3|ELYTRA|false",
            "hawk_dive|4|ELYTRA|false",
            "falling_impact|3|ELYTRA|false",
            "lead_feathers|3|ELYTRA|false",
            "soft_landing|3|ELYTRA|false",
            "silent_flight|2|ELYTRA|false",
            "folded_mantle|3|ELYTRA|false",
            "wind_shield|3|ELYTRA|false",
            "burning_trail|3|ELYTRA|false",
            "frozen_trail|3|ELYTRA|false",
            "toxic_trail|3|ELYTRA|false",
            "storm_tail|3|ELYTRA|false",
            "night_child|3|ELYTRA|false",
            "dawn_angel|3|ELYTRA|false",
            "endless_glide|3|ELYTRA|false",
            "tight_turn|3|ELYTRA|false",
            "eagle_eye|2|ELYTRA|false",
            "vulture_claw|2|ELYTRA|false",
            "sky_archer|3|ELYTRA|false",
            "second_jump|1|ELYTRA|false",
            "feather_shelter|1|ELYTRA|false",
            "dying_escape|3|ELYTRA|false",
            "war_wings|3|ELYTRA|false",
            "icarus|3|ELYTRA|true",
            "bone_wings|3|ELYTRA|true",
            "gargoyle_pact|2|ELYTRA|true",
            "blood_flight|3|ELYTRA|true",
            "miners_vein|3|PICKAXE|false",
            "crypt_digger|3|PICKAXE_SHOVEL|false",
            "inner_forge|1|PICKAXE|false",
            "stone_hearing|3|PICKAXE|false",
            "abyssal_breaker|3|PICKAXE|false",
            "mine_pulse|3|PICKAXE|false",
            "abyss_warning|2|PICKAXE|false",
            "ancient_felling|3|AXE|false",
            "living_sap|3|AXE|false",
            "faithful_sapling|1|AXE|false",
            "war_woodcutter|3|AXE|false",
            "wandering_carpenter|3|AXE|false",
            "gravedigger|3|SHOVEL|false",
            "pilgrim_path|2|SHOVEL|false",
            "ash_sieve|3|SHOVEL|false",
            "no_collapse|1|SHOVEL|false",
            "field_reaper|3|HOE|false",
            "eternal_planting|1|HOE|false",
            "blessed_soil|3|HOE|false",
            "harvest_tithe|3|HOE|false",
            "void_fisher|3|FISHING_ROD|false",
            "hunter_hook|2|FISHING_ROD|false",
            "drowned_patience|3|FISHING_ROD|false",
            "generous_shearing|3|SHEARS|false",
            "herbalist_hand|3|SHEARS|false",
            "grateful_steel|3|TOOLS|false",
            "bonfire_temper|3|TOOLS|false",
            "soul_pocket|2|TOOLS|false",
            "cursed_greed|3|TOOLS|true",
            "condemned_pickaxe|3|PICKAXE|true",
            "crimson_oath|3|CHEST|true",
            "oath_weight|3|ARMOR|true",
            "sentinel_yoke|2|HELMET|true",
            "pilgrim_shackles|3|BOOTS|true",
            "debtor_edge|3|SWORD_AXE|true",
            "butcher_oath|3|SWORD_AXE|true",
            "brittle_steel|3|SWORD_AXE|true",
            "archer_offering|3|BOW|true",
            "thorn_string|3|BOW|true",
            "brimstone_chamber|3|CROSSBOW|true",
            "abyssal_debt|3|TRIDENT|true",
            "pit_salt|3|TRIDENT|true",
            "ash_wings|3|ELYTRA|true",
            "devouring_pick|3|PICKAXE|true",
            "ravenous_axe|3|AXE|true",
            "void_echo|1|SWORD_AXE|false",
            "executioners_mark|1|SWORD_AXE|false",
            "convergence_crimson_harvester|1|SWORD_AXE|false",
            "convergence_resonant_break|1|SWORD|false",
            "convergence_colossus_hunter|1|SWORD_AXE|false",
            "convergence_living_bastion|1|CHEST|false",
            "convergence_phantom_counter|1|CHEST|false",
            "convergence_execution_point|1|BOW|false",
            "convergence_thorn_prison|1|BOW|false",
            "convergence_titan_destroyer|1|CROSSBOW|false",
            "convergence_abyssal_vortex|1|TRIDENT|false",
            "convergence_current_mastery|1|ELYTRA|false",
            "convergence_igneous_prospector|1|PICKAXE|false",
            "convergence_forest_keeper|1|AXE|false",
    };

    public static final RegistryObject<Enchantment> VOID_ECHO;
    public static final RegistryObject<Enchantment> EXECUTIONERS_MARK;

    static {
        for (String definition : CATALOG) {
            String[] fields = definition.split("\\|");
            if (fields.length != 4) {
                throw new IllegalStateException("Invalid Imperio enchantment definition: " + definition);
            }
            String id = fields[0];
            int maximumLevel = Integer.parseInt(fields[1]);
            Profile profile = Profile.valueOf(fields[2]);
            boolean curse = Boolean.parseBoolean(fields[3]);
            registerEnchantment(id, maximumLevel, profile, curse);
        }
        VOID_ECHO = ALL.get("void_echo");
        EXECUTIONERS_MARK = ALL.get("executioners_mark");
    }

    private ModEnchantments() {
    }

    private static RegistryObject<Enchantment> registerEnchantment(
            String id, int maximumLevel, Profile profile, boolean curse
    ) {
        RegistryObject<Enchantment> registered = REGISTRY.register(
                id,
                () -> new ImperioCatalogEnchantment(id, maximumLevel, profile, curse)
        );
        ALL.put(id, registered);
        return registered;
    }

    public static Enchantment get(String id) {
        RegistryObject<Enchantment> registered = ALL.get(id);
        return registered == null ? null : registered.get();
    }

    public static void register(IEventBus modEventBus) {
        REGISTRY.register(modEventBus);
    }

    private enum Profile {
        SWORD_AXE,
        SWORD,
        AXE,
        ARMOR,
        HELMET,
        CHEST,
        LEGS,
        BOOTS,
        SHIELD,
        BOW,
        CROSSBOW,
        TRIDENT,
        ELYTRA,
        PICKAXE,
        SHOVEL,
        PICKAXE_SHOVEL,
        HOE,
        FISHING_ROD,
        SHEARS,
        TOOLS
    }


    private static final Map<String, java.util.Set<String>> EXCLUSIVE_PARTNERS = Map.ofEntries(
            Map.entry("lone_executioner", java.util.Set.of("horde_reaper")),
            Map.entry("horde_reaper", java.util.Set.of("lone_executioner")),
            Map.entry("latent_ember", java.util.Set.of("grave_frost", "crypt_venom")),
            Map.entry("grave_frost", java.util.Set.of("latent_ember", "crypt_venom")),
            Map.entry("crypt_venom", java.util.Set.of("latent_ember", "grave_frost")),
            Map.entry("patient_edge", java.util.Set.of("crow_dance")),
            Map.entry("crow_dance", java.util.Set.of("patient_edge")),
            Map.entry("colossus_cuirass", java.util.Set.of("phantom_step")),
            Map.entry("phantom_step", java.util.Set.of("colossus_cuirass")),
            Map.entry("deadly_patience", java.util.Set.of("light_string")),
            Map.entry("light_string", java.util.Set.of("deadly_patience")),
            Map.entry("overload", java.util.Set.of("tactical_reload")),
            Map.entry("tactical_reload", java.util.Set.of("overload")),
            Map.entry("burning_trail", java.util.Set.of("frozen_trail", "toxic_trail")),
            Map.entry("frozen_trail", java.util.Set.of("burning_trail", "toxic_trail")),
            Map.entry("toxic_trail", java.util.Set.of("burning_trail", "frozen_trail")),
            Map.entry("aerial_dodge", java.util.Set.of("gargoyle_pact")),
            Map.entry("gargoyle_pact", java.util.Set.of("aerial_dodge")),
            Map.entry("pilgrim", java.util.Set.of("oath_weight")),
            Map.entry("oath_weight", java.util.Set.of("pilgrim"))
    );

    /*
     * Fallback compatibility pairs documented by the supported mod versions.
     * Native compatibility is still queried below; these pairs protect the
     * progression/apply path when a mod exposes its conflict list through data
     * or a hook that is not represented by Enchantment#isCompatibleWith.
     */
    private static final java.util.Set<String> DOCUMENTED_EXTERNAL_CONFLICTS = java.util.Set.of(
            pair("mo_enchants:bloodthirst", "mo_enchants:revenant"),
            pair("mo_enchants:conduction", "mo_enchants:frost"),
            pair("mo_enchants:conduction", "mo_enchants:levitating"),
            pair("mo_enchants:conduction", "mo_enchants:detonation"),
            pair("mo_enchants:conduction", "minecraft:flame"),
            pair("mo_enchants:ice_aspect", "mo_enchants:venomfang"),
            pair("mo_enchants:ice_aspect", "mo_enchants:lifesteal"),
            pair("mo_enchants:ice_aspect", "minecraft:fire_aspect"),
            pair("mo_enchants:lifesteal", "mo_enchants:ultimate_finish"),
            pair("mo_enchants:lifesteal", "mo_enchants:venomfang"),
            pair("mo_enchants:lifesteal", "minecraft:fire_aspect"),
            pair("mo_enchants:venomfang", "minecraft:fire_aspect"),
            pair("mo_enchants:panic", "mo_enchants:swiftness"),
            pair("mo_enchants:panic", "minecraft:soul_speed"),
            pair("mo_enchants:reach", "mo_enchants:smelting_touch"),
            pair("mo_enchants:reach", "minecraft:fortune"),
            pair("mo_enchants:reach", "minecraft:silk_touch"),
            pair("mo_enchants:smelting_touch", "minecraft:silk_touch"),
            pair("mo_enchants:magma_walker", "minecraft:frost_walker"),
            pair("mo_enchants:weightless", "mo_enchants:density_curse"),
            pair("mo_enchants:weightless", "minecraft:thorns"),
            pair("mo_enchants:rock_mending", "minecraft:mending"),
            pair("extra_enchantments:zeus_curse", "extra_enchantments:electrified")
    );

    private static String pair(String first, String second) {
        return first.compareTo(second) <= 0 ? first + "|" + second : second + "|" + first;
    }

    /**
     * Applies Imperio's mutually exclusive specialization rules in addition
     * to Minecraft's native enchantment compatibility checks.
     */
    public static boolean areCompatible(Enchantment left, Enchantment right) {
        if (left == null || right == null) return false;
        if (left == right) return true;
        net.minecraft.resources.ResourceLocation leftId = ForgeRegistries.ENCHANTMENTS.getKey(left);
        net.minecraft.resources.ResourceLocation rightId = ForgeRegistries.ENCHANTMENTS.getKey(right);
        if (leftId != null && rightId != null) {
            if (ImperioEnchantmentMastery.MOD_ID.equals(leftId.getNamespace())
                    && EXCLUSIVE_PARTNERS.getOrDefault(leftId.getPath(), java.util.Set.of())
                            .contains(rightId.getPath())) {
                return false;
            }
            if (DOCUMENTED_EXTERNAL_CONFLICTS.contains(pair(leftId.toString(), rightId.toString()))) {
                return false;
            }
        }
        // The bilateral check lets either participating mod declare the conflict.
        return left.isCompatibleWith(right) && right.isCompatibleWith(left);
    }

    private static final class ImperioCatalogEnchantment extends Enchantment {
        private final String id;
        private final int maximumLevel;
        private final Profile profile;
        private final boolean curse;

        private ImperioCatalogEnchantment(String id, int maximumLevel, Profile profile, boolean curse) {
            super(Rarity.VERY_RARE, EnchantmentCategory.BREAKABLE, equipmentSlots(profile));
            this.id = id;
            this.maximumLevel = Math.max(1, maximumLevel);
            this.profile = profile;
            this.curse = curse;
        }

        @Override
        public int getMaxLevel() {
            return maximumLevel;
        }

        @Override
        public boolean canEnchant(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            return switch (profile) {
                case SWORD_AXE -> EquipmentTags.isSword(stack) || EquipmentTags.isAxe(stack)
                        || matchesProfileTree(stack, "sword") || matchesProfileTree(stack, "axe");
                case SWORD -> EquipmentTags.isSword(stack) || matchesProfileTree(stack, "sword");
                case AXE -> EquipmentTags.isAxe(stack) || matchesProfileTree(stack, "axe");
                case ARMOR -> isArmor(stack) || matchesProfileTree(stack, "armor");
                case HELMET -> stack.is(EquipmentTags.HELMETS)
                        || stack.getItem() instanceof ArmorItem armor
                        && armor.getEquipmentSlot() == EquipmentSlot.HEAD;
                case CHEST -> stack.is(EquipmentTags.CHESTPLATES)
                        || stack.getItem() instanceof ArmorItem armor
                        && armor.getEquipmentSlot() == EquipmentSlot.CHEST;
                case LEGS -> stack.is(EquipmentTags.LEGGINGS)
                        || stack.getItem() instanceof ArmorItem armor
                        && armor.getEquipmentSlot() == EquipmentSlot.LEGS;
                case BOOTS -> stack.is(EquipmentTags.BOOTS)
                        || stack.getItem() instanceof ArmorItem armor
                        && armor.getEquipmentSlot() == EquipmentSlot.FEET;
                case SHIELD -> stack.is(EquipmentTags.SHIELDS) || stack.getItem() instanceof ShieldItem;
                case BOW -> stack.is(EquipmentTags.BOWS) || stack.getItem() instanceof BowItem
                        || matchesProfileTree(stack, "bow");
                case CROSSBOW -> stack.is(EquipmentTags.CROSSBOWS) || stack.getItem() instanceof CrossbowItem
                        || matchesProfileTree(stack, "crossbow");
                case TRIDENT -> stack.is(EquipmentTags.TRIDENTS) || stack.getItem() instanceof TridentItem
                        || matchesProfileTree(stack, "trident");
                case ELYTRA -> stack.is(EquipmentTags.ELYTRA) || stack.getItem() instanceof ElytraItem
                        || matchesProfileTree(stack, "elytra");
                case PICKAXE -> EquipmentTags.isPickaxe(stack) || matchesProfileTree(stack, "pickaxe");
                case SHOVEL -> EquipmentTags.isShovel(stack) || matchesProfileTree(stack, "shovel");
                case PICKAXE_SHOVEL -> EquipmentTags.isPickaxe(stack) || EquipmentTags.isShovel(stack)
                        || matchesProfileTree(stack, "pickaxe") || matchesProfileTree(stack, "shovel");
                case HOE -> EquipmentTags.isHoe(stack) || matchesProfileTree(stack, "hoe");
                case FISHING_ROD -> stack.is(EquipmentTags.FISHING_RODS) || stack.getItem() instanceof FishingRodItem
                        || matchesProfileTree(stack, "fishing_rod");
                case SHEARS -> EquipmentTags.isShears(stack) || matchesProfileTree(stack, "shears");
                case TOOLS -> EquipmentTags.isTool(stack) || matchesProfileTree(stack, "tool");
            };
        }

        private static boolean matchesProfileTree(ItemStack stack, String treePath) {
            ResourceLocation tree = SkillTreeReloadListener.ItemProfiles.getTreeId(stack);
            return tree != null && treePath.equals(tree.getPath());
        }

        @Override
        public boolean isTreasureOnly() {
            return true;
        }

        @Override
        public boolean isDiscoverable() {
            return false;
        }

        @Override
        public boolean isTradeable() {
            return false;
        }

        @Override
        public boolean isCurse() {
            return curse;
        }

        private static boolean isArmor(ItemStack stack) {
            return stack.getItem() instanceof ArmorItem || stack.getItem() instanceof ShieldItem
                    || stack.is(EquipmentTags.HELMETS) || stack.is(EquipmentTags.CHESTPLATES)
                    || stack.is(EquipmentTags.LEGGINGS) || stack.is(EquipmentTags.BOOTS)
                    || stack.is(EquipmentTags.SHIELDS);
        }

        private static EquipmentSlot[] equipmentSlots(Profile profile) {
            return switch (profile) {
                case HELMET -> new EquipmentSlot[]{EquipmentSlot.HEAD};
                case CHEST, ELYTRA -> new EquipmentSlot[]{EquipmentSlot.CHEST};
                case LEGS -> new EquipmentSlot[]{EquipmentSlot.LEGS};
                case BOOTS -> new EquipmentSlot[]{EquipmentSlot.FEET};
                case ARMOR -> new EquipmentSlot[]{
                        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                };
                case SHIELD -> new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
                default -> new EquipmentSlot[]{EquipmentSlot.MAINHAND};
            };
        }
    }
}
