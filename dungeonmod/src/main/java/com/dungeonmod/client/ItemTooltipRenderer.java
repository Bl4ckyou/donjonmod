package com.dungeonmod.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.ArrayList;
import java.util.List;

/** Rendu DA fixe des tooltips d'items custom (panneau parchemin/or, en haut à droite). */
public final class ItemTooltipRenderer {

    public static final int TITLE_COLOR = 0xF0D3A7;
    public static final int SUMMARY_COLOR = 0xE0CBA3;
    public static final int STATS_COLOR = 0xC6A462;
    public static final int LABEL_COLOR = 0xA88A58;
    public static final int DETAIL_COLOR = 0xB8A688;
    public static final int FOOTER_COLOR = 0x8A7A60;

    private static final int PANEL_WIDTH = 196;
    private static final int PADDING_X = 8;
    private static final int PADDING_Y = 7;
    private static final int LINE_HEIGHT = 9;
    private static final int GAP_HEIGHT = 3;
    private static final int SCREEN_MARGIN = 10;
    private static final int SCREEN_TOP = 12;

    private ItemTooltipRenderer() {}

    public static boolean isDungeonTooltip(List<Text> lines) {
        if (lines.isEmpty()) return false;
        var first = lines.get(0);
        TextColor color = first.getStyle().getColor();
        return color != null && color.getRgb() == TITLE_COLOR
            && Boolean.TRUE.equals(first.getStyle().isBold());
    }

    public static void render(DrawContext context, TextRenderer font, List<Text> lines) {
        int screenW = context.getScaledWindowWidth();
        int panelW = Math.min(PANEL_WIDTH, Math.max(80, screenW - SCREEN_MARGIN * 2 - 8));
        int innerW = panelW - PADDING_X * 2;
        int x = Math.max(4, screenW - panelW - SCREEN_MARGIN);
        int y = SCREEN_TOP;

        // Titre + séparateur
        List<SizedLine> layout = new ArrayList<>();
        List<String> titleLines = wrap(font, lines.get(0).getString(), innerW);
        int titleHeight = titleLines.size() * LINE_HEIGHT;

        // Corps : lignes vides = petits gaps, le reste est wrappé.
        for (int i = 1; i < lines.size(); i++) {
            Text line = lines.get(i);
            String raw = line.getString();
            if (raw.isEmpty()) {
                layout.add(new SizedLine(null, 0, GAP_HEIGHT));
                continue;
            }
            int color = colorOf(line, DETAIL_COLOR);
            for (String wrapped : wrap(font, raw, innerW)) {
                layout.add(new SizedLine(wrapped, color, LINE_HEIGHT));
            }
        }

        int separatorY = y + PADDING_Y + titleHeight + 2;
        int contentY = separatorY + 5;
        int height = (contentY - y);
        for (SizedLine line : layout) height += line.height;
        height += PADDING_Y;

        // Panneau : ombre, bord sombre, remplissage brun, filet or.
        context.fill(x + 2, y + 3, x + panelW + 2, y + height + 3, 0x66000000);
        context.fill(x - 1, y - 1, x + panelW + 1, y + height + 1, 0xFF0D0905);
        context.fill(x, y, x + panelW, y + height, 0xFF1B1510);
        context.fill(x, y, x + panelW, y + 1, 0xFFC6A462);
        context.fill(x, y, x + 1, y + height, 0xFF3A2C1C);
        context.fill(x + panelW - 1, y, x + panelW, y + height, 0xFF0D0905);
        context.fill(x, y + height - 1, x + panelW, y + height, 0xFF0D0905);

        int textX = x + PADDING_X;
        int ty = y + PADDING_Y;
        for (String titleLine : titleLines) {
            context.drawText(font, titleLine, textX, ty, TITLE_COLOR, true);
            ty += LINE_HEIGHT;
        }
        context.fill(textX, separatorY, x + panelW - PADDING_X, separatorY + 1, 0xFF4A3820);
        context.fill(textX, separatorY, Math.min(x + panelW - PADDING_X, textX + 26), separatorY + 1, 0xFFC6A462);

        int cy = contentY;
        for (SizedLine line : layout) {
            if (line.text != null) context.drawText(font, line.text, textX, cy, line.color, true);
            cy += line.height;
        }
    }

    private record SizedLine(String text, int color, int height) {}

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
