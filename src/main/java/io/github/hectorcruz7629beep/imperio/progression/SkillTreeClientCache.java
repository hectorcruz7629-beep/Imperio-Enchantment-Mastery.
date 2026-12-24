package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client cache filled by explicit server responses when the mastery screen opens. */
public final class SkillTreeClientCache {
    private static final Map<ResourceLocation, JsonObject> TREES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, String> STATUSES = new ConcurrentHashMap<>();
    private static volatile ResourceLocation activeTreeId;
    private static volatile String activeStatus = "pending";

    private SkillTreeClientCache() {
    }

    public static void beginRequest() {
        activeTreeId = null;
        activeStatus = "pending";
    }

    public static void markPending(ResourceLocation id) {
        if (id != null) {
            activeTreeId = id;
            STATUSES.put(id, "pending");
        }
        activeStatus = "pending";
    }

    public static void put(ResourceLocation id, JsonObject document) {
        if (id == null || document == null) return;
        TREES.put(id, document.deepCopy());
        STATUSES.put(id, "loaded");
        activeTreeId = id;
        activeStatus = "loaded";
    }

    public static void markUnavailable(ResourceLocation id, String status) {
        String safeStatus = status == null ? "unavailable" : status;
        if (id != null) {
            TREES.remove(id);
            STATUSES.put(id, safeStatus);
        }
        activeTreeId = id;
        activeStatus = safeStatus;
    }

    public static ResourceLocation getActiveTreeId() {
        return activeTreeId;
    }

    public static String getStatus(ResourceLocation id) {
        if (id == null) return activeStatus;
        return STATUSES.getOrDefault(id, "pending");
    }

    public static JsonObject get(ResourceLocation id) {
        JsonObject document = TREES.get(id);
        return document == null ? null : document.deepCopy();
    }

    public static JsonObject getActive() {
        return get(activeTreeId);
    }
}
