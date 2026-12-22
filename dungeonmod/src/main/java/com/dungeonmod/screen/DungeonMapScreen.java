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
                x + (BG_W - this.textRenderer.getWidth(title)) / 2, y + 10,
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
        for (int i = 0; i < 2; i++) {
            int tx = x + PANEL_X + 2 + i * (TAB_W + 3);
            int ty = y + PANEL_Y + 16;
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

    private void drawMap(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int vx = x + MAP_X, vy = y + MAP_Y;
        int gridW = Math.max(1, data.maxX() - data.minX() + 1);
        int gridH = Math.max(1, data.maxZ() - data.minZ() + 1);
        float cellSize = Math.min((MAP_W - 8) / (float) (gridW + 1), (MAP_H - 8) / (float) (gridH + 1));
        cellSize = Math.max(1.0f, cellSize);
        float ox = vx + (MAP_W - gridW * cellSize) / 2.0f;
        float oy = vy + (MAP_H - gridH * cellSize) / 2.0f;

        // 1) salles (ou brouillard) de l'étage courant
        for (DungeonMapPayload.Room room : data.rooms()) {
            if (room.level() != floor) continue;
            int px0 = Math.round(ox + (room.x() - data.minX()) * cellSize);
            int py0 = Math.round(oy + (room.z() - data.minZ()) * cellSize);
            int px1 = Math.round(ox + (room.x() - data.minX() + room.w()) * cellSize) - 1;
            int py1 = Math.round(oy + (room.z() - data.minZ() + room.d()) * cellSize) - 1;
            int rw = Math.max(1, px1 - px0);
            int rh = Math.max(1, py1 - py0);
            boolean hovered = mouseX >= px0 && mouseX < px0 + rw + 1 && mouseY >= py0 && mouseY < py0 + rh + 1;
            if (!room.discovered()) {
                context.drawTexture(RenderLayer::getGuiTextured, FOG, px0, py0, 0, 0, rw, rh, 16, 16);
                continue;
            }
            RoomType rt = RoomType.byId(room.typeKey());
            int rgb = DungeonVisualizer.colorRgb(rt);
            int fill;
            if (rt != null && rt.isGeneric()) {
                fill = mix(rgb, 0xE8D0A8, 0.55f);
            } else if (rt != null && rt.isSpecial()) {
                fill = mix(rgb, 0x3A2A1A, 0.15f);
            } else {
                fill = rgb;
            }
            context.fill(px0, py0, px0 + rw, py0 + rh, 0xFF000000 | fill);
            if (rt != null && (rt.isSpecial() || rt.isGeneric())) {
                String icon = iconKey(rt);
                if (icon != null) {
                    int iconSize = Math.min(12, Math.max(6, Math.round(Math.min(rw, rh) * 1.25f)));
                    int ix = px0 + (rw - iconSize) / 2;
                    int iy = py0 + (rh - iconSize) / 2;
                    context.drawTexture(RenderLayer::getGuiTextured, icon(icon), ix, iy,
                            0, 0, iconSize, iconSize, 8, 8);
                }
            }
            if (hovered) {
                hoverRoom = room;
                if (rt != null && isWell(rt)) {
                    for (DungeonMapPayload.Well well : data.wells()) {
                        if (well.x() == room.x() && well.z() == room.z() && well.level() == room.level()
                                && well.discovered()) {
                            hoverWellOnMap = well;
                            wellHits.add(new WellHit(well.id(), px0 - 2, py0 - 2, rw + 4, rh + 4));
                            break;
                        }
                    }
                }
            } else if (rt != null && isWell(rt)) {
                for (DungeonMapPayload.Well well : data.wells()) {
                    if (well.x() == room.x() && well.z() == room.z() && well.level() == room.level()
                            && well.discovered()) {
                        wellHits.add(new WellHit(well.id(), px0 - 2, py0 - 2, rw + 4, rh + 4));
                        break;
                    }
                }
            }
        }

        // 2) marqueur joueur (seulement sur son étage)
        if (data.playerLevel() == floor) {
            float pcx = ox + (data.playerX() - data.minX() + 0.5f) * cellSize;
            float pcy = oy + (data.playerZ() - data.minZ() + 0.5f) * cellSize;
            int size = 9;
            context.drawTexture(RenderLayer::getGuiTextured, PLAYER,
                    Math.round(pcx - size / 2.0f), Math.round(pcy - size / 2.0f),
                    0, 0, size, size, 8, 8);
        }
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
                for (int i = 0; i < 2; i++) {
                    int tx = x + PANEL_X + 2 + i * (TAB_W + 3);
                    int ty = y + PANEL_Y + 16;
                    if (mouseX >= tx && mouseX < tx + TAB_W && mouseY >= ty && mouseY < ty + TAB_H) {
                        floor = i;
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
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
        if (rt == RoomType.DOOR_1 || rt == RoomType.DOOR_2 || rt == RoomType.DOOR_3
                || rt == RoomType.DOOR_DONJON) return "porte";
        return null;
    }

    private static int mix(int rgb, int other, float t) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int r2 = (other >> 16) & 0xFF, g2 = (other >> 8) & 0xFF, b2 = other & 0xFF;
        int nr = Math.round(r + (r2 - r) * t);
        int ng = Math.round(g + (g2 - g) * t);
        int nb = Math.round(b + (b2 - b) * t);
        return (nr << 16) | (ng << 8) | nb;
    }
}
