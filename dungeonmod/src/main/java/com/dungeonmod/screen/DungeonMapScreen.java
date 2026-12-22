package com.dungeonmod.screen;

import com.dungeonmod.network.DungeonMapPayload;
import com.dungeonmod.network.MapTeleportPayload;
import com.dungeonmod.worldgen.DungeonVisualizer;
import com.dungeonmod.worldgen.RoomType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Carte du donjon en parchemin : salles importantes avec icônes pixel-art,
 * brouillard sur les salles non découvertes, marqueur joueur et puits
 * cliquables pour voyager (uniquement s'ils ont été découverts).
 */
public class DungeonMapScreen extends Screen {

    private static final Identifier BG = Identifier.of("dungeonmod", "textures/gui/map/background.png");
    private static final Identifier FOG = Identifier.of("dungeonmod", "textures/gui/map/fog.png");
    private static final Identifier REVEAL_DYN = Identifier.of("dungeonmod", "dynamic/map_reveal");
    private static final Identifier TAB = Identifier.of("dungeonmod", "textures/gui/map/tab.png");
    private static final Identifier TAB_SELECTED = Identifier.of("dungeonmod", "textures/gui/map/tab_selected.png");
    private static final Identifier WELL_BTN = Identifier.of("dungeonmod", "textures/gui/map/well_button.png");
    private static final Identifier WELL_BTN_HOVER = Identifier.of("dungeonmod", "textures/gui/map/well_button_hover.png");
    private static final Identifier BADGE = Identifier.of("dungeonmod", "textures/gui/map/badge.png");
    private static final Identifier PLAYER = Identifier.of("dungeonmod", "textures/gui/map/player.png");
    private static final Identifier BTN_ESCAPE = Identifier.of("dungeonmod", "textures/gui/common/close.png");

    private static final int BG_W = 360, BG_H = 220;
    private static final int MAP_X = 15, MAP_Y = 31, MAP_W = 222, MAP_H = 171;
    private static final int PANEL_X = 250, PANEL_Y = 32, PANEL_W = 95, PANEL_H = 171;
    private static final int CLOSE_W = 38, CLOSE_H = 11;
    private static final int TAB_W = 44, TAB_H = 16;
    private static final int WELL_W = 92, WELL_H = 16;
    private static final int PARCHMENT = 0xF0D3A7;

    private final DungeonMapPayload data;
    private int floor;
    private int hoverWell = -1;
    private DungeonMapPayload.Room hoverRoom;
    private DungeonMapPayload.Well hoverWellOnMap;
    private final List<WellHit> wellHits = new ArrayList<>();

    private double zoom = 1.0;
    private double panX = 0.0, panY = 0.0;
    private boolean dragging = false;
    private double dragLastX, dragLastY;

    private NativeImageBackedTexture revealTexture;
    private String revealKey = "";

    private record MapLayout(float cell, float ox, float oy) {}

    private record WellHit(int wellId, int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public DungeonMapScreen(DungeonMapPayload data) {
        super(Text.literal("Carte du donjon"));
        this.data = data;
        this.floor = Math.max(0, Math.min(1, data.playerLevel()));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private boolean isLevelKnown(int level) {
        for (DungeonMapPayload.Room room : data.rooms()) {
            if (room.level() == level) return true;
        }
        return false;
    }

    private List<DungeonMapPayload.Well> wellsForFloor(int level) {
        List<DungeonMapPayload.Well> out = new ArrayList<>();
        for (DungeonMapPayload.Well w : data.wells()) {
            if (w.discovered() && w.level() == level) out.add(w);
        }
        out.sort(Comparator.comparingInt(DungeonMapPayload.Well::x)
                .thenComparingInt(DungeonMapPayload.Well::z));
        return out;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;
        context.drawTexture(RenderLayer::getGuiTextured, BG, x, y, 0, 0, BG_W, BG_H, BG_W, BG_H);
        context.drawTexture(RenderLayer::getGuiTextured, BTN_ESCAPE, 4, 4, 0, 0, CLOSE_W, CLOSE_H, CLOSE_W, CLOSE_H);

        String title = "Carte du donjon";
        context.drawText(this.textRenderer, title,
                x + (BG_W - this.textRenderer.getWidth(title)) / 2, y + 7,
                PARCHMENT, false);

        hoverWell = -1;
        hoverRoom = null;
        hoverWellOnMap = null;
        wellHits.clear();

        if (!data.active()) {
            drawCentered(context, "Aucun donjon actif", x + MAP_X + MAP_W / 2, y + MAP_Y + 78, 0x5A3A22);
            drawCentered(context, "Ouvrez cette carte dans un donjon.", x + MAP_X + MAP_W / 2, y + MAP_Y + 94, 0x5A3A22);
            return;
        }

        drawFloorTabs(context, x, y, mouseX, mouseY);
        drawMap(context, x, y, mouseX, mouseY);
        drawWellPanel(context, x, y, mouseX, mouseY);
        if (hoverWellOnMap != null) {
            String name = roomName(hoverWellOnMap.typeKey());
            context.drawTooltip(this.textRenderer,
                    Text.literal("§6" + name + " §7— clic pour voyager"), mouseX, mouseY);
        } else if (hoverRoom != null) {
            String name = roomName(hoverRoom.typeKey());
            context.drawTooltip(this.textRenderer, Text.literal("§e" + name), mouseX, mouseY);
        }
    }

    private void drawFloorTabs(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int tabSlot = 0;
        for (int i = 0; i < 2; i++) {
            if (!isLevelKnown(i)) continue;
            int tx = x + PANEL_X + 2 + tabSlot * (TAB_W + 3);
            int ty = y + PANEL_Y + 16;
            tabSlot++;
            boolean selected = floor == i;
            context.drawTexture(RenderLayer::getGuiTextured,
                    selected ? TAB_SELECTED : TAB, tx, ty, 0, 0, TAB_W, TAB_H, TAB_W, TAB_H);
            String label = i == 0 ? "Niv. I" : "Niv. II";
            int color = selected ? 0xFFFFFF : PARCHMENT;
            context.drawText(this.textRenderer, label,
                    tx + (TAB_W - this.textRenderer.getWidth(label)) / 2, ty + 4, color, false);
        }
        String heading = "Puits";
        context.drawText(this.textRenderer, heading, x + PANEL_X + (PANEL_W - this.textRenderer.getWidth(heading)) / 2,
                y + PANEL_Y + 52, 0x5A3A22, false);
    }

    @Override
    public void removed() {
        if (this.client != null && revealTexture != null) {
            this.client.getTextureManager().destroyTexture(REVEAL_DYN);
        }
        revealTexture = null;
        revealKey = "";
        super.removed();
    }

    private static long packCell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /**
     * Construit un masque de révélation en résolution écran (1 px = 1 px de la
     * carte) : parchemin avec alpha progressif autour des salles découvertes,
     * posé par-dessus la brume. Le bord est un vrai flou de distance, sans
     * cercles ni blocs visibles.
     */
    private void ensureRevealTexture(DungeonMapPayload payload, MapLayout lay, List<DungeonMapPayload.Room> rooms) {
        if (this.client == null) return;
        String key = floor + "|" + lay.cell() + "|" + lay.ox() + "|" + lay.oy() + "|" + rooms.size();
        if (key.equals(revealKey) && revealTexture != null) return;
        revealKey = key;

        Set<Long> discovered = new HashSet<>();
        for (DungeonMapPayload.Room room : rooms) {
            for (int dz = 0; dz < room.d(); dz++) {
                for (int dx = 0; dx < room.w(); dx++) {
                    discovered.add(packCell(room.x() + dx, room.z() + dz));
                }
            }
        }
        double feather = 0.35; // halo discret : les salles voisines restent sous la brume
        double feather2 = feather * feather;
        int bgX = (this.width - BG_W) / 2 + MAP_X;
        int bgY = (this.height - BG_H) / 2 + MAP_Y;
        NativeImage img = new NativeImage(MAP_W, MAP_H, true);
        for (int py = 0; py < MAP_H; py++) {
            double cellZ = (bgY + py + 0.5 - lay.oy()) / lay.cell() + payload.minZ();
            int baseZ = (int) Math.floor(cellZ);
            for (int px = 0; px < MAP_W; px++) {
                double cellX = (bgX + px + 0.5 - lay.ox()) / lay.cell() + payload.minX();
                int baseX = (int) Math.floor(cellX);
                double best2 = feather2;
                for (int oz = -1; oz <= 1; oz++) {
                    int cz = baseZ + oz;
                    for (int ox = -1; ox <= 1; ox++) {
                        int cx = baseX + ox;
                        if (!discovered.contains(packCell(cx, cz))) continue;
                        double dx = Math.max(0.0, Math.max(cx - cellX, cellX - (cx + 1)));
                        double dz = Math.max(0.0, Math.max(cz - cellZ, cellZ - (cz + 1)));
                        double d2 = dx * dx + dz * dz;
                        if (d2 < best2) best2 = d2;
                    }
                }
                if (best2 >= feather2) {
                    img.setColorArgb(px, py, 0);
                    continue;
                }
                double t = 1.0 - Math.sqrt(best2) / feather;
                t = Math.max(0.0, Math.min(1.0, t));
                int alpha = (int) Math.round(255.0 * (t * t * (3.0 - 2.0 * t)));
                int bgx = MAP_X + px, bgy = MAP_Y + py;
                double v = (Math.sin(bgx * 0.031 + bgy * 0.017) + Math.sin(bgx * 0.011 - bgy * 0.027 + 1.7)) * 3.4;
                int grain = ((bgx * 73 + bgy * 151 + (bgx / 3) * 19) % 11) - 5;
                int d = (int) Math.round(v + grain * 0.45);
                int r = Math.max(0, Math.min(255, 236 + d));
                int g = Math.max(0, Math.min(255, 202 + d));
                int b = Math.max(0, Math.min(255, 154 + d));
                img.setColorArgb(px, py, (alpha << 24) | (r << 16) | (g << 8) | b);
            }
        }
        if (revealTexture != null) this.client.getTextureManager().destroyTexture(REVEAL_DYN);
        revealTexture = new NativeImageBackedTexture(img);
        this.client.getTextureManager().registerTexture(REVEAL_DYN, revealTexture);
    }

    private static final int BADGE_SIZE = 22;
    private static final int ICON_SIZE = 16;

    private MapLayout layout(int x, int y) {
        int vx = x + MAP_X, vy = y + MAP_Y;
        int gridW = Math.max(1, data.maxX() - data.minX() + 1);
        int gridH = Math.max(1, data.maxZ() - data.minZ() + 1);
        float fit = Math.min((MAP_W - 10) / (float) (gridW + 1), (MAP_H - 10) / (float) (gridH + 1));
        // Au debut : cadrage profond ; ensuite on resserre jusqu'a une echelle
        // lisible (22 px/cellule = badges 22x22 sans chevauchement), puis la vue
        // suit le joueur (zoom molette + glisser).
        float base = Math.min(Math.max(fit, 22.0f), 28.0f);
        float cell = Math.max(4.0f, base * (float) zoom);
        float contentW = gridW * cell, contentH = gridH * cell;
        float ox, oy;
        if (contentW > MAP_W - 6) {
            ox = vx + MAP_W / 2.0f - (data.playerX() - data.minX() + 0.5f) * cell + (float) panX;
        } else {
            ox = vx + MAP_W / 2.0f - contentW / 2.0f + (float) panX;
        }
        if (contentH > MAP_H - 6) {
            oy = vy + MAP_H / 2.0f - (data.playerZ() - data.minZ() + 0.5f) * cell + (float) panY;
        } else {
            oy = vy + MAP_H / 2.0f - contentH / 2.0f + (float) panY;
        }
        return new MapLayout(cell, ox, oy);
    }

    private List<DungeonMapPayload.Room> roomsOnFloor(int level) {
        List<DungeonMapPayload.Room> out = new ArrayList<>();
        for (DungeonMapPayload.Room room : data.rooms()) {
            if (room.level() == level && room.discovered()) out.add(room);
        }
        return out;
    }

    private static boolean adjacent(DungeonMapPayload.Room a, DungeonMapPayload.Room b) {
        int ax2 = a.x() + a.w(), az2 = a.z() + a.d();
        int bx2 = b.x() + b.w(), bz2 = b.z() + b.d();
        boolean zOverlap = a.z() < bz2 && b.z() < az2;
        boolean xOverlap = a.x() < bx2 && b.x() < ax2;
        if ((ax2 == b.x() || bx2 == a.x()) && zOverlap) return true;
        return (az2 == b.z() || bz2 == a.z()) && xOverlap;
    }

    private static void drawPath(DrawContext context, int x0, int y0, int x1, int y1,
                                 int thickness, int color) {
        int dx = Math.abs(x1 - x0), sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0), sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int half = thickness / 2;
        int extra = thickness - 1 - half;
        while (true) {
            context.fill(x0 - half, y0 - half, x0 + 1 + extra, y0 + 1 + extra, color);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) { err += dy; x0 += sx; }
            if (e2 <= dx) { err += dx; y0 += sy; }
        }
    }

    private static double[] clipToCard(double cx, double cy, double tx, double ty, double half) {
        double dx = tx - cx, dy = ty - cy;
        if (dx == 0.0 && dy == 0.0) return new double[]{cx, cy};
        double s = Double.MAX_VALUE;
        if (dx != 0.0) s = Math.min(s, half / Math.abs(dx));
        if (dy != 0.0) s = Math.min(s, half / Math.abs(dy));
        return new double[]{cx + dx * s, cy + dy * s};
    }

    /** Trace un chemin d'encre pointillé (tirets courts) pour l'adjacence. */
    private static void drawDottedPath(DrawContext context, double x0, double y0, double x1, double y1) {
        double dx = x1 - x0, dy = y1 - y0;
        double len = Math.hypot(dx, dy);
        if (len < 1.0) return;
        double ux = dx / len, uy = dy / len;
        int ink = 0xFF4E3720;
        double step = 1.0;
        int dash = 0;
        for (double d = 0.0; d <= len; d += step) {
            int phase = (int) (d / 3.2) % 2;
            if (phase != 0) continue;
            int px = (int) Math.round(x0 + ux * d);
            int py = (int) Math.round(y0 + uy * d);
            context.fill(px, py, px + 2, py + 2, ink);
        }
    }

    private void drawMap(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int vx = x + MAP_X, vy = y + MAP_Y;
        MapLayout lay = layout(x, y);
        float cellSize = lay.cell();
        float ox = lay.ox();
        float oy = lay.oy();
        List<DungeonMapPayload.Room> floorRooms = roomsOnFloor(floor);

        context.enableScissor(vx, vy, vx + MAP_W, vy + MAP_H);

        // 1) brume grise douce (motif large 64x64)
        for (int fy = vy; fy < vy + MAP_H; fy += 64) {
            for (int fx = vx; fx < vx + MAP_W; fx += 64) {
                int rw = Math.min(64, vx + MAP_W - fx);
                int rh = Math.min(64, vy + MAP_H - fy);
                context.drawTexture(RenderLayer::getGuiTextured, FOG, fx, fy, 0, 0, rw, rh, 64, 64);
            }
        }

        // 2) parchemin révélé : masque dynamique lissé (bord en fondu, sans cercles)
        ensureRevealTexture(data, lay, floorRooms);
        context.drawTexture(RenderLayer::getGuiTextured, REVEAL_DYN, vx, vy,
                0, 0, MAP_W, MAP_H, MAP_W, MAP_H);

        // 3) chemins d'encre pointillés entre salles adjacentes, arrêtés au bord des badges
        double half = BADGE_SIZE / 2.0 + 1.5;
        for (int i = 0; i < floorRooms.size(); i++) {
            DungeonMapPayload.Room a = floorRooms.get(i);
            double ax = ox + (a.x() - data.minX() + a.w() / 2.0f) * cellSize;
            double ay = oy + (a.z() - data.minZ() + a.d() / 2.0f) * cellSize;
            boolean aCard = iconKey(RoomType.byId(a.typeKey())) != null;
            for (int j = i + 1; j < floorRooms.size(); j++) {
                DungeonMapPayload.Room b = floorRooms.get(j);
                if (!adjacent(a, b)) continue;
                double bx = ox + (b.x() - data.minX() + b.w() / 2.0f) * cellSize;
                double by = oy + (b.z() - data.minZ() + b.d() / 2.0f) * cellSize;
                boolean bCard = iconKey(RoomType.byId(b.typeKey())) != null;
                double sx = ax, sy = ay, ex = bx, ey = by;
                if (aCard) {
                    double[] p = clipToCard(ax, ay, bx, by, half);
                    sx = p[0]; sy = p[1];
                }
                if (bCard) {
                    double[] p = clipToCard(bx, by, ax, ay, half);
                    ex = p[0]; ey = p[1];
                }
                drawDottedPath(context, sx, sy, ex, ey);
            }
        }

        // 4) une seule carte parchemin par salle importante
        for (DungeonMapPayload.Room room : floorRooms) {
            RoomType rt = RoomType.byId(room.typeKey());
            String icon = iconKey(rt);
            if (icon == null) continue;
            float cx = ox + (room.x() - data.minX() + room.w() / 2.0f) * cellSize;
            float cy = oy + (room.z() - data.minZ() + room.d() / 2.0f) * cellSize;
            int ix = Math.round(cx - BADGE_SIZE / 2.0f);
            int iy = Math.round(cy - BADGE_SIZE / 2.0f);
            // badge parchemin 22x22 + icone 16x16 dessinee 1:1 (aucune deformation)
            context.fill(ix + 1, iy + 2, ix + BADGE_SIZE + 1, iy + BADGE_SIZE + 2, 0x44000000);
            context.drawTexture(RenderLayer::getGuiTextured, BADGE, ix, iy,
                    0, 0, BADGE_SIZE, BADGE_SIZE, BADGE_SIZE, BADGE_SIZE);
            context.drawTexture(RenderLayer::getGuiTextured, icon(icon), ix + 3, iy + 3,
                    0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

            boolean hovered = mouseX >= ix && mouseX < ix + BADGE_SIZE && mouseY >= iy && mouseY < iy + BADGE_SIZE;
            if (isWell(rt)) {
                for (DungeonMapPayload.Well well : data.wells()) {
                    if (well.x() == room.x() && well.z() == room.z() && well.level() == room.level()
                            && well.discovered()) {
                        wellHits.add(new WellHit(well.id(), ix - 2, iy - 2, BADGE_SIZE + 4, BADGE_SIZE + 4));
                        if (hovered) hoverWellOnMap = well;
                        break;
                    }
                }
            }
            if (hovered) hoverRoom = room;
        }

        // 5) marqueur joueur
        if (data.playerLevel() == floor) {
            float pcx = ox + (data.playerX() - data.minX() + 0.5f) * cellSize;
            float pcy = oy + (data.playerZ() - data.minZ() + 0.5f) * cellSize;
            int size = 16;
            context.drawTexture(RenderLayer::getGuiTextured, PLAYER,
                    Math.round(pcx - size / 2.0f), Math.round(pcy - size / 2.0f),
                    0, 0, size, size, 16, 16);
        }
        context.disableScissor();
    }

    private void drawWellPanel(DrawContext context, int x, int y, int mouseX, int mouseY) {
        List<DungeonMapPayload.Well> wells = wellsForFloor(floor);
        int startY = y + PANEL_Y + 66;
        if (wells.isEmpty()) {
            drawCentered(context, "Aucun puits", x + PANEL_X + PANEL_W / 2, startY + 8, 0x5A3A22);
            drawCentered(context, "découvert", x + PANEL_X + PANEL_W / 2, startY + 20, 0x5A3A22);
            return;
        }
        int slot = 0;
        for (DungeonMapPayload.Well well : wells) {
            int bx = x + PANEL_X + 2;
            int by = startY + slot * 18;
            boolean hover = mouseX >= bx && mouseX < bx + WELL_W && mouseY >= by && mouseY < by + WELL_H;
            context.drawTexture(RenderLayer::getGuiTextured,
                    hover ? WELL_BTN_HOVER : WELL_BTN, bx, by, 0, 0, WELL_W, WELL_H, WELL_W, WELL_H);
            String label = this.textRenderer.trimToWidth(roomName(well.typeKey()), WELL_W - 8);
            context.drawText(this.textRenderer, label,
                    bx + (WELL_W - this.textRenderer.getWidth(label)) / 2, by + 4,
                    hover ? 0xFFFFFF : PARCHMENT, false);
            wellHits.add(new WellHit(well.id(), bx, by, WELL_W, WELL_H));
            if (hover) hoverWell = well.id();
            slot++;
        }
    }

    private void drawCentered(DrawContext context, String text, int cx, int y, int color) {
        context.drawText(this.textRenderer, text, cx - this.textRenderer.getWidth(text) / 2, y, color, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (mouseX >= 4 && mouseX < 4 + CLOSE_W && mouseY >= 4 && mouseY < 4 + CLOSE_H) {
                close();
                return true;
            }
            if (data.active()) {
                int x = (this.width - BG_W) / 2;
                int y = (this.height - BG_H) / 2;
                int tabSlot = 0;
                for (int i = 0; i < 2; i++) {
                    if (!isLevelKnown(i)) continue;
                    int tx = x + PANEL_X + 2 + tabSlot * (TAB_W + 3);
                    int ty = y + PANEL_Y + 16;
                    tabSlot++;
                    if (mouseX >= tx && mouseX < tx + TAB_W && mouseY >= ty && mouseY < ty + TAB_H) {
                        if (floor != i) { floor = i; panX = 0; panY = 0; }
                        return true;
                    }
                }
                for (WellHit hit : wellHits) {
                    if (hit.contains(mouseX, mouseY)) {
                        ClientPlayNetworking.send(new MapTeleportPayload(hit.wellId()));
                        close();
                        return true;
                    }
                }
                int vx = x + MAP_X, vy = y + MAP_Y;
                if (mouseX >= vx && mouseX < vx + MAP_W && mouseY >= vy && mouseY < vy + MAP_H) {
                    dragging = true;
                    dragLastX = mouseX;
                    dragLastY = mouseY;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging && button == 0) {
            panX += deltaX;
            panY += deltaY;
            // garde la carte dans une plage raisonnable pour ne pas la perdre
            panX = Math.max(-MAP_W * 2.0, Math.min(MAP_W * 2.0, panX));
            panY = Math.max(-MAP_H * 2.0, Math.min(MAP_H * 2.0, panY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!data.active() || verticalAmount == 0.0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;
        int vx = x + MAP_X, vy = y + MAP_Y;
        if (mouseX < vx || mouseX >= vx + MAP_W || mouseY < vy || mouseY >= vy + MAP_H) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        MapLayout before = layout(x, y);
        double gx = (mouseX - before.ox()) / before.cell();
        double gz = (mouseY - before.oy()) / before.cell();
        double factor = verticalAmount > 0 ? 1.18 : 1.0 / 1.18;
        zoom = Math.max(0.6, Math.min(6.0, zoom * factor));
        MapLayout after = layout(x, y);
        panX += mouseX - (after.ox() + gx * after.cell());
        panY += mouseY - (after.oy() + gz * after.cell());
        return true;
    }

    private static String roomName(String typeKey) {
        if (typeKey == null) return "";
        switch (typeKey) {
            case "T1": return "Taverne";
            case "Ca1": return "Campement";
            case "CC1": return "Camp central";
            case "Int1": return "Intendant";
            case "PrisonC1": return "Prison centrale";
            case "Chapelle1": return "Chapelle";
            case "Crypte1": return "Crypte";
            case "Fin1": return "Salle Fin";
            case "TroneG1": return "Trône gobelin";
            case "Bib1": return "Bibliothèque";
            default: break;
        }
        RoomType rt = RoomType.byId(typeKey);
        return rt != null ? DungeonVisualizer.nameOf(rt) : typeKey;
    }

    private static boolean isWell(RoomType rt) {
        return rt == RoomType.WELL || rt == RoomType.WELL_DJ || rt == RoomType.GOBLIN_WELL;
    }

    private static Identifier icon(String key) {
        return Identifier.of("dungeonmod", "textures/gui/map/icon_" + key + ".png");
    }

    private static String iconKey(RoomType rt) {
        if (rt == null) return null;
        if (rt.isGeneric()) return null;
        if (isWell(rt)) return "puits";
        if (rt == RoomType.GARDE_MANGER) return "garde_manger";
        if (rt == RoomType.FOUNTAIN) return "fontaine";
        if (rt == RoomType.STATUE) return "statue";
        if (rt == RoomType.START) return "depart";
        if (rt == RoomType.TEMPLE) return "temple";
        if (rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2) return "chapelle";
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2) return "crypte";
        if (rt == RoomType.TREE) return "arbre";
        if (rt == RoomType.GARDEN) return "jardin";
        if (rt == RoomType.CENTRALE) return "centrale";
        if (rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return "fin";
        if (rt == RoomType.BLACK_MARKET) return "marche_noir";
        if (rt == RoomType.ORC) return "orc";
        if (rt == RoomType.OGRE) return "cyclope";
        if (rt.isTavern()) return "taverne";
        if (rt.isCamp()) return "camp";
        if (rt.isCampCentral()) return "camp_central";
        if (rt.isIntendant()) return "intendant";
        if (rt == RoomType.SHOP) return "shop";
        if (rt == RoomType.BIB_1 || rt == RoomType.BIB_2) return "bibli";
        if (rt.isPrisonCentral()) return "prison_c";
        if (rt == RoomType.PRISON) return "prison";
        if (rt == RoomType.LOOT_1) return "loot";
        if (rt.isDjLoot()) return "loot_dj";
        if (rt == RoomType.MONSTER_5) return "miniboss";
        if (rt == RoomType.MONSTER_DJ_1 || rt == RoomType.MONSTER_DJ_2 || rt == RoomType.MONSTER_DJ_3
                || rt == RoomType.MONSTER_DJ_4 || rt == RoomType.MONSTER_DJ_5) return "monstre_dj";
        if (rt.isMonster()) return "monstre";
        if (rt == RoomType.GOBLIN_THRONE_1 || rt == RoomType.GOBLIN_THRONE_2) return "trone";
        if (rt.isGoblinHouse()) return "maison";
        if (rt == RoomType.GOBLIN_MARCH) return "marchand";
        if (rt == RoomType.GOBLIN_TREASURE) return "tresor";
        if (rt == RoomType.GOBLIN_ARMORY) return "armurerie";
        if (rt == RoomType.GOBLIN_DOOR) return "portegob";
        if (rt == RoomType.GOBLIN_WELL) return "puits";
        return null;
    }
}
