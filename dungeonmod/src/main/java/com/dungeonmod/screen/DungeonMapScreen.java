package com.dungeonmod.screen;

import com.dungeonmod.ModItems;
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
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Carte du donjon style Minecraft : fenêtre parchemin biseautée, carte en blocs
 * pixel-art (salles texturées par famille, couloirs en chemin brun continu),
 * icônes = vrais items vanilla posés dans des slots creusés, brume pleine,
 * flèche joueur orientée selon son yaw, puits cliquables.
 */
public class DungeonMapScreen extends Screen {

    private static final Identifier FOG_DYN = Identifier.of("dungeonmod", "dynamic/map_fog");
    private static final Identifier ARROW_DYN = Identifier.of("dungeonmod", "dynamic/map_arrow");

    // Fenêtre 360x220 (tient à l'écran en GUI scale 2)
    private static final int BG_W = 360, BG_H = 220;
    private static final int VX = 8, VY = 26, VW = 238, VH = 186;
    private static final int PX = 252, PW = 100;

    // Palette du mod (identique à la maquette HTML)
    private static final int C_OUTER = 0xFF140F08;
    private static final int C_HILITE = 0xFFF0D3A7;
    private static final int C_BODY = 0xFFE6C48E;
    private static final int C_BODY_DARK = 0xFFE0BC8C;
    private static final int C_BODY_LIGHT = 0xFFECD0A0;
    private static final int C_SHADOW = 0xFFA37F4E;
    private static final int C_RIBBON = 0xFF362A1A;
    private static final int C_RIBBON_HI = 0xFF6D5733;
    private static final int C_RIBBON_LO = 0xFF1F180E;
    private static final int C_INK = 0xFF3F2F1C;
    private static final int C_MUTED = 0xFF7A5A34;
    private static final int C_CREAM = 0xFFF5EBD2;
    private static final int C_GOLD = 0xFFC6A462;
    private static final int C_SLOT_DARK = 0xFF8F7045;
    private static final int C_SLOT_FILL = 0xFFC9A56E;
    private static final int C_RED = 0xFFB33527;
    private static final int C_RED_HI = 0xFFD55A4B;
    private static final int C_RED_LO = 0xFF7A2018;

    private static final int TAB_Y = 39, TAB_H = 17, TAB_W = 46;
    private static final int WELL_Y = 75, WELL_H = 18, WELL_STEP = 20, MAX_WELL_ROWS = 3;
    private static final float MIN_CELL = 4.0f, MAX_CELL = 60.0f;

    /** Zones cartographiques réelles = phases du générateur (pas le type de salle). */
    private enum MapZone {
        CAVE("LES GROTTES", 0x4C3A4A30, 0xFF7D9A68, 0x706F8F4E),
        DUNGEON("LE DONJON", 0x4C304066, 0xFF7F93BD, 0x707E8FB0),
        SANCTUARY("LE SANCTUAIRE", 0x523A2A60, 0xFF9B7FC4, 0x88C6A462),
        GOBLIN("VILLAGE GOBELIN", 0x5C3F2214, 0xFFB56A44, 0x88C06A3A),
        FIN("LA ZONE DE FIN", 0x5C3A1826, 0xFFC07888, 0x99D06470);

        final String label;
        final int tint;
        final int textColor;
        final int motif;

        MapZone(String label, int tint, int textColor, int motif) {
            this.label = label;
            this.tint = tint;
            this.textColor = textColor;
            this.motif = motif;
        }
    }

    private record MapLayout(float cell, float ox, float oy, float base, int minX, int minZ) {}
    private record Rect(int x, int y, int w, int h) {}
    private record FloorStyle(int base, int light, int dark) {}

    private record WellHit(int wellId, int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final DungeonMapPayload data;
    private int floor;
    private int hoverWell = -1;
    private DungeonMapPayload.Room hoverRoom;
    private DungeonMapPayload.Well hoverWellOnMap;
    private final List<WellHit> wellHits = new ArrayList<>();
    private final Map<Item, ItemStack> stackCache = new HashMap<>();

    private double zoom = 1.0;
    private double panX = 0.0, panY = 0.0;
    private boolean dragging = false;
    private boolean draggingZoom = false;

    private NativeImageBackedTexture fogTexture;
    private NativeImageBackedTexture arrowTexture;
    private final float[] zoneGridX = new float[MapZone.values().length];
    private final float[] zoneGridZ = new float[MapZone.values().length];
    private final int[] zoneCount = new int[MapZone.values().length];
    private ItemStack tavernStack;

    public DungeonMapScreen(DungeonMapPayload data) {
        super(Text.literal("Carte du donjon"));
        this.data = data;
        this.floor = Math.max(0, Math.min(1, data.playerLevel()));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        if (this.client != null) {
            if (fogTexture != null) this.client.getTextureManager().destroyTexture(FOG_DYN);
            if (arrowTexture != null) this.client.getTextureManager().destroyTexture(ARROW_DYN);
        }
        fogTexture = null;
        arrowTexture = null;
        super.removed();
    }

    // ------------------------------------------------------------------
    // Données / helpers
    // ------------------------------------------------------------------

    private boolean isLevelKnown(int level) {
        for (DungeonMapPayload.Room room : data.rooms()) {
            if (room.level() == level) return true;
        }
        return false;
    }

    private List<DungeonMapPayload.Room> roomsOnFloor(int level) {
        List<DungeonMapPayload.Room> out = new ArrayList<>();
        for (DungeonMapPayload.Room room : data.rooms()) {
            if (room.level() == level && room.discovered()) out.add(room);
        }
        return out;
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

    private static boolean isCorridor(RoomType rt) {
        return rt != null && rt.isGeneric();
    }

    private static boolean isWell(RoomType rt) {
        return rt == RoomType.WELL || rt == RoomType.WELL_DJ || rt == RoomType.GOBLIN_WELL;
    }

    /**
     * Nom affiché sur la carte. Les couloirs, virages, intersections et
     * cul-de-sacs génériques n'ont pas de nom (null). Les salles spéciales
     * portent un nom lisible dédié à la carte.
     */
    private static String roomName(String typeKey) {
        RoomType rt = RoomType.byId(typeKey);
        if (rt == null || rt.isGeneric()) return null;
        return mapName(rt);
    }

    private static String mapName(RoomType rt) {
        if (rt == null || rt.isGeneric()) return null;
        if (isWell(rt)) return "Puits";
        if (rt == RoomType.START) return "Départ";
        if (rt.isTavern()) return "Taverne";
        if (rt.isCamp()) return "Campement";
        if (rt.isCampCentral()) return "Camp central";
        if (rt.isIntendant()) return "Intendant";
        if (rt.isPrisonCentral()) return "Prison centrale";
        if (rt == RoomType.PRISON) return "Geôle";
        if (rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2) return "Chapelle";
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2) return "Crypte";
        if (rt == RoomType.BIB_1 || rt == RoomType.BIB_2) return "Bibliothèque";
        if (rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return "Sanctuaire final";
        if (rt == RoomType.GOBLIN_THRONE_1 || rt == RoomType.GOBLIN_THRONE_2) return "Trône gobelin";
        if (rt == RoomType.MONSTER_5) return "Antre du chef";
        if (rt.isDjLoot()) return "Butin des profondeurs";
        if (rt == RoomType.MONSTER_DJ_1 || rt == RoomType.MONSTER_DJ_2 || rt == RoomType.MONSTER_DJ_3
                || rt == RoomType.MONSTER_DJ_4 || rt == RoomType.MONSTER_DJ_5) return "Créature des profondeurs";
        if (rt.isMonster()) return "Repaire de monstres";
        if (rt == RoomType.LOOT_1) return "Coffre de butin";
        if (rt == RoomType.GOBLIN_TREASURE) return "Trésor gobelin";
        if (rt == RoomType.GOBLIN_MARCH) return "Marchand gobelin";
        if (rt == RoomType.GOBLIN_ARMORY) return "Armurerie gobeline";
        if (rt.isGoblinHouse()) return "Maison gobeline";
        if (rt == RoomType.GOBLIN_DOOR) return "Porte gobeline";
        if (rt == RoomType.DOOR_DONJON) return "Porte du donjon";
        if (rt == RoomType.DOOR_1 || rt == RoomType.DOOR_2 || rt == RoomType.DOOR_3) return "Porte";
        if (rt == RoomType.SHOP) return "Boutique";
        if (rt == RoomType.GARDE_MANGER) return "Garde-manger";
        if (rt == RoomType.FOUNTAIN) return "Fontaine";
        if (rt == RoomType.STATUE) return "Statue";
        if (rt == RoomType.TREE) return "Arbre ancien";
        if (rt == RoomType.GARDEN) return "Jardin";
        if (rt == RoomType.CENTRALE) return "Centrale";
        if (rt == RoomType.BLACK_MARKET) return "Marché noir";
        if (rt == RoomType.TEMPLE) return "Temple";
        if (rt == RoomType.OGRE) return "Repaire du Cyclope";
        if (rt == RoomType.ORC) return "Repaire orc";
        return null;
    }

    private static MapZone zoneOf(String zone) {
        if (zone == null) return MapZone.CAVE;
        return switch (zone) {
            case "DUNGEON" -> MapZone.DUNGEON;
            case "SANCTUARY" -> MapZone.SANCTUARY;
            case "GOBLIN" -> MapZone.GOBLIN;
            case "FIN" -> MapZone.FIN;
            default -> MapZone.CAVE;
        };
    }

    private FloorStyle floorStyle(RoomType rt) {
        if (rt == null) return F_SAND;
        if (rt.isTavern() || rt.isCamp() || rt.isCampCentral() || rt.isIntendant()
                || rt.isGoblinHouse() || rt == RoomType.SHOP || rt == RoomType.BLACK_MARKET) return F_WOOD;
        if (rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2 || rt == RoomType.TEMPLE
                || rt == RoomType.CENTRALE || rt == RoomType.STATUE || rt == RoomType.FOUNTAIN
                || rt == RoomType.START) return F_STONE;
        if (rt.isPrisonCentral() || rt == RoomType.PRISON || rt == RoomType.GOBLIN_ARMORY) return F_SLATE;
        if (rt == RoomType.TREE || rt == RoomType.GARDEN || rt == RoomType.GARDE_MANGER) return F_MOSS;
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2 || rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return F_DARK;
        if (rt == RoomType.GOBLIN_TREASURE || rt == RoomType.LOOT_1 || rt == RoomType.MONSTER_5) return F_GOLD;
        return F_SAND;
    }

    private static final FloorStyle F_SAND  = new FloorStyle(0xFFD9B77C, 0xFFECD0A0, 0xFFBD9862);
    private static final FloorStyle F_WOOD  = new FloorStyle(0xFFB98A52, 0xFFD1A56B, 0xFF9C7042);
    private static final FloorStyle F_STONE = new FloorStyle(0xFFB8AD92, 0xFFD0C6AB, 0xFF978D74);
    private static final FloorStyle F_SLATE = new FloorStyle(0xFF8F8878, 0xFFA8A190, 0xFF736C5E);
    private static final FloorStyle F_MOSS  = new FloorStyle(0xFF9FA168, 0xFFB8BA80, 0xFF82854F);
    private static final FloorStyle F_GOLD  = new FloorStyle(0xFFCFA859, 0xFFE6C47A, 0xFFAE873E);
    private static final FloorStyle F_DARK  = new FloorStyle(0xFF7D7568, 0xFF958D7E, 0xFF625B50);

    /** Item vanilla affiché pour une salle spéciale (null = couloir / pas d'icône). */
    private static Item iconItem(RoomType rt) {
        if (rt == null || rt.isGeneric()) return null;
        if (isWell(rt)) return Items.WATER_BUCKET;
        if (rt == RoomType.GARDE_MANGER) return Items.APPLE;
        if (rt == RoomType.FOUNTAIN) return Items.CAULDRON;
        if (rt == RoomType.STATUE) return Items.ARMOR_STAND;
        if (rt == RoomType.START) return Items.COMPASS;
        if (rt == RoomType.TEMPLE) return Items.BELL;
        if (rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2) return Items.CANDLE;
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2) return Items.BONE;
        if (rt == RoomType.TREE) return Items.OAK_SAPLING;
        if (rt == RoomType.GARDEN) return Items.POPPY;
        if (rt == RoomType.CENTRALE) return Items.BEACON;
        if (rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return Items.NETHER_STAR;
        if (rt == RoomType.BLACK_MARKET) return Items.ECHO_SHARD;
        if (rt == RoomType.ORC) return Items.IRON_AXE;
        if (rt == RoomType.OGRE) return Items.ENDER_EYE;
        if (rt.isTavern()) return null; // item custom (biere_viking) via iconStack
        if (rt.isCamp()) return Items.CAMPFIRE;
        if (rt.isCampCentral()) return Items.SOUL_CAMPFIRE;
        if (rt.isIntendant()) return Items.BARREL;
        if (rt == RoomType.SHOP) return Items.EMERALD;
        if (rt == RoomType.BIB_1 || rt == RoomType.BIB_2) return Items.BOOK;
        if (rt.isPrisonCentral()) return Items.IRON_BARS;
        if (rt == RoomType.PRISON) return Items.CHAIN;
        if (rt == RoomType.LOOT_1) return Items.CHEST;
        if (rt.isDjLoot()) return Items.ENDER_CHEST;
        if (rt == RoomType.MONSTER_5) return Items.WITHER_SKELETON_SKULL;
        if (rt == RoomType.MONSTER_DJ_1 || rt == RoomType.MONSTER_DJ_2 || rt == RoomType.MONSTER_DJ_3
                || rt == RoomType.MONSTER_DJ_4 || rt == RoomType.MONSTER_DJ_5) return Items.DIAMOND_SWORD;
        if (rt.isMonster()) return Items.IRON_SWORD;
        if (rt == RoomType.GOBLIN_THRONE_1 || rt == RoomType.GOBLIN_THRONE_2) return Items.GOLDEN_HELMET;
        if (rt.isGoblinHouse()) return Items.BROWN_BED;
        if (rt == RoomType.GOBLIN_MARCH) return Items.GOLD_NUGGET;
        if (rt == RoomType.GOBLIN_TREASURE) return Items.GOLD_INGOT;
        if (rt == RoomType.GOBLIN_ARMORY) return Items.IRON_CHESTPLATE;
        if (rt == RoomType.GOBLIN_DOOR) return Items.SPRUCE_DOOR;
        if (rt == RoomType.DOOR_1 || rt == RoomType.DOOR_2 || rt == RoomType.DOOR_3
                || rt == RoomType.DOOR_DONJON) return Items.OAK_DOOR;
        return null;
    }

    private ItemStack iconStack(RoomType rt) {
        if (rt != null && rt.isTavern()) {
            if (tavernStack == null) {
                var beer = ModItems.get("biere_viking");
                tavernStack = beer != null ? beer.createStack() : new ItemStack(Items.HONEY_BOTTLE);
            }
            return tavernStack;
        }
        Item item = iconItem(rt);
        if (item == null) return ItemStack.EMPTY;
        return stackCache.computeIfAbsent(item, ItemStack::new);
    }

    // ------------------------------------------------------------------
    // Textures dynamiques (brume pixel + flèche joueur)
    // ------------------------------------------------------------------

    private static long hash2(int x, int y) {
        long h = (long) x * 374761393L + (long) y * 668265263L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        return (h ^ (h >>> 16)) & 0xFFFFFFFFL;
    }

    private void ensureTextures() {
        if (this.client == null) return;
        if (fogTexture == null) {
            NativeImage img = new NativeImage(48, 48, true);
            int[] cols = {0xFF2C261C, 0xFF1D1811, 0xFF352D21, 0xFF332B20};
            for (int y = 0; y < 48; y++) {
                for (int x = 0; x < 48; x++) {
                    long h = hash2(x + 11, y + 37);
                    img.setColorArgb(x, y, h % 9 == 0 ? cols[(int) (h % 4)] : 0xFF241F17);
                }
            }
            for (int i = 0; i < 7; i++) {
                int x = (int) (hash2(i, 3) % 45);
                int y = (int) (hash2(i, 9) % 45);
                img.setColorArgb(x, y, 0xFF332B20);
                img.setColorArgb(x + 1, y, 0xFF332B20);
                img.setColorArgb(x, y + 1, 0xFF332B20);
            }
            fogTexture = new NativeImageBackedTexture(img);
            this.client.getTextureManager().registerTexture(FOG_DYN, fogTexture);
        }
        if (arrowTexture == null) {
            NativeImage img = new NativeImage(32, 32, true);
            // point central + barre orientee vers le haut (pivot au centre 16,16)
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    double dx = x - 15.5, dy = y - 15.5;
                    double d = Math.sqrt(dx * dx + dy * dy);
                    boolean dotOuter = d <= 8.6;
                    boolean dotInner = d <= 7.2;
                    boolean barOuter = x >= 12 && x <= 19 && y >= 1 && y <= 16;
                    boolean barInner = x >= 14 && x <= 17 && y >= 3 && y <= 16;
                    int color = 0;
                    if (dotOuter || barOuter) color = 0xFF17110A;
                    if (dotInner || barInner) {
                        color = 0xFFF7F4EA;
                        if (dotInner && (dx + dy > 5.2)) color = 0xFFC8C0B0;
                        if (barInner && x >= 17) color = 0xFFC8C0B0;
                    }
                    if (color != 0) img.setColorArgb(x, y, color);
                }
            }
            arrowTexture = new NativeImageBackedTexture(img);
            this.client.getTextureManager().registerTexture(ARROW_DYN, arrowTexture);
        }
    }

    // ------------------------------------------------------------------
    // Rendu principal
    // ------------------------------------------------------------------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        ensureTextures();
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;

        drawWindow(context, x, y);

        hoverWell = -1;
        hoverRoom = null;
        hoverWellOnMap = null;
        wellHits.clear();

        if (!data.active()) {
            drawCentered(context, "Aucun donjon actif", x + VX + VW / 2, y + VY + 80, C_MUTED);
            drawCentered(context, "Ouvrez cette carte dans un donjon.", x + VX + VW / 2, y + VY + 94, C_MUTED);
            return;
        }

        drawMap(context, x, y, mouseX, mouseY);
        drawPanel(context, x, y, mouseX, mouseY);
        drawHeader(context, x, y);

        if (hoverWellOnMap != null) {
            String name = roomName(hoverWellOnMap.typeKey());
            if (name == null) name = "Puits";
            context.drawTooltip(this.textRenderer,
                    Text.literal("§6" + name + " §7— clic pour voyager"), mouseX, mouseY);
        } else if (hoverRoom != null) {
            String name = roomName(hoverRoom.typeKey());
            if (name != null) {
                context.drawTooltip(this.textRenderer, Text.literal("§e" + name), mouseX, mouseY);
            }
        }
    }

    private void drawWindow(DrawContext context, int x, int y) {
        context.fill(x, y, x + BG_W, y + BG_H, C_OUTER);
        context.fill(x + 2, y + 2, x + BG_W - 2, y + 4, C_HILITE);
        context.fill(x + 2, y + 2, x + 4, y + BG_H - 2, C_HILITE);
        context.fill(x + 2, y + BG_H - 6, x + BG_W - 2, y + BG_H - 2, C_SHADOW);
        context.fill(x + BG_W - 6, y + 2, x + BG_W - 2, y + BG_H - 2, C_SHADOW);
        context.fill(x + 4, y + 4, x + BG_W - 4, y + BG_H - 4, C_BODY);
        // grain de parchemin discret
        for (int yy = y + 4; yy < y + BG_H - 4; yy++) {
            for (int xx = x + 4; xx < x + BG_W - 4; xx += 3) {
                long h = hash2(xx, yy);
                if (h % 23 == 0) context.fill(xx, yy, xx + 1, yy + 1, C_BODY_DARK);
                else if (h % 29 == 0) context.fill(xx, yy, xx + 1, yy + 1, C_BODY_LIGHT);
            }
        }
    }

    private void drawHeader(DrawContext context, int x, int y) {
        context.fill(x + 4, y + 4, x + BG_W - 4, y + 22, C_RIBBON);
        context.fill(x + 4, y + 4, x + BG_W - 4, y + 6, C_RIBBON_HI);
        context.fill(x + 4, y + 20, x + BG_W - 4, y + 22, C_RIBBON_LO);
        String title = "CARTE DU DONJON";
        context.drawText(this.textRenderer, Text.literal(title),
                x + (BG_W - this.textRenderer.getWidth(title)) / 2, y + 9, C_HILITE, true);
        // bouton fermer biseauté
        int bx = x + 336, by = y + 5;
        context.fill(bx, by, bx + 14, by + 14, 0xFF1C140B);
        context.fill(bx + 1, by + 1, bx + 13, by + 13, C_RED);
        context.fill(bx + 1, by + 1, bx + 13, by + 3, C_RED_HI);
        context.fill(bx + 1, by + 1, bx + 3, by + 13, C_RED_HI);
        context.fill(bx + 1, by + 11, bx + 13, by + 13, C_RED_LO);
        context.fill(bx + 11, by + 1, bx + 13, by + 13, C_RED_LO);
        for (int i = 0; i < 6; i++) {
            context.fill(bx + 4 + i, by + 4 + i, bx + 6 + i, by + 6 + i, C_CREAM);
            context.fill(bx + 9 - i, by + 4 + i, bx + 11 - i, by + 6 + i, C_CREAM);
        }
    }

    private void drawPanel(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int px = x + PX;
        drawText(context, "ETAGE", px, y + 29, C_INK, false);

        // onglets niveau
        int slot = 0;
        for (int i = 0; i < 2; i++) {
            if (!isLevelKnown(i)) continue;
            int bx = px + slot * (TAB_W + 2);
            int by = y + TAB_Y;
            boolean selected = floor == i;
            boolean hov = inside(mouseX, mouseY, bx, by, TAB_W, TAB_H);
            context.fill(bx, by, bx + TAB_W, by + TAB_H, 0xFF1C140B);
            context.fill(bx + 1, by + 1, bx + TAB_W - 1, by + TAB_H - 1,
                    selected ? C_BODY_LIGHT : (hov ? 0xFFD1AB76 : 0xFFBF9A63));
            if (selected) {
                context.fill(bx + 1, by + 1, bx + TAB_W - 1, by + 3, C_GOLD);
                context.fill(bx + 1, by + TAB_H - 3, bx + TAB_W - 1, by + TAB_H - 1, C_SHADOW);
            } else {
                context.fill(bx + 1, by + 1, bx + TAB_W - 1, by + 3, C_BODY);
                context.fill(bx + 1, by + 1, bx + 3, by + TAB_H - 1, C_BODY);
                context.fill(bx + 1, by + TAB_H - 3, bx + TAB_W - 1, by + TAB_H - 1, C_SLOT_DARK);
                context.fill(bx + TAB_W - 3, by + 1, bx + TAB_W - 1, by + TAB_H - 1, C_SLOT_DARK);
            }
            drawTextCentered(context, i == 0 ? "Niv. I" : "Niv. II", bx + TAB_W / 2, by + 5,
                    selected ? C_RIBBON : 0xFF4A3622, false);
            slot++;
        }

        drawText(context, "PUITS", px, y + 61, C_INK, false);
        context.fill(px, y + 71, x + PX + PW - 4, y + 72, C_SLOT_DARK);

        List<DungeonMapPayload.Well> wells = wellsForFloor(floor);
        if (wells.isEmpty()) {
            drawTextCentered(context, "Aucun puits", px + (PW - 4) / 2, y + 80, C_MUTED, false);
            drawTextCentered(context, "découvert", px + (PW - 4) / 2, y + 92, C_MUTED, false);
        } else {
            int shown = Math.min(wells.size(), MAX_WELL_ROWS);
            for (int i = 0; i < shown; i++) {
                DungeonMapPayload.Well well = wells.get(i);
                int bx = px, by = y + WELL_Y + i * WELL_STEP, bw = PW - 4;
                boolean hov = inside(mouseX, mouseY, bx, by, bw, WELL_H);
                drawInsetSlot(context, bx, by, bw, WELL_H, hov ? C_BODY : C_SLOT_FILL);
                drawItemIcon(context, stackCache.computeIfAbsent(Items.WATER_BUCKET, ItemStack::new),
                    bx + 12, by + 9, 1.0f);
                String coord = well.x() + "," + well.z();
                int coordW = this.textRenderer.getWidth(coord);
                int labelMax = bw - 24 - coordW - 8;
                String safeName = roomName(well.typeKey());
                if (safeName == null) safeName = "Puits";
                String label = this.textRenderer.trimToWidth(safeName, Math.max(20, labelMax));
                context.drawText(this.textRenderer, label, bx + 23, by + 5,
                        hov ? C_RIBBON : C_INK, false);
                context.drawText(this.textRenderer, coord, bx + bw - 4 - coordW, by + 5, C_MUTED, false);
                wellHits.add(new WellHit(well.id(), bx, by, bw, WELL_H));
                if (hov) hoverWell = well.id();
            }
            if (wells.size() > shown) {
                drawText(context, "+" + (wells.size() - shown), px + PW - 18,
                        y + WELL_Y + shown * WELL_STEP + 2, C_MUTED, false);
            }
        }

        // légende
        drawText(context, "LEGENDE", px, y + 139, C_INK, false);
        context.fill(px, y + 149, x + PX + PW - 4, y + 150, C_SLOT_DARK);
        String[] labels = {"Salle", "Couloir", "Puits", "Inexploré"};
        int[] colors = {0xFFD9B77C, 0xFF8A6238, 0xFF2F7FA8, 0xFF241F17};
        for (int i = 0; i < labels.length; i++) {
            int ly = y + 154 + i * 12;
            context.fill(px, ly, px + 10, ly + 10, 0xFF3F2F1C);
            context.fill(px + 2, ly + 2, px + 8, ly + 8, colors[i]);
            drawText(context, labels[i], px + 14, ly + 1, C_INK, false);
        }
    }

    private void drawInsetSlot(DrawContext context, int x, int y, int w, int h, int fill) {
        context.fill(x, y, x + w, y + h, 0xFF1C140B);
        context.fill(x + 1, y + 1, x + w - 1, y + 3, C_SLOT_DARK);
        context.fill(x + 1, y + 1, x + 3, y + h - 1, C_SLOT_DARK);
        context.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, C_HILITE);
        context.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, C_HILITE);
        context.fill(x + 3, y + 3, x + w - 3, y + h - 3, fill);
    }

    /** Dessine un item vanilla centré en (cx, cy), à l'échelle donnee (1 = 16x16 natif). */
    private void drawItemIcon(DrawContext context, ItemStack stack, float cx, float cy, float scale) {
        if (stack.isEmpty()) return;
        MatrixStack ms = context.getMatrices();
        ms.push();
        ms.translate(cx, cy, 0.0f);
        ms.scale(scale, scale, 1.0f);
        context.drawItemWithoutEntity(stack, -8, -8);
        ms.pop();
    }

    // ------------------------------------------------------------------
    // Carte
    // ------------------------------------------------------------------

    private MapLayout layout(int x, int y) {
        int vx = x + VX, vy = y + VY;
        List<DungeonMapPayload.Room> rooms = roomsOnFloor(floor);
        int minX = data.minX(), minZ = data.minZ(), maxX = data.maxX(), maxZ = data.maxZ();
        if (!rooms.isEmpty()) {
            minX = Integer.MAX_VALUE; minZ = Integer.MAX_VALUE;
            maxX = Integer.MIN_VALUE; maxZ = Integer.MIN_VALUE;
            for (DungeonMapPayload.Room r : rooms) {
                minX = Math.min(minX, r.x()); minZ = Math.min(minZ, r.z());
                maxX = Math.max(maxX, r.x() + r.w() - 1);
                maxZ = Math.max(maxZ, r.z() + r.d() - 1);
            }
        }
        int gridW = Math.max(1, maxX - minX + 1);
        int gridH = Math.max(1, maxZ - minZ + 1);
        float fit = Math.min((VW - 20) / (float) gridW, (VH - 20) / (float) gridH);
        // Au debut (peu explore) : cadrage plus serre ; plus on decouvre, plus
        // la carte se dezoome d'elle-meme jusqu'a la limite 16 px/cellule.
        float base = Math.min(Math.max(fit, 16.0f), 40.0f);
        float cell = Math.max(MIN_CELL, Math.min(MAX_CELL, base * (float) zoom));
        float contentW = gridW * cell, contentH = gridH * cell;
        float ox, oy;
        if (contentW > VW - 16) {
            ox = vx + VW / 2.0f - (data.playerX() - minX + 0.5f) * cell + (float) panX;
        } else {
            ox = vx + VW / 2.0f - contentW / 2.0f + (float) panX;
        }
        if (contentH > VH - 16) {
            oy = vy + VH / 2.0f - (data.playerZ() - minZ + 0.5f) * cell + (float) panY;
        } else {
            oy = vy + VH / 2.0f - contentH / 2.0f + (float) panY;
        }
        return new MapLayout(cell, ox, oy, base, minX, minZ);
    }

    private static int zoomBarX(int vx) { return vx + VW - 11; }
    private static int zoomBarTop(int vy) { return vy + 10; }
    private static int zoomBarBottom(int vy) { return vy + VH - 12; }

    private static boolean zoomBarHit(double mx, double my, int x, int y) {
        int vx = x + VX, vy = y + VY;
        int cx = zoomBarX(vx), y0 = zoomBarTop(vy), y1 = zoomBarBottom(vy);
        return mx >= cx - 8 && mx <= cx + 9 && my >= y0 - 6 && my <= y1 + 6;
    }

    private void applyZoomFromSlider(double mouseY, int x, int y) {
        int vy = y + VY;
        int y0 = zoomBarTop(vy), y1 = zoomBarBottom(vy);
        double t = 1.0 - (mouseY - y0) / (double) Math.max(1, y1 - y0);
        t = Math.max(0.0, Math.min(1.0, t));
        float targetCell = (float) (MIN_CELL + t * (MAX_CELL - MIN_CELL));
        float base = layout(x, y).base();
        zoom = targetCell / base;
    }

    private static long packCell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static void addLinkRect(List<Rect> out, float px, float py, float cell,
                                    int pathW, int x1, int z1, int x2, int z2) {
        float cx1 = px + (x1 + 0.5f) * cell, cy1 = py + (z1 + 0.5f) * cell;
        float cx2 = px + (x2 + 0.5f) * cell, cy2 = py + (z2 + 0.5f) * cell;
        if (x1 == x2) {
            int rx = Math.round(cx1 - pathW / 2.0f);
            int ry = Math.round(Math.min(cy1, cy2) - pathW / 2.0f);
            int rh = Math.round(Math.abs(cy2 - cy1) + pathW);
            out.add(new Rect(rx, ry, pathW, rh));
        } else {
            int rx = Math.round(Math.min(cx1, cx2) - pathW / 2.0f);
            int ry = Math.round(cy1 - pathW / 2.0f);
            int rw = Math.round(Math.abs(cx2 - cx1) + pathW);
            out.add(new Rect(rx, ry, rw, pathW));
        }
    }

    /** Grain pixel unique (meme hash que les chemins) : texture continue partout. */
    private static void drawPathGrain(DrawContext context, int x0, int y0, int x1, int y1) {
        for (int yy = y0; yy < y1; yy++) {
            for (int xx = x0; xx < x1; xx++) {
                long h = hash2(xx, yy);
                if (h % 9 == 0) context.fill(xx, yy, xx + 1, yy + 1, 0xFFA67A48);
                else if (h % 11 == 0) context.fill(xx, yy, xx + 1, yy + 1, 0xFF6F4D2C);
            }
        }
    }

    /** Remplit un rectangle exprime en coordonnees (le long de la direction, perpendiculaire). */
    private static void fillOriented(DrawContext context, float cx, float cy, int dx, int dz,
                                     float a0, float a1, int p0, int p1, int color) {
        if (a1 < a0) { float t = a0; a0 = a1; a1 = t; }
        if (dx != 0) {
            float xa = cx + dx * a0, xb = cx + dx * a1;
            int x0 = Math.round(Math.min(xa, xb)), x1 = Math.round(Math.max(xa, xb));
            context.fill(x0, Math.round(cy) + p0, x1, Math.round(cy) + p1, color);
        } else {
            float ya = cy + dz * a0, yb = cy + dz * a1;
            int y0 = Math.round(Math.min(ya, yb)), y1 = Math.round(Math.max(ya, yb));
            context.fill(Math.round(cx) + p0, y0, Math.round(cx) + p1, y1, color);
        }
    }

    /**
     * Petit prolongement de chemin (environ 1/3 de case) qui deborde dans la case
     * inconnue voisine, avec une extremite irreguliere facon dechiree/erafflee :
     * pas de bord net ni de cadre, juste des brins de chemin qui s'effilochent.
     */
    private static void drawFrontierStub(DrawContext context, float px, float py, float cell,
                                         int pathW, int pathBorder, int x, int z, int dx, int dz) {
        float cx = px + (x + 0.5f) * cell;
        float cy = py + (z + 0.5f) * cell;
        int half = pathW / 2;
        int left = -half, right = pathW - half;
        float boundary = cell * 0.5f;
        float solidEnd = boundary + Math.max(1.0f, cell * 0.20f);
        float frayLen = Math.max(1.0f, cell * 0.13f);

        // bordures sombres sur les cotes, a partir du bord du chemin/centre ;
        // ainsi elles ne traversent jamais un chemin perpendiculaire deja dessine.
        if (pathBorder > 0) {
            fillOriented(context, cx, cy, dx, dz, half, solidEnd, left - pathBorder, left, 0xFF4A3622);
            fillOriented(context, cx, cy, dx, dz, half, solidEnd, right, right + pathBorder, 0xFF4A3622);
        }
        // partie pleine du chemin + meme grain que les autres troncons
        fillOriented(context, cx, cy, dx, dz, 0.0f, solidEnd, left, right, 0xFF8A6238);
        if (dx != 0) {
            float xa = cx, xb = cx + dx * solidEnd;
            int x0 = Math.round(Math.min(xa, xb)), x1 = Math.round(Math.max(xa, xb));
            int y0 = Math.round(cy) + left, y1 = Math.round(cy) + right;
            drawPathGrain(context, x0, y0, x1, y1);
        } else {
            float ya = cy, yb = cy + dz * solidEnd;
            int y0 = Math.round(Math.min(ya, yb)), y1 = Math.round(Math.max(ya, yb));
            int x0 = Math.round(cx) + left, x1 = Math.round(cx) + right;
            drawPathGrain(context, x0, y0, x1, y1);
        }

        // extremite dechiree : chaque file de pixels s'effiloche sur une longueur variable
        int baseX = Math.round(cx), baseY = Math.round(cy);
        for (int p = left; p < right; p++) {
            long h = hash2(baseX + dx * 7 + p * 13, baseY + dz * 11 + p * 5);
            float centered = 1.0f - Math.abs((p - (left + right - 1) * 0.5f) / Math.max(1.0f, (right - left) * 0.5f));
            float rand = (h & 0xFFFF) / 65535.0f;
            int ext = Math.round(frayLen * (0.35f + 0.65f * centered) * (0.25f + 0.75f * rand));
            for (int a = 0; a < ext; a++) {
                long ph = hash2(baseX + dx * (a + 3) + p * 17, baseY + dz * (a + 5) + p * 29);
                if (a >= ext - 1 && (ph % 3) == 0) continue;
                int color = (ph % 5) == 0 ? 0xFFA67A48 : ((ph % 7) == 0 ? 0xFF6F4D2C : 0xFF8A6238);
                float along = solidEnd + a;
                fillOriented(context, cx, cy, dx, dz, along, along + 1.0f, p, p + 1, color);
            }
        }
        // quelques erasions isolees au-dela des brins (effet dechirure)
        for (int i = 0; i < 4; i++) {
            long h = hash2(baseX + i * 41 + dx * 3, baseY + i * 67 + dz * 9);
            double spread = (double) (half - 1);
            int p = left + (int) Math.round((((h & 0xFF) / 255.0) * 2.0 - 1.0) * spread);
            float along = solidEnd + frayLen * (0.45f + (i / 4.0f) * 0.5f);
            int color = (i & 1) == 0 ? 0xFF8A6238 : 0xFFA67A48;
            fillOriented(context, cx, cy, dx, dz, along, along + 1.5f, p, p + 1, color);
        }
    }

    private void drawZoneBackground(DrawContext context, List<DungeonMapPayload.Room> rooms,
                                    float px, float py, float cell, int vx, int vy) {
        Map<Long, MapZone> zoneCells = new HashMap<>();
        Map<Long, Integer> dist = new HashMap<>();
        double[] sumX = new double[MapZone.values().length];
        double[] sumZ = new double[MapZone.values().length];
        int[] counts = new int[MapZone.values().length];
        for (DungeonMapPayload.Room r : rooms) {
            MapZone z = zoneOf(r.zone());
            if (RoomType.byId(r.typeKey()) == RoomType.CENTRALE && r.level() >= 1) z = MapZone.SANCTUARY;
            for (int dz = 0; dz < r.d(); dz++) {
                for (int dx = 0; dx < r.w(); dx++) {
                    int gx = r.x() + dx, gz = r.z() + dz;
                    long key = packCell(gx, gz);
                    zoneCells.put(key, z);
                    dist.put(key, 0);
                    sumX[z.ordinal()] += gx + 0.5;
                    sumZ[z.ordinal()] += gz + 0.5;
                    counts[z.ordinal()]++;
                }
            }
        }
        for (MapZone z : MapZone.values()) {
            int i = z.ordinal();
            zoneCount[i] = counts[i];
            if (counts[i] > 0) {
                zoneGridX[i] = (float) (sumX[i] / counts[i]);
                zoneGridZ[i] = (float) (sumZ[i] / counts[i]);
            }
        }
        // expansion de 3 cellules autour des zones connues (halo colore dans la brume)
        ArrayDeque<Long> queue = new ArrayDeque<>(zoneCells.keySet());
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            long key = queue.poll();
            int d = dist.get(key);
            if (d >= 3) continue;
            int gx = (int) (key >> 32), gz = (int) (long) key;
            MapZone z = zoneCells.get(key);
            for (int[] dir : dirs) {
                long nk = packCell(gx + dir[0], gz + dir[1]);
                if (dist.containsKey(nk)) continue;
                dist.put(nk, d + 1);
                zoneCells.put(nk, z);
                queue.add(nk);
            }
        }
        for (Map.Entry<Long, MapZone> e : zoneCells.entrySet()) {
            int gx = (int) (long) (e.getKey() >> 32), gz = (int) (long) e.getKey();
            int x0 = Math.round(px + gx * cell), x1 = Math.round(px + (gx + 1) * cell);
            int y0 = Math.round(py + gz * cell), y1 = Math.round(py + (gz + 1) * cell);
            if (x1 <= vx || x0 >= vx + VW || y1 <= vy || y0 >= vy + VH) continue;
            MapZone z = e.getValue();
            context.fill(x0, y0, x1, y1, z.tint);
            int cw = x1 - x0, ch = y1 - y0;
            if (cw >= 10 && ch >= 10) drawZoneMotif(context, x0, y0, cw, ch, z, gx, gz);
        }
        // noms de zones en filigrane : taille adaptee au zoom + anti-chevauchement
        MatrixStack ms = context.getMatrices();
        MapZone[] order = MapZone.values();
        Integer[] indices = new Integer[order.length];
        for (int i = 0; i < order.length; i++) indices[i] = i;
        java.util.Arrays.sort(indices, (a, b) -> Integer.compare(counts[b], counts[a]));
        int labelScale = cell >= 20 ? 2 : 1;
        List<int[]> placed = new ArrayList<>();
        for (int i : indices) {
            if (counts[i] == 0) continue;
            MapZone z = order[i];
            float zx = px + (float) (sumX[i] / counts[i]) * cell;
            float zy = py + (float) (sumZ[i] / counts[i]) * cell;
            if (zx < vx - 100 || zx > vx + VW + 100 || zy < vy - 30 || zy > vy + VH + 30) continue;
            int tw = this.textRenderer.getWidth(z.label) * labelScale;
            int th = 7 * labelScale;
            int baseX = Math.round(zx - tw / 2.0f);
            int baseY = Math.round(zy - th / 2.0f);
            int[][] offsets = {{0, 0}, {0, -(th + 5)}, {0, th + 5},
                    {0, -(2 * th + 10)}, {0, 2 * th + 10}};
            boolean done = false;
            for (int[] off : offsets) {
                int lx = Math.max(vx + 4, Math.min(vx + VW - 4 - tw, baseX + off[0]));
                int ly = Math.max(vy + 4, Math.min(vy + VH - 4 - th, baseY + off[1]));
                boolean overlap = false;
                for (int[] r : placed) {
                    if (lx < r[0] + r[2] + 4 && lx + tw + 4 > r[0]
                            && ly < r[1] + r[3] + 4 && ly + th + 4 > r[1]) {
                        overlap = true;
                        break;
                    }
                }
                if (overlap) continue;
                int textTw = this.textRenderer.getWidth(z.label);
                ms.push();
                ms.translate(lx, ly, 0.0f);
                ms.scale(labelScale, labelScale, 1.0f);
                context.drawText(this.textRenderer, z.label, 0, 0, dimColor(z.textColor, 0.62f), false);
                ms.pop();
                placed.add(new int[]{lx, ly, tw, th});
                done = true;
                break;
            }
            if (!done) continue;
        }
    }

    private static int dimColor(int argb, float factor) {
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void drawZoneMotif(DrawContext context, int x, int y, int w, int h,
                                      MapZone z, int gx, int gz) {
        long hsh = hash2(gx * 17 + 3, gz * 29 + 7);
        int mx = x + 3 + (int) (hsh % Math.max(1, w - 6));
        int my = y + 3 + (int) ((hsh >> 8) % Math.max(1, h - 6));
        switch (z) {
            case CAVE -> {
                context.fill(mx, my, mx + 2, my + 1, z.motif);
                context.fill(mx + 4, my + 4, mx + 5, my + 6, z.motif);
            }
            case DUNGEON -> {
                context.fill(mx, my, mx + 3, my + 1, z.motif);
                context.fill(mx + 2, my, mx + 3, my + 3, z.motif);
            }
            case GOBLIN -> {
                context.fill(mx, my, mx + 2, my + 2, z.motif);
                context.fill(mx + 3, my + 2, mx + 5, my + 3, z.motif);
            }
            case SANCTUARY -> {
                context.fill(mx - 1, my, mx + 2, my + 1, z.motif);
                context.fill(mx, my - 1, mx + 1, my + 2, z.motif);
            }
            case FIN -> {
                context.fill(mx - 2, my, mx + 3, my + 1, z.motif);
                context.fill(mx, my - 2, mx + 1, my + 3, z.motif);
            }
        }
    }

    /**
     * Étiquettes compactes de zone, dessinées au premier plan mais placées dans
     * les zones libres (hors salles) : lisibles sans masquer la carte. Le grand
     * nom en filigrane reste en arrière-plan.
     */
    private void drawZoneTags(DrawContext context, List<DungeonMapPayload.Room> rooms,
                              float px, float py, float cell, int vx, int vy) {
        List<int[]> blocked = new ArrayList<>();
        for (DungeonMapPayload.Room r : rooms) {
            int rx = Math.round(px + r.x() * cell), ry = Math.round(py + r.z() * cell);
            int rw = Math.round(r.w() * cell), rh = Math.round(r.d() * cell);
            blocked.add(new int[]{rx - 2, ry - 2, rw + 4, rh + 4});
        }
        List<int[]> placed = new ArrayList<>();
        MapZone[] zones = MapZone.values();
        Integer[] order = new Integer[zones.length];
        for (int i = 0; i < zones.length; i++) order[i] = i;
        java.util.Arrays.sort(order, (a, b) -> Integer.compare(zoneCount[b], zoneCount[a]));
        List<int[]> offsets = new ArrayList<>();
        for (int dy = -140; dy <= 140; dy += 8) {
            for (int dx = -180; dx <= 180; dx += 8) {
                offsets.add(new int[]{dx, dy, dx * dx + dy * dy});
            }
        }
        offsets.sort(Comparator.comparingInt(o -> o[2]));
        for (int i : order) {
            if (zoneCount[i] == 0) continue;
            MapZone z = zones[i];
            int tw = this.textRenderer.getWidth(z.label);
            int tw2 = tw + 15, th = 12;
            int ax = Math.round(px + zoneGridX[i] * cell - tw2 / 2.0f);
            int ay = Math.round(py + zoneGridZ[i] * cell - th / 2.0f);
            for (int[] off : offsets) {
                int lx = ax + off[0], ly = ay + off[1];
                if (lx < vx + 3 || lx + tw2 > vx + VW - 14 || ly < vy + 3 || ly + th > vy + VH - 3) continue;
                boolean hit = false;
                for (int[] r : blocked) {
                    if (lx < r[0] + r[2] && lx + tw2 > r[0] && ly < r[1] + r[3] && ly + th > r[1]) { hit = true; break; }
                }
                if (hit) continue;
                for (int[] r : placed) {
                    if (lx < r[0] + r[2] + 3 && lx + tw2 + 3 > r[0] && ly < r[1] + r[3] + 3 && ly + th + 3 > r[1]) { hit = true; break; }
                }
                if (hit) continue;
                // cartouche parchemin façon carte ancienne (palette du mod, coins chanfreinés)
                context.fill(lx, ly, lx + tw2, ly + th, 0xFF1F180E);
                context.fill(lx + 1, ly + 1, lx + tw2 - 1, ly + th - 1, 0xFFE6C48E);
                // coins chanfreinés
                context.fill(lx + 1, ly + 1, lx + 2, ly + 2, 0xFF1F180E);
                context.fill(lx + tw2 - 2, ly + 1, lx + tw2 - 1, ly + 2, 0xFF1F180E);
                context.fill(lx + 1, ly + th - 2, lx + 2, ly + th - 1, 0xFF1F180E);
                context.fill(lx + tw2 - 2, ly + th - 2, lx + tw2 - 1, ly + th - 1, 0xFF1F180E);
                // biseau clair / ombre
                context.fill(lx + 2, ly + 1, lx + tw2 - 2, ly + 2, 0xFFF0D3A7);
                context.fill(lx + 2, ly + th - 2, lx + tw2 - 2, ly + th - 1, 0xFFA37F4E);
                // petit carré couleur de zone (rappel discret, style légende)
                context.fill(lx + 4, ly + 4, lx + 8, ly + 8, 0xFF1F180E);
                context.fill(lx + 5, ly + 5, lx + 7, ly + 7, z.textColor);
                context.drawText(this.textRenderer, z.label, lx + 10, ly + 2, C_INK, false);
                placed.add(new int[]{lx, ly, tw2, th});
                break;
            }
        }
    }

    private void drawMap(DrawContext context, int x, int y, int mouseX, int mouseY) {
        int vx = x + VX, vy = y + VY;
        MapLayout lay = layout(x, y);
        float cellSize = lay.cell();
        float ox = lay.ox(), oy = lay.oy();
        float mapPx = ox - lay.minX() * cellSize;
        float mapPy = oy - lay.minZ() * cellSize;
        List<DungeonMapPayload.Room> floorRooms = roomsOnFloor(floor);

        // cadre creusé autour de la carte
        context.fill(vx - 3, vy - 3, vx + VW + 3, vy + VH + 3, 0xFF1C140B);
        context.fill(vx - 2, vy - 2, vx + VW + 2, vy + VH + 2, C_SLOT_DARK);
        context.fill(vx - 2, vy - 2, vx + VW + 2, vy, C_SLOT_DARK);
        context.fill(vx - 2, vy - 2, vx, vy + VH + 2, C_SLOT_DARK);
        context.fill(vx - 2, vy + VH, vx + VW + 2, vy + VH + 2, C_HILITE);
        context.fill(vx + VW, vy - 2, vx + VW + 2, vy + VH + 2, C_HILITE);

        context.enableScissor(vx, vy, vx + VW, vy + VH);

        // 1) brume pixel (motif 48x48)
        if (fogTexture != null) {
            for (int fy = vy; fy < vy + VH; fy += 48) {
                for (int fx = vx; fx < vx + VW; fx += 48) {
                    int rw = Math.min(48, vx + VW - fx);
                    int rh = Math.min(48, vy + VH - fy);
                    context.drawTexture(RenderLayer::getGuiTextured, FOG_DYN, fx, fy,
                            0, 0, rw, rh, 48, 48);
                }
            }
        } else {
            context.fill(vx, vy, vx + VW, vy + VH, 0xFF241F17);
        }

        if (floorRooms.isEmpty()) {
            drawCentered(context, "Aucune salle découverte à cet étage",
                    vx + VW / 2, vy + VH / 2 - 4, C_CREAM);
            context.disableScissor();
            return;
        }

        // 1bis) fonds de zones colorees + noms en filigrane (derriere la carte)
        drawZoneBackground(context, floorRooms, mapPx, mapPy, cellSize, vx, vy);

        // survol d'une salle
        hoverRoom = null;
        for (DungeonMapPayload.Room r : floorRooms) {
            int rx = Math.round(mapPx + r.x() * cellSize);
            int ry = Math.round(mapPy + r.z() * cellSize);
            int rw = Math.round(r.w() * cellSize), rh = Math.round(r.d() * cellSize);
            if (inside(mouseX, mouseY, rx, ry, rw, rh)) hoverRoom = r;
        }

        // 2) chemins : vraies arêtes d'adjacence du graphe (pas le simple contact géométrique)
        float px = mapPx;
        float py = mapPy;
        int pathW = Math.max(1, Math.round(cellSize * 0.38f));
        int pathBorder = cellSize >= 16 ? 2 : (cellSize >= 8 ? 1 : 0);
        List<Rect> pathRects = new ArrayList<>();
        if (!data.edges().isEmpty()) {
            Set<Long> discovered = new HashSet<>();
            for (DungeonMapPayload.Room r : floorRooms) {
                for (int dz = 0; dz < r.d(); dz++) {
                    for (int dx = 0; dx < r.w(); dx++) {
                        discovered.add(packCell(r.x() + dx, r.z() + dz));
                    }
                }
            }
            Set<String> seen = new HashSet<>();
            for (DungeonMapPayload.Edge e : data.edges()) {
                if (e.level() != floor) continue;
                if (!discovered.contains(packCell(e.x1(), e.z1()))) continue;
                if (!discovered.contains(packCell(e.x2(), e.z2()))) continue;
                int ax = e.x1(), az = e.z1(), bx = e.x2(), bz = e.z2();
                if (ax > bx || (ax == bx && az > bz)) {
                    int tx = ax; ax = bx; bx = tx;
                    int tz = az; az = bz; bz = tz;
                }
                if (!seen.add(ax + "," + az + "|" + bx + "," + bz)) continue;
                addLinkRect(pathRects, px, py, cellSize, pathW, e.x1(), e.z1(), e.x2(), e.z2());
            }
        } else {
            // Compatibilité anciennes sauvegardes sans arêtes : voisinage géométrique.
            Map<Long, DungeonMapPayload.Room> owner = new HashMap<>();
            for (DungeonMapPayload.Room r : floorRooms) {
                for (int dz = 0; dz < r.d(); dz++) {
                    for (int dx = 0; dx < r.w(); dx++) {
                        owner.put(packCell(r.x() + dx, r.z() + dz), r);
                    }
                }
            }
            for (Map.Entry<Long, DungeonMapPayload.Room> e : owner.entrySet()) {
                int cx = (int) (e.getKey() >> 32);
                int cz = (int) (long) e.getKey();
                DungeonMapPayload.Room a = e.getValue();
                int[][] neighbors = {{cx + 1, cz}, {cx, cz + 1}};
                for (int[] nb : neighbors) {
                    DungeonMapPayload.Room b = owner.get(packCell(nb[0], nb[1]));
                    if (b == null || b == a) continue;
                    addLinkRect(pathRects, px, py, cellSize, pathW, cx, cz, nb[0], nb[1]);
                }
            }
            for (DungeonMapPayload.Room r : floorRooms) {
                RoomType rt = RoomType.byId(r.typeKey());
                if (!isCorridor(rt)) continue;
                for (int dz = 0; dz < r.d(); dz++) {
                    for (int dx = 0; dx < r.w(); dx++) {
                        int cx = Math.round(px + (r.x() + dx + 0.5f) * cellSize);
                        int cy = Math.round(py + (r.z() + dz + 0.5f) * cellSize);
                        pathRects.add(new Rect(cx - pathW / 2, cy - pathW / 2, pathW, pathW));
                    }
                }
            }
        }
        // liseré sombre puis chemin brun texturé (épaisseur adaptée au dézoom)
        if (pathBorder > 0) {
            for (Rect rc : pathRects) {
                context.fill(rc.x - pathBorder, rc.y - pathBorder,
                        rc.x + rc.w + pathBorder, rc.y + rc.h + pathBorder, 0xFF4A3622);
            }
        }
        for (Rect rc : pathRects) context.fill(rc.x, rc.y, rc.x + rc.w, rc.y + rc.h, 0xFF8A6238);
        for (Rect rc : pathRects) {
            drawPathGrain(context, rc.x, rc.y, rc.x + rc.w, rc.y + rc.h);
        }

        // prolongements vers l'inconnu : environ 1/3 de case, avec une fin dechiree
        Set<String> seenStubs = new HashSet<>();
        for (DungeonMapPayload.Exit e : data.exits()) {
            if (e.level() != floor) continue;
            if (!seenStubs.add(e.x() + "," + e.z() + "|" + e.dx() + "," + e.dz())) continue;
            drawFrontierStub(context, px, py, cellSize, pathW, pathBorder, e.x(), e.z(), e.dx(), e.dz());
        }

        // 3) sols des salles (blocs texturés par famille)
        for (DungeonMapPayload.Room r : floorRooms) {
            RoomType rt = RoomType.byId(r.typeKey());
            if (isCorridor(rt)) continue;
            int rx = Math.round(px + r.x() * cellSize);
            int ry = Math.round(py + r.z() * cellSize);
            int rw = Math.round(r.w() * cellSize), rh = Math.round(r.d() * cellSize);
            FloorStyle st = floorStyle(rt);
            int inset = cellSize >= 10 ? 2 : 1;
            context.fill(rx, ry, rx + rw, ry + rh, 0xFF3F2F1C);
            context.fill(rx + inset, ry + inset, rx + rw - inset, ry + rh - inset, st.base());
            if (cellSize >= 10) {
                context.fill(rx + 2, ry + 2, rx + rw - 2, ry + 4, st.light());
                context.fill(rx + 2, ry + 2, rx + 4, ry + rh - 2, st.light());
                context.fill(rx + 2, ry + rh - 4, rx + rw - 2, ry + rh - 2, st.dark());
                context.fill(rx + rw - 4, ry + 2, rx + rw - 2, ry + rh - 2, st.dark());
                for (int yy = ry + 4; yy < ry + rh - 4; yy++) {
                    for (int xx = rx + 4; xx < rx + rw - 4; xx++) {
                        long h = hash2(xx * 3 + 5, yy * 3 + 11);
                        if (h % 19 == 0) context.fill(xx, yy, xx + 1, yy + 1, st.dark());
                        else if (h % 23 == 0) context.fill(xx, yy, xx + 1, yy + 1, st.light());
                    }
                }
                if (st == F_WOOD) {
                    for (int yy = ry + 8; yy < ry + rh - 4; yy += 8) {
                        context.fill(rx + 4, yy, rx + rw - 4, yy + 1, st.dark());
                    }
                }
            }
        }

        // 4) slots + items vanilla : taille proportionnelle au zoom (pas de saut brutal)
        int slot = Math.max(3, Math.min(52, Math.round(cellSize * 0.86f)));
        int iconPx = slot >= 14 ? (slot - 6) : Math.max(2, slot - 4);
        float itemScale = iconPx / 16.0f;
        for (DungeonMapPayload.Room r : floorRooms) {
            RoomType rt = RoomType.byId(r.typeKey());
            ItemStack stack = iconStack(rt);
            if (stack.isEmpty()) continue;
            float cx = px + (r.x() + r.w() / 2.0f) * cellSize;
            float cy = py + (r.z() + r.d() / 2.0f) * cellSize;
            int sx = Math.round(cx - slot / 2.0f), sy = Math.round(cy - slot / 2.0f);
            context.fill(sx, sy, sx + slot, sy + slot, 0xFF1C140B);
            if (slot >= 10) {
                context.fill(sx + 1, sy + 1, sx + slot - 1, sy + 2, C_SLOT_DARK);
                context.fill(sx + 1, sy + 1, sx + 2, sy + slot - 1, C_SLOT_DARK);
                context.fill(sx + 1, sy + slot - 2, sx + slot - 1, sy + slot - 1, C_HILITE);
                context.fill(sx + slot - 2, sy + 1, sx + slot - 1, sy + slot - 1, C_HILITE);
                context.fill(sx + 2, sy + 2, sx + slot - 2, sy + slot - 2, C_SLOT_FILL);
                context.fill(sx + 3, sy + 4, sx + slot - 3, sy + slot - 3, 0x28000000);
            } else {
                context.fill(sx + 1, sy + 1, sx + slot - 1, sy + slot - 1, C_SLOT_FILL);
            }
            drawItemIcon(context, stack, sx + slot / 2.0f, sy + slot / 2.0f, itemScale);

            if (isWell(rt)) {
                for (DungeonMapPayload.Well well : data.wells()) {
                    if (well.x() == r.x() && well.z() == r.z() && well.level() == r.level()
                            && well.discovered()) {
                        wellHits.add(new WellHit(well.id(), sx, sy, slot, slot));
                        if (inside(mouseX, mouseY, sx, sy, slot, slot)) hoverWellOnMap = well;
                        break;
                    }
                }
            }
        }

        // 5) contour doré sur la salle survolée
        if (hoverRoom != null) {
            int hx = Math.round(px + hoverRoom.x() * cellSize);
            int hy = Math.round(py + hoverRoom.z() * cellSize);
            int hw = Math.round(hoverRoom.w() * cellSize);
            int hh = Math.round(hoverRoom.d() * cellSize);
            context.fill(hx, hy, hx + hw, hy + 2, C_HILITE);
            context.fill(hx, hy + hh - 2, hx + hw, hy + hh, C_HILITE);
            context.fill(hx, hy, hx + 2, hy + hh, C_HILITE);
            context.fill(hx + hw - 2, hy, hx + hw, hy + hh, C_HILITE);
            context.fill(hx + 2, hy + 2, hx + hw - 2, hy + 3, C_GOLD);
            context.fill(hx + 2, hy + hh - 3, hx + hw - 2, hy + hh - 2, C_GOLD);
            context.fill(hx + 2, hy + 2, hx + 3, hy + hh - 2, C_GOLD);
            context.fill(hx + hw - 3, hy + 2, hx + hw - 2, hy + hh - 2, C_GOLD);
        }

        // étiquettes compactes de zone au premier plan (dans les espaces libres)
        drawZoneTags(context, floorRooms, px, py, cellSize, vx, vy);

        // 6) marqueur joueur : gros point + barre indiquant la direction du regard
        if (data.playerLevel() == floor && arrowTexture != null) {
            float pcx = px + (data.playerX() + 0.5f) * cellSize;
            float pcy = py + (data.playerZ() + 0.5f) * cellSize;
            float yaw = this.client != null && this.client.player != null
                    ? this.client.player.getYaw() : 180.0f;
            float angle = (float) Math.toRadians(yaw + 180.0f);
            float markerScale = Math.max(0.28f, slot / 26.0f);
            int dotShadow = Math.round(13 * markerScale);
            MatrixStack ms = context.getMatrices();
            ms.push();
            context.fill(Math.round(pcx - dotShadow / 2.0f + 1), Math.round(pcy - dotShadow / 2.0f + 2),
                    Math.round(pcx + dotShadow / 2.0f + 1), Math.round(pcy + dotShadow / 2.0f + 2), 0x44000000);
            // z eleve : le marqueur passe au-dessus des items rendus par drawItem
            ms.translate(pcx, pcy, 300.0);
            ms.multiply(new org.joml.Quaternionf().rotationZ(angle));
            ms.scale(markerScale, markerScale, 1.0f);
            context.drawTexture(RenderLayer::getGuiTextured, ARROW_DYN, -16, -16,
                    0, 0, 32, 32, 32, 32);
            ms.pop();
        }

        // ombre interne du cadre
        context.fill(vx, vy, vx + VW, vy + 2, 0x880C0905);
        context.fill(vx, vy, vx + 2, vy + VH, 0x880C0905);
        context.disableScissor();

        drawZoomOverlay(context, vx, vy, cellSize);
    }

    /** Barre de zoom verticale avec curseur perpendiculaire et valeur en px. */
    private void drawZoomOverlay(DrawContext context, int vx, int vy, float cell) {
        MatrixStack ms = context.getMatrices();
        ms.push();
        ms.translate(0.0f, 0.0f, 260.0f);

        int cx = zoomBarX(vx);
        int y0 = zoomBarTop(vy), y1 = zoomBarBottom(vy);
        int trackW = 4;
        context.fill(cx - trackW / 2 - 2, y0 - 2, cx + trackW / 2 + 2 + (trackW % 2), y1 + 2, 0xFF1C140B);
        context.fill(cx - trackW / 2, y0, cx + trackW - trackW / 2, y1, 0xFF241F17);
        context.fill(cx - trackW / 2, y0, cx - trackW / 2 + 1, y1, 0xFF8F7045);
        context.fill(cx - 5, y0 - 2, cx + 6, y0, C_SLOT_DARK);
        context.fill(cx - 5, y1, cx + 6, y1 + 2, C_SLOT_DARK);

        float t = (cell - MIN_CELL) / (MAX_CELL - MIN_CELL);
        t = Math.max(0.0f, Math.min(1.0f, t));
        int cy = Math.round(y0 + (1.0f - t) * (y1 - y0));
        // valeur a cote du curseur : juste "x px"
        String label = Math.round(cell) + " px";
        int tw = this.textRenderer.getWidth(label);
        int lx = cx - 11 - tw - 4;
        int ly = Math.max(vy + 1, Math.min(vy + VH - 13, cy - 6));
        context.fill(lx, ly, lx + tw + 6, ly + 12, 0xAA0C0905);
        context.drawText(this.textRenderer, label, lx + 3, ly + 2, C_HILITE, false);
        // curseur perpendiculaire
        context.fill(cx - 7, cy - 4, cx + 8, cy + 4, 0xFF1C140B);
        context.fill(cx - 6, cy - 3, cx + 7, cy + 3, 0xFFC6A462);
        context.fill(cx - 6, cy - 3, cx + 7, cy - 1, 0xFFF0D3A7);
        context.fill(cx - 6, cy + 2, cx + 7, cy + 3, 0xFF8F7045);
        ms.pop();
    }

    // ------------------------------------------------------------------
    // Texte / helpers géométriques
    // ------------------------------------------------------------------

    private void drawText(DrawContext context, String text, int x, int y, int color, boolean shadow) {
        context.drawText(this.textRenderer, text, x, y, color, shadow);
    }

    private void drawTextCentered(DrawContext context, String text, int cx, int y, int color, boolean shadow) {
        context.drawText(this.textRenderer, text, cx - this.textRenderer.getWidth(text) / 2, y, color, shadow);
    }

    private void drawCentered(DrawContext context, String text, int cx, int y, int color) {
        drawTextCentered(context, text, cx, y, color, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------
    // Interactions
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int x = (this.width - BG_W) / 2;
            int y = (this.height - BG_H) / 2;
            if (inside(mouseX, mouseY, x + 336, y + 5, 14, 14)) {
                close();
                return true;
            }
            if (!data.active()) return super.mouseClicked(mouseX, mouseY, button);
            int px = x + PX;
            int tabSlot = 0;
            for (int i = 0; i < 2; i++) {
                if (!isLevelKnown(i)) continue;
                int tx = px + tabSlot * (TAB_W + 2);
                int ty = y + TAB_Y;
                tabSlot++;
                if (inside(mouseX, mouseY, tx, ty, TAB_W, TAB_H)) {
                    if (floor != i) { floor = i; zoom = 1.0; panX = 0; panY = 0; }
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
            int vx = x + VX, vy = y + VY;
            if (zoomBarHit(mouseX, mouseY, x, y)) {
                draggingZoom = true;
                applyZoomFromSlider(mouseY, x, y);
                return true;
            }
            if (inside(mouseX, mouseY, vx, vy, VW, VH)) {
                dragging = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingZoom && button == 0) {
            int x = (this.width - BG_W) / 2;
            int y = (this.height - BG_H) / 2;
            applyZoomFromSlider(mouseY, x, y);
            return true;
        }
        if (dragging && button == 0) {
            panX += deltaX;
            panY += deltaY;
            panX = Math.max(-VW * 2.0, Math.min(VW * 2.0, panX));
            panY = Math.max(-VH * 2.0, Math.min(VH * 2.0, panY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) { dragging = false; draggingZoom = false; }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!data.active() || verticalAmount == 0.0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;
        int vx = x + VX, vy = y + VY;
        if (!inside(mouseX, mouseY, vx, vy, VW, VH)) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        MapLayout before = layout(x, y);
        double gx = (mouseX - before.ox()) / before.cell();
        double gz = (mouseY - before.oy()) / before.cell();
        double factor = verticalAmount > 0 ? 1.15 : 1.0 / 1.15;
        double minZoom = MIN_CELL / before.base();
        double maxZoom = MAX_CELL / before.base();
        zoom = Math.max(minZoom, Math.min(maxZoom, zoom * factor));
        MapLayout after = layout(x, y);
        panX += mouseX - (after.ox() + gx * after.cell());
        panY += mouseY - (after.oy() + gz * after.cell());
        return true;
    }
}
