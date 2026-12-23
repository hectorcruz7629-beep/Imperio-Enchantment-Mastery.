package io.github.hectorcruz7629beep.imperio.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared material-cost parser for tree progression, previews and enchanted-book application. */
public final class MaterialCosts {
    private MaterialCosts() {
    }

    public record Requirement(ResourceLocation itemId, Item item, int count) {
    }

    public static List<Requirement> read(JsonArray source) {
        if (source == null) {
            return List.of();
        }
        List<Requirement> result = new ArrayList<>();
        for (JsonElement element : source) {
            if (!element.isJsonObject()) {
                return List.of();
            }
            JsonObject entry = element.getAsJsonObject();
            ResourceLocation itemId = ResourceLocation.tryParse(
                    entry.has("item") ? entry.get("item").getAsString() : ""
            );
            int count = entry.has("count") ? entry.get("count").getAsInt() : 0;
            Item item = itemId == null ? null : ForgeRegistries.ITEMS.getValue(itemId);
            if (item == null || count < 1) {
                return List.of();
            }
            result.add(new Requirement(itemId, item, count));
        }
        return List.copyOf(result);
    }

    public static boolean hasMaterials(Player player, JsonArray source) {
        if (player == null) {
            return false;
        }
        List<Requirement> requirements = read(source);
        if (source != null && !source.isEmpty() && requirements.isEmpty()) {
            return false;
        }
        for (Requirement requirement : requirements) {
            int available = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(requirement.item())) {
                    available += stack.getCount();
                }
            }
            for (ItemStack stack : player.getInventory().offhand) {
                if (stack.is(requirement.item())) {
                    available += stack.getCount();
                }
            }
            if (available < requirement.count()) {
                return false;
            }
        }
        return true;
    }

    /** Rechecks the inventory and consumes the requested materials atomically on the server. */
    public static boolean consumeMaterials(Player player, JsonArray source) {
        if (!hasMaterials(player, source)) {
            return false;
        }
        for (Requirement requirement : read(source)) {
            int remaining = requirement.count();
            remaining = consumeFrom(player.getInventory().items, requirement.item(), remaining);
            if (remaining > 0) {
                remaining = consumeFrom(player.getInventory().offhand, requirement.item(), remaining);
            }
            if (remaining > 0) {
                return false;
            }
        }
        player.getInventory().setChanged();
        return true;
    }

    private static int consumeFrom(Iterable<ItemStack> stacks, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : stacks) {
            if (remaining <= 0) {
                break;
            }
            if (!stack.isEmpty() && stack.is(item)) {
                int consumed = Math.min(remaining, stack.getCount());
                stack.shrink(consumed);
                remaining -= consumed;
            }
        }
        return remaining;
    }

    /** Merges material arrays so a multi-enchantment book pays each material only once. */
    public static JsonArray merge(JsonArray first, JsonArray second) {
        Map<ResourceLocation, Integer> merged = new LinkedHashMap<>();
        addToMap(merged, first);
        addToMap(merged, second);
        JsonArray result = new JsonArray();
        for (Map.Entry<ResourceLocation, Integer> entry : merged.entrySet()) {
            JsonObject element = new JsonObject();
            element.addProperty("item", entry.getKey().toString());
            element.addProperty("count", entry.getValue());
            result.add(element);
        }
        return result;
    }

    private static void addToMap(Map<ResourceLocation, Integer> target, JsonArray source) {
        if (source == null) {
            return;
        }
        for (Requirement requirement : read(source)) {
            target.merge(requirement.itemId(), requirement.count(), Integer::sum);
        }
    }

    public static JsonArray empty() {
        return new JsonArray();
    }
}
