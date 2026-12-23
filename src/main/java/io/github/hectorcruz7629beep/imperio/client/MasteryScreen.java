package io.github.hectorcruz7629beep.imperio.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.hectorcruz7629beep.imperio.menu.MasteryMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Renders the tree definitions synchronized from the active server datapacks. */
public final class MasteryScreen extends AbstractContainerScreen<MasteryMenu> {
    private static final int BG = 0xFF0B0D14, PANEL = 0xFF191C28, BORDER = 0xFF626477;
    private static final int TEXT = 0xFFE9E9F2, MUTED = 0xFFA5A8BA, PURPLE = 0xFFC28AFF;
    private static final int BLUE = 0xFF70BDE8, GOLD = 0xFFE5B45E;
    private final List<JsonObject> trees = new ArrayList<>();
    private final List<Hit> tabs = new ArrayList<>();
    private final List<NodeHit> nodeHits = new ArrayList<>();
    private int selectedTree;
    private int firstTab;
    private String selectedNode;
    private Hit previous = new Hit(0, 0, 0, 0), next = new Hit(0, 0, 0, 0), close = new Hit(0, 0, 0, 0);

    public MasteryScreen(MasteryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 0;
        imageHeight = 0;
        titleLabelY = 10000;
        inventoryLabelY = 10000;
        readTrees(menu.treeJson());
    }

    @Override public boolean isPauseScreen() { return false; }

    private void readTrees(String json) {
        try {
            JsonArray array = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("trees");
            if (array != null) for (JsonElement value : array) if (value.isJsonObject()) trees.add(value.getAsJsonObject());
            trees.sort((a, b) -> str(a, "id", "").compareTo(str(b, "id", "")));
            if (!trees.isEmpty()) selectedNode = firstNode(trees.get(0));
        } catch (RuntimeException ignored) {
            trees.clear();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(0, 0, width, height, BG);
        for (int y = 0; y < height; y += 32) for (int x = 0; x < width; x += 32)
            if (((x / 32) + (y / 32)) % 2 == 0)
                g.fill(x, y, Math.min(width, x + 32), Math.min(height, y + 32), 0xFF10131C);

        panel(g, 12, 10, width - 24, 48, PURPLE);
        Component title = Component.translatable("screen.imperio_enchantment_mastery.title");
        Component subtitle = Component.translatable("screen.imperio_enchantment_mastery.subtitle");
        g.drawString(font, title, (width - font.width(title)) / 2, 15, TEXT, false);
        g.drawString(font, subtitle, (width - font.width(subtitle)) / 2, 36, MUTED, false);

        Layout l = layout();
        panel(g, l.tx, l.py, l.tw, l.ph, PURPLE);
        panel(g, l.dx, l.py, l.dw, l.ph, BLUE);

        if (trees.isEmpty()) {
            Component empty = Component.literal("No hay ramas cargadas");
            g.drawString(font, empty, l.tx + (l.tw - font.width(empty)) / 2, l.py + 125, TEXT, false);
            wrap(g, "Activa un datapack con archivos en data/<namespace>/imperio/skill_trees/",
                    l.tx + 30, l.py + 151, l.tw - 60, MUTED, 3);
        } else {
            drawTabs(g, l, mouseX, mouseY);
            drawTree(g, l, mouseX, mouseY);
            drawDetails(g, l);
        }

        int fy = height - 32;
        panel(g, 12, fy, width - 24, 24, PURPLE);
        Component instructions = Component.translatable("screen.imperio_enchantment_mastery.footer");
        g.drawString(font, instructions, 24, fy + 8, TEXT, false);
        close = new Hit(width - 96, fy + 2, 76, 19);
        g.fill(close.x, close.y, close.x + close.w, close.y + close.h,
                close.contains(mouseX, mouseY) ? 0xFF5A426E : 0xFF302A3C);
        g.fill(close.x, close.y, close.x + close.w, close.y + 1, PURPLE);
        Component closeText = Component.translatable("gui.imperio_enchantment_mastery.close");
        g.drawString(font, closeText, close.x + (close.w - font.width(closeText)) / 2,
                close.y + 5, TEXT, false);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) { }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) { }

    private void drawTabs(GuiGraphics g, Layout l, int mx, int my) {
        tabs.clear();
        int y = l.py + 10, visible = Math.min(6, trees.size()), gap = 5;
        previous = new Hit(l.tx + 12, y + 11, 19, 19);
        next = new Hit(l.tx + l.tw - 31, y + 11, 19, 19);
        arrow(g, previous, "‹", mx, my);
        arrow(g, next, "›", mx, my);
        int left = previous.x + previous.w + 6, right = next.x - 6;
        int tabW = Math.max(52, (right - left - gap * (visible - 1)) / Math.max(1, visible));
        for (int i = 0; i < visible; i++) {
            int treeIndex = firstTab + i;
            if (treeIndex >= trees.size()) break;
            JsonObject tree = trees.get(treeIndex);
            int x = left + i * (tabW + gap);
            Hit hit = new Hit(x, y, tabW, 42);
            tabs.add(hit);
            boolean active = treeIndex == selectedTree;
            boolean hover = hit.contains(mx, my);
            g.fill(x, y, x + tabW, y + 42, active ? PURPLE : hover ? 0xFF85879A : BORDER);
            g.fill(x + 1, y + 1, x + tabW - 1, y + 41, active ? 0xFF382746 : 0xFF202431);
            Component label = Component.translatable(str(tree, "title", str(tree, "id", "Rama")));
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(label, tabW - 8);
            if (!lines.isEmpty()) g.drawString(font, lines.get(0),
                    x + (tabW - font.width(lines.get(0))) / 2, y + 7, active ? 0xFFF0DFFF : TEXT, false);
            String category = str(tree, "category", "");
            g.drawString(font, category, x + Math.max(4, (tabW - font.width(category)) / 2),
                    y + 27, active ? PURPLE : MUTED, false);
        }
        g.drawString(font, (selectedTree + 1) + " / " + trees.size() + " ramas",
                l.tx + 14, y + 50, MUTED, false);
        g.fill(l.tx + 14, y + 64, l.tx + l.tw - 14, y + 65, 0xFF444757);
    }

    private void drawTree(GuiGraphics g, Layout l, int mx, int my) {
        nodeHits.clear();
        JsonObject tree = trees.get(selectedTree);
        JsonArray nodes = tree.getAsJsonArray("nodes");
        JsonArray edges = tree.getAsJsonArray("connections");
        if (nodes == null || nodes.isEmpty()) return;

        int left = l.tx + 28, right = l.tx + l.tw - 28;
        int top = l.py + 93, bottom = l.py + l.ph - 22;
        int center = (left + right) / 2;
        int minX = 0, maxX = 0, minY = 0, maxY = 0;
        for (JsonElement e : nodes) if (e.isJsonObject()) {
            JsonObject p = e.getAsJsonObject().getAsJsonObject("position");
            if (p != null) { int px = integer(p, "x", 0), py = integer(p, "y", 0);
                minX = Math.min(minX, px); maxX = Math.max(maxX, px);
                minY = Math.min(minY, py); maxY = Math.max(maxY, py); }
        }
        double sx = maxX == minX ? 0 : Math.min(118, (right - left - 92.0) / (maxX - minX));
        double sy = maxY == minY ? 0 : Math.min(94, (bottom - top - 74.0) / (maxY - minY));
        double middleX = (minX + maxX) / 2.0;
        Map<String, Point> points = new HashMap<>();
        for (JsonElement e : nodes) if (e.isJsonObject()) {
            JsonObject n = e.getAsJsonObject(), p = n.getAsJsonObject("position");
            if (p == null) continue;
            points.put(str(n, "id", ""), new Point(
                    (int) Math.round(center + (integer(p, "x", 0) - middleX) * sx),
                    (int) Math.round(top + 24 + (integer(p, "y", 0) - minY) * sy)));
        }
        if (edges != null) for (JsonElement e : edges) if (e.isJsonObject()) {
            JsonObject edge = e.getAsJsonObject();
            Point a = points.get(str(edge, "from", "")), b = points.get(str(edge, "to", ""));
            if (a != null && b != null) line(g, a.x, a.y, b.x, b.y, BLUE);
        }
        for (JsonElement e : nodes) if (e.isJsonObject()) {
            JsonObject node = e.getAsJsonObject();
            String id = str(node, "id", "");
            Point point = points.get(id);
            if (point == null) continue;
            int size = 42, x = point.x - size / 2, y = point.y - size / 2;
            Hit hit = new Hit(x - 4, y - 4, size + 8, size + 30);
            nodeHits.add(new NodeHit(id, hit));
            drawNode(g, node, x, y, size, id.equals(selectedNode), hit.contains(mx, my));
            label(g, str(node, "title", id), point.x, point.y + size / 2 + 5, id.equals(selectedNode));
        }
    }

    private void drawNode(GuiGraphics g, JsonObject node, int x, int y, int size, boolean selected, boolean hover) {
        String kind = str(node, "kind", "normal");
        int accent = kind.equals("special") ? PURPLE : kind.equals("exclusive") ? GOLD : BLUE;
        if (selected) { g.fill(x - 5, y - 5, x + size + 5, y + size + 5, PURPLE);
            g.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xFF3B294E); }
        else if (hover) g.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xFFD8D9E4);
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF070910);
        g.fill(x, y, x + size, y + size, accent);
        g.fill(x + 3, y + 3, x + size - 3, y + size - 3, 0xFF202431);
        drawIcon(g, str(node, "icon", "minecraft:enchanted_book"), x + 13, y + 13);
        g.fill(x + 4, y + size - 4, x + size - 4, y + size - 2, accent);
    }

    private void drawIcon(GuiGraphics g, String rawId, int x, int y) {
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        if (id == null) { g.renderItem(new ItemStack(Items.ENCHANTED_BOOK), x, y); return; }
        String path = id.getPath();
        if (path.startsWith("textures/item/") && path.endsWith(".png"))
            path = path.substring(14, path.length() - 4);
        else if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
        ResourceLocation itemId = new ResourceLocation(id.getNamespace(), path);
        var item = ForgeRegistries.ITEMS.getValue(itemId);
        g.renderItem(item == null || item == Items.AIR
                ? new ItemStack(Items.ENCHANTED_BOOK) : new ItemStack(item), x, y);
    }

    private void label(GuiGraphics g, String key, int center, int y, boolean selected) {
        Component title = Component.translatable(key);
        int w = Math.min(132, Math.max(86, font.width(title) + 16));
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(title, w - 8);
        int shown = Math.min(2, lines.size()), h = 4 + shown * (font.lineHeight + 1), x = center - w / 2;
        g.fill(x, y, x + w, y + h, 0xFF0B0D14);
        g.fill(x, y, x + w, y + 1, selected ? PURPLE : BORDER);
        for (int i = 0; i < shown; i++) g.drawString(font, lines.get(i),
                center - font.width(lines.get(i)) / 2, y + 3 + i * (font.lineHeight + 1),
                selected ? 0xFFEEDCFF : TEXT, false);
    }

    private void drawDetails(GuiGraphics g, Layout l) {
        int x = l.dx + 14, y = l.py + 16, max = l.dw - 32;
        g.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.details"), x, y, MUTED, false);
        y += 25;
        JsonObject node = selectedNode();
        if (node == null) { wrap(g, "Selecciona un nodo para consultar sus datos.", x, y, max, TEXT, 3); return; }

        y = wrap(g, Component.translatable(str(node, "title", "Nodo")).getString(), x, y, max, TEXT, 3) + 8;
        String kind = str(node, "kind", "normal");
        int accent = kind.equals("special") ? PURPLE : kind.equals("exclusive") ? GOLD : BLUE;
        g.fill(x, y, x + Math.min(max, 150), y + 18, 0xFF10131C);
        g.fill(x, y, x + 3, y + 18, accent);
        g.drawString(font, kind.toUpperCase() + " · DATAPACK", x + 9, y + 5, accent, false);
        y += 30;

        String desc = str(node, "description", "");
        if (!desc.isEmpty()) y = wrap(g, Component.translatable(desc).getString(), x, y, max, TEXT, 6) + 10;
        g.fill(x, y, x + max, y + 1, 0xFF444757);
        y += 11;
        g.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.progression"), x, y, PURPLE, false);
        y += 18;

        JsonObject cost = obj(node, "cost");
        if (cost != null) { y = row(g, x, y, max, "XP", Integer.toString(integer(cost, "mastery_xp", 0)));
            y = row(g, x, y, max, "Dominio", Integer.toString(integer(cost, "mastery_level", 0))); }

        JsonArray reqs = arr(node, "requirements");
        if (reqs != null && !reqs.isEmpty()) {
            y += 4; g.drawString(font, "REQUISITOS", x, y, GOLD, false); y += 15;
            for (int i = 0; i < Math.min(4, reqs.size()); i++) if (reqs.get(i).isJsonObject()) {
                JsonObject r = reqs.get(i).getAsJsonObject();
                y = wrap(g, str(r, "type", "requisito") + ": " + requirementValue(r), x + 3, y, max - 3, MUTED, 2) + 3;
            }
        }
        JsonArray effects = arr(node, "effects");
        if (effects != null && !effects.isEmpty()) {
            y += 4; g.drawString(font, "EFECTOS", x, y, BLUE, false); y += 15;
            for (int i = 0; i < Math.min(4, effects.size()); i++) if (effects.get(i).isJsonObject()) {
                JsonObject effect = effects.get(i).getAsJsonObject();
                String text = str(effect, "type", "efecto");
                if (effect.has("enchantment")) text += ": " + str(effect, "enchantment", "") + " " + integer(effect, "level", 1);
                if (effect.has("ability")) text += ": " + str(effect, "ability", "");
                y = wrap(g, text, x + 3, y, max - 3, MUTED, 2) + 3;
            }
        }

        int noteY = l.py + l.ph - 58;
        g.fill(x - 4, noteY, x + max, noteY + 42, 0xFF232034);
        g.fill(x - 4, noteY, x - 1, noteY + 42, PURPLE);
        wrap(g, "Esta rama se leyó del datapack activo. Los desbloqueos se validarán en el servidor.",
                x + 4, noteY + 7, max - 12, 0xFFDCCBEF, 3);
    }

    private JsonObject selectedNode() {
        if (trees.isEmpty()) return null;
        JsonArray nodes = arr(trees.get(selectedTree), "nodes");
        if (nodes == null || nodes.isEmpty()) return null;
        if (selectedNode == null) selectedNode = firstNode(trees.get(selectedTree));
        for (JsonElement e : nodes) if (e.isJsonObject() && str(e.getAsJsonObject(), "id", "").equals(selectedNode))
            return e.getAsJsonObject();
        return nodes.get(0).isJsonObject() ? nodes.get(0).getAsJsonObject() : null;
    }

    private String firstNode(JsonObject tree) {
        JsonArray nodes = arr(tree, "nodes");
        return nodes == null || nodes.isEmpty() || !nodes.get(0).isJsonObject()
                ? null : str(nodes.get(0).getAsJsonObject(), "id", null);
    }

    private void drawEmptyTabsHint(GuiGraphics g, Layout l) { }

    private void arrow(GuiGraphics g, Hit hit, String glyph, int mx, int my) {
        g.fill(hit.x, hit.y, hit.x + hit.w, hit.y + hit.h,
                hit.contains(mx, my) ? 0xFF514064 : 0xFF292D3A);
        g.drawString(font, glyph, hit.x + (hit.w - font.width(glyph)) / 2, hit.y + 4, TEXT, false);
    }

    private int row(GuiGraphics g, int x, int y, int max, String label, String value) {
        g.drawString(font, label, x, y, MUTED, false);
        wrap(g, value, x + 92, y, Math.max(50, max - 92), TEXT, 1);
        return y + 15;
    }

    private int wrap(GuiGraphics g, String value, int x, int y, int max, int color, int maxLines) {
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(value), max);
        int count = Math.min(maxLines, lines.size());
        for (int i = 0; i < count; i++) g.drawString(font, lines.get(i), x, y + i * (font.lineHeight + 2), color, false);
        return y + count * (font.lineHeight + 2);
    }

    private void line(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps <= 0) return;
        for (int i = 0; i <= steps; i++) {
            int x = x1 + (x2 - x1) * i / steps, y = y1 + (y2 - y1) * i / steps;
            g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF080A11);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        g.fill(x, y, x + w, y + h, 0xFF05060B);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BORDER);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF10131C);
        g.fill(x + 5, y + 5, x + w - 5, y + h - 5, PANEL);
        g.fill(x + 5, y + 5, x + 8, y + h - 5, accent);
    }

    private int visibleTabs() { return Math.min(6, Math.max(1, trees.size())); }
    private String requirementValue(JsonObject r) {
        for (String key : List.of("node", "boss", "item", "tag", "flag", "level"))
            if (r.has(key)) return r.get(key).getAsString();
        return "";
    }
    private String str(JsonObject o, String k, String d) {
        return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : d;
    }
    private int integer(JsonObject o, String k, int d) {
        try { return o != null && o.has(k) ? o.get(k).getAsInt() : d; } catch (RuntimeException e) { return d; }
    }
    private JsonObject obj(JsonObject o, String k) { return o != null && o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : null; }
    private JsonArray arr(JsonObject o, String k) { return o != null && o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : null; }

    private Layout layout() {
        int py = 68, ph = Math.max(240, height - py - 44), aw = width - 24;
        int dw = Math.min(310, Math.max(220, aw / 3)), tx = 12, tw = aw - dw - 10;
        return new Layout(tx, tx + tw + 10, py, tw, dw, ph);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).contains(x, y)) {
                selectedTree = firstTab + i;
                selectedNode = firstNode(trees.get(selectedTree));
                return true;
            }
            if (previous.contains(x, y)) { firstTab = Math.max(0, firstTab - 1); return true; }
            if (next.contains(x, y)) { firstTab = Math.min(Math.max(0, trees.size() - visibleTabs()), firstTab + 1); return true; }
            for (NodeHit hit : nodeHits) if (hit.hit.contains(x, y)) { selectedNode = hit.id; return true; }
            if (close.contains(x, y)) { onClose(); return true; }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        Layout l = layout();
        if (!trees.isEmpty() && y >= l.py && y < l.py + 72) {
            selectedTree = Math.max(0, Math.min(trees.size() - 1, selectedTree + (delta < 0 ? 1 : -1)));
            firstTab = Math.max(0, Math.min(Math.max(0, trees.size() - visibleTabs()), selectedTree - visibleTabs() / 2));
            selectedNode = firstNode(trees.get(selectedTree));
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    private record Layout(int tx, int dx, int py, int tw, int dw, int ph) { }
    private record Point(int x, int y) { }
    private record Hit(int x, int y, int w, int h) {
        boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }
    private record NodeHit(String id, Hit hit) { }
}
