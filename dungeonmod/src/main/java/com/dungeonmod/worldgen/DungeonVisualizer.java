package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Visualisation HTML interactive d'un donjon.
 *
 * Les dimensions et orientations viennent directement de {@link RoomType#size}
 * et de {@code roomRotations} : aucune taille de salle n'est codee en dur ici.
 * Les grandes salles (Centrale, Temple, Arbre, Fin1/Fin2...) sont dessinees
 * comme un rectangle couvrant leur empreinte tournee.
 */
public class DungeonVisualizer {

    private static final Map<RoomType, String> ROOM_COLORS = new LinkedHashMap<>();
    private static final Map<RoomType, String> ROOM_LABELS = new LinkedHashMap<>();
    static {
        put(RoomType.START, "#2E7D32", "Départ");
        put(RoomType.C1, "#78909C", "Couloir"); put(RoomType.C2, "#78909C", "Couloir"); put(RoomType.C3, "#78909C", "Couloir");
        put(RoomType.I2, "#4FC3F7", "Virage"); put(RoomType.I3, "#29B6F6", "Intersection 3"); put(RoomType.I4, "#0288D1", "Intersection 4");
        put(RoomType.CUL, "#616161", "Cul-de-sac"); put(RoomType.MONSTER_1, "#E53935", "Monstre 1"); put(RoomType.MONSTER_2, "#C62828", "Monstre 2");
        put(RoomType.MONSTER_5, "#B71C1C", "Monstre 5"); put(RoomType.PRISON, "#B71C1C", "Prison"); put(RoomType.LOOT_1, "#FFD600", "Loot");
        put(RoomType.GARDE_MANGER, "#FF8F00", "Garde-manger");
        put(RoomType.FOUNTAIN, "#42A5F5", "Fontaine"); put(RoomType.WELL, "#0D47A1", "Puits");
        put(RoomType.DOOR_1, "#757575", "Porte"); put(RoomType.DOOR_2, "#757575", "Porte 2"); put(RoomType.DOOR_3, "#757575", "Porte 3");
        put(RoomType.TAVERN_1, "#8D6E63", "Taverne 1"); put(RoomType.TAVERN_2, "#8D6E63", "Taverne 2"); put(RoomType.TAVERN_3, "#8D6E63", "Taverne 3"); put(RoomType.TAVERN_4, "#8D6E63", "Taverne 4");
        put(RoomType.CJ1, "#A1887F", "Couloir donjon"); put(RoomType.CJ2, "#A1887F", "Couloir donjon"); put(RoomType.CJ3, "#A1887F", "Couloir donjon");
        put(RoomType.IJ2, "#7E57C2", "Virage donjon"); put(RoomType.IJ3, "#7E57C2", "Intersection donjon"); put(RoomType.IJ4, "#7E57C2", "Intersection donjon");
        put(RoomType.MONSTER_DJ_1, "#D32F2F", "Monstre donjon"); put(RoomType.MONSTER_DJ_2, "#D32F2F", "Monstre donjon");
        put(RoomType.LOOT_DJ_1, "#FFC107", "Loot donjon"); put(RoomType.LOOT_DJ_2, "#FFC107", "Loot donjon");
        put(RoomType.CAMP_1, "#FF8A65", "Camp 1"); put(RoomType.CAMP_2, "#FF8A65", "Camp 2"); put(RoomType.CAMP_3, "#FF8A65", "Camp 3"); put(RoomType.CAMP_4, "#FF8A65", "Camp 4");
        put(RoomType.CAMP_CENTRAL_1, "#FF7043", "Camp central 1"); put(RoomType.CAMP_CENTRAL_2, "#FF7043", "Camp central 2");
        put(RoomType.CAMP_CENTRAL_3, "#FF7043", "Camp central 3"); put(RoomType.CAMP_CENTRAL_4, "#FF7043", "Camp central 4");
        put(RoomType.INTENDANT_1, "#CE93D8", "Intendant 1"); put(RoomType.INTENDANT_2, "#BA68C8", "Intendant 2"); put(RoomType.INTENDANT_3, "#AB47BC", "Intendant 3");
        put(RoomType.TREE, "#2E7D32", "Arbre"); put(RoomType.ORC, "#4E342E", "Orc"); put(RoomType.DOOR_DONJON, "#616161", "Porte caverne");
        put(RoomType.TEMPLE, "#D4A574", "Temple"); put(RoomType.GOBLIN_THRONE_1, "#FFD600", "Trône gobelin 1"); put(RoomType.GOBLIN_THRONE_2, "#FFC107", "Trône gobelin 2");
        put(RoomType.FIN_1, "#B71C1C", "Fin 1"); put(RoomType.FIN_2, "#880E4F", "Fin 2");
        put(RoomType.BIB_1, "#9C27B0", "Bibliothèque 1"); put(RoomType.BIB_2, "#9C27B0", "Bibliothèque 2"); put(RoomType.SHOP, "#FFD700", "Boutique");
        put(RoomType.CUL_DJ, "#616161", "Cul-de-sac donjon"); put(RoomType.MONSTER_3, "#E57373", "Monstre 3"); put(RoomType.MONSTER_4, "#EF5350", "Monstre 4");
        put(RoomType.OGRE, "#880E4F", "Cyclope"); put(RoomType.MONSTER_DJ_3, "#E91E63", "Monstre donjon 3"); put(RoomType.MONSTER_DJ_4, "#AD1457", "Monstre donjon 4"); put(RoomType.MONSTER_DJ_5, "#880E4F", "Monstre donjon 5");
        put(RoomType.WELL_DJ, "#1565C0", "Puits donjon"); put(RoomType.GARDEN, "#66BB6A", "Jardin"); put(RoomType.LOOT_DJ_3, "#FFB300", "Loot donjon 3");
        put(RoomType.STATUE, "#A1887F", "Statue"); put(RoomType.CENTRALE, "#1B5E20", "Centrale"); put(RoomType.BLACK_MARKET, "#FF8C00", "Marchand noir");
        put(RoomType.CHAPEL_1, "#D4A574", "Chapelle entrée"); put(RoomType.CHAPEL_2, "#D4A574", "Chapelle fond");
        put(RoomType.CRYPT_1, "#5D4037", "Crypte entrée"); put(RoomType.CRYPT_2, "#4E342E", "Crypte fond");
        put(RoomType.PRISON_C1, "#B71C1C", "Prison C1"); put(RoomType.PRISON_C2, "#C62828", "Prison C2"); put(RoomType.PRISON_C3, "#C62828", "Prison C3"); put(RoomType.PRISON_C4, "#D32F2F", "Prison C4");
        put(RoomType.GOBLIN_DOOR, "#8D6E63", "Porte gobeline"); put(RoomType.CG1, "#A1887F", "Couloir gobelin");
        put(RoomType.GI2, "#7E57C2", "Virage gobelin"); put(RoomType.GI3, "#7E57C2", "Intersection gobeline"); put(RoomType.GI4, "#7E57C2", "Intersection gobeline");
        put(RoomType.GOBLIN_WELL, "#1565C0", "Puits gobelin"); put(RoomType.GOBLIN_MARCH, "#FF8A65", "Marchand gobelin"); put(RoomType.GOBLIN_TREASURE, "#FFD700", "Trésor gobelin");
        put(RoomType.GOBLIN_ARMORY, "#B71C1C", "Armurerie gobeline"); put(RoomType.CDG, "#616161", "Cul-de-sac gobelin");
        put(RoomType.GOBLIN_HOUSE_1, "#8BC34A", "Maison gobeline"); put(RoomType.GOBLIN_HOUSE_2, "#8BC34A", "Maison gobeline"); put(RoomType.GOBLIN_HOUSE_3, "#8BC34A", "Maison gobeline");
    }

    private static void put(RoomType t, String c, String l) {
        ROOM_COLORS.put(t, c);
        ROOM_LABELS.put(t, l);
    }

    public static String colorOf(RoomType t) { return ROOM_COLORS.getOrDefault(t, "#607D8B"); }
    public static int colorRgb(RoomType t) { return Integer.parseInt(colorOf(t).substring(1), 16); }
    public static String nameOf(RoomType t) { return ROOM_LABELS.getOrDefault(t, t.id); }
    private static String shortName(RoomType t) {
        String n = nameOf(t);
        return n.length() > 9 ? n.substring(0, 8) + "…" : n;
    }

    private static final int CELL = 78;
    private static final int GAP = 5;
    private static final int PAD = 30;

    public static void renderToHtml(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                     Point startPoint, long seed, String filePath) throws IOException {
        renderToHtml(adj, labels, null, null, startPoint, seed, Map.of(), filePath);
    }

    public static void renderToHtml(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                     Map<Point, Set<Point>> p4Adj, Map<Point, RoomType> topLabels,
                                     Point startPoint, long seed, String filePath) throws IOException {
        renderToHtml(adj, labels, p4Adj, topLabels, startPoint, seed, Map.of(), filePath);
    }

    public static void renderToHtml(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                     Map<Point, Set<Point>> p4Adj, Map<Point, RoomType> topLabels,
                                     Point startPoint, long seed, Map<Point, Integer> rotations,
                                     String filePath) throws IOException {
        if (labels == null || labels.isEmpty()) return;
        Map<Point, Integer> rots = rotations == null ? Map.of() : rotations;

        String svg0 = buildSvg(adj, labels, startPoint, rots, "f0");
        boolean hasTop = topLabels != null && !topLabels.isEmpty();
        String svg1 = hasTop ? buildSvg(p4Adj != null ? p4Adj : adj, topLabels, null, rots, "f1") : "";

        Map<RoomType, Integer> counts0 = countByType(labels);
        Map<RoomType, Integer> counts1 = hasTop ? countByType(topLabels) : Map.of();
        Map<RoomType, Integer> countsAll = new LinkedHashMap<>();
        counts0.forEach((k, v) -> countsAll.merge(k, v, Integer::sum));
        counts1.forEach((k, v) -> countsAll.merge(k, v, Integer::sum));

        StringBuilder legend = new StringBuilder();
        List<RoomType> legendTypes = new ArrayList<>(countsAll.keySet());
        legendTypes.sort(Comparator.comparingInt((RoomType t) -> -countsAll.getOrDefault(t, 0))
                .thenComparing(t -> nameOf(t)));
        for (RoomType t : legendTypes) {
            int c = countsAll.getOrDefault(t, 0);
            legend.append("<button type='button' class='legend-item' data-type='").append(esc(t.id)).append("'>")
                  .append("<span class='swatch' style='background:").append(colorOf(t)).append("'></span>")
                  .append("<span class='legend-name'>").append(esc(nameOf(t))).append("</span>")
                  .append("<span class='legend-count'>").append(c).append("</span></button>\n");
        }

        String html = "<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>DonjonCraft — Seed " + seed + "</title>"
            + "<style>" + CSS + "</style></head><body>"
            + "<header class='topbar'>"
            + "<div class='brand'><span class='logo'>⚔</span><div><h1>DonjonCraft</h1>"
            + "<div class='subtitle'>Carte du donjon · seed <b>" + seed + "</b></div></div></div>"
            + "<div class='stats'>"
            + statCard("Étage 0", labels.size() + " salles")
            + (hasTop ? statCard("Étage 1", topLabels.size() + " salles") : "")
            + statCard("Total", (labels.size() + (hasTop ? topLabels.size() : 0)) + " salles")
            + "</div></header>"
            + "<main>"
            + "<section class='canvas-card'>"
            + "<div class='toolbar'>"
            + (hasTop ? "<div class='tabs'><button class='tab active' data-floor='0'>Étage 0</button><button class='tab' data-floor='1'>Étage 1</button></div>" : "")
            + "<input id='search' type='search' placeholder='Rechercher une salle…' autocomplete='off'>"
            + "<button id='reset-view' class='btn'>Réinitialiser la vue</button>"
            + "</div>"
            + "<div class='floor-wrap active' data-floor='0'>" + svg0 + "</div>"
            + (hasTop ? "<div class='floor-wrap' data-floor='1'>" + svg1 + "</div>" : "")
            + "<div class='hint'>Molette : zoom · glisser : déplacer · survolez une salle pour les détails</div>"
            + "</section>"
            + "<aside class='sidebar'>"
            + "<div class='side-title'>Légende</div>"
            + "<div class='legend-grid'>" + legend + "</div>"
            + "<div class='side-title'>Repères</div>"
            + "<div class='tips'><span class='dot start'></span> Départ"
            + "<br><span class='dot big'></span> Grande salle (empreinte réelle)"
            + "<br>Cliquez une entrée de légende pour surligner ce type.</div>"
            + "</aside></main>"
            + "<script>" + JS + "</script></body></html>";
        Files.writeString(Path.of(filePath), html);
    }

    private static String statCard(String title, String value) {
        return "<div class='stat'><span>" + esc(title) + "</span><b>" + esc(value) + "</b></div>";
    }

    private static Map<RoomType, Integer> countByType(Map<Point, RoomType> labels) {
        Map<RoomType, Integer> counts = new LinkedHashMap<>();
        for (RoomType v : labels.values()) if (v != null) counts.merge(v, 1, Integer::sum);
        return counts;
    }

    private static String buildSvg(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                   Point startPoint, Map<Point, Integer> rots, String prefix) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (var e : labels.entrySet()) {
            RoomType t = e.getValue();
            if (t == null) continue;
            int rot = rots.getOrDefault(e.getKey(), 0);
            int w = DungeonRoomPlacement.rotatedWidth(t.size, rot);
            int d = DungeonRoomPlacement.rotatedDepth(t.size, rot);
            minX = Math.min(minX, e.getKey().x());
            maxX = Math.max(maxX, e.getKey().x() + w - 1);
            minZ = Math.min(minZ, e.getKey().y());
            maxZ = Math.max(maxZ, e.getKey().y() + d - 1);
        }
        if (minX == Integer.MAX_VALUE) return "<svg></svg>";
        int gridW = maxX - minX + 1, gridH = maxZ - minZ + 1;
        int svgW = gridW * CELL + PAD * 2, svgH = gridH * CELL + PAD * 2;
        double cell = CELL;

        // Propriétaire de chaque cellule d'empreinte : permet de relier proprement
        // les couloirs aux grandes salles (bord, cellule d'entrée, etc.).
        Map<Point, Point> owner = new HashMap<>();
        for (var e : labels.entrySet()) {
            RoomType t = e.getValue();
            if (t == null) continue;
            int rot = rots.getOrDefault(e.getKey(), 0);
            for (Point cellPos : DungeonRoomPlacement.footprint(e.getKey(), t.size, rot)) {
                owner.put(cellPos, e.getKey());
            }
        }

        StringBuilder svg = new StringBuilder(4096);
        svg.append("<svg class='map-svg' data-prefix='").append(prefix).append("' viewBox='0 0 ")
           .append(svgW).append(' ').append(svgH).append("' preserveAspectRatio='xMidYMid meet'>\n");
        svg.append("<defs><pattern id='grid-").append(prefix).append("' width='24' height='24' patternUnits='userSpaceOnUse'>")
           .append("<path d='M 24 0 L 0 0 0 24' fill='none' stroke='#1b2638' stroke-width='1'/></pattern></defs>\n");
        svg.append("<rect width='100%' height='100%' fill='#0b1220'/>\n");
        svg.append("<rect width='100%' height='100%' fill='url(#grid-").append(prefix).append(")'/>\n");
        svg.append("<g class='scene'>\n");

        // Liens (derrière les salles). On relie les centres des cellules
        // réellement adjacentes ; les grandes salles occupent leur empreinte.
        Set<String> drawn = new HashSet<>();
        if (adj != null) {
            for (var entry : adj.entrySet()) {
                Point k1 = entry.getKey();
                Point o1 = owner.getOrDefault(k1, labels.containsKey(k1) ? k1 : null);
                if (o1 == null) continue;
                for (Point k2 : entry.getValue()) {
                    Point o2 = owner.getOrDefault(k2, labels.containsKey(k2) ? k2 : null);
                    if (o2 == null || o1.equals(o2)) continue;
                    String ek = k1.key() + "|" + k2.key();
                    String rk = k2.key() + "|" + k1.key();
                    if (drawn.contains(rk) || !drawn.add(ek)) continue;
                    double x1 = PAD + (k1.x() - minX + 0.5) * cell;
                    double y1 = PAD + (k1.y() - minZ + 0.5) * cell;
                    double x2 = PAD + (k2.x() - minX + 0.5) * cell;
                    double y2 = PAD + (k2.y() - minZ + 0.5) * cell;
                    svg.append("<line class='link' x1='").append(fmt(x1)).append("' y1='").append(fmt(y1))
                       .append("' x2='").append(fmt(x2)).append("' y2='").append(fmt(y2))
                       .append("' stroke='#31425e' stroke-width='9' stroke-linecap='round'/>\n");
                }
            }
        }

        // Salles : un rectangle par salle, à la taille exacte de son empreinte XZ.
        List<Map.Entry<Point, RoomType>> rooms = new ArrayList<>(labels.entrySet());
        rooms.sort(Comparator.comparingInt((Map.Entry<Point, RoomType> e) -> {
            RoomType t = e.getValue();
            if (t == null) return 0;
            int rot = rots.getOrDefault(e.getKey(), 0);
            return DungeonRoomPlacement.rotatedWidth(t.size, rot) * DungeonRoomPlacement.rotatedDepth(t.size, rot);
        }));
        for (var e : rooms) {
            Point key = e.getKey();
            RoomType type = e.getValue();
            if (type == null) continue;
            int rot = rots.getOrDefault(key, 0);
            int wc = DungeonRoomPlacement.rotatedWidth(type.size, rot);
            int dc = DungeonRoomPlacement.rotatedDepth(type.size, rot);
            double x = PAD + (key.x() - minX) * cell + GAP;
            double z = PAD + (key.y() - minZ) * cell + GAP;
            double w = wc * cell - GAP * 2;
            double h = dc * cell - GAP * 2;
            boolean big = wc > 1 || dc > 1;
            boolean isStart = startPoint != null && key.equals(startPoint);
            String label = big ? nameOf(type) : shortName(type);
            double fontSize = Math.max(9, Math.min(16, Math.min(h * 0.28, w / Math.max(4, label.length() * 0.62))));
            String tip = esc(type.id) + " — " + esc(nameOf(type)) + "\\nPosition: (" + key.x() + ", " + key.y() + ")"
                    + "\\nEmpreinte: " + wc + "×" + dc + " cases" + (rot != 0 ? " (rotation " + (rot * 90) + "°)" : "");
            svg.append("<g class='room").append(isStart ? " start" : "").append("' data-type='").append(esc(type.id))
               .append("' data-name='").append(esc((type.id + " " + nameOf(type)).toLowerCase(Locale.ROOT))).append("'>")
               .append("<title>").append(tip).append("</title>")
               .append("<rect x='").append(fmt(x)).append("' y='").append(fmt(z)).append("' width='").append(fmt(w))
               .append("' height='").append(fmt(h)).append("' rx='").append(big ? "10" : "7")
               .append("' fill='").append(colorOf(type)).append("' stroke='").append(isStart ? "#FFD600" : "#0b1220")
               .append("' stroke-width='").append(isStart ? "3" : "1.5").append("'/>")
               .append("<text x='").append(fmt(x + w / 2)).append("' y='").append(fmt(z + h / 2 + fontSize * 0.35))
               .append("' text-anchor='middle' font-size='").append(fmt(fontSize))
               .append("' fill='#fff' font-family='Inter,Segoe UI,sans-serif' font-weight='700' pointer-events='none'>")
               .append(esc(label)).append("</text></g>\n");
        }
        svg.append("</g></svg>");
        return svg.toString();
    }

    private static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("'", "&#39;").replace("\"", "&quot;");
    }

    private static final String CSS = """
            :root{--bg:#070d18;--panel:#0f1829;--panel2:#142136;--line:#22324d;--text:#e7eefc;--muted:#8ea3c4;--gold:#ffd600}
            *{box-sizing:border-box}
            body{margin:0;background:radial-gradient(1200px 700px at 20% -10%,#18284a 0%,var(--bg) 55%);color:var(--text);font-family:Inter,Segoe UI,system-ui,sans-serif}
            .topbar{display:flex;justify-content:space-between;align-items:center;gap:20px;padding:18px 26px;border-bottom:1px solid var(--line);background:rgba(9,14,26,.82);backdrop-filter:blur(8px);position:sticky;top:0;z-index:5}
            .brand{display:flex;align-items:center;gap:14px}
            .logo{font-size:30px;filter:drop-shadow(0 0 12px rgba(255,214,0,.35))}
            h1{margin:0;font-size:21px;letter-spacing:.3px}
            .subtitle{color:var(--muted);font-size:13px;margin-top:2px}
            .stats{display:flex;gap:10px;flex-wrap:wrap}
            .stat{background:var(--panel);border:1px solid var(--line);border-radius:12px;padding:8px 14px;min-width:110px}
            .stat span{display:block;color:var(--muted);font-size:11px;text-transform:uppercase;letter-spacing:.08em}
            .stat b{font-size:15px}
            main{display:grid;grid-template-columns:minmax(0,1fr) 310px;gap:18px;padding:18px 22px 26px;max-width:1600px;margin:0 auto}
            @media(max-width:980px){main{grid-template-columns:1fr}.topbar{align-items:flex-start;flex-direction:column}}
            .canvas-card,.sidebar{background:linear-gradient(180deg,var(--panel),#0b1322);border:1px solid var(--line);border-radius:16px;box-shadow:0 18px 40px rgba(0,0,0,.28)}
            .canvas-card{overflow:hidden}
            .toolbar{display:flex;align-items:center;gap:10px;padding:12px 14px;border-bottom:1px solid var(--line);background:rgba(20,33,54,.6)}
            .tabs{display:flex;background:#0a1120;border:1px solid var(--line);border-radius:10px;padding:3px;gap:3px}
            .tab{border:0;background:transparent;color:var(--muted);padding:7px 14px;border-radius:8px;cursor:pointer;font-weight:700}
            .tab.active{background:var(--gold);color:#111}
            #search{flex:1;min-width:120px;background:#0a1120;border:1px solid var(--line);border-radius:10px;padding:9px 12px;color:var(--text);outline:none}
            #search:focus{border-color:#4d7cff}
            .btn{border:1px solid var(--line);background:#16243c;color:var(--text);border-radius:10px;padding:9px 13px;cursor:pointer;font-weight:600}
            .btn:hover{background:#1e3151}
            .floor-wrap{display:none;background:#0b1220}
            .floor-wrap.active{display:block}
            .map-svg{display:block;width:100%;height:min(76vh,860px);cursor:grab;user-select:none;touch-action:none}
            .map-svg.dragging{cursor:grabbing}
            .room rect{transition:filter .12s ease,opacity .12s ease}
            .room:hover rect{filter:brightness(1.18) saturate(1.12)}
            .room.start rect{filter:drop-shadow(0 0 8px rgba(255,214,0,.55))}
            .room.dim{opacity:.16}
            .room.highlight rect{stroke:#fff;stroke-width:3}
            .hint{padding:9px 14px;color:var(--muted);font-size:12px;border-top:1px solid var(--line);background:#0a1120}
            .sidebar{padding:16px;max-height:calc(100vh - 130px);overflow:auto;position:sticky;top:92px}
            @media(max-width:980px){.sidebar{position:static;max-height:none}}
            .side-title{font-size:12px;text-transform:uppercase;letter-spacing:.12em;color:var(--muted);margin:4px 0 10px}
            .legend-grid{display:grid;grid-template-columns:1fr;gap:4px;margin-bottom:18px}
            .legend-item{display:flex;align-items:center;gap:8px;width:100%;background:transparent;border:1px solid transparent;color:var(--text);padding:5px 7px;border-radius:8px;cursor:pointer;text-align:left;font-size:13px}
            .legend-item:hover{background:#16243c}
            .legend-item.active{border-color:#4d7cff;background:#16243c}
            .swatch{width:12px;height:12px;border-radius:4px;flex:0 0 auto;box-shadow:0 0 0 1px rgba(255,255,255,.12) inset}
            .legend-name{flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
            .legend-count{color:var(--muted);font-variant-numeric:tabular-nums}
            .tips{color:var(--muted);font-size:12.5px;line-height:1.9}
            .dot{display:inline-block;width:10px;height:10px;border-radius:3px;margin-right:6px;vertical-align:middle}
            .dot.start{background:#2E7D32;border:2px solid var(--gold)}
            .dot.big{background:#D4A574;border:1px solid #fff}
            """;

    private static final String JS = """
            (() => {
              const wraps = [...document.querySelectorAll('.floor-wrap')];
              const tabs = [...document.querySelectorAll('.tab')];
              const legend = [...document.querySelectorAll('.legend-item')];
              const search = document.getElementById('search');
              let activeFloor = 0;
              const states = new Map();
              let activeType = null;

              function initViewer(svg) {
                const vb = svg.viewBox.baseVal;
                const st = {x: vb.x, y: vb.y, w: vb.width, h: vb.height, drag: null};
                states.set(svg, st);
                const apply = () => svg.setAttribute('viewBox', `${st.x} ${st.y} ${st.w} ${st.h}`);
                svg.addEventListener('wheel', (ev) => {
                  ev.preventDefault();
                  const rect = svg.getBoundingClientRect();
                  const p = svg.createSVGPoint();
                  p.x = ev.clientX; p.y = ev.clientY;
                  const sp = p.matrixTransform(svg.getScreenCTM().inverse());
                  const factor = ev.deltaY < 0 ? 0.88 : 1.14;
                  const nw = Math.min(st.w * 4, Math.max(st.w / 4, st.w * factor));
                  const nh = Math.min(st.h * 4, Math.max(st.h / 4, st.h * factor));
                  st.x = sp.x - (sp.x - st.x) * (nw / st.w);
                  st.y = sp.y - (sp.y - st.y) * (nh / st.h);
                  st.w = nw; st.h = nh;
                  apply();
                }, {passive:false});
                svg.addEventListener('pointerdown', (ev) => {
                  st.drag = {x: ev.clientX, y: ev.clientY, vx: st.x, vy: st.y};
                  svg.classList.add('dragging');
                  svg.setPointerCapture(ev.pointerId);
                });
                svg.addEventListener('pointermove', (ev) => {
                  if (!st.drag) return;
                  const rect = svg.getBoundingClientRect();
                  const sx = st.w / rect.width, sy = st.h / rect.height;
                  st.x = st.drag.vx - (ev.clientX - st.drag.x) * sx;
                  st.y = st.drag.vy - (ev.clientY - st.drag.y) * sy;
                  apply();
                });
                const end = () => { st.drag = null; svg.classList.remove('dragging'); };
                svg.addEventListener('pointerup', end);
                svg.addEventListener('pointercancel', end);
                svg.addEventListener('dblclick', () => resetView(svg));
              }
              function resetView(svg) {
                const st = states.get(svg);
                if (!st) return;
                const vb = svg.getAttribute('data-orig-vb');
                if (!vb) return;
                const p = vb.split(' ').map(Number);
                st.x = p[0]; st.y = p[1]; st.w = p[2]; st.h = p[3];
                svg.setAttribute('viewBox', vb);
              }
              document.querySelectorAll('.map-svg').forEach(svg => {
                svg.setAttribute('data-orig-vb', svg.getAttribute('viewBox'));
                initViewer(svg);
              });
              function activeSvg() {
                const w = wraps[activeFloor];
                return w ? w.querySelector('.map-svg') : null;
              }
              function setFloor(n) {
                activeFloor = n;
                wraps.forEach((w, i) => w.classList.toggle('active', i === n));
                tabs.forEach((t, i) => t.classList.toggle('active', i === n));
                refresh();
              }
              tabs.forEach((t, i) => t.addEventListener('click', () => setFloor(i)));
              document.getElementById('reset-view').addEventListener('click', () => {
                const svg = activeSvg();
                if (svg) resetView(svg);
              });
              function refresh() {
                const svg = activeSvg();
                if (!svg) return;
                const q = (search.value || '').trim().toLowerCase();
                svg.querySelectorAll('.room').forEach(el => {
                  const type = el.getAttribute('data-type');
                  const name = el.getAttribute('data-name') || '';
                  const matchQuery = !q || name.includes(q);
                  const matchType = !activeType || type === activeType;
                  const show = matchQuery && matchType;
                  el.classList.toggle('dim', !show);
                  el.classList.toggle('highlight', !!activeType && matchType);
                });
              }
              search.addEventListener('input', refresh);
              legend.forEach(btn => btn.addEventListener('click', () => {
                const t = btn.getAttribute('data-type');
                activeType = activeType === t ? null : t;
                legend.forEach(b => b.classList.toggle('active', b.getAttribute('data-type') === activeType));
                refresh();
              }));
            })();
            """;

    public static void main(String[] args) {
        long seed = 0;
        String output = "dungeon_viz.html";
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-o") && i + 1 < args.length) output = args[i + 1];
            else if (args[i].equals("-s") && i + 1 < args.length) seed = Long.parseLong(args[i + 1]);
            else if (seed == 0 && Character.isDigit(args[i].charAt(0))) seed = Long.parseLong(args[i]);
        }
        int attempts = 0;
        DungeonFailureLog.reset();
        while (true) {
            attempts++;
            DungeonGenerator.DungeonResult result = DungeonGenerator.generateDungeon(seed);
            if (result != null) {
                try {
                    renderToHtml(result.adj, result.labels, result.p4Adj, result.topLabels,
                            result.startPoint, DungeonGenerator.getLastSeed(), result.roomRotations, output);
                    System.out.println("Donjon genere avec la seed " + DungeonGenerator.getLastSeed() + " (tentative " + attempts + ")");
                    System.out.println("Salles: " + result.labels.size());
                    System.out.println("Visualisation: " + Path.of(output).toAbsolutePath());
                    List<String> probs = DungeonGenerator.validateStructure(result.labels, result.adj, "ETAGE 0");
                    if (result.topLabels != null && result.p4Adj != null) {
                        probs.addAll(DungeonGenerator.validateStructure(result.topLabels, result.p4Adj, "ETAGE 1"));
                    }
                    if (probs.isEmpty()) System.out.println("Validation structure : OK, 0 incoherence");
                    else {
                        System.out.println("Validation structure : " + probs.size() + " incoherence(s) !");
                        for (String p : probs) System.out.println("  - " + p);
                    }
                    DungeonFailureLog.printSummary("resume ouvrir_donjon");
                } catch (IOException e) {
                    System.err.println("Erreur ecriture: " + e.getMessage());
                }
                break;
            }
            if (seed != 0) {
                System.out.println("Seed " + seed + " invalide, essai avec seed aleatoire");
                seed = 0;
            }
        }
    }
}
