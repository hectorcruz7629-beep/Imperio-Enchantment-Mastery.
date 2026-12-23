package io.github.hectorcruz7629beep.imperio.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.ItemMasteryData;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeClientCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Data-driven branching mastery tree. Node unlocks are always validated by the server. */
public final class ImperioEnchantmentScreen extends Screen {
    private static final int PANEL_BACKGROUND = 0xFF191817;
    private static final int PANEL_INNER = 0xFF24211D;
    private static final int PANEL_HEADER = 0xFF34302A;
    private static final int BORDER = 0xFF756B5B;
    private static final int MUTED_TEXT = 0xFFB7AC99;
    private static final int MAIN_TEXT = 0xFFE9E1D3;
    private static final int NODE_SIZE = 36;

    private final ItemStack fallbackItem;
    private ResourceLocation selectedNodeId;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int infoX;
    private int graphCenterX;
    private int graphCenterY;
    private int scaleX;
    private int scaleY;
    private int infoWidth;

    public ImperioEnchantmentScreen(ItemStack heldItem) {
        super(Component.translatable("screen.imperio_enchantment_mastery.title"));
        this.fallbackItem = heldItem == null ? ItemStack.EMPTY : heldItem.copy();
    }

    private ItemStack getHeldItem() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            return minecraft.player.getMainHandItem();
        }
        return fallbackItem;
    }

    private ResourceLocation getTreeId() {
        String category = EquipmentTags.getTreeCategory(getHeldItem());
        return category == null ? null : new ResourceLocation("imperio_enchantment_mastery", category);
    }

    private JsonObject getTreeDocument() {
        ResourceLocation treeId = getTreeId();
        return treeId == null ? null : SkillTreeClientCache.get(treeId);
    }

    private JsonArray getNodes(JsonObject tree) {
        return tree != null && tree.has("nodes") && tree.get("nodes").isJsonArray()
                ? tree.getAsJsonArray("nodes")
                : new JsonArray();
    }

    private JsonObject findNode(JsonArray nodes, ResourceLocation nodeId) {
        if (nodeId == null) {
            return null;
        }
        for (JsonElement element : nodes) {
            if (element.isJsonObject()) {
                JsonObject node = element.getAsJsonObject();
                if (node.has("id") && nodeId.toString().equals(node.get("id").getAsString())) {
                    return node;
                }
            }
        }
        return null;
    }

    private ResourceLocation nodeId(JsonObject node) {
        return node == null || !node.has("id")
                ? null
                : ResourceLocation.tryParse(node.get("id").getAsString());
    }

    private void ensureSelectedNode(JsonArray nodes) {
        if (selectedNodeId != null && findNode(nodes, selectedNodeId) != null) {
            return;
        }
        if (!nodes.isEmpty() && nodes.get(0).isJsonObject()) {
            selectedNodeId = nodeId(nodes.get(0).getAsJsonObject());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        calculateLayout();

        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BACKGROUND);
        drawBorder(graphics, panelX, panelY, panelWidth, panelHeight, BORDER);
        graphics.fill(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + 30, PANEL_HEADER);
        graphics.drawString(font, title, panelX + 12, panelY + 10, MAIN_TEXT, false);
        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.subtitle"),
                panelX + 12,
                panelY + 36,
                MUTED_TEXT,
                false
        );

        JsonObject tree = getTreeDocument();
        if (tree == null) {
            ResourceLocation treeId = getTreeId();
            String status = SkillTreeClientCache.getStatus(treeId);
            String messageKey = switch (status) {
                case "unsupported_item" -> "screen.imperio_enchantment_mastery.unsupported_item";
                case "tree_missing" -> "screen.imperio_enchantment_mastery.tree_missing";
                case "invalid_data" -> "screen.imperio_enchantment_mastery.tree_invalid";
                default -> "screen.imperio_enchantment_mastery.tree_loading";
            };
            graphics.drawCenteredString(
                    font,
                    Component.translatable(messageKey),
                    graphCenterX,
                    graphCenterY,
                    MUTED_TEXT
            );
            drawCentralItem(graphics);
            drawFooter(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        JsonArray nodes = getNodes(tree);
        ensureSelectedNode(nodes);
        drawInfoPanel(graphics, nodes);
        drawConnections(graphics, tree, nodes);
        drawCentralItem(graphics);
        drawNodes(graphics, nodes, mouseX, mouseY);
        drawFooter(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void calculateLayout() {
        panelWidth = Math.min(790, Math.max(300, width - 20));
        panelHeight = Math.min(440, Math.max(230, height - 20));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        infoWidth = Math.min(204, Math.max(150, panelWidth / 3));
        infoX = panelX + panelWidth - infoWidth - 10;
        int graphWidth = infoX - panelX - 20;
        int graphHeight = panelHeight - 100;
        graphCenterX = panelX + 10 + graphWidth / 2;
        graphCenterY = panelY + 58 + graphHeight / 2;
        scaleX = Math.max(22, Math.min(37, graphWidth / 13));
        scaleY = Math.max(20, Math.min(38, graphHeight / 9));
    }

    private Map<ResourceLocation, int[]> buildPositions(JsonArray nodes) {
        Map<ResourceLocation, int[]> positions = new HashMap<>();
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject node = element.getAsJsonObject();
            ResourceLocation id = nodeId(node);
            if (id == null || !node.has("position") || !node.get("position").isJsonObject()) {
                continue;
            }
            JsonObject position = node.getAsJsonObject("position");
            int x = position.get("x").getAsInt();
            int y = position.get("y").getAsInt();
            positions.put(id, new int[]{graphCenterX + x * scaleX, graphCenterY + y * scaleY});
        }
        return positions;
    }

    private void drawConnections(GuiGraphics graphics, JsonObject tree, JsonArray nodes) {
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        JsonArray connections = tree.has("connections") && tree.get("connections").isJsonArray()
                ? tree.getAsJsonArray("connections")
                : new JsonArray();

        for (JsonElement element : connections) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject connection = element.getAsJsonObject();
            ResourceLocation from = ResourceLocation.tryParse(connection.get("from").getAsString());
            ResourceLocation to = ResourceLocation.tryParse(connection.get("to").getAsString());
            int[] start = positions.get(from);
            int[] end = positions.get(to);
            if (start != null && end != null) {
                drawLine(graphics, start[0], start[1], end[0], end[1], 0xFF756B5B);
            }
        }

        // First-tier nodes branch directly from the item in the center.
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject node = element.getAsJsonObject();
            JsonArray requirements = node.has("requirements") ? node.getAsJsonArray("requirements") : new JsonArray();
            boolean hasNodeParent = false;
            for (JsonElement requirement : requirements) {
                if (requirement.isJsonObject()
                        && "node_unlocked".equals(requirement.getAsJsonObject().get("type").getAsString())) {
                    hasNodeParent = true;
                    break;
                }
            }
            ResourceLocation id = nodeId(node);
            int[] point = positions.get(id);
            if (!hasNodeParent && point != null) {
                drawLine(graphics, graphCenterX, graphCenterY, point[0], point[1], 0xFF756B5B);
            }
        }
    }

    private void drawNodes(GuiGraphics graphics, JsonArray nodes, int mouseX, int mouseY) {
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject node = element.getAsJsonObject();
            ResourceLocation id = nodeId(node);
            int[] point = positions.get(id);
            if (point == null) {
                continue;
            }

            boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), id);
            String reason = getUnlockBlockReason(node);
            boolean unavailableChoice = "choice_locked".equals(reason);
            int rarity = rarityColor(node);
            int fill = unlocked ? 0xFF34413B : (unavailableChoice ? 0xFF382A29 : 0xFF292622);
            int border = id.equals(selectedNodeId) ? 0xFFE7D1A2 : (unlocked ? 0xFF8FB49A : rarity);

            graphics.fill(point[0] - NODE_SIZE / 2, point[1] - NODE_SIZE / 2,
                    point[0] + NODE_SIZE / 2, point[1] + NODE_SIZE / 2, fill);
            drawBorder(graphics, point[0] - NODE_SIZE / 2, point[1] - NODE_SIZE / 2,
                    NODE_SIZE, NODE_SIZE, border);
            graphics.renderItem(new ItemStack(unlocked ? Items.ENCHANTED_BOOK : Items.BOOK),
                    point[0] - 8, point[1] - 8);

            boolean hovered = Math.abs(mouseX - point[0]) <= NODE_SIZE / 2
                    && Math.abs(mouseY - point[1]) <= NODE_SIZE / 2;
            if (hovered || id.equals(selectedNodeId)) {
                Component label = Component.translatable(node.get("title").getAsString());
                graphics.drawCenteredString(font, label, point[0], point[1] + NODE_SIZE / 2 + 3, MAIN_TEXT);
            }
        }
    }

    private void drawCentralItem(GuiGraphics graphics) {
        int size = 50;
        int x = graphCenterX - size / 2;
        int y = graphCenterY - size / 2;
        graphics.fill(x, y, x + size, y + size, 0xFF302B24);
        drawBorder(graphics, x, y, size, size, 0xFF9A8B70);

        ItemStack display = getHeldItem().isEmpty() ? new ItemStack(Items.BOOK) : getHeldItem();
        graphics.renderItem(display, graphCenterX - 8, graphCenterY - 8);
        graphics.renderItemDecorations(font, display, graphCenterX - 8, graphCenterY - 8);
    }

    private void drawInfoPanel(GuiGraphics graphics, JsonArray nodes) {
        graphics.fill(infoX, panelY + 32, panelX + panelWidth - 9, panelY + panelHeight - 30, PANEL_INNER);
        graphics.fill(infoX, panelY + 32, infoX + 1, panelY + panelHeight - 30, BORDER);

        int x = infoX + 10;
        int y = panelY + 44;
        int textWidth = infoWidth - 28;
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.details"),
                x, y, MAIN_TEXT, false);
        y += 18;

        JsonObject node = findNode(nodes, selectedNodeId);
        if (node == null) {
            drawWrapped(graphics, Component.translatable("screen.imperio_enchantment_mastery.no_nodes"),
                    x, y, textWidth, MUTED_TEXT);
            return;
        }

        Component titleText = Component.translatable(node.get("title").getAsString());
        Component description = Component.translatable(node.get("description").getAsString());
        y = drawWrapped(graphics, titleText, x, y, textWidth, MAIN_TEXT) + 7;
        y = drawWrapped(graphics, description, x, y, textWidth, MUTED_TEXT) + 10;

        String kind = node.get("kind").getAsString();
        String rarity = node.has("rarity") ? node.get("rarity").getAsString() : kind;
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.rarity"),
                x, y, MUTED_TEXT, false);
        y += 12;
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.rarity." + rarity),
                x, y, rarityColor(node), false);
        y += 20;

        JsonObject cost = node.getAsJsonObject("cost");
        int requiredLevel = cost.get("mastery_level").getAsInt();
        long requiredXp = cost.get("mastery_xp").getAsLong();
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.cost_level", requiredLevel),
                x, y, MAIN_TEXT, false);
        y += 12;
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.cost_xp", requiredXp),
                x, y, MAIN_TEXT, false);
        y += 18;

        String reason = getUnlockBlockReason(node);
        boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), nodeId(node));
        if (unlocked) {
            drawWrapped(graphics, Component.translatable("screen.imperio_enchantment_mastery.node_unlocked"),
                    x, y, textWidth, 0xFF9BC7A5);
        } else if (reason != null) {
            drawWrapped(graphics, Component.translatable("screen.imperio_enchantment_mastery.block." + reason),
                    x, y, textWidth, 0xFFD58E83);
        } else {
            drawWrapped(graphics, Component.translatable("screen.imperio_enchantment_mastery.node_available"),
                    x, y, textWidth, 0xFF9BC7A5);
        }
        drawUnlockButton(graphics, reason == null && !unlocked, unlocked);
    }

    private void drawUnlockButton(GuiGraphics graphics, boolean available, boolean unlocked) {
        int x = infoX + 10;
        int y = panelY + panelHeight - 58;
        int w = infoWidth - 30;
        int h = 22;
        int background = unlocked ? 0xFF354139 : (available ? 0xFF554832 : 0xFF302D28);
        graphics.fill(x, y, x + w, y + h, background);
        drawBorder(graphics, x, y, w, h, available ? 0xFFB8A477 : BORDER);
        Component label = unlocked
                ? Component.translatable("screen.imperio_enchantment_mastery.node_unlocked")
                : Component.translatable("screen.imperio_enchantment_mastery.unlock");
        graphics.drawCenteredString(font, label, x + w / 2, y + 7,
                available ? MAIN_TEXT : MUTED_TEXT);
    }

    private String getUnlockBlockReason(JsonObject node) {
        ResourceLocation id = nodeId(node);
        ItemStack stack = getHeldItem();
        if (id != null && ItemMasteryData.hasUnlockedNode(stack, id)) {
            return "already";
        }

        JsonObject cost = node.getAsJsonObject("cost");
        if (ItemMasteryData.getLevel(stack) < cost.get("mastery_level").getAsInt()) {
            return "level";
        }
        if (ItemMasteryData.getExperience(stack) < cost.get("mastery_xp").getAsLong()) {
            return "xp";
        }

        String kind = node.get("kind").getAsString();
        if ("exclusive".equals(kind) || "special".equals(kind)) {
            ResourceLocation group = ResourceLocation.tryParse(node.get("choice_group").getAsString());
            String chosen = ItemMasteryData.getChosenChoice(stack, group);
            if (chosen != null && !chosen.equals(id.toString())) {
                return "choice_locked";
            }
        }

        JsonArray requirements = node.has("requirements") ? node.getAsJsonArray("requirements") : new JsonArray();
        for (JsonElement requirementElement : requirements) {
            if (!requirementElement.isJsonObject()) {
                return "requirement";
            }
            JsonObject requirement = requirementElement.getAsJsonObject();
            String type = requirement.get("type").getAsString();
            if ("node_unlocked".equals(type)) {
                ResourceLocation required = ResourceLocation.tryParse(requirement.get("node").getAsString());
                if (required == null || !ItemMasteryData.hasUnlockedNode(stack, required)) {
                    return "requirement";
                }
            } else if ("player_level".equals(type)) {
                Minecraft minecraft = Minecraft.getInstance();
                int requiredLevel = requirement.has("level") ? requirement.get("level").getAsInt() : 0;
                if (minecraft.player == null || minecraft.player.experienceLevel < requiredLevel) {
                    return "player_level";
                }
            } else {
                return "requirement";
            }
        }
        return null;
    }

    private int rarityColor(JsonObject node) {
        String rarity = node.has("rarity")
                ? node.get("rarity").getAsString()
                : node.get("kind").getAsString();
        return switch (rarity) {
            case "uncommon" -> 0xFF6EA8E8;
            case "rare", "exclusive" -> 0xFFB47CE0;
            case "epic" -> 0xFFC08BD8;
            case "legendary", "special" -> 0xFFE0B75D;
            default -> 0xFFB9B9B9;
        };
    }

    private int drawWrapped(GuiGraphics graphics, Component component, int x, int y,
                            int maxWidth, int color) {
        int startY = y;
        for (var line : font.split(component, Math.max(50, maxWidth))) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    private void drawFooter(GuiGraphics graphics) {
        int y = panelY + panelHeight - 18;
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.footer"),
                panelX + 11, y, MUTED_TEXT, false);

        int buttonX = panelX + panelWidth - 66;
        graphics.fill(buttonX, y - 4, buttonX + 54, y + 13, 0xFF3A342C);
        drawBorder(graphics, buttonX, y - 4, 54, 17, BORDER);
        graphics.drawCenteredString(font,
                Component.translatable("screen.imperio_enchantment_mastery.close"),
                buttonX + 27, y + 1, MAIN_TEXT);
    }

    private void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0);
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            graphics.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int twiceError = 2 * error;
            if (twiceError >= dy) {
                error += dy;
                x0 += sx;
            }
            if (twiceError <= dx) {
                error += dx;
                y0 += sy;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        calculateLayout();
        int footerY = panelY + panelHeight - 18;
        int closeX = panelX + panelWidth - 66;
        if (mouseX >= closeX && mouseX <= closeX + 54
                && mouseY >= footerY - 4 && mouseY <= footerY + 13) {
            onClose();
            return true;
        }

        int unlockX = infoX + 10;
        int unlockY = panelY + panelHeight - 58;
        int unlockW = infoWidth - 30;
        if (mouseX >= unlockX && mouseX <= unlockX + unlockW
                && mouseY >= unlockY && mouseY <= unlockY + 22) {
            JsonObject tree = getTreeDocument();
            JsonObject node = tree == null ? null : findNode(getNodes(tree), selectedNodeId);
            if (node != null && getUnlockBlockReason(node) == null) {
                ResourceLocation treeId = getTreeId();
                ResourceLocation nodeId = nodeId(node);
                if (treeId != null && nodeId != null) {
                    ImperioNetwork.requestUnlock(treeId, nodeId);
                }
            }
            return true;
        }

        JsonObject tree = getTreeDocument();
        if (tree != null) {
            for (Map.Entry<ResourceLocation, int[]> entry : buildPositions(getNodes(tree)).entrySet()) {
                int[] point = entry.getValue();
                if (Math.abs(mouseX - point[0]) <= NODE_SIZE / 2
                        && Math.abs(mouseY - point[1]) <= NODE_SIZE / 2) {
                    selectedNodeId = entry.getKey();
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
