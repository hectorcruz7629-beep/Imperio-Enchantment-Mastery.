package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Validated, server-loaded skill tree definition supplied by a datapack. */
public record SkillTreeDefinition(
        ResourceLocation id,
        String category,
        String title,
        String description,
        Map<ResourceLocation, JsonObject> nodes,
        List<Connection> connections,
        int exclusiveGroupCount,
        int specialChoiceGroupCount
) {
    public SkillTreeDefinition {
        nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        connections = List.copyOf(connections);
    }

    public record Connection(ResourceLocation from, ResourceLocation to) {
    }
}
