package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client cache filled by explicit server responses when the mastery screen opens. */
public final class SkillTreeClientCache {
    private static final Map<ResourceLocation, JsonObject> TREES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, String> STATUSES = new ConcurrentHashMap<>();
    private SkillTreeClientCache() {}
    public static void markPending(ResourceLocation id) { if (id != null) STATUSES.put(id, "pending"); }
    public static void put(ResourceLocation id, JsonObject document) {
        if (id == null || document == null) return;
        TREES.put(id, document.deepCopy());
        STATUSES.put(id, "loaded");
    }
    public static void markUnavailable(ResourceLocation id, String status) {
        if (id == null) return;
        TREES.remove(id);
        STATUSES.put(id, status == null ? "unavailable" : status);
    }
    public static String getStatus(ResourceLocation id) {
        return id == null ? "unsupported_item" : STATUSES.getOrDefault(id, "pending");
    }
    public static JsonObject get(ResourceLocation id) {
        JsonObject document = TREES.get(id);
        return document == null ? null : document.deepCopy();
    }
}
