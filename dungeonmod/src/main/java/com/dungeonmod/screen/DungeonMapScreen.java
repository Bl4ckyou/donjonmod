package com.dungeonmod.screen;

import com.dungeonmod.network.DungeonMapPayload;
import com.dungeonmod.network.MapTeleportPayload;
import com.dungeonmod.worldgen.DungeonVisualizer;
import com.dungeonmod.worldgen.RoomType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Carte du donjon en parchemin : salles importantes avec icônes pixel-art,
 * brouillard sur les salles non découvertes, marqueur joueur et puits
 * cliquables pour voyager (uniquement s'ils ont été découverts).
 */
public class DungeonMapScreen extends Screen {

    private static final Identifier BG = Identifier.of("dungeonmod", "textures/gui/map/background.png");
    private static final Identifier FOG = Identifier.of("dungeonmod", "textures/gui/map/fog.png");
    private static final Identifier TAB = Identifier.of("dungeonmod", "textures/gui/map/tab.png");
    private static final Identifier TAB_SELECTED = Identifier.of("dungeonmod", "textures/gui/map/tab_selected.png");
    private static final Identifier WELL_BTN = Identifier.of("dungeonmod", "textures/gui/map/well_button.png");
    private static final Identifier WELL_BTN_HOVER = Identifier.of("dungeonmod", "textures/gui/map/well_button_hover.png");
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

    private MapLayout layout(int x, int y) {
        int vx = x + MAP_X, vy = y + MAP_Y;
        int gridW = Math.max(1, data.maxX() - data.minX() + 1);
        int gridH = Math.max(1, data.maxZ() - data.minZ() + 1);
        float fit = Math.min((MAP_W - 10) / (float) (gridW + 1), (MAP_H - 10) / (float) (gridH + 1));
        float base = Math.min(fit, 26.0f);
        float cell = Math.max(2.0f, base * (float) zoom);
        float ox = vx + MAP_W / 2.0f - (gridW * cell) / 2.0f + (float) panX;
        float oy = vy + MAP_H / 2.0f - (gridH * cell) / 2.0f + (float) panY;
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

    private void drawMap(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int vx = x + MAP_X, vy = y + MAP_Y;
        MapLayout lay = layout(x, y);
        float cellSize = lay.cell();
        float ox = lay.ox();
        float oy = lay.oy();
        List<DungeonMapPayload.Room> floorRooms = roomsOnFloor(floor);

        context.enableScissor(vx, vy, vx + MAP_W, vy + MAP_H);

        // 1) brume grise uniforme : rien de ce qui n'est pas découvert n'est dessiné
        for (int fy = vy; fy < vy + MAP_H; fy += 16) {
            for (int fx = vx; fx < vx + MAP_W; fx += 16) {
                int rw = Math.min(16, vx + MAP_W - fx);
                int rh = Math.min(16, vy + MAP_H - fy);
                context.drawTexture(RenderLayer::getGuiTextured, FOG, fx, fy, 0, 0, rw, rh, 16, 16);
            }
        }

        final int clearColor = 0xFFECCA9A;
        int halo = Math.max(2, Math.round(cellSize * 0.55f));

        // 2) zone révélée : on "efface" la brume autour des cellules découvertes
        for (DungeonMapPayload.Room room : floorRooms) {
            for (int cz = 0; cz < room.d(); cz++) {
                for (int cx = 0; cx < room.w(); cx++) {
                    float px = ox + (room.x() - data.minX() + cx + 0.5f) * cellSize;
                    float py = oy + (room.z() - data.minZ() + cz + 0.5f) * cellSize;
                    context.fill(Math.round(px) - halo, Math.round(py) - halo,
                            Math.round(px) + halo + 1, Math.round(py) + halo + 1, clearColor);
                }
            }
        }

        // 3) chemin d'encre entre salles adjacentes (couloirs, virages, intersections = de l'adj)
        int ink = 0xFF4A3620;
        int pathThickness = cellSize >= 9.0f ? 2 : 1;
        for (int i = 0; i < floorRooms.size(); i++) {
            DungeonMapPayload.Room a = floorRooms.get(i);
            float ax = ox + (a.x() - data.minX() + a.w() / 2.0f) * cellSize;
            float ay = oy + (a.z() - data.minZ() + a.d() / 2.0f) * cellSize;
            for (int j = i + 1; j < floorRooms.size(); j++) {
                DungeonMapPayload.Room b = floorRooms.get(j);
                if (!adjacent(a, b)) continue;
                float bx = ox + (b.x() - data.minX() + b.w() / 2.0f) * cellSize;
                float by = oy + (b.z() - data.minZ() + b.d() / 2.0f) * cellSize;
                drawPath(context, Math.round(ax), Math.round(ay), Math.round(bx), Math.round(by),
                        pathThickness, ink);
            }
        }

        // 4) uniquement les salles spéciales / importantes reçoivent une icône
        for (DungeonMapPayload.Room room : floorRooms) {
            RoomType rt = RoomType.byId(room.typeKey());
            String icon = iconKey(rt);
            if (icon == null) continue;
            float cx = ox + (room.x() - data.minX() + room.w() / 2.0f) * cellSize;
            float cy = oy + (room.z() - data.minZ() + room.d() / 2.0f) * cellSize;
            int iconSize = 16;
            int ix = Math.round(cx - iconSize / 2.0f);
            int iy = Math.round(cy - iconSize / 2.0f);
            // petit fond parchemin pour que le chemin ne traverse pas l'icône
            context.fill(ix - 2, iy - 2, ix + iconSize + 2, iy + iconSize + 2, clearColor);
            context.drawTexture(RenderLayer::getGuiTextured, icon(icon), ix, iy,
                    0, 0, iconSize, iconSize, 10, 10);

            boolean hovered = mouseX >= ix - 3 && mouseX < ix + iconSize + 3
                    && mouseY >= iy - 3 && mouseY < iy + iconSize + 3;
            if (isWell(rt)) {
                for (DungeonMapPayload.Well well : data.wells()) {
                    if (well.x() == room.x() && well.z() == room.z() && well.level() == room.level()
                            && well.discovered()) {
                        wellHits.add(new WellHit(well.id(), ix - 4, iy - 4, iconSize + 8, iconSize + 8));
                        if (hovered) hoverWellOnMap = well;
                        break;
                    }
                }
            }
            if (hovered) hoverRoom = room;
        }

        // 5) marqueur joueur (sur son étage)
        if (data.playerLevel() == floor) {
            float pcx = ox + (data.playerX() - data.minX() + 0.5f) * cellSize;
            float pcy = oy + (data.playerZ() - data.minZ() + 0.5f) * cellSize;
            int size = 11;
            context.drawTexture(RenderLayer::getGuiTextured, PLAYER,
                    Math.round(pcx - size / 2.0f), Math.round(pcy - size / 2.0f),
                    0, 0, size, size, 8, 8);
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
        if (isWell(rt)) return "puits";
        if (rt == RoomType.START) return "depart";
        if (rt == RoomType.TEMPLE || rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2) return "temple";
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2) return "crypte";
        if (rt == RoomType.TREE) return "arbre";
        if (rt == RoomType.GARDEN) return "jardin";
        if (rt == RoomType.CENTRALE) return "centrale";
        if (rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return "fin";
        if (rt == RoomType.BLACK_MARKET) return "marchand";
        if (rt == RoomType.ORC) return "orc";
        if (rt == RoomType.SHOP || rt.isTavern() || rt.isCamp() || rt.isCampCentral()
                || rt.isIntendant() || rt == RoomType.BIB_1 || rt == RoomType.BIB_2) return "refuge";
        if (rt.isGoblinHouse() || rt == RoomType.GOBLIN_DOOR || rt == RoomType.GOBLIN_WELL
                || rt == RoomType.GOBLIN_MARCH || rt == RoomType.GOBLIN_ARMORY
                || rt == RoomType.GOBLIN_TREASURE || rt == RoomType.GOBLIN_THRONE_1
                || rt == RoomType.GOBLIN_THRONE_2 || rt.isGoblinCorridor()
                || rt == RoomType.GI2 || rt == RoomType.GI3 || rt == RoomType.GI4
                || rt == RoomType.CDG) return "gobelin";
        if (rt == RoomType.PRISON || rt.isPrisonCentral()) return "prison";
        if (rt == RoomType.LOOT_1 || rt.isDjLoot()) return "loot";
        if (rt == RoomType.OGRE || rt.isMonster()) return "monstre";
        return null;
    }

}
