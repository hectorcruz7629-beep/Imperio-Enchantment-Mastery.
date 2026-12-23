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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.zip.GZIPOutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads data/<namespace>/imperio/skill_trees/*.json from enabled datapacks.
 * Invalid trees are skipped individually with an actionable log message.
 */
public final class SkillTreeReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().create();
    private static final Set<String> NODE_KINDS = Set.of("normal", "exclusive", "special");
    private static final Set<String> REQUIREMENT_TYPES = Set.of(
            "node_unlocked", "boss_defeated", "item", "item_tag", "player_level", "world_flag"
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

    /**
     * Builds a compact tree snapshot for the table menu. The GZIP payload is
     * bounded by NetworkHooks' menu-open packet size limit.
     */
    public static byte[] createClientPayload() {
        JsonObject root = new JsonObject();
        JsonArray trees = new JsonArray();

        loadedTrees.values().stream()
                .sorted(Comparator.comparing(tree -> tree.id().toString()))
                .forEach(tree -> {
                    JsonObject encoded = new JsonObject();
                    encoded.addProperty("id", tree.id().toString());
                    encoded.addProperty("category", tree.category());
                    encoded.addProperty("title", tree.title());
                    encoded.addProperty("description", tree.description());

                    JsonArray nodes = new JsonArray();
                    tree.nodes().entrySet().stream()
                            .sorted(Map.Entry.comparingByKey())
                            .forEach(node -> nodes.add(node.getValue().deepCopy()));
                    encoded.add("nodes", nodes);

                    JsonArray connections = new JsonArray();
                    for (SkillTreeDefinition.Connection connection : tree.connections()) {
                        JsonObject edge = new JsonObject();
                        edge.addProperty("from", connection.from().toString());
                        edge.addProperty("to", connection.to().toString());
                        connections.add(edge);
                    }
                    encoded.add("connections", connections);
                    trees.add(encoded);
                });

        root.add("trees", trees);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
                gzip.write(GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
            }
            byte[] payload = bytes.toByteArray();
            if (payload.length > 30_000) {
                LOGGER.error(
                        "[Imperio] Datapack tree snapshot is too large for the table menu ({} bytes compressed). "
                                + "Reduce the number of visible nodes/trees.",
                        payload.length
                );
                return new byte[0];
            }
            return payload;
        } catch (IOException exception) {
            LOGGER.error("[Imperio] Could not encode skill tree snapshot for the client.", exception);
            return new byte[0];
        }
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> resources,
            ResourceManager resourceManager,
            ProfilerFiller profiler
    ) {
        Map<ResourceLocation, SkillTreeDefinition> parsedTrees = new HashMap<>();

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
                        exception.getMessage()
                );
            }
        }

        loadedTrees = Map.copyOf(parsedTrees);
        LOGGER.info("[Imperio] Loaded {} skill tree definition(s).", loadedTrees.size());
    }

    private static SkillTreeDefinition parseTree(ResourceLocation fileId, JsonObject root) {
        int schemaVersion = requiredInt(root, "schema_version");
        if (schemaVersion != 1) {
            throw new JsonParseException("Unsupported schema_version " + schemaVersion + "; expected 1.");
        }

        ResourceLocation treeId = requiredId(root, "id");
        if (!treeId.equals(fileId)) {
            throw new JsonParseException(
                    "Tree id '" + treeId + "' must match its data resource location '" + fileId + "'."
            );
        }

        // Categories are identifiers, not a Java enum. Datapacks can introduce
        // new branches/categories without modifying the Imperio JAR.
        String category = requiredString(root, "category");
        String title = requiredString(root, "title");
        String description = requiredString(root, "description");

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
            if (requiredInt(cost, "mastery_xp") < 0 || requiredInt(cost, "mastery_level") < 0) {
                throw new JsonParseException("Node '" + nodeId + "' has a negative cost.");
            }

            validateTypedArray(node, "requirements", REQUIREMENT_TYPES, nodeId);
            validateEffects(node, nodeId);

            if (kind.equals("exclusive") || kind.equals("special")) {
                ResourceLocation group = requiredId(node, "choice_group");
                Map<String, Integer> groups = kind.equals("exclusive") ? exclusiveGroups : specialGroups;
                groups.merge(group.toString(), 1, Integer::sum);
            }

            if (nodes.putIfAbsent(nodeId, node.deepCopy()) != null) {
                throw new JsonParseException("Duplicate node ID '" + nodeId + "'.");
            }
        }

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
                title,
                description,
                nodes,
                connections,
                exclusiveGroups.size(),
                specialGroups.size()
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
}
