package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.enchantment.ApotheosisSupport;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Adds registered third-party enchantments to existing equipment trees.
 *
 * This layer never implements an external enchantment effect. It only discovers
 * registry entries, asks the enchantment/item whether they are compatible, and
 * supplies safe progression metadata. Detailed metadata can be overridden with
 * data/<namespace>/imperio/enchantment_overrides/*.json.
 */
public final class AutomaticEnchantmentCatalog {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String OVERRIDE_DIRECTORY = "imperio/enchantment_overrides";
    private static final List<String> BRANCH_ORDER = List.of(
            "offense", "defense", "control", "mobility", "utility", "curses", "general"
    );
    private static final int MAX_COLUMNS_PER_BRANCH = 5;
    private static final int MAX_EXPLICIT_UPGRADE_COSTS = 12;
    private static final MobType[] PROBED_MOB_TYPES = {
            MobType.UNDEFINED, MobType.UNDEAD, MobType.ARTHROPOD, MobType.ILLAGER, MobType.WATER
    };

    private AutomaticEnchantmentCatalog() {
    }

    public static Map<ResourceLocation, SkillTreeDefinition> enrich(
            Map<ResourceLocation, SkillTreeDefinition> source,
            ResourceManager resourceManager
    ) {
        Map<ResourceLocation, SkillTreeDefinition> trees = new LinkedHashMap<>(source);
        Map<String, List<ItemStack>> equipmentByCategory = discoverEquipment();

        // Curios-only items do not inherit a vanilla equipment class. Give them a
        // runtime tree only when an actual registered curse can be applied to one.
        ResourceLocation curiosTreeId = new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, "curios");
        if (!equipmentByCategory.getOrDefault("curios", List.of()).isEmpty()
                && !trees.containsKey(curiosTreeId)) {
            trees.put(curiosTreeId, createEmptyCuriosTree(curiosTreeId));
        }

        List<Override> overrides = loadOverrides(resourceManager);
        Map<ResourceLocation, SkillTreeDefinition> enriched = new HashMap<>(source);
        int totalAdded = 0;
        int apotheosisLevelsExtended = 0;

        for (Map.Entry<ResourceLocation, SkillTreeDefinition> entry : trees.entrySet()) {
            ResourceLocation treeId = entry.getKey();
            SkillTreeDefinition tree = entry.getValue();
            if (!ImperioEnchantmentMastery.MOD_ID.equals(treeId.getNamespace())) {
                continue;
            }

            List<ItemStack> compatibleEquipment = equipmentByCategory.get(tree.category());
            if (compatibleEquipment == null || compatibleEquipment.isEmpty()) {
                continue;
            }

            JsonObject document = tree.document();
            JsonArray nodes = getOrCreateArray(document, "nodes");
            Set<ResourceLocation> alreadyPresent = collectEnchantmentIds(nodes);
            List<Enchantment> discovered = discoverEnchantments(
                    tree.category(), compatibleEquipment, alreadyPresent
            );
            Map<String, List<JsonObject>> byBranch = new TreeMap<>(Comparator
                    .comparingInt(AutomaticEnchantmentCatalog::branchOrder)
                    .thenComparing(value -> value));

            for (Enchantment enchantment : discovered) {
                ResourceLocation enchantmentId = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
                if (enchantmentId == null) {
                    continue;
                }

                String branchKey = classifyCatalogBranch(tree.category(), enchantmentId, enchantment);
                JsonObject node = createNode(treeId, enchantmentId, enchantment, branchKey);
                applyOverrides(node, enchantmentId, tree.category(), overrides);
                String finalBranch = node.has("branch")
                        ? normalizeBranchKey(node.get("branch").getAsString()) : branchKey;
                byBranch.computeIfAbsent(finalBranch, ignored -> new ArrayList<>()).add(node);
            }

            if (byBranch.isEmpty()) {
                if (applyApotheosisOvercapCosts(document)) {
                    apotheosisLevelsExtended++;
                    try {
                        enriched.put(treeId, SkillTreeReloadListener.parseTree(treeId, document));
                    } catch (RuntimeException exception) {
                        LOGGER.error("[Imperio] Could not extend Apotheosis levels for tree '{}': {}",
                                treeId, exception.getMessage());
                    }
                }
                continue;
            }

            JsonArray branches = getOrCreateArray(document, "branches");
            JsonArray connections = getOrCreateArray(document, "connections");
            Set<String> existingBranchIds = collectBranchIds(branches);
            int branchRow = 0;
            float minimumX = findBound(nodes, "x", true, 0.0F);
            float maximumY = findBound(nodes, "y", false, 0.0F);

            for (Map.Entry<String, List<JsonObject>> branchEntry : byBranch.entrySet()) {
                String branchKey = branchEntry.getKey();
                List<JsonObject> branchNodes = branchEntry.getValue();
                branchNodes.sort(Comparator.comparing(node -> node.get("enchantment").getAsString()));

                if (appendToExistingBranch(treeId, branchKey, branchNodes, nodes, branches, connections)) {
                    continue;
                }

                // Unknown effects and datapack-defined branch overrides retain a
                // safe fallback branch instead of being assigned a guessed effect.
                int rowCount = Math.max(1, (branchNodes.size() + MAX_COLUMNS_PER_BRANCH - 1)
                        / MAX_COLUMNS_PER_BRANCH);
                float branchY = maximumY + 5.0F + branchRow * 3.2F;

                for (int index = 0; index < branchNodes.size(); index++) {
                    JsonObject node = branchNodes.get(index);
                    JsonObject position = node.getAsJsonObject("position");
                    position.addProperty("x", minimumX + (index % MAX_COLUMNS_PER_BRANCH) * 3.0F);
                    position.addProperty("y", branchY + (index / MAX_COLUMNS_PER_BRANCH) * 2.5F);
                    nodes.add(node);

                    if (index > 0) {
                        addConnection(connections,
                                branchNodes.get(index - 1).get("id").getAsString(),
                                node.get("id").getAsString());
                    }
                }

                String branchId = "auto_" + safePath(branchKey);
                if (existingBranchIds.add(branchId)) {
                    JsonObject branchDefinition = new JsonObject();
                    branchDefinition.addProperty("id", branchId);
                    branchDefinition.addProperty("root", branchNodes.get(0).get("id").getAsString());
                    String titleKey = branchNodes.get(0).has("branch_title")
                            ? branchNodes.get(0).get("branch_title").getAsString()
                            : "branch.imperio_enchantment_mastery.automatic." + safePath(branchKey);
                    branchDefinition.addProperty("title", titleKey);
                    branches.add(branchDefinition);
                }
                branchRow += rowCount + 1;
            }

            int addedForTree = branchNodesCount(byBranch);
            if (applyApotheosisOvercapCosts(document)) {
                apotheosisLevelsExtended++;
            }
            try {
                SkillTreeDefinition rebuilt = SkillTreeReloadListener.parseTree(treeId, document);
                enriched.put(treeId, rebuilt);
                totalAdded += addedForTree;
                LOGGER.info(
                        "[Imperio] Automatically discovered {} external enchantment(s) for tree '{}' ({} branch group(s)).",
                        addedForTree,
                        treeId,
                        byBranch.size()
                );
            } catch (RuntimeException exception) {
                // A malformed third-party override must never disable a valid built-in tree.
                LOGGER.error(
                        "[Imperio] Automatic discovery could not enrich tree '{}'; keeping its original definition: {}",
                        treeId,
                        exception.getMessage()
                );
            }
        }

        if (totalAdded > 0) {
            LOGGER.info("[Imperio] Automatic catalog added {} registered external enchantment node(s).", totalAdded);
        } else {
            LOGGER.info("[Imperio] Automatic catalog found no additional external enchantments for loaded trees.");
        }
        if (apotheosisLevelsExtended > 0) {
            LOGGER.info("[Imperio] Apotheosis raised the effective vanilla enchantment cap in {} tree(s); over-cap ranks received exponential progression costs.",
                    apotheosisLevelsExtended);
        }
        return Map.copyOf(enriched);
    }

    private static SkillTreeDefinition createEmptyCuriosTree(ResourceLocation treeId) {
        JsonObject document = new JsonObject();
        document.addProperty("schema_version", 2);
        document.addProperty("id", treeId.toString());
        document.addProperty("category", "curios");
        document.add("nodes", new JsonArray());
        document.add("connections", new JsonArray());
        document.add("branches", new JsonArray());
        return new SkillTreeDefinition(treeId, "curios", Map.of(), List.of(), 0, 0, document);
    }

    private static boolean applyApotheosisOvercapCosts(JsonObject document) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("apotheosis")
                || !document.has("nodes") || !document.get("nodes").isJsonArray()) {
            return false;
        }

        boolean changed = false;
        for (JsonElement element : document.getAsJsonArray("nodes")) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject node = element.getAsJsonObject();
            if (!node.has("enchantment") || !node.has("max_level")) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(node.get("enchantment").getAsString());
            if (id == null) {
                continue;
            }

            Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(id);
            if (enchantment == null) {
                continue;
            }

            int declaredMaximum = Math.max(1, node.get("max_level").getAsInt());
            int originalMaximum = "minecraft".equals(id.getNamespace())
                    ? vanillaMaximum(id.getPath(), declaredMaximum)
                    : declaredMaximum;
            int effectiveMaximum = Math.max(declaredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
            if (effectiveMaximum <= originalMaximum) {
                continue;
            }

            if (effectiveMaximum != declaredMaximum) {
                node.addProperty("max_level", effectiveMaximum);
                changed = true;
            }

            // Only rank upgrades use this progressive cost schedule. The initial
            // table application is a separate, fixed action in SkillTreeProgression.
            replaceOvercapRankCosts(node, "upgrade_costs", originalMaximum, effectiveMaximum);
            changed = true;
        }
        return changed;
    }

    private static int vanillaMaximum(String path, int fallback) {
        return switch (path) {
            case "sharpness", "smite", "bane_of_arthropods", "efficiency", "power", "impaling" -> 5;
            case "protection", "fire_protection", "blast_protection", "projectile_protection",
                    "feather_falling" -> 4;
            case "respiration", "thorns", "depth_strider", "soul_speed", "swift_sneak",
                    "looting", "sweeping_edge", "fortune", "unbreaking", "luck_of_the_sea",
                    "lure", "loyalty" -> 3;
            case "knockback", "fire_aspect", "punch", "frost_walker" -> 2;
            case "quick_charge", "riptide" -> 3;
            case "aqua_affinity", "silk_touch", "binding_curse", "vanishing_curse",
                    "mending", "flame", "infinity", "channeling", "multishot" -> 1;
            case "piercing" -> 4;
            default -> fallback;
        };
    }

    private static void replaceOvercapRankCosts(
            JsonObject node, String listKey, int vanillaMaximum, int effectiveMaximum
    ) {
        JsonArray existing = node.has(listKey) && node.get(listKey).isJsonArray()
                ? node.getAsJsonArray(listKey) : new JsonArray();
        JsonArray rebuilt = new JsonArray();
        for (JsonElement element : existing) {
            if (!element.isJsonObject()) {
                rebuilt.add(element.deepCopy());
                continue;
            }
            JsonObject rank = element.getAsJsonObject();
            int level = rank.has("level") ? rank.get("level").getAsInt() : 0;
            if (level <= vanillaMaximum || level > effectiveMaximum) {
                rebuilt.add(rank.deepCopy());
            }
        }

        for (int level = vanillaMaximum + 1; level <= effectiveMaximum; level++) {
            rebuilt.add(createApotheosisOvercapCost(level, vanillaMaximum));
        }
        node.add(listKey, rebuilt);
    }

    private static JsonObject createApotheosisOvercapCost(int level, int vanillaMaximum) {
        int overcap = Math.max(1, level - vanillaMaximum);
        long scale = 1L << Math.min(9, overcap - 1);
        JsonObject entry = new JsonObject();
        entry.addProperty("level", level);
        JsonArray materials = new JsonArray();
        addMaterial(materials, "minecraft:lapis_lazuli", boundedCount(16L * scale));
        addMaterial(materials, "minecraft:amethyst_shard", boundedCount(8L * scale));
        addMaterial(materials, "minecraft:echo_shard", boundedCount(scale));
        addMaterial(materials, "minecraft:netherite_ingot", boundedCount(scale));
        if (overcap >= 2) {
            addMaterial(materials, "minecraft:nether_star", boundedCount(Math.max(1L, scale / 2L)));
        }
        if (overcap >= 3) {
            addMaterial(materials, "minecraft:dragon_breath", boundedCount(Math.max(1L, scale / 2L)));
        }
        entry.add("materials", materials);
        entry.addProperty("experience_levels", boundedCount(24L * scale));
        return entry;
    }

    private static int boundedCount(long value) {
        return (int) Math.max(1L, Math.min(64000L, value));
    }

    private static boolean appendToExistingBranch(
            ResourceLocation treeId,
            String rawBranchKey,
            List<JsonObject> additions,
            JsonArray nodes,
            JsonArray branches,
            JsonArray connections
    ) {
        String branchKey = normalizeBranchKey(rawBranchKey);
        JsonObject targetBranch = null;
        for (JsonElement element : branches) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject candidate = element.getAsJsonObject();
            String candidateId = candidate.has("id") ? candidate.get("id").getAsString() : "";
            String title = candidate.has("title") ? candidate.get("title").getAsString() : "";
            if ("curses".equals(branchKey)) {
                if (candidateId.contains("curse_branch") && title.endsWith(".curses")) {
                    targetBranch = candidate;
                    break;
                }
                if (targetBranch == null && title.endsWith(".curses")) {
                    targetBranch = candidate;
                }
            } else if (candidateId.equals("catalog_" + branchKey)) {
                targetBranch = candidate;
                break;
            }
        }
        if (targetBranch == null || !targetBranch.has("root")) {
            return false;
        }

        String rootId = targetBranch.get("root").getAsString();
        JsonObject tail = findNode(nodes, rootId);
        if (tail == null) {
            return false;
        }

        String nodePrefix = treeId.getNamespace() + ":" + treeId.getPath() + "/catalog_" + branchKey + "_";
        float tailY = nodeY(tail, 0.0F);
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject candidate = element.getAsJsonObject();
            String candidateId = candidate.has("id") ? candidate.get("id").getAsString() : "";
            if (candidateId.startsWith(nodePrefix)) {
                float candidateY = nodeY(candidate, tailY);
                if (candidateY >= tailY) {
                    tailY = candidateY;
                    tail = candidate;
                }
            }
        }

        JsonObject tailPosition = tail.has("position") && tail.get("position").isJsonObject()
                ? tail.getAsJsonObject("position") : new JsonObject();
        float x = tailPosition.has("x") ? tailPosition.get("x").getAsFloat() : 0.0F;
        float y = tailPosition.has("y") ? tailPosition.get("y").getAsFloat() : 0.0F;
        String previousId = tail.get("id").getAsString();

        for (int index = 0; index < additions.size(); index++) {
            JsonObject node = additions.get(index);
            JsonObject position = node.getAsJsonObject("position");
            position.addProperty("x", x);
            position.addProperty("y", y + 2.35F * (index + 1));
            nodes.add(node);
            String nodeId = node.get("id").getAsString();
            addConnection(connections, previousId, nodeId);
            previousId = nodeId;
        }
        return true;
    }

    private static JsonObject findNode(JsonArray nodes, String nodeId) {
        for (JsonElement element : nodes) {
            if (element.isJsonObject()) {
                JsonObject node = element.getAsJsonObject();
                if (node.has("id") && nodeId.equals(node.get("id").getAsString())) {
                    return node;
                }
            }
        }
        return null;
    }

    private static float nodeY(JsonObject node, float fallback) {
        if (node.has("position") && node.get("position").isJsonObject()
                && node.getAsJsonObject("position").has("y")) {
            return node.getAsJsonObject("position").get("y").getAsFloat();
        }
        return fallback;
    }

    private static void addConnection(JsonArray connections, String from, String to) {
        JsonObject connection = new JsonObject();
        connection.addProperty("from", from);
        connection.addProperty("to", to);
        connections.add(connection);
    }

    private static String normalizeBranchKey(String branch) {
        String normalized = safePath(branch);
        return normalized.startsWith("catalog_") ? normalized.substring("catalog_".length()) : normalized;
    }

    private static String classifyCatalogBranch(String category, ResourceLocation id, Enchantment enchantment) {
        // Curios accessories are deliberately a curse-only progression path.
        // Equipment-bound curses on ordinary items still belong to their semantic family branch.
        if ("curios".equals(category)) {
            return "curses";
        }

        String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
        String generic = classifyBranch(id, enchantment);

        switch (category) {
            case "sword", "axe" -> {
                if ("axe".equals(category) && hasAny(path, "lumber", "wood", "tree", "felling", "chainsaw", "saw", "carpenter")) return "logging";
                if (hasAny(path, "blood", "lifesteal", "life_steal", "leech", "drain", "sacrifice",
                        "pain_cycle", "bloodthirst", "hunger", "soul_steal", "harming",
                        "true_life_steal")) return "blood";
                if (hasAny(path, "stun", "paraly", "slow", "snare", "root", "bind", "trap", "shackle",
                        "silence", "stagger", "knockback", "floating", "levitat", "disarm", "discord",
                        "transposition", "anchor")) return "rupture";
                if (hasAny(path, "hunter", "reaper", "death", "kill", "execute", "dungeon", "scaveng",
                        "revenant", "undead", "looting", "dungeoneer", "guard", "slayer",
                        "shadow", "persistent", "scavenger")) return "hunt";
                if (hasAny(path, "swift", "speed", "critical", "crit", "quick", "rapid", "reach",
                        "first_strike", "attack_speed", "combo", "patient", "fatigue", "weariness",
                        "exhaust", "reach")) return "rhythm";
                if (hasAny(path, "flame", "fire", "frost", "ice", "venom", "poison", "lightning",
                        "thunder", "aqua", "water", "chaos", "element")) return "elemental";
                if ("offense".equals(generic)) return "hunt";
            }
            case "armor" -> {
                if (hasAny(path, "speed", "swift", "jump", "weightless", "density", "step", "fall", "walker",
                        "grace", "mobility", "panic")) return "movement";
                if (hasAny(path, "vision", "night", "insomnia", "stealth", "eye", "sentinel", "detect", "sight",
                        "blind", "nausea", "dark_realm", "darkness")) return "perception";
                if (hasAny(path, "thorn", "reflect", "retaliat", "revenge", "zeus", "scorch", "electric",
                        "electrified", "weakness", "wither")) return "reprisal";
                if (hasAny(path, "heal", "regen", "vital", "bless", "antidote", "cure", "restore",
                        "mending", "heart", "panic", "solar", "eternal", "resistant", "aquaphobia",
                        "boiling", "frostbite", "fireproof", "undead")) return "resistance";
                if ("defense".equals(generic)) return "fortress";
            }
            case "bow" -> {
                if (hasAny(path, "precision", "snip", "headshot", "power", "true_shot", "homing",
                        "hawk", "distance", "range", "accuracy", "watchman")) return "aim";
                if (hasAny(path, "anchor", "paraly", "float", "levitat", "transposition", "chain",
                        "pull", "silence", "snare", "root")) return "control";
                if (hasAny(path, "explode", "deton", "shatter", "burst", "multi", "ricochet",
                        "bounce", "volley", "rain", "projectile")) return "volley";
                if (hasAny(path, "quick_draw", "swift", "rapid", "reload", "chamber", "infinity",
                        "quiver", "loyal", "return", "tempo")) return "tempo";
                if (hasAny(path, "conduction", "lightning", "torch", "flame", "fire", "ice", "frost",
                        "venom", "poison", "electric", "element", "arrow", "chaos")) return "elemental";
                if ("offense".equals(generic)) return "aim";
            }
            case "crossbow" -> {
                if (hasAny(path, "pierce", "perfor", "armor_break", "hunter", "first_bolt",
                        "final_bolt", "true_shot", "penetr")) return "penetration";
                if (hasAny(path, "explode", "shatter", "shrapnel", "burst", "charge", "rune", "galvan",
                        "chamber", "ammo", "incandescent", "crescendo", "back_to_chamber")) return "ammo";
                if (hasAny(path, "chain", "silence", "shackle", "soporific", "levitat",
                        "transposition", "paraly", "grapple")) return "control";
                if (hasAny(path, "quick", "reload", "teleport", "reposition", "tactical",
                        "return", "recamber", "back_to_chamber")) return "reload";
                if (hasAny(path, "banner", "parapet", "roulette", "support", "saving", "defense")) return "support";
                if ("offense".equals(generic)) return "penetration";
            }
            case "trident" -> {
                if (hasAny(path, "abyss", "whirlpool", "water", "tide", "briny", "geyser", "marea")) return "abyss";
                if (hasAny(path, "drowned", "hunter", "sea", "monster", "harpoon", "fishing", "angler")) return "hunt";
                if (hasAny(path, "return", "teleport", "impulse", "rush", "throw", "dash", "jump", "mobility")) return "return";
                if (hasAny(path, "anchor", "gill", "blessing", "wall", "phalanx", "guard", "defense")) return "defense";
                if (hasAny(path, "storm", "lightning", "fog", "coral", "sting", "frost", "siren",
                        "electric", "venom", "poison")) return "storm";
                if ("offense".equals(generic)) return "hunt";
            }
            case "elytra" -> {
                if (hasAny(path, "durability", "landing", "folded", "shield", "refuge", "bone", "gargoyle",
                        "safety", "protection")) return "safety";
                if (hasAny(path, "updraft", "boost", "dodge", "wind", "glide", "turn", "jump",
                        "flight", "speed", "maneuver")) return "maneuver";
                if (hasAny(path, "dive", "impact", "claw", "archer", "war", "aerial", "combat")) return "aerial_combat";
                if (hasAny(path, "trail", "ember", "frost", "toxic", "burn", "fire", "ice", "poison")) return "trails";
                if (hasAny(path, "silent", "night", "dawn", "eye", "vision", "perception")) return "perception";
                if ("offense".equals(generic)) return "aerial_combat";
            }
            case "pickaxe" -> {
                if (hasAny(path, "mine", "ore", "vein", "stone", "obsidian", "fervor", "smelt", "rock",
                        "breaker", "mining", "excavat", "reach", "stone_lover", "obsidian_buster",
                        "shadow", "fumbling", "clumsy")) return "mining";
                return "utility";
            }
            case "shovel" -> {
                if (hasAny(path, "dig", "buried", "crypt", "grave", "sieve", "excav", "collapse", "earth",
                        "fumbling", "clumsy")) return "digging";
                return "utility";
            }
            case "hoe" -> {
                if (hasAny(path, "farm", "harvest", "plant", "grow", "soil", "crop", "green", "growth", "nature")) return "farming";
                return "utility";
            }
            case "shears" -> {
                if (hasAny(path, "shear", "wool", "herb", "gather", "collect", "harvest")) return "shearing";
                return "utility";
            }
            case "fishing_rod" -> {
                if (hasAny(path, "fish", "hook", "lure", "catch", "angler", "fisher", "harpoon",
                        "fishing", "aberrant", "chromatic", "snatch", "grappl")) return "fishing";
                return "utility";
            }
        }

        if (enchantment.isCurse() || "curses".equals(generic)) return "curses";
        return "general";
    }

    private static Map<String, List<ItemStack>> discoverEquipment() {
        Map<String, List<ItemStack>> result = new LinkedHashMap<>();
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            if (item == Items.AIR) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            ResourceLocation profileTree = SkillTreeReloadListener.ItemProfiles.getTreeId(stack);
            String category = profileTree != null
                    && ImperioEnchantmentMastery.MOD_ID.equals(profileTree.getNamespace())
                    ? profileTree.getPath()
                    : EquipmentTags.getTreeCategory(stack);
            if (category != null) {
                result.computeIfAbsent(category, ignored -> new ArrayList<>()).add(stack);
            }
        }
        return result;
    }

    private static List<Enchantment> discoverEnchantments(
            String category,
            List<ItemStack> equipment,
            Set<ResourceLocation> alreadyPresent
    ) {
        List<Enchantment> result = new ArrayList<>();
        for (Enchantment enchantment : ForgeRegistries.ENCHANTMENTS.getValues()) {
            ResourceLocation enchantmentId = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
            if (enchantmentId == null
                    || "minecraft".equals(enchantmentId.getNamespace())
                    || ImperioEnchantmentMastery.MOD_ID.equals(enchantmentId.getNamespace())
                    || alreadyPresent.contains(enchantmentId)
                    // Explicit user exclusion: Random Enchants 2 Instant Death never enters Imperio.
                    || "instant_death".equals(enchantmentId.getPath())
                    // Curios-only profiles are intentionally limited to curses, including
                    // Enigmatic Legacy's Curse of Eternal Binding.
                    || ("curios".equals(category) && !enchantment.isCurse())) {
                continue;
            }

            boolean compatible = false;
            for (ItemStack stack : equipment) {
                if (enchantment.canEnchant(stack) || stack.canApplyAtEnchantingTable(enchantment)) {
                    compatible = true;
                    break;
                }
            }
            if (compatible) {
                result.add(enchantment);
            }
        }
        result.sort(Comparator.comparing(value -> ForgeRegistries.ENCHANTMENTS.getKey(value).toString()));
        return result;
    }

    private static JsonObject createNode(
            ResourceLocation treeId,
            ResourceLocation enchantmentId,
            Enchantment enchantment,
            String branch
    ) {
        JsonObject node = new JsonObject();
        String nodePath = treeId.getPath() + "/auto_" + safePath(enchantmentId.getNamespace())
                + "_" + safePath(enchantmentId.getPath()) + "_" 
                + Integer.toHexString(enchantmentId.toString().hashCode());
        node.addProperty("id", new ResourceLocation(ImperioEnchantmentMastery.MOD_ID, nodePath).toString());
        node.addProperty("kind", "normal");
        String rarity = defaultRarity(enchantment);
        node.addProperty("rarity", rarity);
        node.addProperty("branch", branch);
        node.addProperty("auto_generated", true);

        JsonObject position = new JsonObject();
        position.addProperty("x", 0);
        position.addProperty("y", 0);
        node.add("position", position);
        node.addProperty("icon", "minecraft:textures/item/enchanted_book.png");
        node.addProperty("title", "enchantment." + enchantmentId.getNamespace() + "." + enchantmentId.getPath());
        node.addProperty("description", "node.imperio_enchantment_mastery.automatic.description");
        node.addProperty("enchantment", enchantmentId.toString());
        node.addProperty("initial_level", 1);
        int maximum = Math.max(1, enchantment.getMaxLevel());
        node.addProperty("max_level", maximum);
        node.add("cost", createUnlockCost(rarity));
        node.add("requirements", new JsonArray());
        node.add("upgrade_costs", createUpgradeCosts(rarity, maximum));
        return node;
    }

    private static JsonObject createUnlockCost(String rarity) {
        JsonObject cost = new JsonObject();
        JsonArray materials = new JsonArray();
        int lapis = switch (rarity) {
            case "uncommon" -> 5;
            case "rare" -> 8;
            case "epic", "legendary" -> 12;
            default -> 3;
        };
        addMaterial(materials, "minecraft:lapis_lazuli", lapis);
        if ("uncommon".equals(rarity)) {
            addMaterial(materials, "minecraft:amethyst_shard", 1);
        } else if ("rare".equals(rarity)) {
            addMaterial(materials, "minecraft:amethyst_shard", 2);
        } else if ("epic".equals(rarity) || "legendary".equals(rarity)) {
            addMaterial(materials, "minecraft:amethyst_shard", 3);
            addMaterial(materials, "minecraft:blaze_powder", 1);
        }
        cost.add("materials", materials);
        cost.addProperty("experience_levels", MaterialCosts.baseExperienceLevels(rarity));
        return cost;
    }

    private static JsonArray createUpgradeCosts(String rarity, int maximum) {
        JsonArray costs = new JsonArray();
        int baseLapis = switch (rarity) {
            case "uncommon" -> 3;
            case "rare" -> 5;
            case "epic", "legendary" -> 8;
            default -> 2;
        };
        // Higher ranks retain their true maximum; MaterialCosts supplies the fallback formula
        // beyond this compact, explicit section so unusual mods cannot inflate the sync payload.
        for (int level = 2; level <= Math.min(maximum, MAX_EXPLICIT_UPGRADE_COSTS); level++) {
            JsonObject entry = new JsonObject();
            entry.addProperty("level", level);
            JsonArray materials = new JsonArray();
            addMaterial(materials, "minecraft:lapis_lazuli", baseLapis + level - 2);
            if ("uncommon".equals(rarity) || "rare".equals(rarity)
                    || "epic".equals(rarity) || "legendary".equals(rarity)) {
                addMaterial(materials, "minecraft:amethyst_shard",
                        Math.max(1, level / 2 + ("uncommon".equals(rarity) ? 0 : 1)));
            }
            if (("epic".equals(rarity) || "legendary".equals(rarity)) && level >= 3) {
                addMaterial(materials, "minecraft:blaze_powder", 1);
            }
            entry.add("materials", materials);
            entry.addProperty("experience_levels",
                    Math.min(10, MaterialCosts.baseExperienceLevels(rarity) + level - 2));
            costs.add(entry);
        }
        return costs;
    }

    private static String defaultRarity(Enchantment enchantment) {
        if (enchantment.isCurse()) {
            return "epic";
        }
        if (enchantment.isTreasureOnly()) {
            return "rare";
        }
        return switch (enchantment.getRarity()) {
            case VERY_RARE -> "epic";
            case RARE -> "rare";
            case UNCOMMON -> "uncommon";
            default -> {
                if (enchantment.getMaxLevel() >= 7) {
                    yield "rare";
                }
                if (enchantment.getMaxLevel() >= 4) {
                    yield "uncommon";
                }
                yield "common";
            }
        };
    }

    /**
     * The fallback classifier is deliberately conservative. It uses stable
     * registry-name hints and curse metadata; unknown effects go to "general"
     * instead of being assigned a gameplay meaning that Imperio cannot verify.
     */
    private static String classifyBranch(ResourceLocation id, Enchantment enchantment) {
        if (enchantment.isCurse()) {
            return "curses";
        }

        // Some enchantments expose their direct damage bonus through Minecraft's
        // Enchantment API. Probe each mob type at the registered maximum rank.
        // This detects functional damage bonuses even when the registry ID is opaque.
        try {
            int level = Math.max(1, enchantment.getMaxLevel());
            for (MobType mobType : PROBED_MOB_TYPES) {
                if (enchantment.getDamageBonus(level, mobType) > 0.0F) {
                    return "offense";
                }
            }
        } catch (RuntimeException exception) {
            LOGGER.debug("[Imperio] Could not inspect direct damage metadata for '{}': {}",
                    id, exception.getMessage());
        }

        String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
        if (hasAny(path, "protection", "resistance", "ward", "shield", "guard", "armor",
                "health", "vital", "regen", "healing", "thorn", "fortify", "block", "deflect", "parry")) {
            return "defense";
        }
        if (hasAny(path, "stun", "slow", "freeze", "snare", "root", "bind", "trap", "shackle",
                "silence", "stagger", "knockback", "repel", "pull", "anchor", "immobil")) {
            return "control";
        }
        if (hasAny(path, "speed", "swift", "step", "jump", "leap", "glide", "flight", "dash",
                "dodge", "sprint", "fall", "wind", "air")) {
            return "mobility";
        }
        if (hasAny(path, "efficiency", "fortune", "loot", "mending", "repair", "durability",
                "silk", "touch", "mining", "harvest", "fishing", "lure", "luck", "experience",
                "xp", "reach", "vision", "night", "respiration", "aqua", "breathe", "oxygen",
                "torch", "light", "smelt", "magnet", "pickup", "capacity")) {
            return "utility";
        }
        if (hasAny(path, "damage", "attack", "sharpness", "power", "strength", "smite", "bane",
                "bleed", "crit", "pierce", "break", "execute", "flame", "fire", "frost", "ice",
                "venom", "poison", "lightning", "thunder", "explosion", "blast", "projectile",
                "rend", "slash", "strike", "soul", "siphon", "leech", "drain")) {
            return "offense";
        }
        return "general";
    }

    private static boolean hasAny(String value, String... terms) {
        for (String term : terms) {
            if (value.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private static List<Override> loadOverrides(ResourceManager manager) {
        List<Override> result = new ArrayList<>();
        Map<ResourceLocation, Resource> resources = manager.listResources(
                OVERRIDE_DIRECTORY,
                id -> id.getPath().endsWith(".json")
        );
        List<ResourceLocation> ids = new ArrayList<>(resources.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation resourceId : ids) {
            try (Reader reader = resources.get(resourceId).openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                ResourceLocation enchantment = ResourceLocation.tryParse(
                        json.has("enchantment") ? json.get("enchantment").getAsString() : ""
                );
                if (enchantment == null) {
                    throw new IllegalArgumentException("Missing or invalid 'enchantment' resource ID.");
                }
                String category = json.has("category") ? json.get("category").getAsString() : "";
                result.add(new Override(enchantment, category, json.deepCopy()));
            } catch (Exception exception) {
                LOGGER.error("[Imperio] Ignoring invalid enchantment override '{}': {}",
                        resourceId, exception.getMessage());
            }
        }
        LOGGER.info("[Imperio] Loaded {} automatic enchantment metadata override(s).", result.size());
        return List.copyOf(result);
    }

    private static void applyOverrides(
            JsonObject node,
            ResourceLocation enchantmentId,
            String category,
            List<Override> overrides
    ) {
        for (Override override : overrides) {
            if (!override.enchantment().equals(enchantmentId)
                    || (!override.category().isEmpty() && !override.category().equals(category))) {
                continue;
            }
            JsonObject data = override.data();
            copyIfPresent(data, node, "branch");
            copyIfPresent(data, node, "branch_title");

            boolean rarityChanged = data.has("rarity");
            boolean rankRangeChanged = data.has("max_level") || data.has("initial_level");
            copyIfPresent(data, node, "rarity");
            copyIfPresent(data, node, "title");
            copyIfPresent(data, node, "description");
            copyIfPresent(data, node, "icon");
            copyIfPresent(data, node, "max_level");
            copyIfPresent(data, node, "initial_level");

            String effectiveRarity = node.has("rarity") ? node.get("rarity").getAsString() : "common";
            int effectiveMaximum = node.has("max_level")
                    ? Math.max(1, node.get("max_level").getAsInt()) : 1;
            if (data.has("cost")) {
                copyIfPresent(data, node, "cost");
            } else if (rarityChanged) {
                node.add("cost", createUnlockCost(effectiveRarity));
            }
            if (data.has("upgrade_costs")) {
                copyIfPresent(data, node, "upgrade_costs");
            } else if (rarityChanged || rankRangeChanged) {
                node.add("upgrade_costs", createUpgradeCosts(effectiveRarity, effectiveMaximum));
            }
            copyIfPresent(data, node, "requirements");
        }
    }

    private static void copyIfPresent(JsonObject source, JsonObject target, String key) {
        if (source.has(key)) {
            target.add(key, source.get(key).deepCopy());
        }
    }

    private static Set<ResourceLocation> collectEnchantmentIds(JsonArray nodes) {
        Set<ResourceLocation> result = new HashSet<>();
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject node = element.getAsJsonObject();
            if (node.has("enchantment")) {
                ResourceLocation id = ResourceLocation.tryParse(node.get("enchantment").getAsString());
                if (id != null) result.add(id);
            }
        }
        return result;
    }

    private static Set<String> collectBranchIds(JsonArray branches) {
        Set<String> result = new HashSet<>();
        for (JsonElement element : branches) {
            if (element.isJsonObject() && element.getAsJsonObject().has("id")) {
                result.add(element.getAsJsonObject().get("id").getAsString());
            }
        }
        return result;
    }

    private static JsonArray getOrCreateArray(JsonObject root, String key) {
        if (root.has(key) && root.get(key).isJsonArray()) {
            return root.getAsJsonArray(key);
        }
        JsonArray result = new JsonArray();
        root.add(key, result);
        return result;
    }

    private static float findBound(JsonArray nodes, String axis, boolean minimum, float fallback) {
        float result = fallback;
        boolean found = false;
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject node = element.getAsJsonObject();
            if (!node.has("position") || !node.get("position").isJsonObject()) continue;
            JsonObject position = node.getAsJsonObject("position");
            if (!position.has(axis) || !position.get(axis).isJsonPrimitive()) continue;
            float value = position.get(axis).getAsFloat();
            if (!found || (minimum ? value < result : value > result)) {
                result = value;
                found = true;
            }
        }
        return result;
    }

    private static int branchOrder(String branch) {
        int index = BRANCH_ORDER.indexOf(branch);
        return index < 0 ? BRANCH_ORDER.size() : index;
    }

    private static int branchNodesCount(Map<String, List<JsonObject>> branches) {
        return branches.values().stream().mapToInt(List::size).sum();
    }

    private static String safePath(String value) {
        return value.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_")
                .replace('/', '_').replace('-', '_').replace('.', '_');
    }

    private static void addMaterial(JsonArray materials, String item, int count) {
        JsonObject material = new JsonObject();
        material.addProperty("item", item);
        material.addProperty("count", Math.max(1, count));
        materials.add(material);
    }

    private record Override(ResourceLocation enchantment, String category, JsonObject data) {
    }
}
