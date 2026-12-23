package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client cache filled by the server when a player opens the mastery screen. */
public final class SkillTreeClientCache {
    private static final Map<ResourceLocation, JsonObject> TREES = new ConcurrentHashMap<>();

    private SkillTreeClientCache() {
    }

    public static void put(ResourceLocation id, JsonObject document) {
        TREES.put(id, document.deepCopy());
    }

    public static JsonObject get(ResourceLocation id) {
        JsonObject document = TREES.get(id);
        return document == null ? null : document.deepCopy();
    }
}
