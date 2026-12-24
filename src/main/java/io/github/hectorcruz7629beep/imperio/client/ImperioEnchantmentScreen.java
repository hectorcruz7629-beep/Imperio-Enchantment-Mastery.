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
import net.minecraft.client.resources.language.I18n;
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
import io.github.hectorcruz7629beep.imperio.progression.SkillTreeProgression;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** Data-driven enchantment skill tree. The held item is the root; nodes represent enchantments and each branch shows its actual unlock path. Node unlocks are always validated by the server. */
public final class ImperioEnchantmentScreen extends Screen {
    private static final int PANEL_BACKGROUND = 0xFF191817;
    private static final int PANEL_INNER = 0xFF24211D;
    private static final int PANEL_HEADER = 0xFF34302A;
    private static final int BORDER = 0xFF756B5B;
    private static final int MUTED_TEXT = 0xFFB7AC99;
    private static final int MAIN_TEXT = 0xFFE9E1D3;
    private static final int NODE_SIZE = 28;
    // Keep connector endpoints aligned with the outermost node ring and arrow tip.
    private static final int NODE_RADIUS = NODE_SIZE / 2 + 3;
    private static final int CONNECTOR_ARROW_TIP = 3;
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
    private final List<RequirementLink> requirementLinks = new ArrayList<>();
    private ResourceLocation blockingNodeId;
    private Component blockingEnchantmentName;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int infoX;
    private int graphX;
    private int graphY;
    private int graphWidth;
    private int graphHeight;
    private int graphCenterX;
    private int graphCenterY;
    private int scaleX;
    private int scaleY;
    private int infoWidth;
    // Keep fractional datapack coordinates so close branches do not collapse onto
    // the same pixel row or column when a tree grows.
    private float minGridX;
    private float maxGridX;
    private float maxGridY;
    private int infoScrollOffset;
    private int infoContentHeight;

    // The skill-tree canvas has its own zoom and camera offset. The details
    // panel keeps its independent text scroll.
    private float treeZoom = 1.25F;
    private float treePanX;
    private float treePanY;
    private boolean draggingTree;
    private boolean draggingTreeScrollbar;

    private record RequirementLink(int xMin, int yMin, int xMax, int yMax, ResourceLocation target) {
    }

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

    private ResourceLocation findNodeForEnchantment(JsonArray nodes, ResourceLocation enchantmentId) {
        if (enchantmentId == null) {
            return null;
        }
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject candidate = element.getAsJsonObject();
            if (!candidate.has("enchantment")) continue;
            if (enchantmentId.toString().equals(candidate.get("enchantment").getAsString())) {
                return nodeId(candidate);
            }
        }
        return null;
    }

    private void focusNode(ResourceLocation target, JsonArray nodes) {
        int[] p = buildPositions(nodes).get(target);
        if (p != null) {
            treePanX += graphCenterX - p[0];
            treePanY += graphCenterY - p[1];
            clampTreePan();
        }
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

        // A vanilla-styled frame: warm stone panels, quiet copper trim and no
        // dependency on optional texture files from a separate resource pack.
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF11100E);
        graphics.fill(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + panelHeight - 2,
                PANEL_BACKGROUND);
        drawBorder(graphics, panelX, panelY, panelWidth, panelHeight, 0xFF85745A);
        graphics.fill(panelX + 3, panelY + 3, panelX + panelWidth - 3, panelY + 30, PANEL_HEADER);
        graphics.fill(panelX + 3, panelY + 30, panelX + panelWidth - 3, panelY + 31, 0xFF7A6141);

        graphics.drawString(font, title, panelX + 13, panelY + 9, MAIN_TEXT, false);
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.subtitle"),
                panelX + 13, panelY + 34, MUTED_TEXT, false);

        ResourceLocation currentTreeId = getTreeId();
        String categoryName = currentTreeId == null ? "—"
                : currentTreeId.getPath().replace('_', ' ').toUpperCase();
        Component categoryLabel = Component.literal(categoryName);
        if (currentTreeId != null) {
            String translationKey = "tree.imperio_enchantment_mastery." + currentTreeId.getPath() + ".title";
            if (I18n.exists(translationKey)) {
                categoryLabel = Component.translatable(translationKey);
            }
        }
        graphics.drawString(font, categoryLabel, panelX + panelWidth - 174, panelY + 10,
                0xFFE0C18B, false);
        ItemStack held = getHeldItem();
        if (!held.isEmpty()) {
            graphics.renderItem(held, panelX + panelWidth - 36, panelY + 7);
            graphics.renderItemDecorations(font, held, panelX + panelWidth - 36, panelY + 7);
        }

        JsonObject tree = getTreeDocument();
        graphics.fill(graphX, graphY, graphX + graphWidth, graphY + graphHeight, 0xFF1A1916);
        drawBorder(graphics, graphX, graphY, graphWidth, graphHeight, 0xFF51483B);
        drawMapGrid(graphics);
        drawTreeControls(graphics);

        if (tree == null) {
            ResourceLocation treeId = getTreeId();
            String status = SkillTreeClientCache.getStatus(treeId);
            String messageKey = switch (status) {
                case "unsupported_item" -> "screen.imperio_enchantment_mastery.unsupported_item";
                case "tree_missing" -> "screen.imperio_enchantment_mastery.tree_missing";
                case "invalid_data" -> "screen.imperio_enchantment_mastery.tree_invalid";
                default -> "screen.imperio_enchantment_mastery.tree_loading";
            };
            graphics.drawCenteredString(font, Component.translatable(messageKey),
                    graphCenterX, graphCenterY, MUTED_TEXT);
            drawInfoPanel(graphics, new JsonArray());
            drawTreeScrollbar(graphics);
            drawStatusLegend(graphics);
            drawFooter(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        JsonArray nodes = getNodes(tree);
        ensureSelectedNode(nodes);
        drawInfoPanel(graphics, nodes);

        graphics.enableScissor(graphX + 1, graphY + 1, graphX + graphWidth - 10, graphY + graphHeight - 1);
        constellation(graphics,nodes);
        drawNodes(graphics, nodes, mouseX, mouseY);
        drawCentralItem(graphics);
        graphics.disableScissor();
        drawTreeScrollbar(graphics);
        drawTreeControls(graphics);
        // The status key is an overlay: render it after wires, nodes and controls
        // so connector lines can never obscure its labels or color samples.
        drawStatusLegend(graphics);

        drawFooter(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void calculateLayout() {
        // Grow with the available GUI viewport so large trees and longer
        // enchantment descriptions have more room without overflowing smaller screens.
        panelWidth = Math.min(1440, Math.max(320, width - 24));
        panelHeight = Math.min(820, Math.max(230, height - 24));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        infoWidth = Math.min(340, Math.max(220, panelWidth / 3));
        infoX = panelX + panelWidth - infoWidth - 10;
        graphX = panelX + 12;
        graphY = panelY + 46;
        graphWidth = infoX - graphX - 10;
        graphHeight = panelHeight - 78;

        graphCenterX = graphX + graphWidth / 2;
        graphCenterY = graphY + graphHeight / 2;

        float minX = 0.0F;
        float maxX = 0.0F;
        float maxY = 0.0F;
        JsonArray nodes = getNodes(getTreeDocument());
        boolean found = false;
        for (JsonElement element : nodes) {
            if (!element.isJsonObject() || !element.getAsJsonObject().has("position")) continue;
            JsonObject pos = element.getAsJsonObject().getAsJsonObject("position");
            float x = pos.get("x").getAsFloat();
            float y = pos.get("y").getAsFloat();
            if (!found) {
                minX = x;
                maxX = x;
                found = true;
            } else {
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
            }
            maxY = Math.max(maxY, Math.abs(y));
        }
        minGridX = minX;

        int columns = Math.max(1, (int) Math.ceil(maxX - minX));
        int verticalRows = Math.max(1, (int) Math.ceil(maxY * 2.0F));
        int horizontalFit = Math.max(32,
                (graphWidth - 58 - NODE_RADIUS - 24) / columns);
        int verticalFit = Math.max(30,
                (graphHeight - NODE_SIZE - 30) / verticalRows);
        scaleX = Math.max(40, Math.min(52, horizontalFit));
        scaleY = Math.max(36, Math.min(38, verticalFit));
        maxGridX = maxX;
        maxGridY = maxY;
        clampTreePan();
    }

    private void drawMapGrid(GuiGraphics graphics) {
        graphics.fill(graphX+1,graphY+1,graphX+graphWidth-1,graphY+graphHeight-1,0xff091525);
        java.util.Random rng = new java.util.Random(731);
        for(int i=0;i<110;i++){
            int x=graphX+2+rng.nextInt(Math.max(1,graphWidth-5)), y=graphY+2+rng.nextInt(Math.max(1,graphHeight-5));
            graphics.fill(x,y,x+1,y+1,i%7==0?0xff8daec9:0xff314865);
        }
    }

    private final Map<ResourceLocation,double[]> chart=new java.util.LinkedHashMap<>();
    private final Map<ResourceLocation,ResourceLocation> parentOf=new java.util.HashMap<>();
    private String signature="";
    private int dot=6, preview=1, limit=1, browseY=-100;
    private ResourceLocation browsing;
    private double unit;
    private static final String[] FULL={"Sangre y sacrificio", "Ruptura y combos", "Caza y ejecución", "Ritmo y maestría", "Juramentos elementales", "Fortaleza y absorción", "Recuperación y resistencia", "Movimiento y agotamiento", "Represalia y pactos", "Percepción y sigilo", "Precisión y distancia", "Control y captura", "Volúmenes y rebotes", "Ritmo, movilidad y sustento", "Munición elemental", "Penetración y asedio", "Munición de asedio", "Control y captura", "Movilidad y recarga", "Apoyo y protección", "Dominio del abismo", "Caza marina", "Retorno y movilidad", "Defensa y dominio", "Tormenta y elementos", "Durabilidad y seguridad", "Velocidad y maniobra", "Combate aéreo", "Estelas elementales", "Sigilo y percepción", "Minería y vetas", "Tala y madera", "Excavación y hallazgos", "Agricultura y cosecha", "Pesca y recolección", "Maldiciones", "Dominio", "Otros"};
    private static final String[] TITLES={"Sangre", "Daño y combos", "Ejecución", "Ritmo", "Elementos", "Fortaleza", "Resistencia", "Movimiento", "Represalia", "Sigilo", "Precisión", "Control", "Rebotes", "Ritmo", "Elementos", "Asedio", "Munición", "Captura", "Recarga", "Apoyo", "Abismo", "Caza marina", "Retorno", "Defensa", "Tormenta", "Seguridad", "Maniobra", "Combate aéreo", "Estelas", "Sigilo", "Minería", "Tala", "Excavación", "Cultivos", "Recolección", "Maldiciones", "Dominio", "Otros"};
    private static final int[] COLORS={0xffe78989,0xffffbc73,0xff87d8ae,0xff89bcff,0xffc59bf6,0xff79d9de,0xffd2c293};
    private int ink(int k){return k==35?0xffc18aa9:COLORS[k%7];}
    private int theme(JsonObject n){
        return switch((getTreeId()==null?"":getTreeId().getPath())+"|"+nodeId(n)){
            case "fishing_rod|imperio_enchantment_mastery:tool/ench_unbreaking","fishing_rod|imperio_enchantment_mastery:tool/ench_mending","shears|imperio_enchantment_mastery:tool/ench_unbreaking","shears|imperio_enchantment_mastery:tool/ench_mending","hoe|imperio_enchantment_mastery:tool/ench_unbreaking","hoe|imperio_enchantment_mastery:tool/ench_mending","tool|imperio_enchantment_mastery:tool/ench_unbreaking","tool|imperio_enchantment_mastery:tool/ench_mending","shovel|imperio_enchantment_mastery:tool/ench_unbreaking","shovel|imperio_enchantment_mastery:tool/ench_mending","sword|imperio_enchantment_mastery:sword/ascension","pickaxe|imperio_enchantment_mastery:tool/ench_unbreaking","pickaxe|imperio_enchantment_mastery:tool/ench_mending" -> 36;
case "fishing_rod|imperio_enchantment_mastery:tool/ench_vanishing_curse","bow|imperio_enchantment_mastery:bow/ench_vanishing_curse","shears|imperio_enchantment_mastery:tool/ench_vanishing_curse","hoe|imperio_enchantment_mastery:tool/ench_vanishing_curse","tool|imperio_enchantment_mastery:tool/ench_vanishing_curse","armor|imperio_enchantment_mastery:armor/ench_vanishing_curse","armor|imperio_enchantment_mastery:armor/ench_binding_curse","crossbow|imperio_enchantment_mastery:crossbow/ench_vanishing_curse","trident|imperio_enchantment_mastery:trident/ench_vanishing_curse","shovel|imperio_enchantment_mastery:tool/ench_vanishing_curse","sword|imperio_enchantment_mastery:sword/ench_vanishing_curse","pickaxe|imperio_enchantment_mastery:tool/ench_vanishing_curse","axe|imperio_enchantment_mastery:tool/ench_vanishing_curse","elytra|imperio_enchantment_mastery:elytra/ench_vanishing_curse" -> 35;
case "fishing_rod|imperio_enchantment_mastery:tool/ench_luck_of_the_sea","fishing_rod|imperio_enchantment_mastery:tool/ench_lure","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_void_fisher","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_hunter_hook","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_drowned_patience","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_grateful_steel","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_bonfire_temper","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_soul_pocket","fishing_rod|imperio_enchantment_mastery:fishing_rod/catalog_cursed_greed","shears|imperio_enchantment_mastery:tool/ench_efficiency","shears|imperio_enchantment_mastery:shears/catalog_generous_shearing","shears|imperio_enchantment_mastery:shears/catalog_herbalist_hand","shears|imperio_enchantment_mastery:shears/catalog_grateful_steel","shears|imperio_enchantment_mastery:shears/catalog_bonfire_temper","shears|imperio_enchantment_mastery:shears/catalog_soul_pocket","shears|imperio_enchantment_mastery:shears/catalog_cursed_greed","hoe|imperio_enchantment_mastery:hoe/catalog_grateful_steel","hoe|imperio_enchantment_mastery:hoe/catalog_bonfire_temper","hoe|imperio_enchantment_mastery:hoe/catalog_soul_pocket","hoe|imperio_enchantment_mastery:hoe/catalog_cursed_greed","tool|imperio_enchantment_mastery:tool/catalog_grateful_steel","tool|imperio_enchantment_mastery:tool/catalog_bonfire_temper","tool|imperio_enchantment_mastery:tool/catalog_soul_pocket","tool|imperio_enchantment_mastery:tool/catalog_cursed_greed","shovel|imperio_enchantment_mastery:shovel/catalog_grateful_steel","shovel|imperio_enchantment_mastery:shovel/catalog_bonfire_temper","shovel|imperio_enchantment_mastery:shovel/catalog_soul_pocket","shovel|imperio_enchantment_mastery:shovel/catalog_cursed_greed","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_grateful_steel","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_bonfire_temper","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_soul_pocket","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_cursed_greed","axe|imperio_enchantment_mastery:axe/catalog_grateful_steel","axe|imperio_enchantment_mastery:axe/catalog_bonfire_temper","axe|imperio_enchantment_mastery:axe/catalog_soul_pocket","axe|imperio_enchantment_mastery:axe/catalog_cursed_greed" -> 34;
case "bow|imperio_enchantment_mastery:bow/ench_unbreaking","bow|imperio_enchantment_mastery:bow/ench_infinity","bow|imperio_enchantment_mastery:bow/ench_mending","bow|imperio_enchantment_mastery:bow/catalog_light_string","bow|imperio_enchantment_mastery:bow/catalog_retreat","bow|imperio_enchantment_mastery:bow/catalog_breath_thief","bow|imperio_enchantment_mastery:bow/catalog_leech","bow|imperio_enchantment_mastery:bow/catalog_lantern","bow|imperio_enchantment_mastery:bow/catalog_loyal_quiver","bow|imperio_enchantment_mastery:bow/catalog_lifeblood_arrow","bow|imperio_enchantment_mastery:bow/catalog_archer_offering","bow|imperio_enchantment_mastery:bow/catalog_thorn_string" -> 13;
case "bow|imperio_enchantment_mastery:bow/ench_power","bow|imperio_enchantment_mastery:bow/catalog_watchman_shot","bow|imperio_enchantment_mastery:bow/catalog_held_breath","bow|imperio_enchantment_mastery:bow/catalog_hawkeye","bow|imperio_enchantment_mastery:bow/catalog_headshot","bow|imperio_enchantment_mastery:bow/catalog_deadly_patience","bow|imperio_enchantment_mastery:bow/catalog_heavy_arrow","bow|imperio_enchantment_mastery:bow/catalog_cursed_eye","bow|imperio_enchantment_mastery:bow/catalog_convergence_execution_point" -> 10;
case "bow|imperio_enchantment_mastery:bow/ench_punch","bow|imperio_enchantment_mastery:bow/catalog_anchor_arrow","bow|imperio_enchantment_mastery:bow/catalog_wing_hunter","bow|imperio_enchantment_mastery:bow/catalog_knockdown","bow|imperio_enchantment_mastery:bow/catalog_vine_snare","bow|imperio_enchantment_mastery:bow/catalog_decoy","bow|imperio_enchantment_mastery:bow/catalog_distant_stagger","bow|imperio_enchantment_mastery:bow/catalog_convergence_thorn_prison" -> 11;
case "bow|imperio_enchantment_mastery:bow/ench_flame","bow|imperio_enchantment_mastery:bow/catalog_blood_arrow","bow|imperio_enchantment_mastery:bow/catalog_ember_tip","bow|imperio_enchantment_mastery:bow/catalog_winter_tip","bow|imperio_enchantment_mastery:bow/catalog_rotten_tip","bow|imperio_enchantment_mastery:bow/catalog_dawn_arrow","bow|imperio_enchantment_mastery:bow/catalog_thunderstring" -> 14;
case "bow|imperio_enchantment_mastery:bow/catalog_rain_of_judgment","bow|imperio_enchantment_mastery:bow/catalog_twin_shadow","bow|imperio_enchantment_mastery:bow/catalog_archer_streak","bow|imperio_enchantment_mastery:bow/catalog_ricochet_arrow" -> 12;
case "hoe|imperio_enchantment_mastery:tool/ench_efficiency","hoe|imperio_enchantment_mastery:hoe/catalog_field_reaper","hoe|imperio_enchantment_mastery:hoe/catalog_eternal_planting","hoe|imperio_enchantment_mastery:hoe/catalog_blessed_soil","hoe|imperio_enchantment_mastery:hoe/catalog_harvest_tithe" -> 33;
case "hoe|imperio_enchantment_mastery:tool/ench_fortune","hoe|imperio_enchantment_mastery:tool/ench_silk_touch","tool|imperio_enchantment_mastery:tool/ench_fortune","tool|imperio_enchantment_mastery:tool/ench_silk_touch","shovel|imperio_enchantment_mastery:tool/ench_efficiency","shovel|imperio_enchantment_mastery:tool/ench_fortune","shovel|imperio_enchantment_mastery:tool/ench_silk_touch","shovel|imperio_enchantment_mastery:shovel/catalog_gravedigger","shovel|imperio_enchantment_mastery:shovel/catalog_pilgrim_path","shovel|imperio_enchantment_mastery:shovel/catalog_ash_sieve","shovel|imperio_enchantment_mastery:shovel/catalog_no_collapse","pickaxe|imperio_enchantment_mastery:tool/ench_fortune","pickaxe|imperio_enchantment_mastery:tool/ench_silk_touch","axe|imperio_enchantment_mastery:tool/ench_fortune","axe|imperio_enchantment_mastery:tool/ench_silk_touch" -> 32;
case "tool|imperio_enchantment_mastery:tool/ench_efficiency","shovel|imperio_enchantment_mastery:shovel/catalog_crypt_digger","pickaxe|imperio_enchantment_mastery:tool/ench_efficiency","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_miners_vein","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_crypt_digger","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_inner_forge","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_stone_hearing","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_abyssal_breaker","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_mine_pulse","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_abyss_warning","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_condemned_pickaxe","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_devouring_pick","pickaxe|imperio_enchantment_mastery:pickaxe/catalog_convergence_igneous_prospector" -> 30;
case "armor|imperio_enchantment_mastery:armor/ench_unbreaking","armor|imperio_enchantment_mastery:armor/ench_mending","armor|imperio_enchantment_mastery:armor/ench_respiration","armor|imperio_enchantment_mastery:armor/ench_aqua_affinity","armor|imperio_enchantment_mastery:armor/catalog_bonfire_heart","armor|imperio_enchantment_mastery:armor/catalog_spell_seal","armor|imperio_enchantment_mastery:armor/catalog_cold_blood","armor|imperio_enchantment_mastery:armor/catalog_living_antidote","armor|imperio_enchantment_mastery:armor/catalog_cauterized_flesh","armor|imperio_enchantment_mastery:armor/catalog_calm_mind","armor|imperio_enchantment_mastery:armor/catalog_overflowing_chalice" -> 6;
case "armor|imperio_enchantment_mastery:armor/ench_protection","armor|imperio_enchantment_mastery:armor/ench_fire_protection","armor|imperio_enchantment_mastery:armor/ench_blast_protection","armor|imperio_enchantment_mastery:armor/ench_projectile_protection","armor|imperio_enchantment_mastery:armor/catalog_ash_skin","armor|imperio_enchantment_mastery:armor/catalog_iron_will","armor|imperio_enchantment_mastery:armor/catalog_last_breath","armor|imperio_enchantment_mastery:armor/catalog_bulwark","armor|imperio_enchantment_mastery:armor/catalog_steadfast_roots","armor|imperio_enchantment_mastery:armor/catalog_threshold_guardian","armor|imperio_enchantment_mastery:armor/catalog_hollow_multitude","armor|imperio_enchantment_mastery:armor/catalog_unbreakable_knee","armor|imperio_enchantment_mastery:armor/catalog_colossus_cuirass","armor|imperio_enchantment_mastery:armor/catalog_perfect_guard","armor|imperio_enchantment_mastery:armor/catalog_sentinel_yoke","armor|imperio_enchantment_mastery:armor/catalog_convergence_living_bastion" -> 5;
case "armor|imperio_enchantment_mastery:armor/ench_feather_falling","armor|imperio_enchantment_mastery:armor/ench_depth_strider","armor|imperio_enchantment_mastery:armor/ench_frost_walker","armor|imperio_enchantment_mastery:armor/ench_soul_speed","armor|imperio_enchantment_mastery:armor/catalog_anchor_greaves","armor|imperio_enchantment_mastery:armor/catalog_second_wind","armor|imperio_enchantment_mastery:armor/catalog_knight_lung","armor|imperio_enchantment_mastery:armor/catalog_phantom_step","armor|imperio_enchantment_mastery:armor/catalog_pilgrim","armor|imperio_enchantment_mastery:armor/catalog_stalker_boots","armor|imperio_enchantment_mastery:armor/catalog_meteor_fall","armor|imperio_enchantment_mastery:armor/catalog_pilgrim_shackles" -> 7;
case "armor|imperio_enchantment_mastery:armor/ench_swift_sneak","armor|imperio_enchantment_mastery:armor/catalog_wanderer_mantle","armor|imperio_enchantment_mastery:armor/catalog_watchful_eye","armor|imperio_enchantment_mastery:armor/catalog_crypt_vision","armor|imperio_enchantment_mastery:armor/catalog_augur_helm" -> 9;
case "armor|imperio_enchantment_mastery:armor/ench_thorns","armor|imperio_enchantment_mastery:armor/catalog_blood_thorns","armor|imperio_enchantment_mastery:armor/catalog_contained_rage","armor|imperio_enchantment_mastery:armor/catalog_penance_aura","armor|imperio_enchantment_mastery:armor/catalog_soul_shield","armor|imperio_enchantment_mastery:armor/catalog_martyr_burden","armor|imperio_enchantment_mastery:armor/catalog_hungry_armor","armor|imperio_enchantment_mastery:armor/catalog_crimson_oath","armor|imperio_enchantment_mastery:armor/catalog_oath_weight","armor|imperio_enchantment_mastery:armor/catalog_convergence_phantom_counter" -> 8;
case "crossbow|imperio_enchantment_mastery:crossbow/ench_quick_charge","crossbow|imperio_enchantment_mastery:crossbow/catalog_climber_hook","crossbow|imperio_enchantment_mastery:crossbow/catalog_tactical_reload","crossbow|imperio_enchantment_mastery:crossbow/catalog_executioner_reload","crossbow|imperio_enchantment_mastery:crossbow/catalog_blood_bolt" -> 18;
case "crossbow|imperio_enchantment_mastery:crossbow/ench_piercing","crossbow|imperio_enchantment_mastery:crossbow/catalog_armor_piercing_bolt","crossbow|imperio_enchantment_mastery:crossbow/catalog_first_bolt","crossbow|imperio_enchantment_mastery:crossbow/catalog_final_bolt","crossbow|imperio_enchantment_mastery:crossbow/catalog_boss_hunter","crossbow|imperio_enchantment_mastery:crossbow/catalog_corrosion","crossbow|imperio_enchantment_mastery:crossbow/catalog_siege_scope","crossbow|imperio_enchantment_mastery:crossbow/catalog_vertical_judgment","crossbow|imperio_enchantment_mastery:crossbow/catalog_convergence_titan_destroyer" -> 15;
case "crossbow|imperio_enchantment_mastery:crossbow/ench_multishot","crossbow|imperio_enchantment_mastery:crossbow/catalog_explosive_bolt","crossbow|imperio_enchantment_mastery:crossbow/catalog_shrapnel","crossbow|imperio_enchantment_mastery:crossbow/catalog_triple_burst","crossbow|imperio_enchantment_mastery:crossbow/catalog_fire_mouth","crossbow|imperio_enchantment_mastery:crossbow/catalog_galvanic_charge","crossbow|imperio_enchantment_mastery:crossbow/catalog_runic_bolt","crossbow|imperio_enchantment_mastery:crossbow/catalog_brutal_recoil","crossbow|imperio_enchantment_mastery:crossbow/catalog_overload","crossbow|imperio_enchantment_mastery:crossbow/catalog_impact_echo","crossbow|imperio_enchantment_mastery:crossbow/catalog_brimstone_chamber" -> 16;
case "crossbow|imperio_enchantment_mastery:crossbow/ench_unbreaking","crossbow|imperio_enchantment_mastery:crossbow/ench_mending","crossbow|imperio_enchantment_mastery:crossbow/catalog_banner","crossbow|imperio_enchantment_mastery:crossbow/catalog_parapet","crossbow|imperio_enchantment_mastery:crossbow/catalog_condemned_roulette","crossbow|imperio_enchantment_mastery:crossbow/catalog_armorer_saver" -> 19;
case "crossbow|imperio_enchantment_mastery:crossbow/catalog_chain_harpoon","crossbow|imperio_enchantment_mastery:crossbow/catalog_stake_nail","crossbow|imperio_enchantment_mastery:crossbow/catalog_silence","crossbow|imperio_enchantment_mastery:crossbow/catalog_shackle","crossbow|imperio_enchantment_mastery:crossbow/catalog_soporific","crossbow|imperio_enchantment_mastery:crossbow/catalog_stock_strike" -> 17;
case "trident|imperio_enchantment_mastery:trident/ench_unbreaking","trident|imperio_enchantment_mastery:trident/ench_mending","trident|imperio_enchantment_mastery:trident/catalog_captains_anchor","trident|imperio_enchantment_mastery:trident/catalog_war_gills","trident|imperio_enchantment_mastery:trident/catalog_shipwreck_blessing","trident|imperio_enchantment_mastery:trident/catalog_water_wall","trident|imperio_enchantment_mastery:trident/catalog_phalanx" -> 23;
case "trident|imperio_enchantment_mastery:trident/ench_impaling","trident|imperio_enchantment_mastery:trident/catalog_drowned_spear","trident|imperio_enchantment_mastery:trident/catalog_deep_pressure","trident|imperio_enchantment_mastery:trident/catalog_sea_monster_hunter","trident|imperio_enchantment_mastery:trident/catalog_drowned_vow","trident|imperio_enchantment_mastery:trident/catalog_salty_thirst","trident|imperio_enchantment_mastery:trident/catalog_abyss_heir" -> 21;
case "trident|imperio_enchantment_mastery:trident/ench_loyalty","trident|imperio_enchantment_mastery:trident/ench_riptide","trident|imperio_enchantment_mastery:trident/catalog_return_pearl","trident|imperio_enchantment_mastery:trident/catalog_cutting_return","trident|imperio_enchantment_mastery:trident/catalog_leviathan_rush","trident|imperio_enchantment_mastery:trident/catalog_dancing_spear","trident|imperio_enchantment_mastery:trident/catalog_charged_throw","trident|imperio_enchantment_mastery:trident/catalog_dolphin_leap" -> 22;
case "trident|imperio_enchantment_mastery:trident/ench_channeling","trident|imperio_enchantment_mastery:trident/catalog_storm_eye","trident|imperio_enchantment_mastery:trident/catalog_lightning_rod","trident|imperio_enchantment_mastery:trident/catalog_harbor_fog","trident|imperio_enchantment_mastery:trident/catalog_coral_edge","trident|imperio_enchantment_mastery:trident/catalog_medusa_sting","trident|imperio_enchantment_mastery:trident/catalog_pit_frost","trident|imperio_enchantment_mastery:trident/catalog_siren_song" -> 24;
case "trident|imperio_enchantment_mastery:trident/catalog_black_tide","trident|imperio_enchantment_mastery:trident/catalog_abyssal_whirlpool","trident|imperio_enchantment_mastery:trident/catalog_briny_chain","trident|imperio_enchantment_mastery:trident/catalog_geyser","trident|imperio_enchantment_mastery:trident/catalog_harpooner","trident|imperio_enchantment_mastery:trident/catalog_tide_sweep","trident|imperio_enchantment_mastery:trident/catalog_pit_salt","trident|imperio_enchantment_mastery:trident/catalog_abyssal_debt","trident|imperio_enchantment_mastery:trident/catalog_convergence_abyssal_vortex" -> 20;
case "sword|imperio_enchantment_mastery:sword/ench_sharpness","sword|imperio_enchantment_mastery:sword/ench_sweeping","sword|imperio_enchantment_mastery:sword/ench_knockback","sword|imperio_enchantment_mastery:sword/ench_imperio_enchantment_mastery_void_echo","sword|imperio_enchantment_mastery:sword/catalog_brittle_steel","sword|imperio_enchantment_mastery:sword/catalog_stancebreaker","sword|imperio_enchantment_mastery:sword/catalog_executioners_echo","sword|imperio_enchantment_mastery:sword/catalog_counteredge","sword|imperio_enchantment_mastery:sword/catalog_seismic_wave","sword|imperio_enchantment_mastery:sword/catalog_convergence_resonant_break","axe|imperio_enchantment_mastery:tool/ench_sharpness","axe|imperio_enchantment_mastery:axe/catalog_brittle_steel","axe|imperio_enchantment_mastery:axe/catalog_stancebreaker","axe|imperio_enchantment_mastery:axe/catalog_counteredge","axe|imperio_enchantment_mastery:axe/catalog_armor_breaker","axe|imperio_enchantment_mastery:axe/catalog_seismic_wave" -> 1;
case "sword|imperio_enchantment_mastery:sword/ench_fire_aspect","sword|imperio_enchantment_mastery:sword/catalog_penitent_light","sword|imperio_enchantment_mastery:sword/catalog_shadow_threshold","sword|imperio_enchantment_mastery:sword/catalog_latent_ember","sword|imperio_enchantment_mastery:sword/catalog_grave_frost","sword|imperio_enchantment_mastery:sword/catalog_crypt_venom","axe|imperio_enchantment_mastery:axe/catalog_penitent_light","axe|imperio_enchantment_mastery:axe/catalog_shadow_threshold","axe|imperio_enchantment_mastery:axe/catalog_latent_ember","axe|imperio_enchantment_mastery:axe/catalog_grave_frost","axe|imperio_enchantment_mastery:axe/catalog_crypt_venom" -> 4;
case "sword|imperio_enchantment_mastery:sword/ench_looting","sword|imperio_enchantment_mastery:sword/ench_imperio_enchantment_mastery_executioners_mark","sword|imperio_enchantment_mastery:sword/ench_smite","sword|imperio_enchantment_mastery:sword/ench_bane_of_arthropods","sword|imperio_enchantment_mastery:sword/catalog_funeral_bell","sword|imperio_enchantment_mastery:sword/catalog_hunter_mark","sword|imperio_enchantment_mastery:sword/catalog_titan_hunter","sword|imperio_enchantment_mastery:sword/catalog_sentence","sword|imperio_enchantment_mastery:sword/catalog_lone_executioner","sword|imperio_enchantment_mastery:sword/catalog_horde_reaper","sword|imperio_enchantment_mastery:sword/catalog_soul_harvest","sword|imperio_enchantment_mastery:sword/catalog_convergence_colossus_hunter","axe|imperio_enchantment_mastery:tool/ench_smite","axe|imperio_enchantment_mastery:tool/ench_bane_of_arthropods","axe|imperio_enchantment_mastery:axe/catalog_funeral_bell","axe|imperio_enchantment_mastery:axe/catalog_hunter_mark","axe|imperio_enchantment_mastery:axe/catalog_titan_hunter","axe|imperio_enchantment_mastery:axe/catalog_sentence","axe|imperio_enchantment_mastery:axe/catalog_lone_executioner","axe|imperio_enchantment_mastery:axe/catalog_horde_reaper","axe|imperio_enchantment_mastery:axe/catalog_soul_harvest","axe|imperio_enchantment_mastery:axe/catalog_convergence_colossus_hunter" -> 2;
case "sword|imperio_enchantment_mastery:sword/ench_unbreaking","sword|imperio_enchantment_mastery:sword/ench_mending","sword|imperio_enchantment_mastery:sword/catalog_patient_edge","sword|imperio_enchantment_mastery:sword/catalog_crow_dance","sword|imperio_enchantment_mastery:sword/catalog_oblivion_backstab","sword|imperio_enchantment_mastery:sword/catalog_warrior_breath","sword|imperio_enchantment_mastery:sword/catalog_duelist_step","axe|imperio_enchantment_mastery:tool/ench_unbreaking","axe|imperio_enchantment_mastery:tool/ench_mending","axe|imperio_enchantment_mastery:axe/catalog_giant_weight","axe|imperio_enchantment_mastery:axe/catalog_patient_edge","axe|imperio_enchantment_mastery:axe/catalog_warrior_breath","axe|imperio_enchantment_mastery:axe/catalog_duelist_step" -> 3;
case "sword|imperio_enchantment_mastery:sword/catalog_blood_debt","sword|imperio_enchantment_mastery:sword/catalog_hollow_oath","sword|imperio_enchantment_mastery:sword/catalog_weapon_hunger","sword|imperio_enchantment_mastery:sword/catalog_crimson_bleed","sword|imperio_enchantment_mastery:sword/catalog_vital_offering","sword|imperio_enchantment_mastery:sword/catalog_crystal_edge","sword|imperio_enchantment_mastery:sword/catalog_last_oath","sword|imperio_enchantment_mastery:sword/catalog_debtor_edge","sword|imperio_enchantment_mastery:sword/catalog_butcher_oath","sword|imperio_enchantment_mastery:sword/catalog_convergence_crimson_harvester","axe|imperio_enchantment_mastery:axe/catalog_blood_debt","axe|imperio_enchantment_mastery:axe/catalog_hollow_oath","axe|imperio_enchantment_mastery:axe/catalog_weapon_hunger","axe|imperio_enchantment_mastery:axe/catalog_crimson_bleed","axe|imperio_enchantment_mastery:axe/catalog_vital_offering","axe|imperio_enchantment_mastery:axe/catalog_last_oath","axe|imperio_enchantment_mastery:axe/catalog_debtor_edge","axe|imperio_enchantment_mastery:axe/catalog_butcher_oath","axe|imperio_enchantment_mastery:axe/catalog_convergence_crimson_harvester" -> 0;
case "axe|imperio_enchantment_mastery:tool/ench_efficiency","axe|imperio_enchantment_mastery:axe/catalog_ancient_felling","axe|imperio_enchantment_mastery:axe/catalog_living_sap","axe|imperio_enchantment_mastery:axe/catalog_faithful_sapling","axe|imperio_enchantment_mastery:axe/catalog_war_woodcutter","axe|imperio_enchantment_mastery:axe/catalog_wandering_carpenter","axe|imperio_enchantment_mastery:axe/catalog_ravenous_axe","axe|imperio_enchantment_mastery:axe/catalog_convergence_forest_keeper" -> 31;
case "elytra|imperio_enchantment_mastery:elytra/ench_unbreaking","elytra|imperio_enchantment_mastery:elytra/ench_mending","elytra|imperio_enchantment_mastery:elytra/catalog_raven_wings","elytra|imperio_enchantment_mastery:elytra/catalog_lead_feathers","elytra|imperio_enchantment_mastery:elytra/catalog_soft_landing","elytra|imperio_enchantment_mastery:elytra/catalog_folded_mantle","elytra|imperio_enchantment_mastery:elytra/catalog_wind_shield","elytra|imperio_enchantment_mastery:elytra/catalog_feather_shelter","elytra|imperio_enchantment_mastery:elytra/catalog_bone_wings","elytra|imperio_enchantment_mastery:elytra/catalog_gargoyle_pact" -> 25;
case "elytra|imperio_enchantment_mastery:elytra/catalog_updraft","elytra|imperio_enchantment_mastery:elytra/catalog_ash_boost","elytra|imperio_enchantment_mastery:elytra/catalog_aerial_dodge","elytra|imperio_enchantment_mastery:elytra/catalog_storm_tail","elytra|imperio_enchantment_mastery:elytra/catalog_endless_glide","elytra|imperio_enchantment_mastery:elytra/catalog_tight_turn","elytra|imperio_enchantment_mastery:elytra/catalog_second_jump","elytra|imperio_enchantment_mastery:elytra/catalog_dying_escape","elytra|imperio_enchantment_mastery:elytra/catalog_convergence_current_mastery","elytra|imperio_enchantment_mastery:elytra/catalog_blood_flight" -> 26;
case "elytra|imperio_enchantment_mastery:elytra/catalog_ash_wings","elytra|imperio_enchantment_mastery:elytra/catalog_burning_trail","elytra|imperio_enchantment_mastery:elytra/catalog_frozen_trail","elytra|imperio_enchantment_mastery:elytra/catalog_toxic_trail","elytra|imperio_enchantment_mastery:elytra/catalog_icarus" -> 28;
case "elytra|imperio_enchantment_mastery:elytra/catalog_hawk_dive","elytra|imperio_enchantment_mastery:elytra/catalog_falling_impact","elytra|imperio_enchantment_mastery:elytra/catalog_vulture_claw","elytra|imperio_enchantment_mastery:elytra/catalog_sky_archer","elytra|imperio_enchantment_mastery:elytra/catalog_war_wings" -> 27;
case "elytra|imperio_enchantment_mastery:elytra/catalog_silent_flight","elytra|imperio_enchantment_mastery:elytra/catalog_night_child","elytra|imperio_enchantment_mastery:elytra/catalog_dawn_angel","elytra|imperio_enchantment_mastery:elytra/catalog_eagle_eye" -> 29;
            default -> switch(n.get("title").getAsString()){
                case "Ciclo de dolor" -> 0;
case "Robo de vida (Extra)" -> 0;
case "Robo de vida (Mo')" -> 0;
case "Robo de vida verdadero" -> 0;
case "Sed de sangre" -> 0;
case "Segador de almas" -> 0;
case "Desarme" -> 1;
case "Flotación" -> 1;
case "Parálisis" -> 1;
case "Salto maldito" -> 1;
case "Azote de saqueadores" -> 2;
case "Carroñero" -> 2;
case "Cazador" -> 2;
case "Conocimiento de las eras" -> 2;
case "Discordia" -> 2;
case "Expedicionario de mazmorras" -> 2;
case "Golpe guardián" -> 2;
case "Hoja del pescador" -> 2;
case "Magnético" -> 2;
case "Remate definitivo" -> 2;
case "Renacido" -> 2;
case "Alcance (Extra)" -> 3;
case "Frenesí" -> 3;
case "Golpe crítico" -> 3;
case "Primer golpe" -> 3;
case "Rapidez (Extra)" -> 3;
case "Resonador enigma" -> 3;
case "Rápido" -> 3;
case "Aspecto congelante" -> 4;
case "Aspecto de hielo" -> 4;
case "Colmillo venenoso" -> 4;
case "Golpe caótico" -> 4;
case "Relámpago" -> 4;
case "Tajo acuoso" -> 4;
case "Abrazo etéreo" -> 5;
case "Resistente" -> 5;
case "Sobrescudo" -> 5;
case "Vitalidad" -> 5;
case "Bendición del ángel" -> 6;
case "Electrificado" -> 6;
case "Eterno" -> 6;
case "Protección ígnea" -> 6;
case "Pánico" -> 6;
case "Reparación vital" -> 6;
case "Solar" -> 6;
case "Barajada dimensional" -> 7;
case "Caminante de magma" -> 7;
case "Caminante infernal" -> 7;
case "Gracia salvadora" -> 7;
case "Ingrávido" -> 7;
case "Pisada estable" -> 7;
case "Rapidez (Mo')" -> 7;
case "Defensas reflectantes" -> 8;
case "Espinas ardientes" -> 8;
case "Espinas congelantes" -> 8;
case "Espinas de hielo" -> 8;
case "Furia del berserker" -> 8;
case "Golpe de escudo" -> 8;
case "Rechazo" -> 8;
case "Reflejo" -> 8;
case "Santuario zen" -> 9;
case "Visión espectral" -> 9;
case "Visión nocturna" -> 9;
case "Buscador" -> 10;
case "Disparo resonante" -> 10;
case "Tiro verdadero" -> 10;
case "Levitación" -> 11;
case "Detonación" -> 12;
case "Explosivo" -> 12;
case "Quebravidrios" -> 12;
case "Rebote" -> 12;
case "Carcaj infinito" -> 13;
case "Disparo sombrío" -> 13;
case "Regreso a la recámara" -> 13;
case "Antorchas" -> 14;
case "Conducción" -> 14;
case "Disparo electrificante" -> 14;
case "Escarcha" -> 14;
case "Bloqueo de objetivo" -> 15;
case "Crescendo de virotes" -> 16;
case "Incandescente" -> 16;
case "Sobrecarga" -> 16;
case "Disparo levitante" -> 17;
case "Transposición" -> 17;
case "Recarga rápida (Random)" -> 18;
case "Teletransporte" -> 18;
case "Pesca con arpón" -> 21;
case "Protección cinética" -> 25;
case "Amante de la piedra" -> 30;
case "Atado a la piedra" -> 30;
case "Bendición de la tierra" -> 30;
case "Fervor del minero" -> 30;
case "Reparación pétrea" -> 30;
case "Rompeobsidiana" -> 30;
case "Toque fundidor" -> 30;
case "Leñador (Random)" -> 31;
case "Motosierra" -> 31;
case "Alcance minero" -> 32;
case "Azar" -> 32;
case "Catalizador de experiencia" -> 32;
case "Minado igualado" -> 32;
case "Bendición de la naturaleza" -> 33;
case "Cosecha a distancia" -> 33;
case "Pulgar verde" -> 33;
case "Tentación" -> 33;
case "Aberración cromática" -> 34;
case "Despojo" -> 34;
case "Explotación laboral" -> 34;
case "Garfio" -> 34;
case "Suero de crecimiento" -> 34;
case "Maldición de Zeus †" -> 35;
case "Maldición de abrasamiento †" -> 35;
case "Maldición de ceguera †" -> 35;
case "Maldición de congelación †" -> 35;
case "Maldición de daño propio †" -> 35;
case "Maldición de debilidad †" -> 35;
case "Maldición de densidad †" -> 35;
case "Maldición de desgaste †" -> 35;
case "Maldición de ebullición †" -> 35;
case "Maldición de fobia acuática †" -> 35;
case "Maldición de incompatibilidad †" -> 35;
case "Maldición de insomnio †" -> 35;
case "Maldición de las sombras †" -> 35;
case "Maldición de lentitud †" -> 35;
case "Maldición de manos torpes †" -> 35;
case "Maldición de marchitamiento †" -> 35;
case "Maldición de náusea †" -> 35;
case "Maldición de rotura †" -> 35;
case "Maldición de sacrificio †" -> 35;
case "Maldición de sombras persistentes †" -> 35;
case "Maldición de torpeza †" -> 35;
case "Maldición del no muerto †" -> 35;
case "Maldición del reino oscuro †" -> 35;

                default -> 37;
            };
        };
    }
    private final Map<ResourceLocation,Integer> themeIds=new HashMap<>();
    private final Map<Integer,Double> angles=new java.util.LinkedHashMap<>();
    private double range,xScale,yScale;
    private int order(JsonObject node,Map<ResourceLocation,Integer> depths){
        int rank=0;
        if(node.has("requirements"))for(var entry:node.getAsJsonArray("requirements")){
            var r=entry.getAsJsonObject();
            if(r.has("node"))rank=Math.max(rank,1+depths.getOrDefault(ResourceLocation.tryParse(r.get("node").getAsString()),0));
            if(r.has("nodes"))rank=Math.max(rank,1);
        }
        return rank;
    }
    private Map<ResourceLocation,int[]> buildPositions(JsonArray nodes){
        StringBuilder key=new StringBuilder();
        for(var e:nodes)key.append(nodeId(e.getAsJsonObject())).append(';');
        if(!signature.contentEquals(key)){
            signature=key.toString();chart.clear();parentOf.clear();angles.clear();themeIds.clear();
            Map<Integer,List<ResourceLocation>> groups=new java.util.TreeMap<>();
            Map<ResourceLocation,Integer> depths=new HashMap<>();
            for(var e:nodes){
                var n=e.getAsJsonObject();var id=nodeId(n);int k=theme(n);
                themeIds.put(id,k);
                if(!groups.containsKey(k))groups.put(k,new ArrayList<>());
                groups.get(k).add(id);
                depths.put(id,0);
            }
            for(int pass=0;pass<nodes.size();pass++){
                boolean change=false;
                for(var e:nodes){
                    var n=e.getAsJsonObject();var id=nodeId(n);int v=order(n,depths);
                    if(depths.put(id,v)!=v)change=true;
                }
                if(!change)break;
            }
            double total=0;
            for(var list:groups.values())total+=Math.sqrt(list.size()+3);
            double edge=-Math.PI-.27;
            for(var entry:groups.entrySet()){
                var list=entry.getValue();
                list.sort(java.util.Comparator.comparingInt(depths::get));
                double arc=(Math.PI+.54)*Math.sqrt(list.size()+3)/total;
                double axis=edge+arc/2;
                edge+=arc;
                angles.put(entry.getKey(),axis);
                int start=0,last=0,count=0;
                int rows=1;
                while(rows*(rows+1)/2<list.size())rows++;
                for(int row=0;start<list.size();row++){
                    int size=Math.min(list.size()-start,row+1);
                    for(int i=0;i<size;i++){
                        var id=list.get(start+i);
                        int seed=id.toString().hashCode();
                        double a=axis+arc*((i+.5)/size-.5)*.94+arc*.025*Math.sin(row*1.8+axis);
                        double radius=.265+.725*row/Math.max(1,rows-1)+.022*Math.sin(seed);
                        if(rows==1)radius=.34;
                        chart.put(id,new double[]{radius*Math.cos(a),.45+1.37*radius*Math.sin(a)});
                        if(row>0)parentOf.put(id,list.get(last+(int)((i+.5)*count/size)));
                    }
                    last=start;count=size;start+=size;
                }
            }
            range=1;
            for(var a:chart.values())for(var b:chart.values())if(a!=b)
                range=Math.min(range,Math.hypot(a[0]-b[0],a[1]-b[1]));
            treePanX=treePanY=0;treeZoom=1;
        }
        var out=new java.util.LinkedHashMap<ResourceLocation,int[]>();
        yScale=Math.max(1,graphHeight/2-23)*treeZoom;
        xScale=Math.max(1,graphWidth/2-42)*treeZoom;
        unit=range*Math.min(xScale,yScale);
        dot=Math.max(2,Math.min(17,(int)(unit*.38)));
        for(var e:chart.entrySet()){
            var v=e.getValue();
            out.put(e.getKey(),new int[]{graphCenterX+Math.round(treePanX)+(int)Math.round(v[0]*xScale),graphCenterY+Math.round(treePanY)+(int)Math.round(v[1]*yScale)});
        }
        return out;
    }
    private void constellation(GuiGraphics g,JsonArray nodes){
        var map=buildPositions(nodes);
        Set<ResourceLocation> needs=new HashSet<>();
        var chosen=findNode(nodes,selectedNodeId);
        if(chosen!=null && chosen.has("requirements"))for(var e:chosen.getAsJsonArray("requirements")){
            var r=e.getAsJsonObject();
            if(r.has("node"))needs.add(ResourceLocation.tryParse(r.get("node").getAsString()));
            if(r.has("nodes"))for(var alt:r.getAsJsonArray("nodes"))needs.add(ResourceLocation.tryParse(alt.getAsString()));
        }
        var path=new HashSet<ResourceLocation>();
        for(var k=selectedNodeId;k!=null;k=parentOf.get(k))path.add(k);
        int cx=graphCenterX+Math.round(treePanX),cy=graphCenterY+Math.round(treePanY);
        int base=cy+(int)Math.round(yScale),fork=cy+(int)Math.round(.45*yScale);
        int[] core={cx,fork};int i=0;
        int width=Math.max(2,Math.min(10,(base-fork)/9));
        int tx=cx,ty=base;
        for(int j=1;j<=5;j++){
            int xx=cx+(int)(width*(j==5?0:Math.sin(j*1.8)*.8)),yy=base-(base-fork)*j/5;
            int w=Math.max(1,width*(7-j)/6);
            for(int h=-w;h<=w;h++)drawLine(g,tx+h,ty,xx+h,yy,h==0?0xffedc789:h==-w?0xff799aba:0xff334e70);
            tx=xx;ty=yy;
        }
        for(int side:new int[]{-1,1}){
            drawLine(g,cx,base-10,cx+side*19,base+3,0xff927957);
            drawLine(g,cx+side*19,base+3,cx+side*30,base+6,0xff927957);
        }
        for(var e:map.entrySet()){
            var id=e.getKey();var parent=parentOf.get(id);
            int[] p=map.getOrDefault(parent,core),q=e.getValue();
            if(needs.contains(id))fillCircle(g,q[0],q[1],dot+2,0xff77f5ee);
            boolean lit=path.contains(id);
            int color=lit?0xffffd46e:ink(themeIds.get(id));
            double dx=q[0]-p[0],dy=q[1]-p[1],len=Math.max(1,Math.hypot(dx,dy));
            double sign=(id.hashCode()&1)==0?1:-1;
            int x=p[0],y=p[1];
            int spark=(int)((System.currentTimeMillis()+397L*i)%2400);
            for(int j=1;j<=4;j++){
                double t=j*.25;
                double bend=sign*(j==1?.09:j==2?-.045:j==3?.062:0);
                int xx=(int)Math.round(p[0]+t*dx-dy*bend);
                int yy=(int)Math.round(p[1]+t*dy+dx*bend);
                int w=parent==null?Math.max(1,width*(5-j)/6):lit?1:0;
                for(int h=-w;h<=w;h++){
                    int ox=Math.abs(dy)>Math.abs(dx)?h:0,oy=ox==0?h:0;
                    drawLine(g,x+ox,y+oy,xx+ox,yy+oy,h==0?color:lit?0xffae803f:0xff415876);
                }
                if(j==2 && len>28 && i%3==0){
                    int sx=xx+(int)((dx*.11-dy*.13*sign)),sy=yy+(int)((dy*.11+dx*.13*sign));
                    drawLine(g,xx,yy,sx,sy,0xff7190ac);
                    drawLine(g,sx,sy,sx+(int)(dx*.09),sy+(int)(dy*.09),0xff7190ac);
                }
                if((lit||i%8==0)&&spark/600==j-1){
                    double f=(spark%600)/600.0;
                    fillCircle(g,x+(int)((xx-x)*f),y+(int)((yy-y)*f),lit?2:1,lit?0xffffefab:0xffacf1ff);
                }
                x=xx;y=yy;
            }
            i++;
        }
        for(var e:angles.entrySet()){
            int x=cx+(int)Math.round((xScale+16)*Math.cos(e.getValue()));
            int y=cy+(int)Math.round(yScale*.45+(1.37*yScale+16)*Math.sin(e.getValue()));
            String label=TITLES[e.getKey()];
            int w=font.width(label)/2+4;
            if(treeZoom<=1)x=Math.max(graphX+w+2,Math.min(graphX+graphWidth-w-12,x));
            g.fill(x-w,y-6,x+w,y+6,0xee0a1829);
            g.drawCenteredString(font,label,x,y-4,ink(e.getKey()));
        }
    }

    private void drawRootConnections(GuiGraphics graphics, JsonObject tree, JsonArray nodes) {
        JsonArray connections = tree.has("connections") && tree.get("connections").isJsonArray()
                ? tree.getAsJsonArray("connections") : new JsonArray();
        Set<ResourceLocation> targets = new HashSet<>();
        for (JsonElement element : connections) {
            if (element.isJsonObject() && element.getAsJsonObject().has("to")) {
                ResourceLocation target = ResourceLocation.tryParse(
                        element.getAsJsonObject().get("to").getAsString());
                if (target != null) targets.add(target);
            }
        }

        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        int hubX = graphX + 18;
        int hubY = graphCenterY;
        int trunkX = graphX + 38;
        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject node = element.getAsJsonObject();
            ResourceLocation id = nodeId(node);
            if (id == null || targets.contains(id)) continue;
            int[] point = positions.get(id);
            if (point == null) continue;

            boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), id);
            int color = connectorColor(unlocked ? "active" : "copper");
            int startX = hubX + 17;
            int endX = point[0] - NODE_RADIUS - CONNECTOR_ARROW_TIP;
            if (endX <= startX) continue;

            int laneX = Math.min(trunkX, endX - 2);
            drawWireHorizontal(graphics, startX, laneX, hubY, color);
            drawWireVertical(graphics, laneX, hubY, point[1], color);
            drawWireHorizontal(graphics, laneX, endX, point[1], color);
            drawArrowHead(graphics, endX, point[1], color);
            drawJunction(graphics, laneX, hubY, color);
            drawJunction(graphics, laneX, point[1], color);
            drawJunction(graphics, endX, point[1], color);
        }
    }

    private void drawChoiceGroupFrames(GuiGraphics graphics, JsonArray nodes) {
        Map<String, List<int[]>> groups = new HashMap<>();
        Map<String, Boolean> specialGroups = new HashMap<>();
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);

        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject node = element.getAsJsonObject();
            if (!node.has("choice_group")) continue;
            String kind = node.has("kind") ? node.get("kind").getAsString() : "normal";
            if (!"exclusive".equals(kind) && !"special".equals(kind)) continue;
            ResourceLocation id = nodeId(node);
            int[] point = positions.get(id);
            if (point == null) continue;
            String group = node.get("choice_group").getAsString();
            groups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(point);
            specialGroups.merge(group, "special".equals(kind), (left, right) -> left || right);
        }

        for (Map.Entry<String, List<int[]>> entry : groups.entrySet()) {
            List<int[]> points = entry.getValue();
            if (points.size() < 2) continue;

            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            for (int[] point : points) {
                minX = Math.min(minX, point[0]);
                minY = Math.min(minY, point[1]);
                maxX = Math.max(maxX, point[0]);
                maxY = Math.max(maxY, point[1]);
            }

            int paddingX = Math.max(11, NODE_SIZE / 2 + 5);
            int paddingY = Math.max(10, NODE_SIZE / 2 + 5);
            int left = Math.max(graphX + 4, minX - paddingX);
            int top = Math.max(graphY + 4, minY - paddingY);
            int right = Math.min(graphX + graphWidth - 4, maxX + paddingX);
            int bottom = Math.min(graphY + graphHeight - 4, maxY + paddingY);
            boolean special = specialGroups.getOrDefault(entry.getKey(), false);
            int accent = special ? 0xFF9A7A42 : 0xFF76664B;
            graphics.fill(left, top, right, bottom, special ? 0x302D2414 : 0x242D2921);
            graphics.fill(left, top, right, top + 1, accent);
            graphics.fill(left, bottom - 1, right, bottom, accent);
            graphics.fill(left, top, left + 1, bottom, accent);
            graphics.fill(right - 1, top, right, bottom, accent);

            Component label = Component.translatable("screen.imperio_enchantment_mastery.choice_group");
            int labelWidth = font.width(label) + 10;
            int labelX = Math.max(graphX + 4, Math.min(graphX + graphWidth - labelWidth - 4, left + 6));
            int labelY = Math.max(graphY + 2, top - 12);
            graphics.fill(labelX, labelY, labelX + labelWidth, labelY + 11, 0xE51B1812);
            graphics.drawString(font, label, labelX + 5, labelY + 2, special ? 0xFFE7C987 : 0xFFD7C7A8, false);
        }
    }

    private void drawConnections(GuiGraphics graphics, JsonObject tree, JsonArray nodes) {
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        JsonArray connections = tree.has("connections") && tree.get("connections").isJsonArray()
                ? tree.getAsJsonArray("connections") : new JsonArray();

        for (JsonElement element : connections) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject connection = element.getAsJsonObject();
            ResourceLocation from = ResourceLocation.tryParse(connection.get("from").getAsString());
            ResourceLocation to = ResourceLocation.tryParse(connection.get("to").getAsString());
            int[] start = positions.get(from);
            int[] end = positions.get(to);
            if (start == null || end == null || findNode(nodes, from) == null || findNode(nodes, to) == null) {
                continue;
            }

            boolean fromUnlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), from);
            boolean toUnlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), to);
            String state = fromUnlocked && toUnlocked ? "active" : (fromUnlocked ? "copper" : "locked");
            drawBranchConnection(graphics, start[0], start[1], end[0], end[1], state,
                    positions, from, to);
        }
    }

    private int connectorColor(String state) {
        return switch (state) {
            case "active" -> 0xFFD8B54F;
            case "copper" -> 0xFFE58C3E;
            default -> 0xFF5A554B;
        };
    }

    private void drawWireHorizontal(GuiGraphics graphics, int x0, int x1, int y, int color) {
        int left = Math.min(x0, x1);
        int right = Math.max(x0, x1);
        if (right <= left) return;
        graphics.fill(left, y - 1, right, y + 2, 0xFF0D0C0A);
        graphics.fill(left, y, right, y + 1, color);
    }

    private void drawWireVertical(GuiGraphics graphics, int x, int y0, int y1, int color) {
        int top = Math.min(y0, y1);
        int bottom = Math.max(y0, y1);
        if (bottom <= top) return;
        graphics.fill(x - 1, top, x + 2, bottom, 0xFF0D0C0A);
        graphics.fill(x, top, x + 1, bottom, color);
    }

    /** Small sockets make every elbow and branch junction explicit. */
    private void drawJunction(GuiGraphics graphics, int x, int y, int color) {
        fillCircle(graphics, x, y, 2, 0xFF0D0C0A);
        fillCircle(graphics, x, y, 1, color);
    }

    /** A clear right-facing arrow marks the direction in which mastery advances. */
    private void drawArrowHead(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x - 7, y - 1, x + 1, y + 2, color);
        graphics.fill(x - 3, y - 4, x - 1, y + 5, color);
        graphics.fill(x - 1, y - 3, x + 1, y + 4, color);
        graphics.fill(x + 1, y - 2, x + 3, y + 3, color);
    }

    private int countPathIntersections(
            int ax, int ay, int bx, int by,
            Map<ResourceLocation, int[]> positions,
            ResourceLocation fromId, ResourceLocation toId
    ) {
        int collisions = 0;
        int clearance = NODE_RADIUS + 1;
        for (Map.Entry<ResourceLocation, int[]> entry : positions.entrySet()) {
            if (entry.getKey().equals(fromId) || entry.getKey().equals(toId)) continue;
            int px = entry.getValue()[0];
            int py = entry.getValue()[1];
            boolean intersects;
            if (ay == by) {
                int nearestX = Math.max(Math.min(ax, bx), Math.min(Math.max(ax, bx), px));
                int dx = px - nearestX;
                intersects = Math.abs(py - ay) < clearance && dx * dx
                        + (py - ay) * (py - ay) < clearance * clearance;
            } else if (ax == bx) {
                int nearestY = Math.max(Math.min(ay, by), Math.min(Math.max(ay, by), py));
                int dy = py - nearestY;
                intersects = Math.abs(px - ax) < clearance && dy * dy
                        + (px - ax) * (px - ax) < clearance * clearance;
            } else {
                intersects = false;
            }
            if (intersects) collisions++;
        }
        return collisions;
    }

    /**
     * Draw a compact, symmetric arrow whose final pixel is exactly centered
     * on the destination node. The old stepped shape extended past its
     * supplied endpoint, which made vertical arrows look offset.
     */
    private void drawVerticalArrowHead(GuiGraphics graphics, int x, int y, int direction, int color) {
        int sign = direction >= 0 ? 1 : -1;
        for (int row = 0; row <= 5; row++) {
            int rowY = y - sign * (5 - row);
            int halfWidth = 5 - row;
            graphics.fill(x - halfWidth, rowY, x + halfWidth + 1, rowY + 1, color);
        }
    }

    /**
     * Routes branches which advance up or down into the CENTER of the target
     * node. Their final leg is vertical, independent of the horizontal
     * distance between the two nodes.
     */
    private void drawVerticalTargetConnection(
            GuiGraphics graphics, int x0, int y0, int x1, int y1, int color,
            Map<ResourceLocation, int[]> positions, ResourceLocation fromId, ResourceLocation toId
    ) {
        int direction = Integer.compare(y1, y0);
        if (direction == 0) return;

        int sourceEdgeY = y0 + direction * NODE_RADIUS;
        int targetTipY = y1 - direction * NODE_RADIUS;
        int arrowBaseY = targetTipY - direction * 5;
        if (direction * (arrowBaseY - sourceEdgeY) <= 1) return;

        if (x0 == x1) {
            drawWireVertical(graphics, x0, sourceEdgeY, arrowBaseY, color);
            drawVerticalArrowHead(graphics, x1, targetTipY, direction, color);
            return;
        }

        int middleY = (sourceEdgeY + arrowBaseY) / 2;
        int bestLaneY = middleY;
        int bestCollisions = Integer.MAX_VALUE;
        int bestDistance = Integer.MAX_VALUE;

        for (int offset : new int[]{0, -12, 12, -24, 24, -36, 36}) {
            int laneY = middleY + offset;
            if (laneY < graphY + 8 || laneY > graphY + graphHeight - 8) continue;

            int collisions = countPathIntersections(
                    x0, sourceEdgeY, x0, laneY, positions, fromId, toId)
                    + countPathIntersections(
                    x0, laneY, x1, laneY, positions, fromId, toId)
                    + countPathIntersections(
                    x1, laneY, x1, arrowBaseY, positions, fromId, toId);
            int distance = Math.abs(offset);
            if (collisions < bestCollisions
                    || (collisions == bestCollisions && distance < bestDistance)) {
                bestCollisions = collisions;
                bestDistance = distance;
                bestLaneY = laneY;
            }
        }

        drawWireVertical(graphics, x0, sourceEdgeY, bestLaneY, color);
        drawWireHorizontal(graphics, x0, x1, bestLaneY, color);
        drawWireVertical(graphics, x1, bestLaneY, arrowBaseY, color);
        drawJunction(graphics, x0, bestLaneY, color);
        drawJunction(graphics, x1, bestLaneY, color);
        drawVerticalArrowHead(graphics, x1, targetTipY, direction, color);
    }

    private void drawBranchConnection(
            GuiGraphics graphics, int x0, int y0, int x1, int y1, String state,
            Map<ResourceLocation, int[]> positions, ResourceLocation fromId, ResourceLocation toId
    ) {
        int color = connectorColor(state);
        if (y0 != y1) {
            drawVerticalTargetConnection(graphics, x0, y0, x1, y1, color,
                    positions, fromId, toId);
            return;
        }
        if (x1 <= x0) return;

        int startX = x0 + NODE_RADIUS;
        int endX = x1 - NODE_RADIUS - CONNECTOR_ARROW_TIP;
        if (endX <= startX + 4) return;

        // Keep the existing horizontal route: its arrowheads were already
        // aligned correctly and do not need a visual change.
        int centerLaneX = startX + (endX - startX) / 2;
        int bestLaneX = centerLaneX;
        int bestXCollisions = Integer.MAX_VALUE;
        for (int offset : new int[]{0, -8, 8}) {
            int laneX = Math.max(startX + 3, Math.min(endX - 3, centerLaneX + offset));
            int collisions = countPathIntersections(startX, y0, laneX, y0, positions, fromId, toId)
                    + countPathIntersections(laneX, y0, laneX, y1, positions, fromId, toId)
                    + countPathIntersections(laneX, y1, endX, y1, positions, fromId, toId);
            if (collisions < bestXCollisions
                    || (collisions == bestXCollisions
                    && Math.abs(laneX - centerLaneX) < Math.abs(bestLaneX - centerLaneX))) {
                bestXCollisions = collisions;
                bestLaneX = laneX;
            }
        }

        if (bestXCollisions == 0) {
            drawWireHorizontal(graphics, startX, bestLaneX, y0, color);
            drawWireHorizontal(graphics, bestLaneX, endX, y1, color);
            drawJunction(graphics, bestLaneX, y0, color);
            drawJunction(graphics, endX, y1, color);
            drawArrowHead(graphics, endX, y1, color);
            return;
        }

        // If a horizontal link has to dodge another node, enter the target
        // from above or below at its exact center rather than at its left rim.
        int middleY = y0;
        int bestLaneY = middleY - 36;
        int bestYCollisions = Integer.MAX_VALUE;
        int bestDistance = Integer.MAX_VALUE;
        int targetDirection = 1;
        int targetTipY = y1 - NODE_RADIUS;
        int arrowBaseY = targetTipY - 5;
        for (int offset : new int[]{-56, -44, -32, 32, 44, 56}) {
            int candidateY = middleY + offset;
            if (candidateY < graphY + 8 || candidateY > graphY + graphHeight - 8) continue;
            int direction = candidateY < y1 ? 1 : -1;
            int candidateTipY = y1 - direction * NODE_RADIUS;
            int candidateBaseY = candidateTipY - direction * 5;
            // The route must approach the arrowhead from its base side. A
            // lane inside the arrowhead would make the line look misdirected.
            if (direction * (candidateBaseY - candidateY) <= 1) continue;
            int collisions = countPathIntersections(startX, y0, startX, candidateY,
                    positions, fromId, toId)
                    + countPathIntersections(startX, candidateY, x1, candidateY,
                    positions, fromId, toId)
                    + countPathIntersections(x1, candidateY, x1, candidateBaseY,
                    positions, fromId, toId);
            int distance = Math.abs(offset);
            if (collisions < bestYCollisions
                    || (collisions == bestYCollisions && distance < bestDistance)) {
                bestYCollisions = collisions;
                bestDistance = distance;
                bestLaneY = candidateY;
                targetDirection = direction;
                targetTipY = candidateTipY;
                arrowBaseY = candidateBaseY;
            }
        }

        drawWireVertical(graphics, startX, y0, bestLaneY, color);
        drawWireHorizontal(graphics, startX, x1, bestLaneY, color);
        drawWireVertical(graphics, x1, bestLaneY, arrowBaseY, color);
        drawJunction(graphics, startX, bestLaneY, color);
        drawJunction(graphics, x1, bestLaneY, color);
        drawVerticalArrowHead(graphics, x1, targetTipY, targetDirection, color);
    }

    private void drawBranchLabels(GuiGraphics graphics, JsonObject tree, JsonArray nodes) {
        if (!tree.has("branches") || !tree.get("branches").isJsonArray()) return;
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        for (JsonElement element : tree.getAsJsonArray("branches")) {
            if (!element.isJsonObject()) continue;
            JsonObject branch = element.getAsJsonObject();
            if (!branch.has("root") || !branch.has("title")) continue;
            ResourceLocation root = ResourceLocation.tryParse(branch.get("root").getAsString());
            int[] point = positions.get(root);
            if (point == null) continue;
            Component label = Component.translatable(branch.get("title").getAsString());
            int labelWidth = Math.min(graphWidth - 8, font.width(label));
            int x = Math.max(graphX + 4, Math.min(graphX + graphWidth - labelWidth - 4,
                    point[0] - labelWidth / 2));
            int y = Math.max(graphY + 3, point[1] - NODE_SIZE / 2 - 13);
            graphics.drawString(font, label, x, y, 0xFFB7A17D, false);
        }
    }

    private boolean rectanglesIntersect(int ax, int ay, int aw, int ah,
                                        int bx, int by, int bw, int bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    private void fillCircle(GuiGraphics graphics, int centerX, int centerY, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int halfWidth = (int) Math.floor(Math.sqrt(radius * radius - row * row));
            graphics.fill(centerX - halfWidth, centerY + row,
                    centerX + halfWidth + 1, centerY + row + 1, color);
        }
    }

    private boolean isPointOnNode(double mouseX, double mouseY, int centerX, int centerY) {
        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        int radius = dot;
        return dx * dx + dy * dy <= radius * radius;
    }

    private void drawNodes(GuiGraphics graphics, JsonArray nodes, int mouseX, int mouseY) {
        Map<ResourceLocation, int[]> positions = buildPositions(nodes);
        int labelWidth = Math.max(62, Math.min(118, Math.round(scaleX * 1.8F)));

        for (JsonElement element : nodes) {
            if (!element.isJsonObject()) continue;
            JsonObject node = element.getAsJsonObject();
            ResourceLocation id = nodeId(node);
            int[] point = positions.get(id);
            if (point == null) continue;

            if (point[0] < graphX - NODE_SIZE || point[0] > graphX + graphWidth + NODE_SIZE
                    || point[1] < graphY - NODE_SIZE || point[1] > graphY + graphHeight + NODE_SIZE) continue;

            boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), id);
            boolean applied = hasSelectedEnchantmentApplied(node);
            boolean selected = id.equals(selectedNodeId);
            boolean hovered = isPointOnNode(mouseX, mouseY, point[0], point[1]);
            String visualState = getNodeVisualState(node);
            int frameColor = nodeStateColor(visualState);
            int fillColor = nodeStateFill(visualState);

            int tint=rarityColor(node);
            boolean gold=tint==0xFFE0B75D;
            if(gold || selected || hovered) fillCircle(graphics,point[0],point[1],dot+3,gold?0x66ffbf43:0x5579cdff);
            if(gold){
                int px=point[0],py=point[1]-dot-3;
                fillCircle(graphics,px,py,2,0xffffdb75);
                graphics.fill(px,py-4,px+1,py+4,0xffffefa1);
            }
            if(dot<17){
                fillCircle(graphics,point[0],point[1],dot,selected||hovered?0xffffffff:gold?tint:frameColor);
                fillCircle(graphics,point[0],point[1],Math.max(1,dot-2),0xff122339);
                if(dot>=11) graphics.renderItem(new ItemStack(Items.ENCHANTED_BOOK),point[0]-8,point[1]-8);
                else fillCircle(graphics,point[0],point[1],Math.max(1,dot/3),tint);
                continue;
            }
            if (selected || hovered) {
                fillCircle(graphics, point[0], point[1], NODE_SIZE / 2 + 5, 0xFFE8D9B8);
            }
            fillCircle(graphics, point[0], point[1], NODE_SIZE / 2 + 3, 0xFF0D0C0A);
            fillCircle(graphics, point[0], point[1], NODE_SIZE / 2 + 1, frameColor);
            fillCircle(graphics, point[0], point[1], NODE_SIZE / 2 - 2, fillColor);
            fillCircle(graphics, point[0], point[1], NODE_SIZE / 2 - 5, 0xFF1B1916);

            boolean iconDrawn = false;
            if (node.has("icon")) {
                ResourceLocation icon = ResourceLocation.tryParse(node.get("icon").getAsString());
                if (icon != null && Minecraft.getInstance().getResourceManager().getResource(icon).isPresent()) {
                    blitTexture(graphics, icon, point[0] - 8, point[1] - 8, 16, 16, 16, 16);
                    iconDrawn = true;
                }
            }
            if (!iconDrawn) graphics.renderItem(new ItemStack(Items.ENCHANTED_BOOK), point[0] - 8, point[1] - 8);

            if ("exclusive".equals(node.get("kind").getAsString())) {
                graphics.fill(point[0] + 8, point[1] - 12, point[0] + 12, point[1] - 8, 0xFFE4B96D);
            } else if ("special".equals(node.get("kind").getAsString())) {
                graphics.fill(point[0] + 7, point[1] - 13, point[0] + 13, point[1] - 7, 0xFFFFD56A);
            }

            if (selected || hovered) {
                Component titleText = Component.translatable(node.get("title").getAsString());
                var titleLines = font.split(titleText, labelWidth - 6);
                int visibleLines = Math.min(2, titleLines.size());
                int labelHeight = Math.max(10, visibleLines * 8 + 2);
                int labelY = point[1] - NODE_SIZE / 2 - labelHeight - 5;
                if (labelY < graphY + 3) labelY = point[1] + NODE_SIZE / 2 + 4;
                int labelX = point[0] - labelWidth / 2;
                labelX = Math.max(graphX + 3, Math.min(graphX + graphWidth - labelWidth - 3, labelX));
                graphics.fill(labelX - 3, labelY - 2, labelX + labelWidth + 3,
                        labelY + labelHeight + 2, 0xF01A1814);
                graphics.fill(labelX - 3, labelY - 2, labelX + labelWidth + 3,
                        labelY - 1, frameColor);
                graphics.fill(labelX - 3, labelY + labelHeight + 1, labelX + labelWidth + 3,
                        labelY + labelHeight + 2, 0xFF514638);
                for (int line = 0; line < visibleLines; line++) {
                    graphics.drawCenteredString(font, titleLines.get(line), labelX + labelWidth / 2,
                            labelY + line * 8, MAIN_TEXT);
                }
            }

            if (applied || unlocked) {
                graphics.fill(point[0] + 8, point[1] - 13, point[0] + 15, point[1] - 6,
                        applied ? 0xFFFFD65A : 0xFFE6B35B);
                graphics.drawCenteredString(font, applied ? "✓" : "•",
                        point[0] + 11, point[1] - 12, 0xFF241C10);
            }

            if (unlocked && node.has("enchantment")) {
                ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
                Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
                if (enchantment != null) {
                    int actual = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
                    int allowed = ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId);
                    int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
                    int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
                    graphics.fill(point[0] - 10, point[1] + 8, point[0] + 10, point[1] + 16, 0xE50D0C0A);
                    graphics.drawCenteredString(font, Math.max(actual, allowed) + "/" + maximum,
                            point[0], point[1] + 8, 0xFFE8D8B7);
                }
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
        int centerX = graphCenterX+Math.round(treePanX);
        int centerY = graphCenterY+Math.round(treePanY)+(int)Math.round(yScale);
        fillCircle(graphics, centerX, centerY, 16, 0xFF0D0C0A);
        fillCircle(graphics, centerX, centerY, 14, 0xFFB18A52);
        fillCircle(graphics, centerX, centerY, 11, 0xFF29251F);
        ItemStack display = getHeldItem().isEmpty() ? new ItemStack(Items.BOOK) : getHeldItem();
        graphics.renderItem(display, centerX - 8, centerY - 8);
        graphics.renderItemDecorations(font, display, centerX - 8, centerY - 8);
    }

    private String rankEffect(ResourceLocation id,int n,JsonObject node){
        String key="imperio.rank."+id.getNamespace()+"."+id.getPath()+"."+n;
        if(I18n.exists(key)) return I18n.get(key);
        return switch(id.toString()){
            case "imperio_enchantment_mastery:latent_ember" -> "Fuego al activarse: "+(2+n)+" s";
            case "imperio_enchantment_mastery:grave_frost" -> "Lentitud "+(n>=3?"II":"I")+" durante "+(1+n*.5)+" s";
            case "imperio_enchantment_mastery:crypt_venom" -> "Veneno "+(n>=3?"II":"I")+" durante "+(1.5+n*.75)+" s";
            case "imperio_enchantment_mastery:crimson_bleed" -> "Sangrado: "+Math.min(8,n*1.5)+" % de vida máxima";
            case "imperio_enchantment_mastery:ash_skin","imperio_enchantment_mastery:spell_seal","imperio_enchantment_mastery:crimson_oath","imperio_enchantment_mastery:bulwark" -> "Reducción al activarse: "+4*n+" %";
            case "imperio_enchantment_mastery:steadfast_roots" -> "Reducción al activarse: "+10*n+" %";
            case "imperio_enchantment_mastery:threshold_guardian" -> "Reducción al activarse: "+3*n+" %";
            case "imperio_enchantment_mastery:colossus_cuirass" -> "Reducción: "+4.5*n+" %";
            case "imperio_enchantment_mastery:convergence_living_bastion","imperio_enchantment_mastery:anchor_greaves" -> "Reducción al activarse: "+3.5*n+" %";
            case "imperio_enchantment_mastery:hungry_armor" -> "Reducción: "+1.5*n+" %";
            case "imperio_enchantment_mastery:oath_weight","imperio_enchantment_mastery:pilgrim_shackles" -> "Reducción: "+2.5*n+" %";
            case "minecraft:sharpness" -> "Daño adicional: +"+(0.5+n*0.5);
            case "minecraft:smite","minecraft:bane_of_arthropods","minecraft:impaling" -> "Daño contra objetivos válidos: +"+(2.5*n);
            case "minecraft:efficiency" -> "Velocidad adicional en bloques adecuados: +"+(n*n+1);
            case "minecraft:power" -> "Bonificación base: +"+(25*(1+n))+" %";
            case "minecraft:respiration" -> "Aire adicional medio: "+(15*n)+" s";
            case "minecraft:fire_aspect" -> "Duración del fuego: "+(4*n)+" s";
            case "minecraft:quick_charge" -> "Reducción de carga: "+(0.25*n)+" s";
            case "minecraft:feather_falling" -> "Reducción de caída: "+Math.min(80,12*n)+" % antes de combinar protecciones";
            case "minecraft:protection" -> "Reducción aplicable: "+Math.min(80,4*n)+" % antes de combinar protecciones";
            case "imperio_enchantment_mastery:blood_debt" -> "Recupera "+(12*n)+" % del daño reciente (5 s). Máximo: "+(1.5*n)+" puntos de vida por golpe.";
            case "imperio_enchantment_mastery:butcher_oath","imperio_enchantment_mastery:hollow_oath","imperio_enchantment_mastery:penitent_light","imperio_enchantment_mastery:giant_weight" -> "Daño condicional: +"+8*n+" %";
            case "imperio_enchantment_mastery:hunter_mark" -> "Daño al objetivo marcado: +"+6*n+" %";
            case "imperio_enchantment_mastery:lone_executioner","imperio_enchantment_mastery:shadow_threshold" -> "Daño condicional: +"+5*n+" %";
            case "imperio_enchantment_mastery:horde_reaper" -> "Daño por enemigo válido: +"+2.5*n+" %";
            case "imperio_enchantment_mastery:brittle_steel" -> "Daño por punto de armadura: +"+1.25*n+" % · Límite: 20 %";
            case "imperio_enchantment_mastery:armor_breaker" -> "Daño por punto de armadura: +"+(4*n/10.0)+" % · Límite: 24 %";
            case "imperio_enchantment_mastery:sentence" -> "Daño condicional: +"+15*n+" %";
            case "imperio_enchantment_mastery:crystal_edge" -> "Daño condicional: +"+18*n+" %";
            case "imperio_enchantment_mastery:convergence_crimson_harvester" -> "Daño condicional: +"+25*n+" %";
            case "imperio_enchantment_mastery:duelist_step" -> "Daño condicional: +"+10*n+" %";
            case "imperio_enchantment_mastery:counteredge","imperio_enchantment_mastery:vital_offering" -> "Daño condicional: +"+12*n+" %";
            case "imperio_enchantment_mastery:phantom_step" -> "Evasión base: "+(5*Math.min(n,3))+" % · Límite: "+(n==1?25:n==2?40:55)+" %";
            case "imperio_enchantment_mastery:debtor_edge" -> "Daño por impacto consecutivo: +"+(2.5*n)+" % · Máximo: +"+(20*n)+" %";
            case "imperio_enchantment_mastery:titan_hunter" -> "Daño condicional: +"+(5*n+n*(n-1))+" %";
            case "imperio_enchantment_mastery:convergence_colossus_hunter" -> "Daño condicional: +"+25*n+" %";
            case "imperio_enchantment_mastery:oblivion_backstab","imperio_enchantment_mastery:patient_edge" -> "Daño condicional: +"+12*n+" %";
            default -> limit==1?"Efecto de nivel único": "Sin cifra verificada para este nivel.";
        };
    }

    private void drawInfoPanel(GuiGraphics graphics, JsonArray nodes) {
        int top = panelY + 32;
        int bottom = panelY + panelHeight - 30;
        graphics.fill(infoX, top, infoX + infoWidth, bottom, PANEL_BACKGROUND);
        graphics.fill(infoX + 2, top + 2, infoX + infoWidth - 2, top + 27, PANEL_HEADER);
        drawBorder(graphics, infoX, top, infoWidth, bottom - top, BORDER);

        int x = infoX + 12;
        int textWidth = infoWidth - 24;
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.details"),
                x, top + 9, MAIN_TEXT, false);

        browseY=-100;
        requirementLinks.clear();
        blockingNodeId = null;
        blockingEnchantmentName = null;
        JsonObject node = findNode(nodes, selectedNodeId);
        int contentTop = top + 34;
        int buttonY = panelY + panelHeight - 65;
        int contentBottom = buttonY - 8;
        graphics.enableScissor(infoX + 5, contentTop, infoX + infoWidth - 5, contentBottom);
        int y = contentTop + 3 - infoScrollOffset;

        if (node == null) {
            drawWrapped(graphics, Component.translatable("screen.imperio_enchantment_mastery.no_nodes"),
                    x, y, textWidth, MUTED_TEXT);
            graphics.disableScissor();
            return;
        }

        Component titleText = Component.translatable(node.get("title").getAsString());
        Component description = Component.translatable(node.get("description").getAsString());
        int family=theme(node);
        y=drawWrapped(graphics,Component.literal("Rama · "+FULL[family]),x,y,textWidth,ink(family))+4;
        y = drawWrapped(graphics, titleText, x, y, textWidth, 0xFFE6C17A) + 4;
        y = drawWrapped(graphics, description, x, y, textWidth, MUTED_TEXT) + 8;

        boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), nodeId(node));
        String rarity = node.has("rarity") ? node.get("rarity").getAsString()
                : (node.has("kind") ? node.get("kind").getAsString() : "common");
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.rarity"),
                x, y, MUTED_TEXT, false);
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.rarity." + rarity),
                x + 48, y, rarityColor(node), false);
        y += 16;
        if (node.has("choice_group")) {
            graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.choice_group"),
                    x, y, 0xFFE0C18B, false);
            y += 14;
        }

        if (node.has("enchantment")) {
            ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
            Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
            if (enchantment != null) {
                int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
                int allowedLevel = ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId);
                int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
                int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
                y += 2;
                graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.rank",
                        Math.max(allowedLevel, actualLevel), maximum), x, y, MAIN_TEXT, false);
                y += 13;
                graphics.drawString(font, Component.translatable(
                        "screen.imperio_enchantment_mastery.applied_rank", actualLevel), x, y, MUTED_TEXT, false);
                y += 15;
                if(!nodeId(node).equals(browsing)){
                    browsing=nodeId(node);
                    preview=Math.max(1,actualLevel);
                }
                limit=Math.max(1,maximum);
                preview=Math.min(limit,preview);
                if(y>=contentTop && y+16<contentBottom) browseY=y;
                graphics.fill(x,y,x+textWidth,y+16,0xff162f47);
                graphics.drawCenteredString(font,"<   Nivel "+preview+" / "+limit+"   >",x+textWidth/2,y+4,rarityColor(node));
                y+=20;
                y=drawWrapped(graphics,Component.literal(rankEffect(enchantmentId,preview,node)),x,y,textWidth,0xffacdfff)+6;
                int xpPreview=MaterialCosts.rankExperienceLevels(node,preview==1?"application_costs":"upgrade_costs",preview);
                if(xpPreview>0)y=drawWrapped(graphics,Component.literal((preview==1?"Aplicar":"Mejorar")+" a nivel "+preview+": "+xpPreview+" niveles de XP"),x,y,textWidth,0xffa2db99)+4;
                int price=SkillTreeProgression.yieldFor(node)*4;
                y=drawWrapped(graphics,Component.literal("Fragmentos del equipo: "+SkillTreeProgression.shards(getHeldItem())+
                    " · Si faltan materiales al mejorar, se gastan "+price+" automáticamente. Se requieren niveles de XP."),x,y,textWidth,0xffeaca87)+6;
            }
        } else {
            graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.milestone"),
                    x, y, unlocked ? 0xFF9BC7A5 : MUTED_TEXT, false);
            y += 16;
        }

        y = drawNodeRequirements(graphics, node, nodes, x, y, textWidth) + 5;

        boolean awaitingTable = isAwaitingTableApplication(node);
        JsonArray materials = getCurrentMaterialCost(node);
        int experienceCost = getCurrentExperienceLevelsCost(node);
        if (awaitingTable) {
            y = drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.ready_for_table"),
                    x, y, textWidth, 0xFF9BC7A5) + 3;
            y = drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.table_cost"),
                    x, y, textWidth, 0xFFE0C18B) + 5;
            y = drawMaterialCosts(graphics, materials, x, y, textWidth) + 3;
            if (experienceCost > 0) {
                y = drawExperienceCost(graphics, experienceCost, x, y, textWidth) + 5;
            }
        } else if (!materials.isEmpty() || experienceCost > 0) {
            graphics.drawString(font, Component.translatable(unlocked
                    ? "screen.imperio_enchantment_mastery.next_upgrade_cost"
                    : "screen.imperio_enchantment_mastery.unlock_cost"), x, y, 0xFFE0C18B, false);
            y += 13;
            if (!materials.isEmpty()) {
                y = drawMaterialCosts(graphics, materials, x, y, textWidth) + 3;
            }
            if (experienceCost > 0) {
                y = drawExperienceCost(graphics, experienceCost, x, y, textWidth) + 5;
            }
        } else if (unlocked && node.has("enchantment")) {
            graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.max_rank"),
                    x, y, 0xFF9BC7A5, false);
            y += 16;
        }

        String reason = getUnlockBlockReason(node);
        String visualState = getNodeVisualState(node, reason);
        if (reason == null) {
            String stateKey = unlocked
                    ? (hasSelectedEnchantmentApplied(node)
                        ? "screen.imperio_enchantment_mastery.node_applied"
                        : "screen.imperio_enchantment_mastery.node_unlocked")
                    : "screen.imperio_enchantment_mastery.node_available";
            y = drawWrapped(graphics, Component.translatable(stateKey),
                    x, y, textWidth, nodeStateColor(visualState)) + 5;
        } else {
            y = drawWrapped(graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.block." + reason),
                    x, y, textWidth, nodeStateColor(visualState)) + 3;
            if (blockingEnchantmentName != null) {
                Component detail = Component.translatable(
                        "screen.imperio_enchantment_mastery.block."
                                + ("choice_locked".equals(reason) ? "choice_locked_named" : "incompatible_existing_named"),
                        blockingEnchantmentName
                );
                int detailTop = y;
                int detailBottom = drawWrapped(graphics, detail, x, y, textWidth, 0xFFE0C18B);
                if (blockingNodeId != null) {
                    requirementLinks.add(new RequirementLink(x, detailTop, x + textWidth, detailBottom, blockingNodeId));
                }
                y = detailBottom + 5;
            } else {
                y += 5;
            }
        }

        if (node.has("effect_description")) {
            graphics.fill(x, y, x + textWidth, y + 1, 0xFF51483B);
            y += 8;
            graphics.drawString(font,
                    Component.translatable("screen.imperio_enchantment_mastery.effect_description"),
                    x, y, 0xFFE0C18B, false);
            y += 13;
            Component effectText = Component.translatable(node.get("effect_description").getAsString());
            for (String effectLine : effectText.getString().split("\\n")) {
                String trimmed = effectLine.stripLeading();
                int effectColor = trimmed.startsWith("✚") ? 0xFF9FD7A4
                        : trimmed.startsWith("−") ? 0xFFE18A80
                        : trimmed.startsWith("◷") || trimmed.startsWith("◎")
                        || trimmed.startsWith("⚔") || trimmed.startsWith("◆")
                        ? 0xFFE0C18B : MAIN_TEXT;
                y = drawWrapped(graphics, Component.literal(effectLine),
                        x, y, textWidth, effectColor) + 2;
            }
            y += 2;
        }

        infoContentHeight = Math.max(0, y + infoScrollOffset - (contentTop + 3));
        infoScrollOffset = Math.min(infoScrollOffset,
                Math.max(0, infoContentHeight - (contentBottom - contentTop)));
        graphics.disableScissor();
        drawUnlockButton(graphics, reason == null, unlocked, node, reason);
        if (hasSelectedEnchantmentApplied(node)) {
            drawRemoveEnchantmentButton(graphics);
        }
    }

    private int drawNodeRequirements(
            GuiGraphics graphics, JsonObject node, JsonArray nodes, int x, int y, int width
    ) {
        if (!node.has("requirements") || !node.get("requirements").isJsonArray()
                || node.getAsJsonArray("requirements").isEmpty()) return y;

        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.requirements"),
                x, y, 0xFFE0C18B, false);
        y += 13;
        ItemStack held = getHeldItem();
        for (JsonElement element : node.getAsJsonArray("requirements")) {
            if (!element.isJsonObject()) continue;
            JsonObject requirement = element.getAsJsonObject();
            String type = requirement.has("type") ? requirement.get("type").getAsString() : "";
            String label;
            boolean met = true;
            ResourceLocation missingNode = null;
            List<ResourceLocation> missingAlternatives = new ArrayList<>();

            if ("node_unlocked".equals(type)) {
                ResourceLocation requiredId = ResourceLocation.tryParse(requirement.get("node").getAsString());
                JsonObject requiredNode = findNode(nodes, requiredId);
                label = requiredNode == null ? requirement.get("node").getAsString()
                        : Component.translatable(requiredNode.get("title").getAsString()).getString();
                met = requiredId != null && ItemMasteryData.hasUnlockedNode(held, requiredId);
                if (!met) missingNode = requiredId;
            } else if ("node_unlocked_any".equals(type)) {
                JsonArray alternatives = requirement.getAsJsonArray("nodes");
                List<String> labels = new ArrayList<>();
                met = false;
                for (JsonElement alternative : alternatives) {
                    ResourceLocation requiredId = ResourceLocation.tryParse(alternative.getAsString());
                    JsonObject requiredNode = findNode(nodes, requiredId);
                    if (requiredNode != null) {
                        labels.add(Component.translatable(requiredNode.get("title").getAsString()).getString());
                    }
                    if (requiredId != null && ItemMasteryData.hasUnlockedNode(held, requiredId)) {
                        met = true;
                    } else if (requiredId != null) {
                        missingAlternatives.add(requiredId);
                    }
                }
                label = String.join(" / ", labels);
            } else if ("item_tag".equals(type)) {
                ResourceLocation tagId = ResourceLocation.tryParse(requirement.get("tag").getAsString());
                label = Component.translatable("screen.imperio_enchantment_mastery.req_equipment").getString();
                met = tagId != null && held.is(TagKey.create(Registries.ITEM, tagId));
            } else if ("player_level".equals(type)) {
                int level = requirement.has("level") ? requirement.get("level").getAsInt() : 0;
                label = Component.translatable("screen.imperio_enchantment_mastery.req_level", level).getString();
                Minecraft minecraft = Minecraft.getInstance();
                met = minecraft.player != null && minecraft.player.experienceLevel >= level;
            } else {
                label = Component.translatable("screen.imperio_enchantment_mastery.req_special").getString();
            }

            if (!met && !missingAlternatives.isEmpty()) {
                y = drawWrapped(graphics,
                        Component.translatable("screen.imperio_enchantment_mastery.req_one_of"),
                        x + 2, y, width - 2, 0xFFB7AC99) + 1;
                for (ResourceLocation alternativeId : missingAlternatives) {
                    JsonObject alternativeNode = findNode(nodes, alternativeId);
                    String alternativeName = alternativeNode != null && alternativeNode.has("title")
                            ? Component.translatable(alternativeNode.get("title").getAsString()).getString()
                            : alternativeId.toString();
                    int linkTop = y;
                    int linkBottom = drawWrapped(graphics, Component.literal("› " + alternativeName),
                            x + 4, y, width - 4, 0xFFE0C18B);
                    requirementLinks.add(new RequirementLink(x + 2, linkTop, x + width, linkBottom, alternativeId));
                    y = linkBottom + 1;
                }
                continue;
            }

            int lineTop = y;
            Component line = Component.literal(met ? "✓ " + label : "› Falta: " + label);
            int lineBottom = drawWrapped(graphics, line, x + 2, y, width - 2,
                    met ? 0xFF9BC7A5 : 0xFFE0C18B);
            if (!met && missingNode != null) {
                requirementLinks.add(new RequirementLink(x + 2, lineTop, x + width, lineBottom, missingNode));
            }
            y = lineBottom + 1;
        }
        return y;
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

    private int drawExperienceCost(GuiGraphics graphics, int requiredLevels, int x, int y, int textWidth) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return y;
        }
        boolean creative = minecraft.player.getAbilities().instabuild;
        int availableLevels = minecraft.player.experienceLevel;
        boolean canPay = creative || availableLevels >= requiredLevels;
        ItemStack icon = new ItemStack(Items.EXPERIENCE_BOTTLE);
        graphics.renderItem(icon, x, y - 2);
        Component costText = creative
                ? Component.translatable("screen.imperio_enchantment_mastery.experience_cost_creative",
                        requiredLevels)
                : Component.translatable("screen.imperio_enchantment_mastery.experience_cost",
                        requiredLevels, availableLevels);
        String label = costText.getString();
        if (font.width(label) > textWidth - 24) {
            label = font.plainSubstrByWidth(label, Math.max(30, textWidth - 24));
        }
        graphics.drawString(font, label, x + 22, y + 3,
                canPay ? MAIN_TEXT : 0xFFD58E83, false);
        return y + 18;
    }

    private int getCurrentExperienceLevelsCost(JsonObject node) {
        if (node == null) {
            return 0;
        }
        boolean unlocked = ItemMasteryData.hasUnlockedNode(getHeldItem(), nodeId(node));
        if (!unlocked) {
            return MaterialCosts.unlockExperienceLevels(node);
        }
        if (!node.has("enchantment")) {
            return 0;
        }
        if (isAwaitingTableApplication(node)) {
            int initialLevel = node.has("initial_level")
                    ? Math.max(1, node.get("initial_level").getAsInt()) : 1;
            return MaterialCosts.rankExperienceLevels(node, "application_costs", initialLevel);
        }

        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null
                ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return 0;
        }
        int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
        int currentLevel = Math.max(actualLevel,
                ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId));
        int configuredMaximum = node.has("max_level")
                ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
        int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
        int nextLevel = currentLevel + 1;
        return nextLevel > maximum
                ? 0 : MaterialCosts.rankExperienceLevels(node, "upgrade_costs", nextLevel);
    }

    private boolean isAwaitingTableApplication(JsonObject node) {
        if (node == null || !node.has("enchantment")) {
            return false;
        }
        ResourceLocation id = nodeId(node);
        if (id == null || !ItemMasteryData.hasUnlockedNode(getHeldItem(), id)) {
            return false;
        }
        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null
                ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        return enchantment != null
                && EnchantmentHelper.getTagEnchantmentLevel(enchantment, getHeldItem()) <= 0;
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
        if (isAwaitingTableApplication(node)) {
            int initialLevel = node.has("initial_level")
                    ? Math.max(1, node.get("initial_level").getAsInt()) : 1;
            JsonArray applicationMaterials = MaterialCosts.rankMaterials(node, "application_costs", initialLevel);
            return applicationMaterials == null
                    ? MaterialCosts.defaultApplicationCost() : applicationMaterials;
        }
        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        if (enchantment == null) {
            return new JsonArray();
        }
        int actualLevel = EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem());
        int currentLevel = Math.max(actualLevel, ItemMasteryData.getEnchantmentCap(getHeldItem(), enchantmentId));
        int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
        int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
        int nextLevel = currentLevel + 1;
        if (nextLevel > maximum) {
            return new JsonArray();
        }

        JsonArray upgradeMaterials = MaterialCosts.rankMaterials(node, "upgrade_costs", nextLevel);
        return upgradeMaterials == null || upgradeMaterials.isEmpty()
                ? MaterialCosts.defaultUpgradeCost(nextLevel) : upgradeMaterials;
    }

    private boolean hasSelectedEnchantmentApplied(JsonObject node) {
        if (node == null || !node.has("enchantment")) {
            return false;
        }
        ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
        Enchantment enchantment = enchantmentId == null
                ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
        return enchantment != null
                && EnchantmentHelper.getItemEnchantmentLevel(enchantment, getHeldItem()) > 0;
    }

    private void drawRemoveEnchantmentButton(GuiGraphics graphics) {
        int x = infoX + 10;
        int y = panelY + panelHeight - 45;
        int w = infoWidth - 20;
        int h = 15;
        graphics.fill(x, y, x + w, y + h, 0xFF3D2927);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFF9D6256);
        drawBorder(graphics, x, y, w, h, 0xFF8B625A);
        graphics.drawCenteredString(font,
                Component.translatable("screen.imperio_enchantment_mastery.remove_enchantment"),
                x + w / 2, y + 4, 0xFFE8C7BE);
    }

    private void drawUnlockButton(
            GuiGraphics graphics, boolean available, boolean unlocked, JsonObject node, String reason
    ) {
        int x = infoX + 10;
        int y = panelY + panelHeight - 65;
        int w = infoWidth - 20;
        int h = 18;
        String visualState = getNodeVisualState(node);
        graphics.fill(x, y, x + w, y + h, nodeStateFill(visualState));
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, nodeStateColor(visualState));
        graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0xFF161411);
        drawBorder(graphics, x, y, w, h, nodeStateColor(visualState));

        boolean milestoneComplete = unlocked && !node.has("enchantment");
        String key = milestoneComplete ? "screen.imperio_enchantment_mastery.milestone_complete"
                : "maxed".equals(reason) ? "screen.imperio_enchantment_mastery.max_rank"
                : "materials".equals(reason) ? "screen.imperio_enchantment_mastery.missing_materials"
                : "experience".equals(reason) ? "screen.imperio_enchantment_mastery.missing_experience"
                : reason != null ? "screen.imperio_enchantment_mastery.locked"
                : isAwaitingTableApplication(node) ? "screen.imperio_enchantment_mastery.enchant_at_table"
                : unlocked ? "screen.imperio_enchantment_mastery.upgrade"
                : "screen.imperio_enchantment_mastery.unlock";
        graphics.drawCenteredString(font, Component.translatable(key), x + w / 2, y + 7,
                available ? MAIN_TEXT : MUTED_TEXT);
    }

    private String getUnlockBlockReason(JsonObject node) {
        blockingNodeId = null;
        blockingEnchantmentName = null;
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
            int actualLevel = EnchantmentHelper.getTagEnchantmentLevel(enchantment, stack);
            if (actualLevel <= 0) {
                int initialLevel = node.has("initial_level")
                        ? Math.max(1, node.get("initial_level").getAsInt()) : 1;
                return ItemMasteryData.getEnchantmentCap(stack, enchantmentId) >= initialLevel
                        ? null : "rank_locked";
            }
            int currentLevel = Math.max(actualLevel, ItemMasteryData.getEnchantmentCap(stack, enchantmentId));
            int configuredMaximum = node.has("max_level") ? node.get("max_level").getAsInt() : enchantment.getMaxLevel();
            int maximum = Math.min(configuredMaximum, ApotheosisSupport.getMaxLevel(enchantment));
            if (currentLevel >= maximum) {
                return "maxed";
            }
        } else if ("exclusive".equals(node.get("kind").getAsString())
                || "special".equals(node.get("kind").getAsString())) {
            ResourceLocation group = ResourceLocation.tryParse(node.get("choice_group").getAsString());
            String chosen = ItemMasteryData.getChosenChoice(stack, group);
            if (chosen != null && !chosen.equals(id.toString())) {
                blockingNodeId = ResourceLocation.tryParse(chosen);
                JsonObject chosenNode = findNode(getNodes(getTreeDocument()), blockingNodeId);
                if (chosenNode != null && chosenNode.has("title")) {
                    blockingEnchantmentName = Component.translatable(chosenNode.get("title").getAsString());
                }
                return "choice_locked";
            }
        }

        if (!unlocked && node.has("enchantment")) {
            ResourceLocation enchantmentId = ResourceLocation.tryParse(node.get("enchantment").getAsString());
            Enchantment selected = enchantmentId == null
                    ? null : ForgeRegistries.ENCHANTMENTS.getValue(enchantmentId);
            if (selected != null) {
                if (!selected.canEnchant(stack) && !stack.canApplyAtEnchantingTable(selected)) {
                    return "incompatible_item";
                }
                for (Enchantment existing : EnchantmentHelper.getEnchantments(stack).keySet()) {
                    if (existing != selected
                            && !io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments.areCompatible(selected, existing)) {
                        ResourceLocation existingId = ForgeRegistries.ENCHANTMENTS.getKey(existing);
                        blockingNodeId = findNodeForEnchantment(getNodes(getTreeDocument()), existingId);
                        blockingEnchantmentName = Component.translatable(existing.getDescriptionId());
                        JsonObject existingNode = findNode(getNodes(getTreeDocument()), blockingNodeId);
                        if (existingNode != null && existingNode.has("title")) {
                            blockingEnchantmentName = Component.translatable(existingNode.get("title").getAsString());
                        }
                        return "incompatible_existing";
                    }
                }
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
        if (!MaterialCosts.hasMaterials(Minecraft.getInstance().player, cost)
                && !(ItemMasteryData.hasUnlockedNode(stack,nodeId(node)) && hasSelectedEnchantmentApplied(node)
                && SkillTreeProgression.shards(stack)>=4*SkillTreeProgression.yieldFor(node))) {
            return "materials";
        }
        if (!MaterialCosts.hasExperienceLevels(
                Minecraft.getInstance().player, getCurrentExperienceLevelsCost(node))) {
            return "experience";
        }
        return null;
    }

    private String getNodeVisualState(JsonObject node) {
        return getNodeVisualState(node, getUnlockBlockReason(node));
    }

    private String getNodeVisualState(JsonObject node, String reason) {
        if (node == null) return "locked";
        ResourceLocation id = nodeId(node);
        if (id != null && ItemMasteryData.hasUnlockedNode(getHeldItem(), id)) return "acquired";
        if (reason == null) return "available";
        return switch (reason) {
            case "incompatible_item", "incompatible_existing", "choice_locked" -> "incompatible";
            default -> "locked";
        };
    }

    private int nodeStateColor(String state) {
        return switch (state) {
            case "acquired" -> 0xFFFFD65A;
            case "available" -> 0xFFFFA34A;
            case "incompatible" -> 0xFFE05A52;
            default -> 0xFF85878B;
        };
    }

    private int nodeStateFill(String state) {
        return switch (state) {
            case "acquired" -> 0xFF55451F;
            case "available" -> 0xFF57371F;
            case "incompatible" -> 0xFF542522;
            default -> 0xFF323230;
        };
    }

    private void drawStatusLegend(GuiGraphics graphics) {
        if (graphWidth < 260 || graphHeight < 90) return;
        int x = graphX + 7;
        int y = graphY + graphHeight - 36;
        graphics.fill(x, y, x + 246, y + 30, 0xE5100F0D);
        drawBorder(graphics, x, y, 246, 30, 0xFF51483B);
        drawLegendEntry(graphics, x + 7, y + 6, "acquired",
                "screen.imperio_enchantment_mastery.legend.acquired");
        drawLegendEntry(graphics, x + 129, y + 6, "available",
                "screen.imperio_enchantment_mastery.legend.available");
        drawLegendEntry(graphics, x + 7, y + 18, "locked",
                "screen.imperio_enchantment_mastery.legend.locked");
        drawLegendEntry(graphics, x + 129, y + 18, "incompatible",
                "screen.imperio_enchantment_mastery.legend.incompatible");
    }

    private void drawLegendEntry(GuiGraphics graphics, int x, int y, String state, String key) {
        graphics.fill(x, y + 1, x + 6, y + 7, nodeStateColor(state));
        graphics.drawString(font, Component.translatable(key), x + 10, y, 0xFFE0D8CA, false);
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

    private int getTreeMaxPanY(){return Math.round(graphHeight*treeZoom/2);}
    private int getTreeMaxPanX(){return Math.round(graphWidth*treeZoom/2);}

    private void clampTreePan() {
        int maxY = getTreeMaxPanY();
        int maxX = getTreeMaxPanX();
        treePanY = Math.max(-maxY, Math.min(maxY, treePanY));
        treePanX = Math.max(-maxX, Math.min(maxX, treePanX));
    }

    private void zoomTreeAt(float factor, double anchorX, double anchorY) {
        float oldZoom = treeZoom;
        float newZoom = Math.max(0.55F, Math.min(6F, oldZoom * factor));
        if (Math.abs(newZoom - oldZoom) < 0.001F) return;

        float ratio = newZoom / oldZoom;
        float originX = graphCenterX;
        treePanX = (float) (anchorX - originX
                - (anchorX - originX - treePanX) * ratio);
        treePanY = (float) (anchorY - graphCenterY
                - (anchorY - graphCenterY - treePanY) * ratio);
        treeZoom = newZoom;
        clampTreePan();
    }

    private int treeZoomControlsX() {
        return graphX + graphWidth - 75;
    }

    private int treeZoomControlsY() {
        return graphY + 5;
    }

    private void drawTreeControls(GuiGraphics graphics) {
        int x = treeZoomControlsX();
        int y = treeZoomControlsY();
        int percent = Math.round(treeZoom * 100.0F);
        drawButtonBox(graphics, x, y, 18, 15);
        graphics.drawCenteredString(font, "−", x + 9, y + 3, MAIN_TEXT);
        graphics.fill(x + 20, y, x + 51, y + 15, 0xE51A1814);
        drawBorder(graphics, x + 20, y, 31, 15, BORDER);
        graphics.drawCenteredString(font, percent + "%", x + 35, y + 4, MAIN_TEXT);
        drawButtonBox(graphics, x + 53, y, 18, 15);
        graphics.drawCenteredString(font, "+", x + 62, y + 3, MAIN_TEXT);
    }

    private void drawButtonBox(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, 0xE52C2821);
        drawBorder(graphics, x, y, w, h, BORDER);
    }

    private int treeScrollbarTrackTop() {
        return graphY + 25;
    }

    private int treeScrollbarTrackBottom() {
        return graphY + graphHeight - 8;
    }

    private int treeScrollbarThumbHeight() {
        int trackHeight = Math.max(1, treeScrollbarTrackBottom() - treeScrollbarTrackTop());
        int maxPan = getTreeMaxPanY();
        if (maxPan <= 0) return trackHeight;
        return Math.min(trackHeight, Math.max(22,
                trackHeight * graphHeight / Math.max(1, graphHeight + maxPan * 2)));
    }

    private int treeScrollbarThumbTop() {
        int top = treeScrollbarTrackTop();
        int trackHeight = Math.max(1, treeScrollbarTrackBottom() - top);
        int thumbHeight = treeScrollbarThumbHeight();
        int travel = Math.max(0, trackHeight - thumbHeight);
        int maxPan = getTreeMaxPanY();
        float progress = maxPan <= 0 ? 0.0F
                : (maxPan - treePanY) / (2.0F * maxPan);
        return top + Math.round(travel * Math.max(0.0F, Math.min(1.0F, progress)));
    }

    private void drawTreeScrollbar(GuiGraphics graphics) {
        int maxPan = getTreeMaxPanY();
        int x = graphX + graphWidth - 8;
        int top = treeScrollbarTrackTop();
        int bottom = treeScrollbarTrackBottom();
        graphics.fill(x, top, x + 4, bottom, 0xFF100F0D);
        graphics.fill(x + 1, top, x + 3, bottom, 0xFF494237);
        int thumbTop = treeScrollbarThumbTop();
        int thumbHeight = treeScrollbarThumbHeight();
        graphics.fill(x - 1, thumbTop, x + 5, thumbTop + thumbHeight, 0xFF171511);
        if (maxPan <= 0) {
            // Keep a visible, subdued side rail even while the whole tree fits.
            graphics.fill(x, thumbTop + 1, x + 4, thumbTop + thumbHeight - 1, 0xFF5A5040);
            return;
        }
        graphics.fill(x, thumbTop + 1, x + 4, thumbTop + thumbHeight - 1, 0xFFB18A52);
        graphics.fill(x + 1, thumbTop + 2, x + 3, thumbTop + thumbHeight - 2, 0xFFD8B77D);
    }

    private boolean isInsideTreeViewport(double mouseX, double mouseY) {
        return mouseX >= graphX && mouseX < graphX + graphWidth - 9
                && mouseY >= graphY && mouseY < graphY + graphHeight;
    }

    private void drawFooter(GuiGraphics graphics) {
        int y = panelY + panelHeight - 18;
        graphics.fill(panelX + 3, panelY + panelHeight - 28,
                panelX + panelWidth - 3, panelY + panelHeight - 3, 0xFF29251F);
        graphics.fill(panelX + 3, panelY + panelHeight - 28,
                panelX + panelWidth - 3, panelY + panelHeight - 27, 0xFF69563C);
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

        if(mouseY>=browseY && mouseY<browseY+16 && mouseX>=infoX+12 && mouseX<infoX+infoWidth-12){
            preview=Math.max(1,Math.min(limit,preview+(mouseX<infoX+infoWidth/2?-1:1)));
            return true;
        }
        int zoomX = treeZoomControlsX();
        int zoomY = treeZoomControlsY();
        if (mouseY >= zoomY && mouseY <= zoomY + 15
                && mouseX >= zoomX && mouseX <= zoomX + 71) {
            if (mouseX < zoomX + 19) {
                zoomTreeAt(0.88F, graphCenterX, graphCenterY);
            } else if (mouseX >= zoomX + 52) {
                zoomTreeAt(1.14F, graphCenterX, graphCenterY);
            } else {
                treeZoom = 1F;
                treePanX = 0.0F;
                treePanY = 0.0F;
                clampTreePan();
            }
            return true;
        }

        int scrollbarX = graphX + graphWidth - 10;
        if (getTreeMaxPanY() > 0 && mouseX >= scrollbarX
                && mouseX <= graphX + graphWidth
                && mouseY >= treeScrollbarTrackTop()
                && mouseY <= treeScrollbarTrackBottom()) {
            int thumbTop = treeScrollbarThumbTop();
            int thumbBottom = thumbTop + treeScrollbarThumbHeight();
            if (mouseY >= thumbTop && mouseY <= thumbBottom) {
                draggingTreeScrollbar = true;
            } else {
                float page = graphHeight * 0.72F;
                treePanY += mouseY < thumbTop ? page : -page;
                clampTreePan();
                draggingTreeScrollbar = true;
                }
            return true;
        }

        int footerY = panelY + panelHeight - 18;
        int closeX = panelX + panelWidth - 66;
        if (mouseX >= closeX && mouseX <= closeX + 54
                && mouseY >= footerY - 4 && mouseY <= footerY + 13) {
            onClose();
            return true;
        }

        int unlockX = infoX + 10;
        int unlockY = panelY + panelHeight - 65;
        int unlockW = infoWidth - 20;
        if (mouseX >= unlockX && mouseX <= unlockX + unlockW
                && mouseY >= unlockY && mouseY <= unlockY + 18) {
            JsonObject tree = getTreeDocument();
            JsonObject node = tree == null ? null : findNode(getNodes(tree), selectedNodeId);
            if (node != null && getUnlockBlockReason(node) == null) {
                ResourceLocation treeId = getTreeId();
                ResourceLocation selectedId = nodeId(node);
                if (treeId != null && selectedId != null) {
                    if (isAwaitingTableApplication(node)) {
                        ImperioNetwork.requestEnchant(treeId, selectedId);
                    } else {
                        ImperioNetwork.requestUnlock(treeId, selectedId);
                    }
                }
            }
            return true;
        }

        int removeY = panelY + panelHeight - 45;
        if (mouseX >= unlockX && mouseX <= unlockX + unlockW
                && mouseY >= removeY && mouseY <= removeY + 15) {
            JsonObject tree = getTreeDocument();
            JsonObject node = tree == null ? null : findNode(getNodes(tree), selectedNodeId);
            if (hasSelectedEnchantmentApplied(node)) {
                ResourceLocation treeId = getTreeId();
                ResourceLocation selectedId = nodeId(node);
                if (treeId != null && selectedId != null) {
                    ImperioNetwork.requestRemoveEnchantment(treeId, selectedId);
                }
            }
            return true;
        }

        JsonObject tree = getTreeDocument();
        if (tree != null) {
            JsonArray currentNodes = getNodes(tree);
            for (RequirementLink link : requirementLinks) {
                if (mouseX >= link.xMin() && mouseX <= link.xMax()
                        && mouseY >= link.yMin() && mouseY <= link.yMax()) {
                    selectedNodeId = link.target();
                    infoScrollOffset = 0;
                    focusNode(link.target(), currentNodes);
                    return true;
                }
            }
            for (Map.Entry<ResourceLocation, int[]> entry : buildPositions(currentNodes).entrySet()) {
                int[] point = entry.getValue();
                if (isInsideTreeViewport(mouseX,mouseY) && isPointOnNode(mouseX, mouseY, point[0], point[1])) {
                    selectedNodeId = entry.getKey();
                    infoScrollOffset = 0;
                    return true;
                }
            }
        }

        if (isInsideTreeViewport(mouseX, mouseY)) {
            draggingTree = true;
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && draggingTreeScrollbar) {
            int travel = Math.max(1,
                    (treeScrollbarTrackBottom() - treeScrollbarTrackTop()) - treeScrollbarThumbHeight());
            int maxPan = getTreeMaxPanY();
            treePanY -= (float) (dragY * (2.0F * maxPan / travel));
            clampTreePan();
            return true;
        }
        if (button == 0 && draggingTree) {
            treePanX += (float) dragX;
            treePanY += (float) dragY;
            clampTreePan();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingTree || draggingTreeScrollbar)) {
            draggingTree = false;
            draggingTreeScrollbar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        calculateLayout();
        if (mouseX >= infoX && mouseX <= infoX + infoWidth
                && mouseY >= panelY + 32 && mouseY <= panelY + panelHeight - 30) {
            int visibleInfoHeight = Math.max(1, panelHeight - 139);
            int maximumInfoScroll = Math.max(0, infoContentHeight - visibleInfoHeight);
            infoScrollOffset = Math.max(0, Math.min(maximumInfoScroll,
                    infoScrollOffset + (delta > 0 ? -18 : 18)));
            return true;
        }
        if (isInsideTreeViewport(mouseX, mouseY)) {
            if (mouseX >= graphX + graphWidth - 20) {
                treePanY += (float) (delta * 28.0F);
                clampTreePan();
            } else {
                zoomTreeAt(delta > 0 ? 1.12F : 0.89F, mouseX, mouseY);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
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

