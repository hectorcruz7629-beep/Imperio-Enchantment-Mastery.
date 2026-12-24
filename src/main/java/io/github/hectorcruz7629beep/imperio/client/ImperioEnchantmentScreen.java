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
    private int mass(ResourceLocation k, Map<ResourceLocation,List<ResourceLocation>> kids){
        int n=0;
        for(var child:kids.get(k)) n+=mass(child,kids);
        return Math.max(1,n);
    }
    private void spread(ResourceLocation k,Map<ResourceLocation,List<ResourceLocation>> kids,double a,double b,int depth){
        double angle=(a+b)/2;
        if(depth>0)chart.put(k,new double[]{depth,angle});
        double step=(b-a)/mass(k,kids);
        for(var child:kids.get(k)){
            double end=a+step*mass(child,kids);
            spread(child,kids,a,end,depth+1);
            a=end;
        }
    }

    private Map<ResourceLocation,int[]> buildPositions(JsonArray nodes){
        StringBuilder key=new StringBuilder();
        for(var e:nodes) key.append(nodeId(e.getAsJsonObject())).append(';');
        if(!signature.contentEquals(key)){
            signature=key.toString();
            chart.clear(); parentOf.clear();
            Map<ResourceLocation,List<ResourceLocation>> kids=new java.util.LinkedHashMap<>();
            kids.put(null,new ArrayList<>());
            for(var e:nodes) kids.put(nodeId(e.getAsJsonObject()),new ArrayList<>());
            for(var e:nodes){
                var node=e.getAsJsonObject();
                var id=nodeId(node);
                if(!node.has("requirements"))continue;
                for(var req:node.getAsJsonArray("requirements")){
                    var r=req.getAsJsonObject();
                    if(!r.has("node") && (!r.has("nodes")||r.getAsJsonArray("nodes").isEmpty()))continue;
                    var p=ResourceLocation.tryParse((r.has("node")?r.get("node"):r.getAsJsonArray("nodes").get(0)).getAsString());
                    if(p==null||!kids.containsKey(p))continue;
                    var test=p;
                    while(test!=null&&!test.equals(id))test=parentOf.get(test);
                    if(test==null){parentOf.put(id,p);break;}
                }
            }
            for(var k:kids.keySet())if(k!=null)kids.get(parentOf.get(k)).add(k);
            spread(null,kids,-Math.PI,Math.PI,0);
            Map<Integer,List<double[]>> rings=new java.util.TreeMap<>();
            for(var v:chart.values()){
                int d=(int)v[0];
                if(!rings.containsKey(d))rings.put(d,new ArrayList<>());
                rings.get(d).add(v);
            }
            double radius=0;
            for(var ring:rings.values()){
                radius=Math.max(radius==0?2.2:radius+1.55,ring.size()*1.22/(2*Math.PI));
                double gap=1.14/radius, last=-Math.PI-gap/2;
                for(int i=0;i<ring.size();i++){
                    var v=ring.get(i);
                    double angle=Math.max(last+gap,Math.min(v[1],Math.PI-gap*(ring.size()-i-.5)));
                    v[0]=radius*Math.cos(angle);v[1]=radius*Math.sin(angle);
                    last=angle;
                }
            }
            treePanX=treePanY=0; treeZoom=1;
        }
        double extent=1;
        for(var v:chart.values())extent=Math.max(extent,Math.hypot(v[0],v[1]));
        double sy=Math.max(1,graphHeight/2-23)*treeZoom/extent;
        double sx=Math.min(sy*1.25,Math.max(1,graphWidth/2-24)*treeZoom/extent);
        sy=Math.min(sy,sx);
        var out=new java.util.LinkedHashMap<ResourceLocation,int[]>();
        unit=Math.min(sx,sy);
        for(var entry:chart.entrySet()){
            var v=entry.getValue();
            int x=graphCenterX+Math.round(treePanX)+(int)Math.round(v[0]*sx);
            int y=graphCenterY+Math.round(treePanY)+(int)Math.round(v[1]*sy);

            out.put(entry.getKey(),new int[]{x,y});
        }
        dot=Math.max(2,Math.min(17,(int)(unit*.39)));
        return out;
    }

    private void constellation(GuiGraphics g,JsonArray nodes){
        var map=buildPositions(nodes);
        var path=new java.util.HashSet<ResourceLocation>();
        for(var k=selectedNodeId;k!=null;k=parentOf.get(k)) path.add(k);
        int[] core={graphCenterX+Math.round(treePanX),graphCenterY+Math.round(treePanY)};
        int prevX=0,prevY=0;
        double radius=Double.MAX_VALUE,extent=1;
        for(var v:chart.values()){double r=Math.hypot(v[0],v[1]);radius=Math.min(r,radius);extent=Math.max(r,extent);}
        if(chart.isEmpty())return;
        double rx=Math.min(Math.max(1,graphHeight/2-23)*1.25,Math.max(1,graphWidth/2-24))*treeZoom*radius/extent;
        double ry=unit*radius;
        for(int a=0;a<=120;a++){
            double theta=Math.PI*a/60;
            int x=core[0]+(int)Math.round(rx*Math.cos(theta)),y=core[1]+(int)Math.round(ry*Math.sin(theta));
            if(a>0)drawLine(g,prevX,prevY,x,y,0xff385d82);
            prevX=x;prevY=y;
        }
        int i=0;
        for(var e:map.entrySet()){
            int[] p=map.getOrDefault(parentOf.get(e.getKey()),core), q=e.getValue();
            boolean lit=path.contains(e.getKey());
            if(p==core&&!lit)continue;
            double a=Math.atan2((p[1]-core[1])/ry,(p[0]-core[0])/rx);
            double b=Math.atan2((q[1]-core[1])/ry,(q[0]-core[0])/rx);
            double delta=Math.atan2(Math.sin(b-a),Math.cos(b-a));
            double r1=Math.hypot((p[0]-core[0])/rx,(p[1]-core[1])/ry);
            double r2=Math.hypot((q[0]-core[0])/rx,(q[1]-core[1])/ry);
            int x=p[0],y=p[1];
            int spark=(int)(((System.currentTimeMillis()+397L*i)%2400)/150)+1;
            for(int step=1;step<=16;step++){
                double t=step/16.0,r=r1+(r2-r1)*t;
                double angle=p==core?b:a+delta*t*t*(3-2*t);
                int xx=step==16?q[0]:core[0]+(int)Math.round(rx*r*Math.cos(angle));
                int yy=step==16?q[1]:core[1]+(int)Math.round(ry*r*Math.sin(angle));
                drawLine(g,x,y,xx,yy,lit?0xffffd282:0xff5989b7);
                if(step==spark && (lit || i%8==0))fillCircle(g,xx,yy,lit?2:1,lit?0xffffefab:0xffacf1ff);
                x=xx;y=yy;
            }
            i++;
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
        int centerY = graphCenterY+Math.round(treePanY);
        if(unit<17){fillCircle(graphics,centerX,centerY,7,0xffffce71);return;}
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

