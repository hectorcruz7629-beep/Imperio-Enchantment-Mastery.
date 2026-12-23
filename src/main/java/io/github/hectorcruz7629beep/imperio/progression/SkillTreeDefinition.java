package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/** Validated, server-loaded skill tree definition and its original datapack document. */
public record SkillTreeDefinition(
        ResourceLocation id,
        String category,
        Map<ResourceLocation, JsonObject> nodes,
        List<Connection> connections,
        int exclusiveGroupCount,
        int specialChoiceGroupCount,
        JsonObject document
) {
    public SkillTreeDefinition {
        nodes = Map.copyOf(nodes);
        connections = List.copyOf(connections);
        document = document.deepCopy();
    }

    @Override
    public JsonObject document() {
        return document.deepCopy();
    }

    public record Connection(ResourceLocation from, ResourceLocation to) {
    }
}
