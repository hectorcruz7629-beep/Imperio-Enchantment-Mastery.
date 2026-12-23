package io.github.hectorcruz7629beep.imperio.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Temporary client-side preview of the future Imperio enchantment tree.
 *
 * The held ItemStack determines the enchantments shown. This screen is visual
 * only: it does not unlock nodes, alter enchantments, or spend player XP.
 */
public final class ImperioEnchantmentScreen extends Screen {
    private static final int PANEL_BACKGROUND = 0xFF191817;
    private static final int PANEL_INNER = 0xFF24211D;
    private static final int PANEL_HEADER = 0xFF34302A;
    private static final int BORDER = 0xFF756B5B;
    private static final int MUTED_TEXT = 0xFFB7AC99;
    private static final int MAIN_TEXT = 0xFFE9E1D3;

    private static final int[][] NODE_OFFSETS = {
            {-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}
    };

    private final ItemStack heldItem;
    private final List<Enchantment> availableEnchantments = new ArrayList<>();
    private int selectedNode;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int graphCenterX;
    private int graphCenterY;
    private int horizontalOffset;
    private int verticalOffset;
    private int infoX;
    private int visibleNodes;

    public ImperioEnchantmentScreen(ItemStack heldItem) {
        super(Component.translatable("screen.imperio_enchantment_mastery.title"));
        this.heldItem = heldItem == null ? ItemStack.EMPTY : heldItem.copy();
        collectCompatibleEnchantments();
    }

    private void collectCompatibleEnchantments() {
        availableEnchantments.clear();
        if (heldItem.isEmpty()) {
            return;
        }

        for (Enchantment enchantment : ForgeRegistries.ENCHANTMENTS.getValues()) {
            if (enchantment != null && !enchantment.isCurse() && enchantment.canEnchant(heldItem)) {
                availableEnchantments.add(enchantment);
            }
        }

        availableEnchantments.sort(
                Comparator.comparingInt((Enchantment enchantment) -> enchantment.getRarity().ordinal())
                        .thenComparing(enchantment -> String.valueOf(ForgeRegistries.ENCHANTMENTS.getKey(enchantment)))
        );
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        calculateLayout();

        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BACKGROUND);
        drawBorder(graphics, panelX, panelY, panelWidth, panelHeight, BORDER);
        graphics.fill(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + 29, PANEL_HEADER);

        graphics.drawString(font, title, panelX + 12, panelY + 10, MAIN_TEXT, false);
        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.subtitle"),
                panelX + 12,
                panelY + 34,
                MUTED_TEXT,
                false
        );

        drawInfoPanel(graphics);
        drawConnections(graphics);
        drawCentralItem(graphics);
        drawNodes(graphics);
        drawFooter(graphics);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void calculateLayout() {
        panelWidth = Math.min(560, Math.max(280, width - 24));
        panelHeight = Math.min(320, Math.max(220, height - 24));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        infoX = panelX + panelWidth - 148;
        int graphWidth = infoX - panelX - 14;
        graphCenterX = panelX + 12 + graphWidth / 2;
        graphCenterY = panelY + panelHeight / 2 + 8;
        horizontalOffset = Math.max(43, Math.min(105, graphWidth / 3));
        verticalOffset = Math.max(42, Math.min(76, (panelHeight - 74) / 2));
        visibleNodes = Math.min(NODE_OFFSETS.length, availableEnchantments.size());
    }

    private void drawInfoPanel(GuiGraphics graphics) {
        graphics.fill(infoX, panelY + 31, panelX + panelWidth - 9, panelY + panelHeight - 30, PANEL_INNER);
        graphics.fill(infoX, panelY + 31, infoX + 1, panelY + panelHeight - 30, BORDER);

        int x = infoX + 10;
        int y = panelY + 43;
        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.details"),
                x,
                y,
                MAIN_TEXT,
                false
        );
        y += 18;

        if (heldItem.isEmpty()) {
            drawWrapped(
                    graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.no_item"),
                    x,
                    y,
                    panelWidth - (x - panelX) - 22,
                    MUTED_TEXT
            );
            return;
        }

        drawWrapped(graphics, heldItem.getHoverName(), x, y, panelWidth - (x - panelX) - 22, MAIN_TEXT);
        y += 36;

        if (availableEnchantments.isEmpty()) {
            drawWrapped(
                    graphics,
                    Component.translatable("screen.imperio_enchantment_mastery.no_enchantments"),
                    x,
                    y,
                    panelWidth - (x - panelX) - 22,
                    MUTED_TEXT
            );
            return;
        }

        Enchantment selected = availableEnchantments.get(Math.max(0, Math.min(selectedNode, visibleNodes - 1)));
        graphics.fill(x, y, x + 4, y + 25, rarityColor(selected));
        y += 4;
        drawWrapped(graphics, selected.getFullname(1), x + 10, y, panelWidth - (x - panelX) - 34, MAIN_TEXT);
        y += 34;

        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.rarity"),
                x,
                y,
                MUTED_TEXT,
                false
        );
        y += 11;
        graphics.drawString(font, rarityName(selected), x, y, rarityColor(selected), false);
        y += 22;

        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.max_level", selected.getMaxLevel()),
                x,
                y,
                MAIN_TEXT,
                false
        );
        y += 24;

        drawWrapped(
                graphics,
                Component.translatable("screen.imperio_enchantment_mastery.preview_only"),
                x,
                y,
                panelWidth - (x - panelX) - 22,
                MUTED_TEXT
        );
    }

    private void drawCentralItem(GuiGraphics graphics) {
        int size = 48;
        int x = graphCenterX - size / 2;
        int y = graphCenterY - size / 2;

        graphics.fill(x, y, x + size, y + size, 0xFF302B24);
        drawBorder(graphics, x, y, size, size, 0xFF9A8B70);

        ItemStack display = heldItem.isEmpty() ? new ItemStack(Items.BOOK) : heldItem;
        graphics.renderItem(display, graphCenterX - 8, graphCenterY - 8);
        if (!heldItem.isEmpty()) {
            graphics.renderItemDecorations(font, display, graphCenterX - 8, graphCenterY - 8);
        } else {
            graphics.drawCenteredString(
                    font,
                    Component.translatable("screen.imperio_enchantment_mastery.empty_hand"),
                    graphCenterX,
                    graphCenterY + 30,
                    MUTED_TEXT
            );
        }
    }

    private void drawConnections(GuiGraphics graphics) {
        for (int i = 0; i < visibleNodes; i++) {
            int nodeX = graphCenterX + NODE_OFFSETS[i][0] * horizontalOffset;
            int nodeY = graphCenterY + NODE_OFFSETS[i][1] * verticalOffset;
            drawLine(graphics, graphCenterX, graphCenterY, nodeX, nodeY, 0xFF756B5B);
        }
    }

    private void drawNodes(GuiGraphics graphics) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        for (int i = 0; i < visibleNodes; i++) {
            Enchantment enchantment = availableEnchantments.get(i);
            int centerX = graphCenterX + NODE_OFFSETS[i][0] * horizontalOffset;
            int centerY = graphCenterY + NODE_OFFSETS[i][1] * verticalOffset;
            int x = centerX - 17;
            int y = centerY - 17;
            int color = rarityColor(enchantment);

            graphics.fill(x, y, x + 34, y + 34, i == selectedNode ? 0xFF514331 : 0xFF292622);
            drawBorder(graphics, x, y, 34, 34, i == selectedNode ? 0xFFE7D1A2 : color);
            graphics.renderItem(book, centerX - 8, centerY - 8);

            if (mouseIsOver(centerX, centerY, 17)) {
                drawWrapped(
                        graphics,
                        enchantment.getFullname(1),
                        centerX - 55,
                        centerY + 21,
                        110,
                        MAIN_TEXT
                );
            }
        }

        if (visibleNodes == 0) {
            graphics.drawCenteredString(
                    font,
                    Component.translatable("screen.imperio_enchantment_mastery.no_nodes"),
                    graphCenterX,
                    graphCenterY + 34,
                    MUTED_TEXT
            );
        }
    }

    private void drawFooter(GuiGraphics graphics) {
        int y = panelY + panelHeight - 19;
        graphics.drawString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.footer"),
                panelX + 11,
                y,
                MUTED_TEXT,
                false
        );

        int buttonX = panelX + panelWidth - 68;
        graphics.fill(buttonX, y - 3, buttonX + 56, y + 13, 0xFF3A342C);
        drawBorder(graphics, buttonX, y - 3, 56, 16, BORDER);
        graphics.drawCenteredString(
                font,
                Component.translatable("screen.imperio_enchantment_mastery.close"),
                buttonX + 28,
                y + 1,
                MAIN_TEXT
        );
    }

    private void drawWrapped(GuiGraphics graphics, Component component, int x, int y, int maxWidth, int color) {
        for (var line : font.split(component, Math.max(40, maxWidth))) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
    }

    private boolean mouseIsOver(int x, int y, int radius) {
        return false;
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

    private int rarityColor(Enchantment enchantment) {
        return switch (enchantment.getRarity()) {
            case COMMON -> 0xFFB9B9B9;
            case UNCOMMON -> 0xFF6EA8E8;
            case RARE -> 0xFFB47CE0;
            case VERY_RARE -> 0xFFE0B75D;
        };
    }

    private Component rarityName(Enchantment enchantment) {
        return switch (enchantment.getRarity()) {
            case COMMON -> Component.translatable("screen.imperio_enchantment_mastery.rarity.common");
            case UNCOMMON -> Component.translatable("screen.imperio_enchantment_mastery.rarity.uncommon");
            case RARE -> Component.translatable("screen.imperio_enchantment_mastery.rarity.rare");
            case VERY_RARE -> Component.translatable("screen.imperio_enchantment_mastery.rarity.very_rare");
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        calculateLayout();
        int footerY = panelY + panelHeight - 19;
        int closeX = panelX + panelWidth - 68;
        if (mouseX >= closeX && mouseX <= closeX + 56
                && mouseY >= footerY - 3 && mouseY <= footerY + 13) {
            onClose();
            return true;
        }

        for (int i = 0; i < visibleNodes; i++) {
            int centerX = graphCenterX + NODE_OFFSETS[i][0] * horizontalOffset;
            int centerY = graphCenterY + NODE_OFFSETS[i][1] * verticalOffset;
            if (mouseX >= centerX - 18 && mouseX <= centerX + 18
                    && mouseY >= centerY - 18 && mouseY <= centerY + 18) {
                selectedNode = i;
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
