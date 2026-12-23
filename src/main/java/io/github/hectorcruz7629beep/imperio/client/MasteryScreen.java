package io.github.hectorcruz7629beep.imperio.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Visual prototype for the Imperio mastery workstation.
 *
 * This screen intentionally previews the navigation and progression layout only.
 * Node purchases, materials and unlock persistence are not simulated here; those
 * actions will be connected to the server-side progression engine in a later step.
 */
public final class MasteryScreen extends Screen {
    private static final int COLOR_BACKGROUND = 0xFF090B12;
    private static final int COLOR_PANEL = 0xFF171A25;
    private static final int COLOR_PANEL_HEADER = 0xFF202333;
    private static final int COLOR_BORDER = 0xFF555668;
    private static final int COLOR_TEXT = 0xFFE7E7F0;
    private static final int COLOR_MUTED = 0xFF9A9CAD;
    private static final int COLOR_PURPLE = 0xFFB77AFF;
    private static final int COLOR_PURPLE_DARK = 0xFF39264D;
    private static final int COLOR_COMPLETE = 0xFF55B9E8;
    private static final int COLOR_AVAILABLE = 0xFFE5AA4D;
    private static final int COLOR_LOCKED = 0xFF686B7B;

    private final List<Category> categories = createCategories();
    private final List<HitBox> tabHitBoxes = new ArrayList<>();
    private final List<HitBox> nodeHitBoxes = new ArrayList<>();

    private int selectedCategory;
    private int selectedNode = 1;
    private HitBox closeHitBox = new HitBox(0, 0, 0, 0);

    public MasteryScreen() {
        super(Component.translatable("screen.imperio_enchantment_mastery.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics);
        Layout layout = calculateLayout();

        drawHeader(graphics);
        drawPanel(graphics, layout.treeX(), layout.panelY(), layout.treeWidth(), layout.panelHeight(), COLOR_PURPLE);
        drawPanel(graphics, layout.detailX(), layout.panelY(), layout.detailWidth(), layout.panelHeight(), COLOR_PURPLE);
        drawCategoryTabs(graphics, layout, mouseX, mouseY);
        drawTree(graphics, layout, mouseX, mouseY);
        drawDetails(graphics, layout);
        drawFooter(graphics, layout, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int index = 0; index < tabHitBoxes.size(); index++) {
                if (tabHitBoxes.get(index).contains(mouseX, mouseY)) {
                    selectedCategory = index;
                    selectedNode = 1;
                    return true;
                }
            }

            for (int index = 0; index < nodeHitBoxes.size(); index++) {
                if (nodeHitBoxes.get(index).contains(mouseX, mouseY)) {
                    selectedNode = index;
                    return true;
                }
            }

            if (closeHitBox.contains(mouseX, mouseY)) {
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void drawBackdrop(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, COLOR_BACKGROUND);

        // A restrained block grid replaces the old particle-like noise.
        for (int y = 0; y < height; y += 32) {
            for (int x = 0; x < width; x += 32) {
                if (((x / 32) + (y / 32)) % 2 == 0) {
                    graphics.fill(x, y, Math.min(width, x + 32), Math.min(height, y + 32), 0xFF0D1019);
                }
            }
        }

        graphics.fill(0, 0, width, 2, 0xFF292638);
        graphics.fill(0, height - 2, width, height, 0xFF292638);
    }

    private void drawHeader(GuiGraphics graphics) {
        drawPanel(graphics, 12, 10, width - 24, 46, COLOR_PURPLE);
        Component title = Component.literal("IMPERIO ").withStyle(style -> style.withColor(0xFFF0EDF7))
                .append(Component.literal("— MAESTRÍA").withStyle(style -> style.withColor(0xFFC58AFF)));
        int titleX = (width - font.width(title)) / 2;
        graphics.drawString(font, title, titleX, 15, COLOR_TEXT, false);

        Component subtitle = Component.translatable("screen.imperio_enchantment_mastery.subtitle");
        graphics.drawString(font, subtitle, (width - font.width(subtitle)) / 2, 34, COLOR_MUTED, false);
    }

    private void drawCategoryTabs(GuiGraphics graphics, Layout layout, int mouseX, int mouseY) {
        tabHitBoxes.clear();
        int innerX = layout.treeX() + 12;
        int tabY = layout.panelY() + 10;
        int gap = 4;
        int tabWidth = (layout.treeWidth() - 24 - gap * (categories.size() - 1)) / categories.size();
        int tabHeight = 43;

        for (int index = 0; index < categories.size(); index++) {
            Category category = categories.get(index);
            int x = innerX + index * (tabWidth + gap);
            HitBox hitBox = new HitBox(x, tabY, tabWidth, tabHeight);
            tabHitBoxes.add(hitBox);

            boolean active = index == selectedCategory;
            boolean hovered = hitBox.contains(mouseX, mouseY);
            int fill = active ? 0xFF332344 : hovered ? 0xFF292C3B : 0xFF1B1E29;
            int border = active ? COLOR_PURPLE : hovered ? 0xFF85879A : COLOR_BORDER;
            graphics.fill(x, tabY, x + tabWidth, tabY + tabHeight, border);
            graphics.fill(x + 1, tabY + 1, x + tabWidth - 1, tabY + tabHeight - 1, fill);

            int iconX = x + (tabWidth - 16) / 2;
            graphics.renderItem(category.icon(), iconX, tabY + 4);
            Component label = Component.literal(category.shortLabel());
            graphics.drawString(font, label, x + (tabWidth - font.width(label)) / 2,
                    tabY + 25, active ? 0xFFE7D1FF : COLOR_MUTED, false);
        }

        Category category = categories.get(selectedCategory);
        graphics.drawString(font,
                Component.literal("RAMA ACTIVA  /  " + category.name().toUpperCase()),
                layout.treeX() + 14, layout.panelY() + 62, COLOR_TEXT, false);
        graphics.fill(layout.treeX() + 14, layout.panelY() + 76,
                layout.treeX() + layout.treeWidth() - 14, layout.panelY() + 77, 0xFF393B4B);
    }

    private void drawTree(GuiGraphics graphics, Layout layout, int mouseX, int mouseY) {
        nodeHitBoxes.clear();

        Category category = categories.get(selectedCategory);
        int graphTop = layout.panelY() + 91;
        int graphBottom = layout.panelY() + layout.panelHeight() - 10;
        int centerX = layout.treeX() + layout.treeWidth() / 2;
        int branchOffset = Math.min(112, Math.max(70, (int) (layout.treeWidth() * 0.25)));
        int nodeSize = 40;

        int rootY = graphTop + 1;
        int foundationY = rootY + 66;
        int branchY = foundationY + 72;
        int masteryY = graphBottom - 53;

        List<PreviewNode> nodes = createNodes(category);
        int[] nodeX = {
                centerX - nodeSize / 2,
                centerX - nodeSize / 2,
                centerX - branchOffset - nodeSize / 2,
                centerX + branchOffset - nodeSize / 2,
                centerX - nodeSize / 2
        };
        int[] nodeY = {rootY, foundationY, branchY, branchY, masteryY};

        drawPixelLine(graphics, centerX, rootY + nodeSize, centerX, foundationY, COLOR_COMPLETE);
        drawPixelLine(graphics, centerX, foundationY + nodeSize, centerX - branchOffset, branchY, COLOR_AVAILABLE);
        drawPixelLine(graphics, centerX, foundationY + nodeSize, centerX + branchOffset, branchY, COLOR_AVAILABLE);
        drawPixelLine(graphics, centerX - branchOffset, branchY + nodeSize, centerX, masteryY, COLOR_LOCKED);
        drawPixelLine(graphics, centerX + branchOffset, branchY + nodeSize, centerX, masteryY, COLOR_LOCKED);

        int labelWidth = Math.min(112, Math.max(76, branchOffset * 2 - 8));
        for (int index = 0; index < nodes.size(); index++) {
            PreviewNode node = nodes.get(index);
            int x = nodeX[index];
            int y = nodeY[index];
            HitBox hitBox = new HitBox(x - 5, y - 5, nodeSize + 10, nodeSize + 27);
            nodeHitBoxes.add(hitBox);
            drawNode(graphics, node, x, y, nodeSize, index == selectedNode, hitBox.contains(mouseX, mouseY));
            drawNodeLabel(graphics, node.title(), centerXFor(nodeX[index], nodeSize), y + nodeSize + 4,
                    labelWidth, index == selectedNode);
        }

        Component hint = Component.translatable("screen.imperio_enchantment_mastery.preview_hint");
        graphics.drawString(font, hint, layout.treeX() + 14, layout.panelY() + layout.panelHeight() - 18,
                COLOR_MUTED, false);
    }

    private void drawNode(
            GuiGraphics graphics,
            PreviewNode node,
            int x,
            int y,
            int size,
            boolean selected,
            boolean hovered
    ) {
        int stateColor = stateColor(node.state());
        if (selected) {
            graphics.fill(x - 4, y - 4, x + size + 4, y + size + 4, 0xFFB77AFF);
            graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, COLOR_PURPLE_DARK);
        } else if (hovered) {
            graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xFF85879A);
        }

        graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF080910);
        graphics.fill(x, y, x + size, y + size, stateColor);
        graphics.fill(x + 3, y + 3, x + size - 3, y + size - 3,
                node.state() == NodeState.LOCKED ? 0xFF242632 : 0xFF202331);

        graphics.renderItem(node.icon(), x + 12, y + 12);
        graphics.fill(x + 3, y + size - 4, x + size - 3, y + size - 2, stateColor);
    }

    private void drawNodeLabel(
            GuiGraphics graphics,
            String title,
            int centerX,
            int y,
            int maxWidth,
            boolean selected
    ) {
        Component label = Component.literal(title);
        List<FormattedCharSequence> lines = font.split(label, maxWidth - 8);
        int shownLines = Math.min(2, lines.size());
        int labelHeight = shownLines * (font.lineHeight + 1) + 4;
        int left = centerX - maxWidth / 2;

        graphics.fill(left, y, left + maxWidth, y + labelHeight, 0xFF090B12);
        graphics.fill(left, y, left + maxWidth, y + 1, selected ? COLOR_PURPLE : COLOR_BORDER);

        for (int line = 0; line < shownLines; line++) {
            FormattedCharSequence sequence = lines.get(line);
            int textX = centerX - font.width(sequence) / 2;
            graphics.drawString(font, sequence, textX, y + 3 + line * (font.lineHeight + 1),
                    selected ? 0xFFE8D5FF : COLOR_TEXT, false);
        }
    }

    private void drawDetails(GuiGraphics graphics, Layout layout) {
        Category category = categories.get(selectedCategory);
        List<PreviewNode> nodes = createNodes(category);
        PreviewNode node = nodes.get(Math.min(selectedNode, nodes.size() - 1));

        int x = layout.detailX();
        int y = layout.panelY();
        int width = layout.detailWidth();
        graphics.fill(x + 4, y + 4, x + width - 4, y + 33, COLOR_PANEL_HEADER);
        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.details"),
                x + 14, y + 13, COLOR_MUTED, false);

        int contentY = y + 43;
        List<FormattedCharSequence> titleLines = font.split(Component.literal(node.title()), width - 30);
        for (int line = 0; line < Math.min(2, titleLines.size()); line++) {
            graphics.drawString(font, titleLines.get(line), x + 14,
                    contentY + line * (font.lineHeight + 1), COLOR_TEXT, false);
        }
        contentY += Math.min(2, titleLines.size()) * (font.lineHeight + 2) + 5;

        drawStatusPill(graphics, x + 14, contentY, node.state());
        contentY += 29;
        graphics.fill(x + 14, contentY, x + width - 14, contentY + 1, 0xFF414353);
        contentY += 12;

        contentY = drawWrapped(graphics, node.description(), x + 14, contentY, width - 28,
                COLOR_TEXT, 5) + 8;
        graphics.fill(x + 14, contentY, x + width - 14, contentY + 1, 0xFF414353);
        contentY += 11;

        graphics.drawString(font, Component.translatable("screen.imperio_enchantment_mastery.progression"),
                x + 14, contentY, COLOR_PURPLE, false);
        contentY += 16;
        contentY = drawInfoRow(graphics, x + 14, contentY, width - 28,
                "Etapa", (selectedNode + 1) + " / 5");
        contentY = drawInfoRow(graphics, x + 14, contentY, width - 28,
                "Coste", "Por definir");
        contentY = drawInfoRow(graphics, x + 14, contentY, width - 28,
                "Requisitos", requirementFor(selectedNode, category));

        int noteY = Math.max(contentY + 8, y + layout.panelHeight() - 95);
        graphics.fill(x + 10, noteY, x + width - 10, y + layout.panelHeight() - 12, 0xFF241D2E);
        graphics.fill(x + 10, noteY, x + 13, y + layout.panelHeight() - 12, COLOR_PURPLE);
        drawWrapped(graphics,
                "Vista previa: los desbloqueos, materiales y mejoras se conectarán en la siguiente fase.",
                x + 20, noteY + 8, width - 40, 0xFFD8CBE8, 4);
    }

    private int drawInfoRow(GuiGraphics graphics, int x, int y, int maxWidth, String label, String value) {
        graphics.drawString(font, Component.literal(label), x, y, COLOR_MUTED, false);
        List<FormattedCharSequence> lines = font.split(Component.literal(value), Math.max(50, maxWidth - 65));
        if (lines.isEmpty()) {
            return y + 14;
        }
        graphics.drawString(font, lines.get(0), x + 62, y, COLOR_TEXT, false);
        if (lines.size() > 1) {
            graphics.drawString(font, lines.get(1), x + 62, y + font.lineHeight + 1, COLOR_TEXT, false);
            return y + font.lineHeight + 15;
        }
        return y + 14;
    }

    private int drawWrapped(
            GuiGraphics graphics,
            String text,
            int x,
            int y,
            int maxWidth,
            int color,
            int maxLines
    ) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), maxWidth);
        int count = Math.min(maxLines, lines.size());
        for (int index = 0; index < count; index++) {
            graphics.drawString(font, lines.get(index), x, y + index * (font.lineHeight + 2), color, false);
        }
        return y + count * (font.lineHeight + 2);
    }

    private void drawStatusPill(GuiGraphics graphics, int x, int y, NodeState state) {
        String label = switch (state) {
            case COMPLETE -> "COMPLETADO · EJEMPLO";
            case AVAILABLE -> "DISPONIBLE · EJEMPLO";
            case LOCKED -> "BLOQUEADO · EJEMPLO";
        };
        int color = stateColor(state);
        int pillWidth = Math.min(font.width(label) + 18, 190);
        graphics.fill(x, y, x + pillWidth, y + 18, 0xFF10121B);
        graphics.fill(x, y, x + 3, y + 18, color);
        graphics.drawString(font, Component.literal(label), x + 9, y + 5, color, false);
    }

    private void drawFooter(GuiGraphics graphics, Layout layout, int mouseX, int mouseY) {
        int y = height - 32;
        drawPanel(graphics, 12, y, width - 24, 24, COLOR_PURPLE);
        graphics.drawString(font,
                Component.translatable("screen.imperio_enchantment_mastery.footer"),
                24, y + 8, COLOR_TEXT, false);

        int closeWidth = 76;
        int closeHeight = 19;
        int closeX = width - closeWidth - 20;
        int closeY = y + 2;
        closeHitBox = new HitBox(closeX, closeY, closeWidth, closeHeight);
        boolean hovered = closeHitBox.contains(mouseX, mouseY);
        graphics.fill(closeX, closeY, closeX + closeWidth, closeY + closeHeight,
                hovered ? 0xFF514064 : 0xFF302A3C);
        graphics.fill(closeX, closeY, closeX + closeWidth, closeY + 1,
                hovered ? 0xFFE0B9FF : COLOR_PURPLE);
        Component close = Component.translatable("gui.imperio_enchantment_mastery.close");
        graphics.drawString(font, close, closeX + (closeWidth - font.width(close)) / 2,
                closeY + 5, COLOR_TEXT, false);
    }

    private void drawPanel(GuiGraphics graphics, int x, int y, int panelWidth, int panelHeight, int accent) {
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xFF05060B);
        graphics.fill(x + 1, y + 1, x + panelWidth - 1, y + panelHeight - 1, COLOR_BORDER);
        graphics.fill(x + 3, y + 3, x + panelWidth - 3, y + panelHeight - 3, 0xFF0D1019);
        graphics.fill(x + 5, y + 5, x + panelWidth - 5, y + panelHeight - 5, COLOR_PANEL);
        graphics.fill(x + 5, y + 5, x + 8, y + panelHeight - 5, accent);
        graphics.fill(x + 5, y + 5, x + 22, y + 7, 0xFF77798A);
        graphics.fill(x + panelWidth - 22, y + panelHeight - 7,
                x + panelWidth - 5, y + panelHeight - 5, 0xFF77798A);
    }

    private void drawPixelLine(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) {
            graphics.fill(x1 - 1, y1 - 1, x1 + 2, y1 + 2, color);
            return;
        }

        for (int step = 0; step <= steps; step++) {
            int x = x1 + (x2 - x1) * step / steps;
            int y = y1 + (y2 - y1) * step / steps;
            graphics.fill(x - 1, y - 1, x + 2, y + 2, 0xFF090B12);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private int drawInfoRowUnused() {
        return 0;
    }

    private String requirementFor(int nodeIndex, Category category) {
        return switch (nodeIndex) {
            case 0 -> "Inicio de la rama";
            case 1 -> "Cimiento";
            case 2 -> "Dominio";
            case 3 -> "Dominio";
            default -> "Ambas especializaciones";
        };
    }

    private int stateColor(NodeState state) {
        return switch (state) {
            case COMPLETE -> COLOR_COMPLETE;
            case AVAILABLE -> COLOR_AVAILABLE;
            case LOCKED -> COLOR_LOCKED;
        };
    }

    private int centerXFor(int x, int nodeSize) {
        return x + nodeSize / 2;
    }

    private Layout calculateLayout() {
        int panelY = 64;
        int footerY = height - 32;
        int panelHeight = Math.max(250, footerY - panelY - 10);
        int availableWidth = width - 24;
        int detailWidth = Math.min(292, Math.max(205, availableWidth / 3));
        int gap = 10;
        int treeWidth = availableWidth - detailWidth - gap;
        int treeX = 12;
        int detailX = treeX + treeWidth + gap;
        return new Layout(treeX, detailX, panelY, treeWidth, detailWidth, panelHeight);
    }

    private List<PreviewNode> createNodes(Category category) {
        return List.of(
                new PreviewNode("root", category.rootTitle(), category.rootDescription(),
                        category.icon().copy(), NodeState.COMPLETE),
                new PreviewNode("foundation", category.foundationTitle(), category.foundationDescription(),
                        new ItemStack(Items.ENCHANTED_BOOK), NodeState.AVAILABLE),
                new PreviewNode("path_a", category.pathATitle(), category.pathADescription(),
                        category.pathAIcon().copy(), NodeState.LOCKED),
                new PreviewNode("path_b", category.pathBTitle(), category.pathBDescription(),
                        category.pathBIcon().copy(), NodeState.LOCKED),
                new PreviewNode("mastery", category.masteryTitle(), category.masteryDescription(),
                        new ItemStack(Items.NETHER_STAR), NodeState.LOCKED)
        );
    }

    private static List<Category> createCategories() {
        return List.of(
                new Category("sword", "Armas cuerpo a cuerpo", "Melee", new ItemStack(Items.IRON_SWORD),
                        "Inicio", "Punto de partida para el dominio de armas cuerpo a cuerpo.",
                        "Técnica", "Desarrolla el ritmo, el alcance y el control de tus golpes.",
                        "Precisión", "Una ruta enfocada en el control y la oportunidad de cada golpe.",
                        new ItemStack(Items.IRON_SWORD),
                        "Potencia", "Una ruta enfocada en el impacto y la presión ofensiva.",
                        new ItemStack(Items.IRON_AXE),
                        "Maestría", "Convergencia de las dos especializaciones de combate."),
                new Category("armor", "Armaduras", "Armad.", new ItemStack(Items.IRON_CHESTPLATE),
                        "Resistencia", "Base defensiva para dominar las piezas de armadura.",
                        "Fortaleza", "Mejora la estabilidad y la defensa general.",
                        "Protección", "Una ruta centrada en mitigar amenazas directas.",
                        new ItemStack(Items.SHIELD),
                        "Supervivencia", "Una ruta centrada en resistir situaciones límite.",
                        new ItemStack(Items.GOLDEN_APPLE),
                        "Baluarte", "Convergencia de protección y supervivencia."),
                new Category("bow", "Arcos", "Arcos", new ItemStack(Items.BOW),
                        "Mira", "Base para dominar la precisión y el control del arco.",
                        "Tiro", "Desarrolla el control de la tensión y del proyectil.",
                        "Alcance", "Una ruta centrada en la distancia y la precisión.",
                        new ItemStack(Items.SPECTRAL_ARROW),
                        "Control", "Una ruta centrada en marcar y controlar objetivos.",
                        new ItemStack(Items.TARGET),
                        "Arquero", "Convergencia de alcance y control."),
                new Category("crossbow", "Ballestas", "Ball.", new ItemStack(Items.CROSSBOW),
                        "Mecanismo", "Base para dominar la recarga y el disparo de ballestas.",
                        "Preparación", "Mejora la preparación y la respuesta táctica.",
                        "Perforación", "Una ruta centrada en atravesar defensas.",
                        new ItemStack(Items.ARROW),
                        "Asedio", "Una ruta centrada en impactos y control del terreno.",
                        new ItemStack(Items.FIRE_CHARGE),
                        "Artillero", "Convergencia de perforación y asedio."),
                new Category("trident", "Tridente", "Trid.", new ItemStack(Items.TRIDENT),
                        "Marea", "Base para dominar el combate acuático.",
                        "Afinidad", "Mejora el control del tridente y del entorno.",
                        "Tormenta", "Una ruta vinculada al clima y la electricidad.",
                        new ItemStack(Items.LIGHTNING_ROD),
                        "Abismo", "Una ruta vinculada a la presión y las profundidades.",
                        new ItemStack(Items.PRISMARINE_SHARD),
                        "Leviatán", "Convergencia de tormenta y abismo."),
                new Category("elytra", "Élitros", "Élitros", new ItemStack(Items.ELYTRA),
                        "Planeo", "Base para dominar el desplazamiento aéreo.",
                        "Control aéreo", "Mejora las maniobras y la estabilidad durante el vuelo.",
                        "Velocidad", "Una ruta centrada en el impulso y la movilidad.",
                        new ItemStack(Items.FIREWORK_ROCKET),
                        "Defensa", "Una ruta centrada en la seguridad durante el vuelo.",
                        new ItemStack(Items.FEATHER),
                        "Dominio del cielo", "Convergencia de velocidad y control aéreo."),
                new Category("tool", "Herramientas", "Herr.", new ItemStack(Items.DIAMOND_PICKAXE),
                        "Oficio", "Base para dominar las herramientas de trabajo.",
                        "Eficiencia", "Mejora el ritmo y la precisión de las tareas.",
                        "Extracción", "Una ruta centrada en minería y obtención de materiales.",
                        new ItemStack(Items.IRON_PICKAXE),
                        "Recolección", "Una ruta centrada en tala, cultivo y recolección.",
                        new ItemStack(Items.IRON_HOE),
                        "Maestro artesano", "Convergencia de extracción y recolección.")
        );
    }

    private record Layout(
            int treeX,
            int detailX,
            int panelY,
            int treeWidth,
            int detailWidth,
            int panelHeight
    ) {
    }

    private record HitBox(int x, int y, int width, int height) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record PreviewNode(
            String id,
            String title,
            String description,
            ItemStack icon,
            NodeState state
    ) {
    }

    private record Category(
            String id,
            String name,
            String shortLabel,
            ItemStack icon,
            String rootTitle,
            String rootDescription,
            String foundationTitle,
            String foundationDescription,
            String pathATitle,
            String pathADescription,
            ItemStack pathAIcon,
            String pathBTitle,
            String pathBDescription,
            ItemStack pathBIcon,
            String masteryTitle,
            String masteryDescription
    ) {
    }

    private enum NodeState {
        COMPLETE,
        AVAILABLE,
        LOCKED
    }
}
