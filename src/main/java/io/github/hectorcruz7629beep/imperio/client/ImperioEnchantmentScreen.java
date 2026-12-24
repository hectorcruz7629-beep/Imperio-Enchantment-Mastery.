package io.github.hectorcruz7629beep.imperio.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import io.github.hectorcruz7629beep.imperio.progression.EquipmentTags;
import io.github.hectorcruz7629beep.imperio.progression.ItemMasteryData;
import io.github.hectorcruz7629beep.imperio.progression.MaterialCosts;
import io.github.hectorcruz7629beep.imperio.enchantment.ApotheosisSupport;
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeClientCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Data-driven branching mastery tree. Node unlocks are always validated by the server. */
public final class ImperioEnchantmentScreen extends Screen {
    private static final int PANEL_BACKGROUND = 0xFF191817;
    private static final int PANEL_INNER = 0xFF24211D;
    private static final int PANEL_HEADER = 0xFF34302A;
    private static final int BORDER = 0xFF756B5B;
    private static final int MUTED_TEXT = 0xFFB7AC99;
    private static final int MAIN_TEXT = 0xFFE9E1D3;
    private static final int NODE_SIZE = 44;
    private static final ResourceLocation GUI_PANEL = new ResourceLocation("imperio", "textures/gui/enchantment_tree/tree_panel.png");
    private static final ResourceLocation GUI_MAP = new ResourceLocation("imperio", "textures/gui/enchantment_tree/map_background.png");
    private static final ResourceLocation GUI_HEADER = new ResourceLocation("imperio", "textures/gui/enchantment_tree/header.png");
    private static final ResourceLocation GUI_DETAILS = new ResourceLocation("imperio", "textures/gui/enchantment_tree/details_panel.png");
    private static final ResourceLocation GUI_FOOTER = new ResourceLocation("imperio", "textures/gui/enchantment_tree/footer.png");
    private static final ResourceLocation GUI_BUTTON_NORMAL = new ResourceLocation("imperio", "textures/gui/enchantment_tree/button_normal.png");
    private static final ResourceLocation GUI_BUTTON_DISABLED = new ResourceLocation("imperio", "textures/gui/enchantment_tree/button_disabled.png");
    private static final ResourceLocation GUI_HUB_SHADOW = new ResourceLocation("imperio", "textures/gui/enchantment_tree/hub/hub_shadow.png");
    private static final ResourceLocation GUI_HUB_RING = new ResourceLocation("imperio", "textures/gui/enchantment_tree/hub/hub_rune_ring.png");
    private static final ResourceLocation GUI_HUB_SOCKET = new ResourceLocation("imperio", "textures/gui/enchantment_tree/hub/hub_object_socket.png");
    private static final ResourceLocation GUI_CONNECTOR_ELBOW = new ResourceLocation("imperio", "textures/gui/enchantment_tree/connector_elbow.png");
    private static final ResourceLocation GUI_CONNECTOR_ACTIVE_ELBOW = new ResourceLocation("imperio", "textures/gui/enchantment_tree/connector_active_elbow.png");
    private static final ResourceLocation CHAIN_COPPER_H = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_copper_h.png");
    private static final ResourceLocation CHAIN_LOCKED_H = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_locked_h.png");
    private static final ResourceLocation CHAIN_ACTIVE_H = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_active_h.png");
    private static final ResourceLocation CHAIN_COPPER_V = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_copper_v.png");
    private static final ResourceLocation CHAIN_LOCKED_V = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_locked_v.png");
    private static final ResourceLocation CHAIN_ACTIVE_V = new ResourceLocation("imperio", "textures/gui/enchantment_tree/chains/line_active_v.png");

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
        ResourceLocation serverSelectedTree = SkillTreeClientCache.getActiveTreeId();
        if (serverSelectedTree != null) {
            return serverSelectedTree;
        }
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
        blitTexture(graphics, GUI_PANEL, panelX, panelY, panelWidth, panelHeight, 256, 256);
        drawBorder(graphics, panelX, panelY, panelWidth, panelHeight, BORDER);
        blitTexture(graphics, GUI_HEADER, panelX + 2, panelY + 2, panelWidth - 4, 28, 256, 28);
        graphics.drawString(font, title, panelX + 12, panelY + 10, MAIN_TEXT, false);
        drawDomainIndicator(graphics);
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
        int graphX = panelX + 8;
        int graphY = panelY + 48;
        int graphW = infoX - panelX - 18;
        int graphH = panelHeight - 80;
        blitTexture(graphics, GUI_MAP, graphX, graphY, graphW, graphH, 256, 256);
        drawInfoPanel(graphics, nodes);
        // Keep the tree inside its map viewport instead of letting connectors or
        // edge nodes spill into the details panel and footer.
        graphics.enableScissor(graphX, graphY, graphX + graphW, graphY + graphH);
        drawConnections(graphics, tree, nodes);
        drawBranchLabels(graphics, tree, nodes);
        drawCentralItem(graphics);
        drawNodes(graphics, nodes, mouseX, mouseY);
        graphics.disableScissor();
        drawFooter(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void calculateLayout() {
        panelWidth = Math.min(790, Math.max(300, width - 20));
        panelHeight = Math.min(440, Math.max(230, height - 20));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        infoWidth = Math.min(216, Math.max(154, panelWidth / 3));
        infoX = panelX + panelWidth - infoWidth - 10;
        int graphWidth = infoX - panelX - 20;
        int graphHeight = panelHeight - 104;
        graphCenterX = panelX + 10 + graphWidth / 2;
        graphCenterY = panelY + 59 + graphHeight / 2;
        // Keep the graph grid square. Independent X/Y scales distort branch angles
        // and squeeze vertically adjacent nodes into each other.
        int uniformScale = Math.max(38, Math.min(54, Math.min(graphWidth / 9, graphHeight / 7)));
        scaleX = uniformScale;
        scaleY = uniformScale;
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
            JsonObject fromNode = findNode(nodes, from);
            JsonObject toNode = findNode(nodes, to);
            if (start == null || end == null || fromNode == null || toNode == null) {
                continue;
            }

            boolean fromUnlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), from);
            boolean toUnlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), to);
            drawBranchConnection(graphics, start[0], start[1], end[0], end[1],
                    fromUnlocked && toUnlocked ? "active" : (fromUnlocked ? "copper" : "locked"));
        }

        // Unparented nodes are the visible roots of each branch and connect to the item socket.
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject node = element.getAsJsonObject();
            JsonArray requirements = node.has("requirements") ? node.getAsJsonArray("requirements") : new JsonArray();
            boolean hasNodeParent = false;
            for (JsonElement requirement : requirements) {
                if (requirement.isJsonObject()
                        && requirement.getAsJsonObject().has("type")
                        && "node_unlocked".equals(requirement.getAsJsonObject().get("type").getAsString())) {
                    hasNodeParent = true;
                    break;
                }
            }
            ResourceLocation id = nodeId(node);
            int[] point = positions.get(id);
            if (!hasNodeParent && point != null) {
                boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), id);
                drawBranchConnection(graphics, graphCenterX, graphCenterY, point[0], point[1],
                        unlocked ? "active" : "copper");
            }
        }
    }

    private void drawBranchConnection(
            GuiGraphics graphics,
            int x0,
            int y0,
            int x1,
            int y1,
            String state
    ) {
        int halfNode = NODE_SIZE / 2;
        if (Math.abs(x1 - x0) <= 8) {
            int direction = y1 >= y0 ? 1 : -1;
            int startY = y0 + direction * halfNode;
            int endY = y1 - direction * halfNode;
            drawChainVertical(graphics, x0, startY, endY, state);
            return;
        }
        if (Math.abs(y1 - y0) <= 8) {
            int direction = x1 >= x0 ? 1 : -1;
            int startX = x0 + direction * halfNode;
            int endX = x1 - direction * halfNode;
            drawChainHorizontal(graphics, startX, endX, y0, state);
            return;
        }

        // Route every diagonal graph edge through a right-angle junction.
        int verticalDirection = y1 >= y0 ? 1 : -1;
        int startY = y0 + verticalDirection * halfNode;
        int endY = y1 - verticalDirection * halfNode;
        int midY = startY + (endY - startY) / 2;
        drawChainVertical(graphics, x0, startY, midY, state);
        drawChainHorizontal(graphics, x0, x1, midY, state);
        drawChainVertical(graphics, x1, midY, endY, state);
        ResourceLocation elbow = "active".equals(state) ? GUI_CONNECTOR_ACTIVE_ELBOW : GUI_CONNECTOR_ELBOW;
        blitTexture(graphics, elbow, x0 - 8, midY - 8, 16, 16, 16, 16);
        blitTexture(graphics, elbow, x1 - 8, midY - 8, 16, 16, 16, 16);
    }

    private void drawChainHorizontal(GuiGraphics graphics, int x0, int x1, int y, String state) {
        int left = Math.min(x0, x1);
        int width = Math.abs(x1 - x0);
        if (width <= 0) return;
        ResourceLocation texture = "active".equals(state) ? CHAIN_ACTIVE_H
                : ("locked".equals(state) ? CHAIN_LOCKED_H : CHAIN_COPPER_H);
        for (int cursor = left; cursor < left + width; cursor += 12) {
            int segmentWidth = Math.min(12, left + width - cursor);
            graphics.blit(texture, cursor, y - 5, segmentWidth, 10,
                    0.0F, 0.0F, segmentWidth, 10, 12, 10);
        }
    }

    private void drawChainVertical(GuiGraphics graphics, int x, int y0, int y1, String state) {
        int top = Math.min(y0, y1);
        int height = Math.abs(y1 - y0);
        if (height <= 0) return;
        ResourceLocation texture = "active".equals(state) ? CHAIN_ACTIVE_V
                : ("locked".equals(state) ? CHAIN_LOCKED_V : CHAIN_COPPER_V);
        for (int cursor = top; cursor < top + height; cursor += 12) {
            int segmentHeight = Math.min(12, top + height - cursor);
            graphics.blit(texture, x - 5, cursor, 10, segmentHeight,
                    0.0F, 0.0F, 10, segmentHeight, 10, 12);
        }
    }

    private void drawBranchLabels(GuiGraphics graphics, JsonObject tree, JsonArray nodes) {
        if (!tree.has("branches") || !tree.get("branches").isJsonArray()) {
            return;
        }

        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        List<int[]> occupiedLabels = new ArrayList<>();
        int graphLeft = panelX + 8;
        int graphTop = panelY + 48;
        int graphRight = infoX - 10;
        int graphBottom = panelY + panelHeight - 32;
        int labelHeight = font.lineHeight;

        for (JsonElement element : tree.getAsJsonArray("branches")) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject branch = element.getAsJsonObject();
            if (!branch.has("root") || !branch.has("title")) {
                continue;
            }

            ResourceLocation root = ResourceLocation.tryParse(branch.get("root").getAsString());
            int[] point = positions.get(root);
            if (point == null) {
                continue;
            }

            Component label = Component.translatable(branch.get("title").getAsString());
            int labelWidth = font.width(label);
            int gap = 7;
            int halfNode = NODE_SIZE / 2;

            int[] above = new int[]{point[0] - labelWidth / 2, point[1] - halfNode - labelHeight - gap};
            int[] below = new int[]{point[0] - labelWidth / 2, point[1] + halfNode + gap};
            int[] left = new int[]{point[0] - halfNode - gap - labelWidth, point[1] - labelHeight / 2};
            int[] right = new int[]{point[0] + halfNode + gap, point[1] - labelHeight / 2};

            int dx = point[0] - graphCenterX;
            int dy = point[1] - graphCenterY;
            int[] inwardHorizontal = dx < 0 ? right : left;
            int[] outwardHorizontal = dx < 0 ? left : right;
            int[] inwardVertical = dy < 0 ? below : above;
            int[] outwardVertical = dy < 0 ? above : below;
            int[][] candidates = Math.abs(dx) >= Math.abs(dy)
                    ? new int[][]{inwardHorizontal, inwardVertical, outwardHorizontal, outwardVertical}
                    : new int[][]{inwardVertical, inwardHorizontal, outwardVertical, outwardHorizontal};

            int[] chosen = null;
            for (int[] candidate : candidates) {
                int x = candidate[0];
                int y = candidate[1];
                if (x < graphLeft + 4 || x + labelWidth > graphRight - 4
                        || y < graphTop + 4 || y + labelHeight > graphBottom - 4) {
                    continue;
                }

                boolean blocked = false;
                for (int[] occupied : occupiedLabels) {
                    if (rectanglesIntersect(x - 3, y - 2, labelWidth + 6, labelHeight + 4,
                            occupied[0], occupied[1], occupied[2], occupied[3])) {
                        blocked = true;
                        break;
                    }
                }
                if (blocked) {
                    continue;
                }

                // A label must not cover a different node or the central item socket.
                for (Map.Entry<ResourceLocation, int[]> entry : positions.entrySet()) {
                    if (entry.getKey().equals(root)) {
                        continue;
                    }
                    int[] other = entry.getValue();
                    if (rectanglesIntersect(x - 3, y - 2, labelWidth + 6, labelHeight + 4,
                            other[0] - halfNode - 3, other[1] - halfNode - 3,
                            NODE_SIZE + 6, NODE_SIZE + 6)) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked && rectanglesIntersect(x - 3, y - 2, labelWidth + 6, labelHeight + 4,
                        graphCenterX - 43, graphCenterY - 43, 86, 86)) {
                    blocked = true;
                }
                if (!blocked) {
                    chosen = candidate;
                    break;
                }
            }

            if (chosen != null) {
                int x = chosen[0];
                int y = chosen[1];
                graphics.fill(x - 3, y - 2, x + labelWidth + 3, y + labelHeight + 2, 0xCC15130F);
                graphics.fill(x - 3, y - 2, x + labelWidth + 3, y - 1, 0xFF756B5B);
                graphics.fill(x - 3, y + labelHeight + 1, x + labelWidth + 3, y + labelHeight + 2, 0xFF756B5B);
                graphics.drawString(font, label, x, y, 0xFFD5C5A5, false);
                occupiedLabels.add(new int[]{x - 3, y - 2, labelWidth + 6, labelHeight + 4});
            }
        }
    }

    private boolean rectanglesIntersect(int ax, int ay, int aw, int ah,
                                        int bx, int by, int bw, int bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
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
            boolean selected = id.equals(selectedNodeId);
            boolean hovered = Math.abs(mouseX - point[0]) <= NODE_SIZE / 2
                    && Math.abs(mouseY - point[1]) <= NODE_SIZE / 2;
            String rarity = getNodeFrameRarity(node);
            String state = (selected || hovered) ? "selected" : (unlocked ? "unlocked" : "locked");
            ResourceLocation frame = new ResourceLocation("imperio",
                    "textures/gui/enchantment_tree/nodes/node_" + rarity + "_" + state + "_44.png");
            blitTexture(graphics, frame, point[0] - NODE_SIZE / 2, point[1] - NODE_SIZE / 2,
                    NODE_SIZE, NODE_SIZE, 44, 44);

            // A real item icon sits inside each square frame.
            graphics.renderItem(new ItemStack(unlocked ? Items.ENCHANTED_BOOK : Items.BOOK),
                    point[0] - 8, point[1] - 8);

            if (hovered || selected) {
                Component label = Component.translatable(node.get("title").getAsString());
                graphics.drawCenteredString(font, label, point[0], point[1] + NODE_SIZE / 2 + 3,
                        selected ? MAIN_TEXT : MUTED_TEXT);
            }
        }
    }

    private String getNodeFrameRarity(JsonObject node) {
        String rarity = node.has("rarity") ? node.get("rarity").getAsString()
                : (node.has("kind") ? node.get("kind").getAsString() : "common");
        return switch (rarity) {
            case "rare" -> "rare";
            case "epic" -> "epic";
            case "legendary", "special" -> "legendary";
            default -> "normal";
        };
    }

    private void drawCentralItem(GuiGraphics graphics) {
        int size = 64;
        int x = graphCenterX - size / 2;
        int y = graphCenterY - size / 2;
        blitTexture(graphics, GUI_HUB_SHADOW, x - 4, y - 4, 72, 72, 96, 96);
        blitTexture(graphics, GUI_HUB_RING, x - 8, y - 8, 80, 80, 128, 128);
        blitTexture(graphics, GUI_HUB_SOCKET, x, y, size, size, 64, 64);

        ItemStack display = getHeldItem().isEmpty() ? new ItemStack(Items.BOOK) : getHeldItem();
        graphics.renderItem(display, graphCenterX - 8, graphCenterY - 8);
        graphics.renderItemDecorations(font, display, graphCenterX - 8, graphCenterY - 8);
    }

    private void drawInfoPanel(GuiGraphics graphics, JsonArray nodes) {
        int detailHeight = panelHeight - 62;
        blitTexture(graphics, GUI_DETAILS, infoX, panelY + 32, infoWidth, detailHeight, 128, 256);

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
        y = drawWrapped(graphics, titleText, x, y, textWidth, MAIN_TEXT) + 5;
        y = drawWrapped(graphics, description, x, y, textWidth, MUTED_TEXT) + 8;

        String rarity = node.has("rarity") ? node.get("rarity").getAsString() : node.get("kind").getAsString();
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.rarity"),
                x, y, MUTED_TEXT, false);
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.rarity." + rarity),
                x + 44, y, rarityColor(node), false);
        y += 16;

        boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), nodeId(node));
        if (node.has("enchantment")) {
            ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
            Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
            if (enchantment != null) {
                int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
                int allowedLevel = ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId);
                int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
                int maximum = ApotheosisSupport.getMaxLevel(enchantment);
                graphics.drawString(font,
                        Component.translatable("screen.imperio_enchantment_mastery.rank",
                                Math.max(allowedLevel, actualLevel), maximum),
                        x, y, MAIN_TEXT, false);
                y += 13;
                graphics.drawString(font,
                        Component.translatable("screen.imperio_enchantment_mastery.applied_rank", actualLevel),
                        x, y, MUTED_TEXT, false);
                y += 17;
            }
        } else if (unlocked) {
            graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.milestone_complete"),
                    x, y, 0xFF9BC7A5, false);
            y += 17;
        }

        String reason = getUnlockBlockReason(node);
        JsonArray materials = getCurrentMaterialCost(node);
        boolean hasMaterials = reason == null || !"materials".equals(reason);
        if (!materials.isEmpty()) {
            graphics.drawString(font,
                    Component.translatable(unlocked
                            ? "screen.imperio_enchantment_mastery.next_upgrade_cost"
                            : "screen.imperio_enchantment_mastery.unlock_cost"),
                    x, y, MUTED_TEXT, false);
            y += 13;
            y = drawMaterialCosts(graphics, materials, x, y, textWidth);
        }

        JsonArray applicationMaterials = getNextBookApplicationCost(node);
        if (!applicationMaterials.isEmpty() && y < panelY + panelHeight - 118) {
            graphics.drawString(font,
                    Component.translatable("screen.imperio_enchantment_mastery.book_cost"),
                    x, y + 2, MUTED_TEXT, false);
            y = drawMaterialCosts(graphics, applicationMaterials, x, y + 15, textWidth);
        }

        if (unlocked && reason == null) {
            drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.node_unlocked"),
                    x, y + 2, textWidth, 0xFF9BC7A5);
        } else if (reason != null) {
            drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.block." + reason),
                    x, y + 2, textWidth, 0xFFD58E83);
        } else {
            drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.node_available"),
                    x, y + 2, textWidth, 0xFF9BC7A5);
        }
        drawUnlockButton(graphics, reason == null, unlocked, node);
    }

    private int drawMaterialCosts(GuiGraphics graphics, JsonArray materials, int x, int y, int textWidth) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return y;
        }
        for (MaterialCosts.Requirement requirement : MaterialCosts.read(materials)) {
            if (y > panelY + panelHeight - 94) {
                break;
            }
            ItemStack icon = new ItemStack(requirement.item());
            int available = minecraft.player.getInventory().countItem(requirement.item());
            int color = available >= requirement.count() ? MAIN_TEXT : 0xFFD58E83;
            graphics.renderItem(icon, x, y - 2);
            String label = icon.getHoverName().getString();
            String text = label + " " + available + "/" + requirement.count();
            if (font.width(text) > textWidth - 24) {
                text = font.plainSubstrByWidth(text, Math.max(30, textWidth - 24));
            }
            graphics.drawString(font, text, x + 22, y + 3, color, false);
            y += 18;
        }
        return y;
    }

    private JsonArray getCurrentMaterialCost(JsonObject node) {
        boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), nodeId(node));
        if (!unlocked) {
            JsonObject cost = node.has("cost") && node.get("cost").isJsonObject()
                    ? node.getAsJsonObject("cost") : new JsonObject();
            return cost.has("materials") && cost.get("materials").isJsonArray()
                    ? cost.getAsJsonArray("materials") : new JsonArray();
        }

        if (!node.has("enchantment")) {
            return new JsonArray();
        }
        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return new JsonArray();
        }
        int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
        int currentLevel = Math.max(actualLevel, ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId));
        int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
        int maximum = ApotheosisSupport.getMaxLevel(enchantment);
        int nextLevel = currentLevel + 1;
        if (nextLevel > maximum) {
            return new JsonArray();
        }

        if (node.has("upgrade_costs") && node.get("upgrade_costs").isJsonArray()) {
            for (JsonElement element : node.getAsJsonArray("upgrade_costs")) {
                if (element.isJsonObject()) {
                    JsonObject entry = element.getAsJsonObject();
                    if (entry.has("level") && entry.get("level").getAsInt() == nextLevel
                            && entry.has("materials") && entry.get("materials").isJsonArray()) {
                        return entry.getAsJsonArray("materials");
                    }
                }
            }
        }
        return MaterialCosts.defaultUpgradeCost(nextLevel);
    }

    private JsonArray getNextBookApplicationCost(JsonObject node) {
        if (!node.has("enchantment")) {
            return new JsonArray();
        }
        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return new JsonArray();
        }
        int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
        int targetLevel = actualLevel <= 0 ? 1 : actualLevel + 1;
        int maximum = ApotheosisSupport.getMaxLevel(enchantment);
        if (targetLevel > maximum) {
            return new JsonArray();
        }
        if (node.has("application_costs") && node.get("application_costs").isJsonArray()) {
            for (JsonElement element : node.getAsJsonArray("application_costs")) {
                if (element.isJsonObject()) {
                    JsonObject entry = element.getAsJsonObject();
                    if (entry.has("level") && entry.get("level").getAsInt() == targetLevel
                            && entry.has("materials") && entry.get("materials").isJsonArray()) {
                        return entry.getAsJsonArray("materials");
                    }
                }
            }
        }
        return MaterialCosts.defaultUpgradeCost(targetLevel);
    }

    private void drawUnlockButton(GuiGraphics graphics, boolean available, boolean unlocked, JsonObject node) {
        int x = infoX + 10;
        int y = panelY + panelHeight - 58;
        int w = infoWidth - 30;
        int h = 22;
        int background = unlocked ? 0xFF354139 : (available ? 0xFF554832 : 0xFF302D28);
        blitTexture(graphics, available ? GUI_BUTTON_NORMAL : GUI_BUTTON_DISABLED,
                x, y, w, h, 256, 32);
        graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, background & 0x99FFFFFF);
        drawBorder(graphics, x, y, w, h, available ? 0xFFB8A477 : BORDER);
        boolean milestoneComplete = unlocked && !node.has("enchantment");
        Component label = milestoneComplete
                ? Component.translatable("screen.imperio_enchantment_mastery.milestone_complete")
                : Component.translatable(unlocked
                    ? "screen.imperio_enchantment_mastery.upgrade"
                    : "screen.imperio_enchantment_mastery.unlock");
        graphics.drawCenteredString(font, label, x + w / 2, y + 7,
                available ? MAIN_TEXT : MUTED_TEXT);
    }

    private String getUnlockBlockReason(JsonObject node) {
        ResourceLocation id = nodeId(node);
        ItemStack stack = getHeldItem();
        boolean unlocked = id != null && ItemMasteryData.hasUnlockedNode(stack, id);

        if (unlocked) {
            if (!node.has("enchantment")) {
                return "maxed";
            }
            ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
            Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
            if (enchantment == null) {
                return "maxed";
            }
            int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
            int currentLevel = Math.max(actualLevel, ItemMasteryData.getEnchantmentCap(stack, enchantmentId));
            int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
            int maximum = ApotheosisSupport.getMaxLevel(enchantment);
            if (currentLevel >= maximum) {
                return "maxed";
            }
        } else if ("exclusive".equals(node.get("kind").getAsString())
                || "special".equals(node.get("kind").getAsString())) {
            ResourceLocation group = ResourceLocation.tryParse(node.get("choice_group").getAsString());
            String chosen = ItemMasteryData.getChosenChoice(stack, group);
            if (chosen != null && !chosen.equals(id.toString())) {
                return "choice_locked";
            }
        }

        if (!unlocked) {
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
                } else if ("node_unlocked_any".equals(type)) {
                    JsonArray alternatives = requirement.getAsJsonArray("nodes");
                    boolean anyUnlocked = false;
                    for (JsonElement alternative : alternatives) {
                        ResourceLocation required = ResourceLocation.tryParse(alternative.getAsString());
                        if (required != null && ItemMasteryData.hasUnlockedNode(stack, required)) {
                            anyUnlocked = true;
                            break;
                        }
                    }
                    if (!anyUnlocked) {
                        return "requirement";
                    }
                } else if ("player_level".equals(type)) {
                    Minecraft minecraft = Minecraft.getInstance();
                    int requiredLevel = requirement.has("level") ? requirement.get("level").getAsInt() : 0;
                    if (minecraft.player == null || minecraft.player.experienceLevel < requiredLevel) {
                        return "player_level";
                    }
                } else if ("item".equals(type)) {
                    ResourceLocation itemId = ResourceLocation.tryParse(requirement.get("item").getAsString());
                    if (itemId == null || !itemId.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()))) {
                        return "requirement";
                    }
                } else if ("item_tag".equals(type)) {
                    ResourceLocation tagId = ResourceLocation.tryParse(requirement.get("tag").getAsString());
                    if (tagId == null || !stack.is(TagKey.create(Registries.ITEM, tagId))) {
                        return "requirement";
                    }
                } else {
                    // Boss and world-flag gates are intentionally server-managed.
                    return "requirement";
                }
            }
        }

        JsonArray cost = getCurrentMaterialCost(node);
        if (!MaterialCosts.hasMaterials(Minecraft.getInstance().player, cost)) {
            return "materials";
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

    /** Small informational indicator only; domain never gates material progression. */
    private void drawDomainIndicator(GuiGraphics graphics) {
        ItemStack stack = getHeldItem();
        int level = ItemMasteryData.getLevel(stack);
        long experience = ItemMasteryData.getExperience(stack);
        long required = Math.max(1L, ItemMasteryData.getExperienceRequiredForNextLevel(stack));
        float progress = Math.max(0.0F, Math.min(1.0F, experience / (float) required));

        int x = panelX + panelWidth - 158;
        int y = panelY + 8;
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.domain", level),
                x, y + 2, MUTED_TEXT, false);
        int barX = x + 68;
        int barWidth = 78;
        graphics.fill(barX, y + 4, barX + barWidth, y + 11, 0xFF171614);
        if (progress > 0.0F) {
            graphics.fill(barX, y + 4, barX + Math.max(1, Math.round(barWidth * progress)),
                    y + 11, 0xFFB58A50);
        }
    }

    private void drawFooter(GuiGraphics graphics) {
        int y = panelY + panelHeight - 18;
        blitTexture(graphics, GUI_FOOTER, panelX + 2, panelY + panelHeight - 28,
                panelWidth - 4, 26, 256, 26);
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

    private void blitTexture(
            GuiGraphics graphics,
            ResourceLocation texture,
            int x,
            int y,
            int width,
            int height,
            int textureWidth,
            int textureHeight
    ) {
        graphics.blit(texture, x, y, width, height,
                0.0F, 0.0F, textureWidth, textureHeight, textureWidth, textureHeight);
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
    public void onClose() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.player.containerMenu instanceof net.minecraft.world.inventory.EnchantmentMenu) {
            minecraft.player.closeContainer();
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
