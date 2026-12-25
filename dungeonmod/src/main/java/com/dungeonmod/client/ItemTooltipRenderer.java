package com.dungeonmod.client;

import com.dungeonmod.mixin.HandledScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.ArrayList;
import java.util.List;

/**
 * Panneau de tooltip DA, hybride entre ancrage stable et tooltip intelligent :
 * 1. si le conteneur laisse assez de place sur un côté, le panneau reste ancré
 *    à côté de lui (centré verticalement) : aucune case n'est masquée ;
 * 2. sinon (conteneur large ou fenêtre étroite), il se place près de la case
 *    survolée / du curseur, du côté qui déborde le moins de l'écran, sans
 *    jamais recouvrir la case survolée, et bascule automatiquement de côté.
 */
public final class ItemTooltipRenderer {

    public static final int TITLE_COLOR = 0xF0D3A7;
    public static final int SUMMARY_COLOR = 0xE0CBA3;
    public static final int STATS_COLOR = 0xC6A462;
    public static final int LABEL_COLOR = 0xA88A58;
    public static final int DETAIL_COLOR = 0xB8A688;
    public static final int FOOTER_COLOR = 0x9A886C;

    private static final int PREFERRED_WIDTH = 184;
    private static final int MIN_DOCK_WIDTH = 132;
    private static final int SIDE_GAP = 12;
    private static final int NEAR_GAP = 10;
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
    private record Bounds(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }
    }
    private record Run(String text, TooltipIcon icon) {}
    private record WrappedLine(List<Run> runs, int width, int color, int height, int kind, int indent) {}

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

    public static void render(DrawContext context, TextRenderer font, List<Text> lines, int mouseX, int mouseY) {
        // Même élévation que les tooltips vanilla : le panneau passe au-dessus des slots/items.
        context.getMatrices().push();
        context.getMatrices().translate(0.0f, 0.0f, 400.0f);
        try {
            renderPanel(context, font, lines, mouseX, mouseY);
        } finally {
            context.getMatrices().pop();
        }
    }

    private static void renderPanel(DrawContext context, TextRenderer font, List<Text> lines, int mouseX, int mouseY) {
        int screenW = context.getScaledWindowWidth();
        int screenH = context.getScaledWindowHeight();
        GuiBounds gui = currentGuiBounds();

        // 1. Choix de la largeur : ancrage latéral stable si la place suffit, sinon tooltip proche.
        boolean docked = false;
        boolean dockRight = false;
        int panelW;
        if (gui != null) {
            int rightSpace = screenW - (gui.x + gui.width) - SIDE_GAP - SCREEN_MARGIN;
            int leftSpace = gui.x - SIDE_GAP - SCREEN_MARGIN;
            if (rightSpace >= MIN_DOCK_WIDTH) {
                docked = true;
                dockRight = true;
                panelW = Math.min(PREFERRED_WIDTH, rightSpace);
            } else if (leftSpace >= MIN_DOCK_WIDTH) {
                docked = true;
                dockRight = false;
                panelW = Math.min(PREFERRED_WIDTH, leftSpace);
            } else {
                panelW = Math.min(PREFERRED_WIDTH, Math.max(80, screenW - SCREEN_MARGIN * 2));
            }
        } else {
            panelW = Math.min(PREFERRED_WIDTH, Math.max(80, screenW - SCREEN_MARGIN * 2));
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
                body.add(new WrappedLine(List.of(), 0, 0, GAP_HEIGHT, KIND_GAP, 0));
                continue;
            }
            int color = colorOf(line, DETAIL_COLOR);
            boolean bold = Boolean.TRUE.equals(line.getStyle().isBold());
            int kind = color == FOOTER_COLOR ? KIND_FOOTER
                : color == LABEL_COLOR && bold ? KIND_LABEL
                : color == STATS_COLOR ? KIND_STAT : KIND_TEXT;
            String decorated = TooltipIcon.decorate(raw);
            // Une stat qui commence par une icône utilise cette icône comme puce ;
            // sinon on garde le petit carré or et on décale le texte.
            int indent = kind == KIND_STAT && !decorated.startsWith("{") ? STATS_INDENT : 0;
            for (List<Run> runs : wrapRuns(font, decorated, innerW - indent)) {
                body.add(new WrappedLine(runs, runsWidth(font, runs), color, LINE_HEIGHT, kind, indent));
            }
        }

        int separatorY = PADDING_TOP + titleHeight + 3;
        int contentY = separatorY + 6;
        int height = contentY;
        for (WrappedLine line : body) height += line.height;
        height += PADDING_BOTTOM;

        // 3. Placement : dock stable autour du conteneur, sinon près de la case/du curseur.
        int x;
        int y;
        if (gui != null && docked) {
            x = dockRight ? gui.x + gui.width + SIDE_GAP : gui.x - SIDE_GAP - panelW;
            y = clamp(gui.y + (gui.height - height) / 2,
                SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenH - height - SCREEN_MARGIN));
        } else if (gui != null) {
            Bounds hovered = focusedSlotBounds(gui, mouseX, mouseY);
            if (hovered == null) hovered = new Bounds(mouseX - 9, mouseY - 9, 18, 18);
            Bounds guiBounds = new Bounds(gui.x, gui.y, gui.width, gui.height);
            Bounds placed = chooseNearHover(screenW, screenH, guiBounds, hovered, panelW, height);
            x = placed.x;
            y = placed.y;
        } else {
            x = Math.max(SCREEN_MARGIN, screenW - panelW - SCREEN_MARGIN);
            y = clamp((screenH - height) / 2,
                SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenH - height - SCREEN_MARGIN));
        }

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
                if (line.indent > 0) {
                    // Petit carré or dessiné en pixels nets pour les stats sans icône dédiée.
                    context.fill(textX, cy + 4, textX + 2, cy + 6, COL_GOLD);
                }
            } else if (line.kind == KIND_LABEL) {
                int ruleX = lineX + line.width + 6;
                if (ruleX < rightEdge) context.fill(ruleX, cy + 4, rightEdge, cy + 5, COL_RULE);
            } else if (line.kind == KIND_FOOTER) {
                lineX = Math.max(textX, rightEdge - line.width);
            }
            drawRuns(context, font, line.runs, lineX, cy, line.color);
            cy += line.height;
        }
    }

    /**
     * Placement proche de la case survolée : quatre côtés candidats, jamais sur
     * la case, en privilégiant celui qui tient dans l'écran et masque le moins
     * possible le conteneur. Bascule automatique près des bords.
     */
    private static Bounds chooseNearHover(int screenW, int screenH, Bounds gui, Bounds hovered,
                                          int panelW, int panelH) {
        int centerY = hovered.y + (hovered.height - panelH) / 2;
        int centerX = hovered.x + (hovered.width - panelW) / 2;
        Bounds[] candidates = {
            new Bounds(hovered.right() + NEAR_GAP, centerY, panelW, panelH),          // droite
            new Bounds(hovered.x - NEAR_GAP - panelW, centerY, panelW, panelH),       // gauche
            new Bounds(centerX, hovered.bottom() + NEAR_GAP, panelW, panelH),         // dessous
            new Bounds(centerX, hovered.y - NEAR_GAP - panelH, panelW, panelH)        // dessus
        };
        int[] bias = {0, 6, 12, 18};

        Bounds best = candidates[0];
        long bestScore = Long.MAX_VALUE;
        for (int i = 0; i < candidates.length; i++) {
            Bounds candidate = candidates[i];
            long overflow = overflowDistance(candidate, screenW, screenH);
            long onHovered = intersectionArea(candidate, hovered);
            long onGui = intersectionArea(candidate, gui);
            long score = overflow * 100_000L + onHovered * 1_000_000L + onGui * 4L + bias[i];
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }

        int maxX = Math.max(SCREEN_MARGIN, screenW - panelW - SCREEN_MARGIN);
        int maxY = Math.max(SCREEN_MARGIN, screenH - panelH - SCREEN_MARGIN);
        return new Bounds(clamp(best.x, SCREEN_MARGIN, maxX), clamp(best.y, SCREEN_MARGIN, maxY), panelW, panelH);
    }

    private static long overflowDistance(Bounds r, int screenW, int screenH) {
        long out = 0;
        int minX = SCREEN_MARGIN;
        int minY = SCREEN_MARGIN;
        int maxX = screenW - SCREEN_MARGIN;
        int maxY = screenH - SCREEN_MARGIN;
        if (r.x < minX) out += minX - r.x;
        if (r.y < minY) out += minY - r.y;
        if (r.right() > maxX) out += r.right() - maxX;
        if (r.bottom() > maxY) out += r.bottom() - maxY;
        return out;
    }

    private static long intersectionArea(Bounds a, Bounds b) {
        long w = Math.max(0, Math.min(a.right(), b.right()) - Math.max(a.x, b.x));
        long h = Math.max(0, Math.min(a.bottom(), b.bottom()) - Math.max(a.y, b.y));
        return w * h;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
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

    private static Bounds focusedSlotBounds(GuiBounds gui, int mouseX, int mouseY) {
        Screen screen = MinecraftClient.getInstance().currentScreen;
        if (!(screen instanceof HandledScreen<?> handled)) return null;
        Slot slot = ((HandledScreenAccessor) handled).dungeonmod$getFocusedSlot();
        if (slot == null || slot.getStack().isEmpty()) return null;
        // Slot.x/y sont relatifs au conteneur ; on protège la case avec 1 px de marge.
        Bounds bounds = new Bounds(gui.x + slot.x - 1, gui.y + slot.y - 1, 18, 18);
        // Sécurité : le curseur doit réellement être sur cette case (les lignes du shop
        // ne sont pas des Slots et ne doivent pas réutiliser une vieille case focalisée).
        if (mouseX < bounds.x - 1 || mouseX > bounds.right() + 1
                || mouseY < bounds.y - 1 || mouseY > bounds.bottom() + 1) return null;
        return bounds;
    }

    private static int colorOf(Text line, int fallback) {
        TextColor color = line.getStyle().getColor();
        return color == null ? fallback : color.getRgb();
    }

    private static void drawRuns(DrawContext context, TextRenderer font, List<Run> runs,
                                 int x, int y, int color) {
        for (Run run : runs) {
            if (run.icon != null) {
                run.icon.draw(context, x, y + 1);
                x += run.icon.advance();
            } else {
                context.drawText(font, run.text, x, y, color, true);
                x += font.getWidth(run.text);
            }
        }
    }

    /** Découpe un texte (avec marqueurs {ICONE}) en lignes, en gardant les icônes inline. */
    private static List<List<Run>> wrapRuns(TextRenderer font, String text, int maxWidth) {
        List<List<Run>> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            out.add(List.of());
            return out;
        }
        int spaceWidth = font.getWidth(" ");
        List<Run> current = new ArrayList<>();
        int currentWidth = 0;
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            List<Run> runs = parseWord(word);
            int wordWidth = runsWidth(font, runs);
            if (!current.isEmpty() && currentWidth + spaceWidth + wordWidth > maxWidth) {
                out.add(List.copyOf(current));
                current = new ArrayList<>();
                currentWidth = 0;
            }
            if (!current.isEmpty()) {
                current.add(new Run(" ", null));
                currentWidth += spaceWidth;
            }
            current.addAll(runs);
            currentWidth += wordWidth;
        }
        if (!current.isEmpty()) out.add(List.copyOf(current));
        if (out.isEmpty()) out.add(List.of());
        return out;
    }

    private static List<Run> parseWord(String word) {
        List<Run> runs = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < word.length()) {
            char c = word.charAt(i);
            if (c == '{') {
                int close = word.indexOf('}', i + 1);
                if (close > i) {
                    TooltipIcon icon = TooltipIcon.fromToken(word.substring(i + 1, close));
                    if (icon != null) {
                        if (text.length() > 0) {
                            runs.add(new Run(text.toString(), null));
                            text.setLength(0);
                        }
                        runs.add(new Run(null, icon));
                        i = close + 1;
                        continue;
                    }
                }
            }
            text.append(c);
            i++;
        }
        if (text.length() > 0) runs.add(new Run(text.toString(), null));
        if (runs.isEmpty()) runs.add(new Run("", null));
        return runs;
    }

    private static int runsWidth(TextRenderer font, List<Run> runs) {
        int width = 0;
        for (Run run : runs) {
            width += run.icon != null ? run.icon.advance() : font.getWidth(run.text);
        }
        return width;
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
