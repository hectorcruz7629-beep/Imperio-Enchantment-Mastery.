package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * Validated, server-loaded skill tree definition.
 * The raw node JSON is retained for UI/effect systems added in later milestones.
 */
public record SkillTreeDefinition(
        ResourceLocation id,
        String category,
        Map<ResourceLocation, JsonObject> nodes,
        List<Connection> connections,
        int exclusiveGroupCount,
        int specialChoiceGroupCount
) {
    public SkillTreeDefinition {
        nodes = Map.copyOf(nodes);
        connections = List.copyOf(connections);
    }

    public record Connection(ResourceLocation from, ResourceLocation to) {
    }
}
