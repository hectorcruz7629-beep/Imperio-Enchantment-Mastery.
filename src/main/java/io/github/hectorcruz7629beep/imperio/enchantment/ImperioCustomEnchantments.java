package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Registry and stable metadata for Imperio's first custom enchantment catalogue.
 * The names and max levels come from the design catalogue; effect execution is
 * implemented incrementally by CustomEnchantmentEffects.
 */
public final class ImperioCustomEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ImperioEnchantmentMastery.MOD_ID);

    private static final EnchantmentCategory MELEE = EnchantmentCategory.create(
            "imperio_melee", item -> EquipmentTags.isMeleeWeapon(new ItemStack(item)));
    private static final EnchantmentCategory ARMOR = EnchantmentCategory.create(
            "imperio_armor", item -> EquipmentTags.isArmor(new ItemStack(item))
                    && !new ItemStack(item).is(EquipmentTags.ELYTRA));
    private static final EnchantmentCategory BOW = EnchantmentCategory.create(
            "imperio_bow", item -> new ItemStack(item).is(EquipmentTags.BOWS));
    private static final EnchantmentCategory CROSSBOW = EnchantmentCategory.create(
            "imperio_crossbow", item -> new ItemStack(item).is(EquipmentTags.CROSSBOWS));
    private static final EnchantmentCategory TRIDENT = EnchantmentCategory.create(
            "imperio_trident", item -> new ItemStack(item).is(EquipmentTags.TRIDENTS));
    private static final EnchantmentCategory ELYTRA = EnchantmentCategory.create(
            "imperio_elytra", item -> new ItemStack(item).is(EquipmentTags.ELYTRA));
    private static final EnchantmentCategory TOOL = EnchantmentCategory.create(
            "imperio_tool", item -> EquipmentTags.isTool(new ItemStack(item)));

    private static final List<Registered> REGISTERED = new ArrayList<>();
    private static final List<Definition> DEFINITIONS = createDefinitions();

    static {
        for (Definition definition : DEFINITIONS) {
            RegistryObject<Enchantment> enchantment = ENCHANTMENTS.register(
                    definition.id(),
                    () -> new ImperioCustomEnchantment(
                            definition,
                            categoryFor(definition.group()),
                            slotsFor(definition.group())
                    )
            );
            REGISTERED.add(new Registered(definition, enchantment));
        }
    }

    private ImperioCustomEnchantments() {
    }

    public static void register(IEventBus modEventBus) {
        ENCHANTMENTS.register(modEventBus);
    }

    public static List<Definition> definitions() {
        return DEFINITIONS;
    }

    public static List<Registered> registered() {
        return List.copyOf(REGISTERED);
    }

    public static Optional<Registered> find(String id) {
        return REGISTERED.stream().filter(entry -> entry.definition().id().equals(id)).findFirst();
    }

    public static int getLevel(ItemStack stack, String id) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return find(id).filter(entry -> entry.enchantment().isPresent())
                .map(entry -> net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getItemEnchantmentLevel(entry.enchantment().get(), stack))
                .orElse(0);
    }

    public static int count(Group group) {
        return (int) DEFINITIONS.stream().filter(definition -> definition.group() == group).count();
    }

    private static EnchantmentCategory categoryFor(Group group) {
        return switch (group) {
            case MELEE -> MELEE;
            case ARMOR -> ARMOR;
            case BOW -> BOW;
            case CROSSBOW -> CROSSBOW;
            case TRIDENT -> TRIDENT;
            case ELYTRA -> ELYTRA;
            case TOOL -> TOOL;
        };
    }

    private static EquipmentSlot[] slotsFor(Group group) {
        return switch (group) {
            case ARMOR -> new EquipmentSlot[]{
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
            };
            case ELYTRA -> new EquipmentSlot[]{EquipmentSlot.CHEST};
            default -> new EquipmentSlot[]{EquipmentSlot.MAINHAND};
        };
    }

    private static void add(
            List<Definition> definitions,
            String id,
            Group group,
            int maxLevel,
            String effect,
            boolean tradeoff
    ) {
        definitions.add(new Definition(id, group, maxLevel, effect, tradeoff));
    }

    private static List<Definition> createDefinitions() {
        List<Definition> definitions = new ArrayList<>();
        add(definitions, "deuda_de_sangre", Group.MELEE, 3, "lifesteal", false);
        add(definitions, "juramento_del_hueco", Group.MELEE, 3, "low_health_damage", false);
        add(definitions, "quiebraposturas", Group.MELEE, 4, "consecutive_stun", false);
        add(definitions, "eco_del_verdugo", Group.MELEE, 3, "third_hit_echo", false);
        add(definitions, "hambre_del_arma", Group.MELEE, 5, "kill_stacks", true);
        add(definitions, "campana_funebre", Group.MELEE, 1, "boss_mark", false);
        add(definitions, "filo_paciente", Group.MELEE, 3, "charged_first_hit", false);
        add(definitions, "danza_de_cuervos", Group.MELEE, 3, "combo_attack_speed", false);
        add(definitions, "sentencia", Group.MELEE, 3, "execute_low_health", false);
        add(definitions, "brasa_latente", Group.MELEE, 3, "fifth_hit_burst", false);
        add(definitions, "escarcha_del_sepulcro", Group.MELEE, 3, "stacking_slow", false);
        add(definitions, "veneno_de_cripta", Group.MELEE, 3, "stacking_poison", false);
        add(definitions, "hemorragia_carmesi", Group.MELEE, 4, "bleed_threshold", false);
        add(definitions, "cazador_de_titanes", Group.MELEE, 5, "high_max_health_bonus", false);
        add(definitions, "verdugo_solitario", Group.MELEE, 3, "isolated_target_bonus", false);
        add(definitions, "segador_de_hordas", Group.MELEE, 3, "surrounded_target_bonus", false);
        add(definitions, "luz_del_penitente", Group.MELEE, 3, "undead_bonus", false);
        add(definitions, "umbral_sombrio", Group.MELEE, 3, "darkness_bonus", false);
        add(definitions, "punalada_del_olvido", Group.MELEE, 3, "backstab", false);
        add(definitions, "peso_del_gigante", Group.MELEE, 3, "heavy_impact", true);
        add(definitions, "filo_de_cristal", Group.MELEE, 3, "glass_edge", true);
        add(definitions, "ofrenda_vital", Group.MELEE, 3, "health_sacrifice_damage", true);
        add(definitions, "cosecha_de_almas", Group.MELEE, 3, "bonus_kill_experience", false);
        add(definitions, "aliento_del_guerrero", Group.MELEE, 3, "stamina_on_kill", false);
        add(definitions, "contrafilo", Group.MELEE, 3, "post_block_damage", false);
        add(definitions, "paso_del_duelista", Group.MELEE, 3, "post_dodge_damage", false);
        add(definitions, "marca_del_cazador", Group.MELEE, 2, "hunter_mark", false);
        add(definitions, "rompecorazas", Group.MELEE, 4, "armor_pierce", false);
        add(definitions, "onda_sismica", Group.MELEE, 3, "falling_aoe", false);
        add(definitions, "ultimo_juramento", Group.MELEE, 1, "last_heart_strike", false);
        add(definitions, "piel_de_ceniza", Group.ARMOR, 4, "recent_hit_resistance", false);
        add(definitions, "voluntad_de_hierro", Group.ARMOR, 3, "attack_knockback_resistance", false);
        add(definitions, "ultimo_aliento", Group.ARMOR, 1, "lethal_hit_save", false);
        add(definitions, "corazon_de_hoguera", Group.ARMOR, 3, "regeneration_near_fire", false);
        add(definitions, "manto_del_errante", Group.ARMOR, 3, "stealth_detection", false);
        add(definitions, "espinas_de_sangre", Group.ARMOR, 3, "bleeding_thorns", true);
        add(definitions, "pulmon_del_caballero", Group.ARMOR, 4, "stamina_max", false);
        add(definitions, "segundo_viento", Group.ARMOR, 3, "stamina_regeneration", false);
        add(definitions, "baluarte", Group.ARMOR, 3, "stationary_defense", false);
        add(definitions, "paso_fantasma", Group.ARMOR, 3, "dodge_distance", false);
        add(definitions, "peregrino", Group.ARMOR, 3, "out_of_combat_speed", false);
        add(definitions, "raices_firmes", Group.ARMOR, 2, "knockback_resistance", false);
        add(definitions, "sello_contra_hechizos", Group.ARMOR, 4, "magic_resistance", false);
        add(definitions, "sangre_fria", Group.ARMOR, 3, "freeze_resistance", false);
        add(definitions, "antidoto_vivo", Group.ARMOR, 3, "poison_resistance", false);
        add(definitions, "carne_cauterizada", Group.ARMOR, 3, "bleed_fire_resistance", false);
        add(definitions, "mente_serena", Group.ARMOR, 3, "negative_effect_resistance", false);
        add(definitions, "guardian_del_umbral", Group.ARMOR, 3, "boss_damage_reduction", false);
        add(definitions, "multitud_vana", Group.ARMOR, 3, "surrounded_defense", false);
        add(definitions, "ira_contenida", Group.ARMOR, 3, "damage_charge_attack", false);
        add(definitions, "aura_de_penitencia", Group.ARMOR, 3, "undead_aura", false);
        add(definitions, "escudo_de_almas", Group.ARMOR, 3, "soul_absorption", false);
        add(definitions, "rodilla_inquebrantable", Group.ARMOR, 3, "stun_resistance", false);
        add(definitions, "ojo_del_vigia", Group.ARMOR, 1, "attacker_highlight", false);
        add(definitions, "vision_de_cripta", Group.ARMOR, 1, "low_health_night_vision", false);
        add(definitions, "botas_del_acechador", Group.ARMOR, 3, "sneak_speed_silence", false);
        add(definitions, "caida_del_meteoro", Group.ARMOR, 3, "falling_aoe", false);
        add(definitions, "caliz_rebosante", Group.ARMOR, 3, "healing_received_bonus", false);
        add(definitions, "carga_del_martir", Group.ARMOR, 3, "ally_damage_redirect", true);
        add(definitions, "armadura_hambrienta", Group.ARMOR, 3, "hunger_defense_tradeoff", true);
        add(definitions, "tiro_del_vigia", Group.BOW, 5, "range_damage", false);
        add(definitions, "aliento_contenido", Group.BOW, 3, "crouch_projectile_stability", false);
        add(definitions, "flecha_ancla", Group.BOW, 3, "projectile_slow", false);
        add(definitions, "lluvia_de_juicio", Group.BOW, 3, "charged_arrow_barrage", false);
        add(definitions, "ojo_de_halcon", Group.BOW, 2, "hunter_mark", false);
        add(definitions, "cuerda_ligera", Group.BOW, 3, "bow_draw_speed", false);
        add(definitions, "cazador_de_alas", Group.BOW, 4, "flying_target_bonus", false);
        add(definitions, "derribo", Group.BOW, 3, "airborne_knockdown", false);
        add(definitions, "flecha_sangrienta", Group.BOW, 3, "bleeding_projectile", false);
        add(definitions, "punta_de_ascua", Group.BOW, 3, "fire_projectile", false);
        add(definitions, "punta_invernal", Group.BOW, 3, "frost_projectile", false);
        add(definitions, "punta_putrida", Group.BOW, 3, "poison_cloud_projectile", false);
        add(definitions, "flecha_del_alba", Group.BOW, 3, "undead_projectile_bonus", false);
        add(definitions, "sombra_gemela", Group.BOW, 2, "spectral_repeat_shot", false);
        add(definitions, "racha_del_arquero", Group.BOW, 5, "consecutive_ranged_hits", false);
        add(definitions, "disparo_a_la_cabeza", Group.BOW, 3, "headshot_bonus", false);
        add(definitions, "retirada", Group.BOW, 3, "close_range_recoil", false);
        add(definitions, "cuerda_del_trueno", Group.BOW, 3, "lightning_projectile", false);
        add(definitions, "flecha_rebote", Group.BOW, 3, "chain_projectile", false);
        add(definitions, "enredadera", Group.BOW, 2, "root_projectile", false);
        add(definitions, "ladron_de_aliento", Group.BOW, 3, "stamina_on_ranged_hit", false);
        add(definitions, "sanguijuela", Group.BOW, 3, "ranged_lifesteal", false);
        add(definitions, "senuelo", Group.BOW, 2, "projectile_taunt", false);
        add(definitions, "farol", Group.BOW, 1, "impact_light", false);
        add(definitions, "carcaj_fiel", Group.BOW, 3, "arrow_recovery", false);
        add(definitions, "romposturas_lejano", Group.BOW, 3, "ranged_stun", false);
        add(definitions, "paciencia_mortal", Group.BOW, 3, "draw_charge_damage", false);
        add(definitions, "flecha_pesada", Group.BOW, 3, "heavy_projectile", true);
        add(definitions, "flecha_de_vida", Group.BOW, 3, "health_sacrifice_projectile", true);
        add(definitions, "ojo_maldito", Group.BOW, 3, "range_only_damage", true);
        add(definitions, "virote_perforacorazas", Group.CROSSBOW, 4, "armor_pierce_projectile", false);
        add(definitions, "virote_explosivo", Group.CROSSBOW, 3, "explosive_projectile", false);
        add(definitions, "arpon_de_cadena", Group.CROSSBOW, 3, "pull_target", false);
        add(definitions, "gancho_del_escalador", Group.CROSSBOW, 2, "pull_shooter_to_wall", false);
        add(definitions, "clavo_de_estaca", Group.CROSSBOW, 2, "pin_target", false);
        add(definitions, "metralla", Group.CROSSBOW, 3, "close_range_shrapnel", false);
        add(definitions, "rafaga_de_tres", Group.CROSSBOW, 3, "triple_bolt", false);
        add(definitions, "recarga_tactica", Group.CROSSBOW, 3, "dodge_reload", false);
        add(definitions, "recarga_del_verdugo", Group.CROSSBOW, 3, "kill_reload", false);
        add(definitions, "primer_virote", Group.CROSSBOW, 3, "full_health_bonus", false);
        add(definitions, "virote_final", Group.CROSSBOW, 3, "wounded_target_bonus", false);
        add(definitions, "cazajefes", Group.CROSSBOW, 4, "boss_consecutive_hits", false);
        add(definitions, "boca_de_fuego", Group.CROSSBOW, 3, "fire_cone", false);
        add(definitions, "carga_galvanica", Group.CROSSBOW, 3, "chain_lightning", false);
        add(definitions, "virote_runico", Group.CROSSBOW, 3, "delayed_explosion", false);
        add(definitions, "silencio", Group.CROSSBOW, 2, "teleport_suppression", false);
        add(definitions, "grillete", Group.CROSSBOW, 3, "jump_suppression", false);
        add(definitions, "corrosion", Group.CROSSBOW, 3, "armor_shred", false);
        add(definitions, "somnifero", Group.CROSSBOW, 2, "attack_weakness", false);
        add(definitions, "estandarte", Group.CROSSBOW, 2, "ally_mark_bonus", false);
        add(definitions, "culatazo", Group.CROSSBOW, 3, "crossbow_bash_stun", false);
        add(definitions, "parapeto", Group.CROSSBOW, 3, "charged_front_defense", false);
        add(definitions, "mira_del_asedio", Group.CROSSBOW, 3, "crouch_ranged_accuracy", false);
        add(definitions, "retroceso_brutal", Group.CROSSBOW, 3, "recoil_damage", true);
        add(definitions, "sobrecarga", Group.CROSSBOW, 3, "slow_reload_big_shot", true);
        add(definitions, "virote_de_sangre", Group.CROSSBOW, 3, "health_cost_reload", true);
        add(definitions, "ruleta_del_condenado", Group.CROSSBOW, 1, "double_or_nothing", true);
        add(definitions, "eco_de_impacto", Group.CROSSBOW, 3, "delayed_damage_echo", false);
        add(definitions, "ahorro_del_armero", Group.CROSSBOW, 3, "bolt_conservation", false);
        add(definitions, "juicio_vertical", Group.CROSSBOW, 3, "height_damage_bonus", false);
        add(definitions, "marea_negra", Group.TRIDENT, 3, "slow_pool", false);
        add(definitions, "remolino_abisal", Group.TRIDENT, 3, "group_pull", false);
        add(definitions, "lanza_del_ahogado", Group.TRIDENT, 3, "wet_target_bonus", false);
        add(definitions, "cadena_salina", Group.TRIDENT, 3, "shared_damage", false);
        add(definitions, "geiser", Group.TRIDENT, 3, "launch_target", false);
        add(definitions, "perla_de_regreso", Group.TRIDENT, 2, "teleport_to_trident", false);
        add(definitions, "retorno_cortante", Group.TRIDENT, 3, "returning_projectile_damage", false);
        add(definitions, "ancla_del_capitan", Group.TRIDENT, 3, "holding_knockback_resistance", false);
        add(definitions, "embestida_del_leviatan", Group.TRIDENT, 3, "water_dash", false);
        add(definitions, "lanza_danzante", Group.TRIDENT, 3, "water_attack_speed", false);
        add(definitions, "branquias_de_guerra", Group.TRIDENT, 3, "water_air_on_hit", false);
        add(definitions, "bendicion_del_naufragio", Group.TRIDENT, 3, "water_kill_heal", false);
        add(definitions, "ojo_de_la_tormenta", Group.TRIDENT, 3, "storm_damage", false);
        add(definitions, "pararrayos", Group.TRIDENT, 2, "attract_lightning", false);
        add(definitions, "niebla_del_puerto", Group.TRIDENT, 2, "confusion_mist", false);
        add(definitions, "coral_cortante", Group.TRIDENT, 3, "bleeding_projectile", false);
        add(definitions, "aguijon_de_medusa", Group.TRIDENT, 3, "poison_paralysis", false);
        add(definitions, "frio_de_la_fosa", Group.TRIDENT, 3, "wet_freeze", false);
        add(definitions, "presion_profunda", Group.TRIDENT, 4, "depth_damage", false);
        add(definitions, "cazador_de_monstruos_marinos", Group.TRIDENT, 5, "aquatic_boss_bonus", false);
        add(definitions, "arponero", Group.TRIDENT, 3, "pull_small_target", false);
        add(definitions, "muro_de_agua", Group.TRIDENT, 2, "water_block_repel", false);
        add(definitions, "lanzamiento_cargado", Group.TRIDENT, 3, "charged_throw_damage", false);
        add(definitions, "salto_del_delfin", Group.TRIDENT, 2, "water_exit_boost", false);
        add(definitions, "falange", Group.TRIDENT, 3, "melee_reach", false);
        add(definitions, "barrido_de_marea", Group.TRIDENT, 3, "wide_sweep", false);
        add(definitions, "voto_del_ahogado", Group.TRIDENT, 3, "water_power_dry_weakness", true);
        add(definitions, "sed_salada", Group.TRIDENT, 3, "hunger_cost_damage", true);
        add(definitions, "canto_de_sirena", Group.TRIDENT, 2, "taunt_defense_shred", false);
        add(definitions, "heredero_del_abismo", Group.TRIDENT, 1, "water_breathing_fire_weakness", true);
        add(definitions, "alas_del_cuervo", Group.ELYTRA, 3, "elytra_durability", false);
        add(definitions, "corriente_ascendente", Group.ELYTRA, 3, "updraft", false);
        add(definitions, "impulso_de_ceniza", Group.ELYTRA, 3, "elytra_dash", false);
        add(definitions, "esquiva_aerea", Group.ELYTRA, 3, "air_dash", false);
        add(definitions, "picada_del_halcon", Group.ELYTRA, 4, "dive_attack_bonus", false);
        add(definitions, "impacto_caido", Group.ELYTRA, 3, "landing_aoe", false);
        add(definitions, "plumas_de_plomo", Group.ELYTRA, 3, "collision_resistance", false);
        add(definitions, "aterrizaje_suave", Group.ELYTRA, 3, "fall_damage_reduction", false);
        add(definitions, "vuelo_silencioso", Group.ELYTRA, 2, "air_stealth", false);
        add(definitions, "manto_plegado", Group.ELYTRA, 3, "folded_wing_defense", false);
        add(definitions, "escudo_de_viento", Group.ELYTRA, 3, "projectile_deflection", false);
        add(definitions, "estela_ardiente", Group.ELYTRA, 3, "fire_trail", false);
        add(definitions, "estela_helada", Group.ELYTRA, 3, "frost_trail", false);
        add(definitions, "estela_toxica", Group.ELYTRA, 3, "poison_trail", false);
        add(definitions, "cola_de_tormenta", Group.ELYTRA, 3, "rain_flight_speed", false);
        add(definitions, "hijo_de_la_noche", Group.ELYTRA, 3, "night_flight_speed", false);
        add(definitions, "angel_del_alba", Group.ELYTRA, 3, "day_flight_regeneration", false);
        add(definitions, "planeo_eterno", Group.ELYTRA, 3, "glide_efficiency", false);
        add(definitions, "giro_cerrado", Group.ELYTRA, 3, "flight_maneuverability", false);
        add(definitions, "ojo_del_aguila", Group.ELYTRA, 2, "air_enemy_highlight", false);
        add(definitions, "garra_del_buitre", Group.ELYTRA, 2, "lift_small_creature", false);
        add(definitions, "arquero_del_cielo", Group.ELYTRA, 3, "air_ranged_bonus", false);
        add(definitions, "segundo_salto", Group.ELYTRA, 1, "double_jump", false);
        add(definitions, "refugio_de_plumas", Group.ELYTRA, 1, "automatic_elytra_deploy", false);
        add(definitions, "huida_del_moribundo", Group.ELYTRA, 3, "low_health_free_dash", false);
        add(definitions, "alas_de_guerra", Group.ELYTRA, 3, "flight_damage_stability", false);
        add(definitions, "icaro", Group.ELYTRA, 3, "high_altitude_speed_burn", true);
        add(definitions, "alas_de_hueso", Group.ELYTRA, 3, "unbreakable_slow_elytra", true);
        add(definitions, "pacto_de_la_gargola", Group.ELYTRA, 2, "ground_defense_heavy_flight", true);
        add(definitions, "vuelo_de_sangre", Group.ELYTRA, 3, "health_cost_dash", true);
        add(definitions, "veta_del_minero", Group.TOOL, 3, "vein_mining", false);
        add(definitions, "excavador_de_criptas", Group.TOOL, 3, "area_mining", false);
        add(definitions, "fragua_interior", Group.TOOL, 1, "auto_smelt", false);
        add(definitions, "oido_de_piedra", Group.TOOL, 3, "ore_detection", false);
        add(definitions, "romperroca_abisal", Group.TOOL, 3, "deepslate_mining_speed", false);
        add(definitions, "pulso_de_la_mina", Group.TOOL, 3, "consecutive_mining_speed", false);
        add(definitions, "aviso_del_abismo", Group.TOOL, 2, "lava_warning", false);
        add(definitions, "tala_ancestral", Group.TOOL, 3, "tree_felling", false);
        add(definitions, "savia_vital", Group.TOOL, 3, "wood_hunger_restore", false);
        add(definitions, "retono_fiel", Group.TOOL, 1, "tree_replant", false);
        add(definitions, "lenador_de_guerra", Group.TOOL, 3, "wood_absorption", false);
        add(definitions, "carpintero_errante", Group.TOOL, 3, "extra_wood", false);
        add(definitions, "sepulturero", Group.TOOL, 3, "buried_relics", false);
        add(definitions, "senda_del_peregrino", Group.TOOL, 2, "wide_path", false);
        add(definitions, "tamiz_de_ceniza", Group.TOOL, 3, "sifting_drops", false);
        add(definitions, "sin_derrumbe", Group.TOOL, 1, "gravity_column_break", false);
        add(definitions, "segador_del_campo", Group.TOOL, 3, "area_harvest", false);
        add(definitions, "siembra_eterna", Group.TOOL, 1, "auto_replant", false);
        add(definitions, "tierra_bendita", Group.TOOL, 3, "crop_growth_aura", false);
        add(definitions, "diezmo_de_la_cosecha", Group.TOOL, 3, "extra_seeds_fruits", false);
        add(definitions, "pescador_del_vacio", Group.TOOL, 3, "rare_fishing_loot", false);
        add(definitions, "anzuelo_cazador", Group.TOOL, 2, "fishing_hook_pull", false);
        add(definitions, "paciencia_del_ahogado", Group.TOOL, 3, "faster_fishing_bite", false);
        add(definitions, "trasquila_generosa", Group.TOOL, 3, "extra_wool", false);
        add(definitions, "mano_del_herbolario", Group.TOOL, 3, "extra_herbs", false);
        add(definitions, "acero_agradecido", Group.TOOL, 3, "xp_durability_repair", false);
        add(definitions, "temple_de_hoguera", Group.TOOL, 3, "fire_durability_preservation", false);
        add(definitions, "bolsillo_del_alma", Group.TOOL, 2, "auto_inventory", false);
        add(definitions, "avaricia_maldita", Group.TOOL, 3, "loot_durability_tradeoff", true);
        add(definitions, "pico_del_condenado", Group.TOOL, 3, "fast_mining_health_cost", true);
        return List.copyOf(definitions);
    }

    public enum Group {
        MELEE, ARMOR, BOW, CROSSBOW, TRIDENT, ELYTRA, TOOL
    }

    public record Definition(String id, Group group, int maxLevel, String effect, boolean tradeoff) {
        public Definition {
            if (id == null || !id.matches("[a-z0-9_]+")) {
                throw new IllegalArgumentException("Invalid Imperio enchantment ID: " + id);
            }
            if (maxLevel < 1 || maxLevel > 10) {
                throw new IllegalArgumentException("Invalid max level for " + id + ": " + maxLevel);
            }
        }
    }

    public record Registered(Definition definition, RegistryObject<Enchantment> enchantment) {
    }
}
