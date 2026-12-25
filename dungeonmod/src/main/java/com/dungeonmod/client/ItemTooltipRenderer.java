package com.dungeonmod.client;

import com.dungeonmod.mixin.HandledScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.ArrayList;
import java.util.List;

/**
 * Panneau de tooltip DA : compact, ancré à côté du conteneur courant (jamais
 * collé au bord de l'écran ni au curseur), centré verticalement sur celui-ci.
 * Repli : bord droit de l'écran si la fenêtre est trop étroite.
 */
public final class ItemTooltipRenderer {

    public static final int TITLE_COLOR = 0xF0D3A7;
    public static final int SUMMARY_COLOR = 0xE0CBA3;
    public static final int STATS_COLOR = 0xC6A462;
    public static final int LABEL_COLOR = 0xA88A58;
    public static final int DETAIL_COLOR = 0xB8A688;
    public static final int FOOTER_COLOR = 0x9A886C;

    private static final int PREFERRED_WIDTH = 184;
    private static final int MIN_SIDE_WIDTH = 110;
    private static final int SIDE_GAP = 12;
    private static final int SCREEN_MARGIN = 8;
    private static final int TEXT_LEFT = 10;
    private static final int TEXT_RIGHT = 7;
    private static final int PADDING_TOP = 8;
    private static final int PADDING_BOTTOM = 7;
    private static final int LINE_HEIGHT = 9;
    private static final int GAP_HEIGHT = 4;
    private static final int STATS_INDENT = 6;

    private static final int COL_SHADOW = 0x66000000;
    private static final int COL_OUTER = 0xFF080604;
    private static final int COL_FILL = 0xFF1B1510;
    private static final int COL_TOP_HI = 0xFF2A2118;
    private static final int COL_BOTTOM_LO = 0xFF120D09;
    private static final int COL_RULE = 0xFF3A2C1C;
    private static final int COL_GOLD = 0xFFC6A462;
    private static final int COL_GOLD_HI = 0xFFE2C17D;

    private record GuiBounds(int x, int y, int width, int height) {}

    private record WrappedLine(String text, int color, int height, int kind, int indent) {}

    private static final int KIND_TEXT = 0;
    private static final int KIND_STAT = 1;
    private static final int KIND_LABEL = 2;
    private static final int KIND_FOOTER = 3;
    private static final int KIND_GAP = 4;

    private ItemTooltipRenderer() {}

    public static boolean isDungeonTooltip(List<Text> lines) {
        if (lines.isEmpty()) return false;
        var first = lines.get(0);
        TextColor color = first.getStyle().getColor();
        return color != null && color.getRgb() == TITLE_COLOR
            && Boolean.TRUE.equals(first.getStyle().isBold());
    }

    public static void render(DrawContext context, TextRenderer font, List<Text> lines) {
        // Même élévation que les tooltips vanilla : le panneau passe au-dessus des slots/items.
        context.getMatrices().push();
        context.getMatrices().translate(0.0f, 0.0f, 400.0f);
        try {
            renderPanel(context, font, lines);
        } finally {
            context.getMatrices().pop();
        }
    }

    private static void renderPanel(DrawContext context, TextRenderer font, List<Text> lines) {
        int screenW = context.getScaledWindowWidth();
        int screenH = context.getScaledWindowHeight();

        // 1. Largeur et axe : à droite du conteneur, sinon à gauche, sinon repli écran.
        GuiBounds gui = currentGuiBounds();
        int maxWidth = Math.min(PREFERRED_WIDTH, Math.max(100, screenW - SCREEN_MARGIN * 2));
        int panelW = maxWidth;
        int x;
        boolean anchoredToGui = gui != null;
        if (gui != null) {
            int rightSpace = screenW - (gui.x + gui.width) - SIDE_GAP - SCREEN_MARGIN;
            int leftSpace = gui.x - SIDE_GAP - SCREEN_MARGIN;
            boolean placeRight = rightSpace >= leftSpace;
            int available = placeRight ? rightSpace : leftSpace;
            if (available >= MIN_SIDE_WIDTH) {
                panelW = Math.min(PREFERRED_WIDTH, available);
                x = placeRight ? gui.x + gui.width + SIDE_GAP : gui.x - SIDE_GAP - panelW;
            } else {
                // Fenêtre très étroite : on reste ancré au bord le plus proche.
                x = placeRight ? Math.max(SCREEN_MARGIN, screenW - panelW - SCREEN_MARGIN) : SCREEN_MARGIN;
            }
        } else {
            x = Math.max(SCREEN_MARGIN, screenW - panelW - SCREEN_MARGIN);
        }

        int innerW = panelW - TEXT_LEFT - TEXT_RIGHT;

        // 2. Mise en page du contenu.
        List<String> titleLines = wrap(font, lines.get(0).getString(), innerW);
        int titleHeight = titleLines.size() * LINE_HEIGHT;
        List<WrappedLine> body = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            Text line = lines.get(i);
            String raw = line.getString();
            if (raw.isEmpty()) {
                body.add(new WrappedLine("", 0, GAP_HEIGHT, KIND_GAP, 0));
                continue;
            }
            int color = colorOf(line, DETAIL_COLOR);
            boolean bold = Boolean.TRUE.equals(line.getStyle().isBold());
            int kind = color == FOOTER_COLOR ? KIND_FOOTER
                : color == LABEL_COLOR && bold ? KIND_LABEL
                : color == STATS_COLOR ? KIND_STAT : KIND_TEXT;
            int indent = kind == KIND_STAT ? STATS_INDENT : 0;
            int width = innerW - indent;
            for (String wrapped : wrap(font, raw, width)) {
                body.add(new WrappedLine(wrapped, color, LINE_HEIGHT, kind, indent));
            }
        }

        int separatorY = PADDING_TOP + titleHeight + 3;
        int contentY = separatorY + 6;
        int height = contentY;
        for (WrappedLine line : body) height += line.height;
        height += PADDING_BOTTOM;

        // 3. Y : centré sur le conteneur, puis borné à l'écran.
        int y;
        if (gui != null) {
            y = gui.y + (gui.height - height) / 2;
        } else {
            y = (screenH - height) / 2;
        }
        y = Math.max(SCREEN_MARGIN, Math.min(y, Math.max(SCREEN_MARGIN, screenH - height - SCREEN_MARGIN)));

        drawPanel(context, x, y, panelW, height);

        int textX = x + TEXT_LEFT;
        int rightEdge = x + panelW - TEXT_RIGHT;

        int ty = y + PADDING_TOP;
        for (String titleLine : titleLines) {
            context.drawText(font, titleLine, textX, ty, TITLE_COLOR, true);
            ty += LINE_HEIGHT;
        }

        // Filet sous le titre : segment or puis filet sombre.
        int sepY = y + separatorY;
        context.fill(textX, sepY, rightEdge, sepY + 1, COL_RULE);
        context.fill(textX, sepY, Math.min(rightEdge, textX + 24), sepY + 1, COL_GOLD);

        int cy = y + contentY;
        for (WrappedLine line : body) {
            if (line.kind == KIND_GAP) {
                cy += line.height;
                continue;
            }
            int lineX = textX + line.indent;
            if (line.kind == KIND_STAT) {
                // Petit carré or dessiné en pixels nets (plus propre qu'une puce de police).
                context.fill(textX, cy + 4, textX + 2, cy + 6, COL_GOLD);
            } else if (line.kind == KIND_LABEL) {
                int labelW = font.getWidth(line.text);
                int ruleX = lineX + labelW + 6;
                if (ruleX < rightEdge) context.fill(ruleX, cy + 4, rightEdge, cy + 5, COL_RULE);
            } else if (line.kind == KIND_FOOTER) {
                lineX = Math.max(textX, rightEdge - font.getWidth(line.text));
            }
            context.drawText(font, line.text, lineX, cy, line.color, true);
            cy += line.height;
        }
    }

    private static void drawPanel(DrawContext context, int x, int y, int width, int height) {
        // Ombre discrète + bordure noire + remplissage brun.
        context.fill(x + 2, y + 2, x + width + 2, y + height + 2, COL_SHADOW);
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, COL_OUTER);
        context.fill(x, y, x + width, y + height, COL_FILL);

        // Relief interne : lumière en haut, ombre en bas.
        context.fill(x + 1, y + 1, x + width - 1, y + 2, COL_TOP_HI);
        context.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, COL_BOTTOM_LO);

        // Tranche dorée verticale à gauche, avec son reflet clair.
        context.fill(x + 2, y + 5, x + 4, y + height - 5, COL_GOLD);
        context.fill(x + 2, y + 5, x + 3, y + height - 5, COL_GOLD_HI);
    }

    private static GuiBounds currentGuiBounds() {
        Screen screen = MinecraftClient.getInstance().currentScreen;
        if (screen instanceof HandledScreen<?> handled) {
            HandledScreenAccessor accessor = (HandledScreenAccessor) handled;
            return new GuiBounds(accessor.dungeonmod$getGuiX(), accessor.dungeonmod$getGuiY(),
                accessor.dungeonmod$getGuiWidth(), accessor.dungeonmod$getGuiHeight());
        }
        return null;
    }

    private static int colorOf(Text line, int fallback) {
        TextColor color = line.getStyle().getColor();
        return color == null ? fallback : color.getRgb();
    }

    private static List<String> wrap(TextRenderer font, String text, int maxWidth) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            out.add("");
            return out;
        }
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (font.getWidth(candidate) <= maxWidth || current.length() == 0) {
                current = new StringBuilder(candidate);
            } else {
                out.add(current.toString());
                current = new StringBuilder(word);
            }
        }
        if (current.length() > 0) out.add(current.toString());
        if (out.isEmpty()) out.add("");
        return out;
    }
}
