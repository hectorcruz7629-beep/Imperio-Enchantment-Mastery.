package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * Loads data/<namespace>/imperio/skill_trees/*.json from enabled datapacks.
 * Invalid trees are skipped individually with an actionable log message.
 */
public final class SkillTreeReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().create();
    private static final Set<String> NODE_KINDS = Set.of("normal", "exclusive", "special");
    private static final Set<String> REQUIREMENT_TYPES = Set.of(
            "node_unlocked", "node_unlocked_any", "boss_defeated", "item", "item_tag", "player_level", "world_flag"
    );
    private static final Set<String> EFFECT_TYPES = Set.of(
            "unlock_enchantment", "attribute_modifier", "unlock_tree", "ability", "damage_modifier"
    );

    private static volatile Map<ResourceLocation, SkillTreeDefinition> loadedTrees = Map.of();

    public SkillTreeReloadListener() {
        super(GSON, "imperio/skill_trees");
    }

    public static Map<ResourceLocation, SkillTreeDefinition> getLoadedTrees() {
        return loadedTrees;
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> resources,
            ResourceManager resourceManager,
            ProfilerFiller profiler
    ) {
        Map<ResourceLocation, SkillTreeDefinition> parsedTrees = new HashMap<>();

        if (resources.isEmpty()) {
            LOGGER.warn(
                    "[Imperio] Skill-tree reload found no resources under data/*/imperio/skill_trees/*.json."
            );
        } else {
            LOGGER.info(
                    "[Imperio] Skill-tree reload found {} candidate resource(s): {}",
                    resources.size(),
                    resources.keySet()
            );
        }

        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            ResourceLocation fileId = entry.getKey();
            try {
                if (!entry.getValue().isJsonObject()) {
                    throw new JsonParseException("Root must be a JSON object.");
                }

                SkillTreeDefinition definition = parseTree(fileId, entry.getValue().getAsJsonObject());
                if (parsedTrees.putIfAbsent(definition.id(), definition) != null) {
                    throw new JsonParseException("Duplicate tree ID '" + definition.id() + "'.");
                }
            } catch (RuntimeException exception) {
                LOGGER.error(
                        "[Imperio] Ignoring invalid skill tree '{}': {}",
                        fileId,
                        exception
                );
            }
        }

        Map<ResourceLocation, SkillTreeDefinition> completeTrees =
                AutomaticEnchantmentCatalog.enrich(parsedTrees, resourceManager);
        loadedTrees = Map.copyOf(completeTrees);
        for (SkillTreeDefinition tree : loadedTrees.values()) {
            LOGGER.info(
                    "[Imperio] Registered skill tree '{}' (category={}, nodes={}, connections={}).",
                    tree.id(),
                    tree.category(),
                    tree.nodes().size(),
                    tree.connections().size()
            );
        }
        LOGGER.info("[Imperio] Loaded {} skill tree definition(s).", loadedTrees.size());
    }

    private static void validateNodeRequirementReferences(Map<ResourceLocation, JsonObject> nodes) {
        for (Map.Entry<ResourceLocation, JsonObject> entry : nodes.entrySet()) {
            JsonArray requirements = entry.getValue().has("requirements")
                    ? requiredArray(entry.getValue(), "requirements")
                    : new JsonArray();

            for (int index = 0; index < requirements.size(); index++) {
                JsonObject requirement = requirements.get(index).getAsJsonObject();
                String requirementType = requiredString(requirement, "type");
                if ("node_unlocked".equals(requirementType)) {
                    ResourceLocation requiredNode = requiredId(requirement, "node");
                    if (!nodes.containsKey(requiredNode)) {
                        throw new JsonParseException(
                                "Node '" + entry.getKey() + "' requires missing node '" + requiredNode + "'."
                        );
                    }
                } else if ("node_unlocked_any".equals(requirementType)) {
                    JsonArray alternatives = requiredArray(requirement, "nodes");
                    if (alternatives.isEmpty()) {
                        throw new JsonParseException(
                                "Node '" + entry.getKey() + "' has an empty node_unlocked_any requirement."
                        );
                    }
                    for (int alternativeIndex = 0; alternativeIndex < alternatives.size(); alternativeIndex++) {
                        JsonElement alternative = alternatives.get(alternativeIndex);
                        ResourceLocation requiredNode = ResourceLocation.tryParse(alternative.getAsString());
                        if (requiredNode == null || !nodes.containsKey(requiredNode)) {
                            throw new JsonParseException(
                                    "Node '" + entry.getKey() + "' references missing alternative node '"
                                            + alternative + "'."
                            );
                        }
                    }
                }
            }
        }
    }

    public static SkillTreeDefinition parseTree(ResourceLocation fileId, JsonObject root) {
        int schemaVersion = requiredInt(root, "schema_version");
        if (schemaVersion != 1 && schemaVersion != 2) {
            throw new JsonParseException("Unsupported schema_version " + schemaVersion + "; expected 1 or 2.");
        }

        ResourceLocation treeId = requiredId(root, "id");
        if (!treeId.equals(fileId)) {
            throw new JsonParseException(
                    "Tree id '" + treeId + "' must match its data resource location '" + fileId + "'."
            );
        }

        String category = requiredString(root, "category");
        // Category labels are data-driven. ItemProfiles maps equipment to a tree.

        JsonArray nodeArray = requiredArray(root, "nodes");
        if (nodeArray.isEmpty()) {
            throw new JsonParseException("Tree must define at least one node.");
        }

        Map<ResourceLocation, JsonObject> nodes = new LinkedHashMap<>();
        Map<String, Integer> exclusiveGroups = new HashMap<>();
        Map<String, Integer> specialGroups = new HashMap<>();

        for (int index = 0; index < nodeArray.size(); index++) {
            JsonElement element = nodeArray.get(index);
            if (!element.isJsonObject()) {
                throw new JsonParseException("nodes[" + index + "] must be an object.");
            }

            JsonObject node = element.getAsJsonObject();
            ResourceLocation nodeId = requiredId(node, "id");
            String kind = requiredString(node, "kind");
            if (!NODE_KINDS.contains(kind)) {
                throw new JsonParseException("Node '" + nodeId + "' has unknown kind '" + kind + "'.");
            }

            requiredObject(node, "position");
            requiredString(node, "title");
            requiredString(node, "description");
            requiredId(node, "icon");

            JsonObject cost = requiredObject(node, "cost");
            if (schemaVersion == 1) {
                if (requiredInt(cost, "mastery_xp") < 0 || requiredInt(cost, "mastery_level") < 0) {
                    throw new JsonParseException("Node '" + nodeId + "' has a negative cost.");
                }
            } else {
                validateMaterialArray(cost, "materials", nodeId);
                if (node.has("enchantment")) {
                    ResourceLocation enchantmentId = requiredId(node, "enchantment");
                    if (ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId) == null) {
                        throw new JsonParseException("Node '" + nodeId + "' references unknown enchantment '" + enchantmentId + "'.");
                    }
                    int initialLevel = requiredInt(node, "initial_level");
                    int maximumLevel = requiredInt(node, "max_level");
                    if (initialLevel < 1 || maximumLevel < initialLevel) {
                        throw new JsonParseException("Node '" + nodeId + "' has an invalid enchantment rank range.");
                    }
                    validateRankCosts(node, "upgrade_costs", initialLevel + 1, maximumLevel, nodeId);
                    validateRankCosts(node, "application_costs", initialLevel, maximumLevel, nodeId);
                }
            }

            validateTypedArray(node, "requirements", REQUIREMENT_TYPES, nodeId);
            if (schemaVersion == 1) {
                validateEffects(node, nodeId);
            }

            if (kind.equals("exclusive") || kind.equals("special")) {
                ResourceLocation group = requiredId(node, "choice_group");
                Map<String, Integer> groups = kind.equals("exclusive") ? exclusiveGroups : specialGroups;
                groups.merge(group.toString(), 1, Integer::sum);
            }

            if (nodes.putIfAbsent(nodeId, node.deepCopy()) != null) {
                throw new JsonParseException("Duplicate node ID '" + nodeId + "'.");
            }
        }

        validateNodeRequirementReferences(nodes);

        for (Map.Entry<String, Integer> group : exclusiveGroups.entrySet()) {
            if (group.getValue() < 2) {
                throw new JsonParseException(
                        "Exclusive choice group '" + group.getKey() + "' must contain at least two nodes."
                );
            }
        }
        for (Map.Entry<String, Integer> group : specialGroups.entrySet()) {
            if (group.getValue() != 2) {
                throw new JsonParseException(
                        "Special choice group '" + group.getKey() + "' must contain exactly two nodes."
                );
            }
        }

        List<SkillTreeDefinition.Connection> connections = parseConnections(root, nodes);
        return new SkillTreeDefinition(
                treeId,
                category,
                nodes,
                connections,
                exclusiveGroups.size(),
                specialGroups.size(),
                root.deepCopy()
        );
    }

    private static List<SkillTreeDefinition.Connection> parseConnections(
            JsonObject root,
            Map<ResourceLocation, JsonObject> nodes
    ) {
        JsonArray connectionArray = root.has("connections")
                ? requiredArray(root, "connections")
                : new JsonArray();
        Set<String> seen = new HashSet<>();
        List<SkillTreeDefinition.Connection> connections = new java.util.ArrayList<>();

        for (int index = 0; index < connectionArray.size(); index++) {
            JsonElement element = connectionArray.get(index);
            if (!element.isJsonObject()) {
                throw new JsonParseException("connections[" + index + "] must be an object.");
            }

            JsonObject connection = element.getAsJsonObject();
            ResourceLocation from = requiredId(connection, "from");
            ResourceLocation to = requiredId(connection, "to");

            if (!nodes.containsKey(from)) {
                throw new JsonParseException("Connection references missing source node '" + from + "'.");
            }
            if (!nodes.containsKey(to)) {
                throw new JsonParseException("Connection references missing target node '" + to + "'.");
            }
            if (from.equals(to)) {
                throw new JsonParseException("Node '" + from + "' cannot connect to itself.");
            }

            String edgeKey = from + "->" + to;
            if (!seen.add(edgeKey)) {
                throw new JsonParseException("Duplicate connection '" + edgeKey + "'.");
            }
            connections.add(new SkillTreeDefinition.Connection(from, to));
        }

        return connections;
    }

    private static void validateTypedArray(
            JsonObject parent,
            String key,
            Set<String> allowedTypes,
            ResourceLocation nodeId
    ) {
        JsonArray values = parent.has(key) ? requiredArray(parent, key) : new JsonArray();
        for (int index = 0; index < values.size(); index++) {
            if (!values.get(index).isJsonObject()) {
                throw new JsonParseException(key + "[" + index + "] on node '" + nodeId + "' must be an object.");
            }
            String type = requiredString(values.get(index).getAsJsonObject(), "type");
            if (!allowedTypes.contains(type)) {
                throw new JsonParseException(
                        "Node '" + nodeId + "' uses unknown " + key + " type '" + type + "'."
                );
            }
        }
    }

    private static void validateMaterialArray(JsonObject parent, String key, ResourceLocation nodeId) {
        JsonArray materials = requiredArray(parent, key);
        for (int index = 0; index < materials.size(); index++) {
            if (!materials.get(index).isJsonObject()) {
                throw new JsonParseException("Material cost '" + key + "' on node '" + nodeId + "' must contain objects.");
            }
            JsonObject material = materials.get(index).getAsJsonObject();
            ResourceLocation itemId = requiredId(material, "item");
            if (ForgeRegistries.ITEMS.getValue(itemId) == null) {
                throw new JsonParseException("Node '" + nodeId + "' references unknown material item '" + itemId + "'.");
            }
            if (requiredInt(material, "count") < 1) {
                throw new JsonParseException("Node '" + nodeId + "' has a material count below one.");
            }
        }
    }

    private static void validateRankCosts(
            JsonObject node,
            String key,
            int minimumLevel,
            int maximumLevel,
            ResourceLocation nodeId
    ) {
        if (!node.has(key)) {
            return;
        }
        JsonArray ranks = requiredArray(node, key);
        Set<Integer> seen = new HashSet<>();
        for (int index = 0; index < ranks.size(); index++) {
            if (!ranks.get(index).isJsonObject()) {
                throw new JsonParseException("Rank cost '" + key + "' on node '" + nodeId + "' must contain objects.");
            }
            JsonObject rank = ranks.get(index).getAsJsonObject();
            int level = requiredInt(rank, "level");
            if (level < minimumLevel || level > maximumLevel || !seen.add(level)) {
                throw new JsonParseException("Node '" + nodeId + "' has a duplicate or out-of-range rank cost for level " + level + ".");
            }
            validateMaterialArray(rank, "materials", nodeId);
        }
    }

    private static void validateEffects(JsonObject node, ResourceLocation nodeId) {
        JsonArray effects = node.has("effects") ? requiredArray(node, "effects") : new JsonArray();
        for (int index = 0; index < effects.size(); index++) {
            if (!effects.get(index).isJsonObject()) {
                throw new JsonParseException("effects[" + index + "] on node '" + nodeId + "' must be an object.");
            }

            JsonObject effect = effects.get(index).getAsJsonObject();
            String type = requiredString(effect, "type");
            if (!EFFECT_TYPES.contains(type)) {
                throw new JsonParseException("Node '" + nodeId + "' uses unknown effect type '" + type + "'.");
            }

            if (type.equals("unlock_enchantment")) {
                ResourceLocation enchantmentId = requiredId(effect, "enchantment");
                Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
                if (enchantment == null) {
                    throw new JsonParseException(
                            "Node '" + nodeId + "' references unknown enchantment '" + enchantmentId + "'."
                    );
                }
                int level = requiredInt(effect, "level");
                if (level < 1 || level > enchantment.getMaxLevel()) {
                    throw new JsonParseException(
                            "Enchantment effect on node '" + nodeId + "' requests level " + level
                                    + " but '" + enchantmentId + "' supports 1-" + enchantment.getMaxLevel() + "."
                    );
                }
            } else if (type.equals("attribute_modifier")) {
                requiredId(effect, "attribute");
                requiredNumber(effect, "amount");
                String operation = requiredString(effect, "operation");
                if (!Set.of("add", "multiply_base", "multiply_total").contains(operation)) {
                    throw new JsonParseException(
                            "Node '" + nodeId + "' has unknown attribute operation '" + operation + "'."
                    );
                }
            }
        }
    }

    private static JsonObject requiredObject(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) {
            throw new JsonParseException("Missing or invalid object field '" + key + "'.");
        }
        return parent.getAsJsonObject(key);
    }

    private static JsonArray requiredArray(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonArray()) {
            throw new JsonParseException("Missing or invalid array field '" + key + "'.");
        }
        return parent.getAsJsonArray(key);
    }

    private static String requiredString(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonPrimitive()
                || !parent.getAsJsonPrimitive(key).isString()) {
            throw new JsonParseException("Missing or invalid string field '" + key + "'.");
        }
        String value = parent.get(key).getAsString().trim();
        if (value.isEmpty()) {
            throw new JsonParseException("Field '" + key + "' cannot be blank.");
        }
        return value;
    }

    private static int requiredInt(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonPrimitive()
                || !parent.getAsJsonPrimitive(key).isNumber()) {
            throw new JsonParseException("Missing or invalid integer field '" + key + "'.");
        }
        return parent.get(key).getAsInt();
    }

    private static double requiredNumber(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonPrimitive()
                || !parent.getAsJsonPrimitive(key).isNumber()) {
            throw new JsonParseException("Missing or invalid number field '" + key + "'.");
        }
        double value = parent.get(key).getAsDouble();
        if (!Double.isFinite(value)) {
            throw new JsonParseException("Field '" + key + "' must be finite.");
        }
        return value;
    }

    private static ResourceLocation requiredId(JsonObject parent, String key) {
        String raw = requiredString(parent, key);
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            throw new JsonParseException("Field '" + key + "' has invalid resource location '" + raw + "'.");
        }
        return id;
    }

    /** Datapack-driven mapping from registered equipment to any loaded skill tree. */
    public static final class ItemProfiles extends SimpleJsonResourceReloadListener {
        private static volatile List<Profile> profiles = List.of();

        public ItemProfiles() {
            super(GSON, "imperio/item_profiles");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager,
                             ProfilerFiller profiler) {
            List<Profile> loaded = new ArrayList<>();
            for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
                try {
                    JsonObject json = entry.getValue().getAsJsonObject();
                    ResourceLocation id = requiredId(json, "id");
                    ResourceLocation tree = requiredId(json, "tree");
                    if (!id.equals(entry.getKey())) {
                        throw new JsonParseException("Profile id must match its resource location.");
                    }
                    List<ResourceLocation> items = readIds(json, "items");
                    List<ResourceLocation> tags = readIds(json, "item_tags");
                    if (items.isEmpty() && tags.isEmpty()) {
                        throw new JsonParseException("Profile needs at least one item or item tag.");
                    }
                    for (ResourceLocation item : items) {
                        if (ForgeRegistries.ITEMS.getValue(item) == null) {
                            throw new JsonParseException("Unknown item " + item);
                        }
                    }
                    int priority = json.has("priority") ? requiredInt(json, "priority") : 0;
                    loaded.add(new Profile(id, tree, items, tags, priority));
                } catch (RuntimeException ex) {
                    LOGGER.error("[Imperio] Invalid item profile '{}': {}", entry.getKey(), ex.getMessage());
                }
            }
            loaded.sort(Comparator.comparingInt(Profile::priority).reversed()
                    .thenComparing(p -> p.id().toString()));
            profiles = List.copyOf(loaded);
            LOGGER.info("[Imperio] Loaded {} datapack item profile(s).", profiles.size());
        }

        public static ResourceLocation getTreeId(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return null;
            ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
            for (Profile profile : profiles) {
                if (item != null && profile.items().contains(item)) return profile.tree();
                for (ResourceLocation tag : profile.tags()) {
                    if (stack.is(TagKey.create(Registries.ITEM, tag))) return profile.tree();
                }
            }
            String category = EquipmentTags.getTreeCategory(stack);
            return category == null ? null : new ResourceLocation("imperio_enchantment_mastery", category);
        }

        private static List<ResourceLocation> readIds(JsonObject json, String key) {
            if (!json.has(key)) return List.of();
            if (!json.get(key).isJsonArray()) throw new JsonParseException("'" + key + "' must be an array.");
            List<ResourceLocation> ids = new ArrayList<>();
            Set<ResourceLocation> seen = new HashSet<>();
            for (JsonElement value : json.getAsJsonArray(key)) {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                    throw new JsonParseException("'" + key + "' entries must be resource IDs.");
                }
                ResourceLocation id = ResourceLocation.tryParse(value.getAsString());
                if (id == null || !seen.add(id)) throw new JsonParseException("Invalid or duplicate ID in " + key);
                ids.add(id);
            }
            return List.copyOf(ids);
        }

        private static ResourceLocation requiredId(JsonObject json, String key) {
            if (!json.has(key) || !json.get(key).isJsonPrimitive()
                    || !json.getAsJsonPrimitive(key).isString()) {
                throw new JsonParseException("Missing resource ID '" + key + "'.");
            }
            ResourceLocation id = ResourceLocation.tryParse(json.get(key).getAsString());
            if (id == null) throw new JsonParseException("Invalid resource ID '" + key + "'.");
            return id;
        }

        private static int requiredInt(JsonObject json, String key) {
            if (!json.has(key) || !json.get(key).isJsonPrimitive()
                    || !json.getAsJsonPrimitive(key).isNumber()) {
                throw new JsonParseException("Invalid integer '" + key + "'.");
            }
            return json.get(key).getAsInt();
        }

        public record Profile(ResourceLocation id, ResourceLocation tree,
                              List<ResourceLocation> items, List<ResourceLocation> tags, int priority) {
            public Profile {
                items = List.copyOf(items);
                tags = List.copyOf(tags);
            }
        }
    }

}
