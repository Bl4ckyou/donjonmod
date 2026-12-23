package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.FinWallEntry;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Shape;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.RoomType.Size3D;

import java.util.*;

/**
 * P5 / passage secret vers la Salle Fin.
 *
 * S'accroche sur n'importe quelle salle de caverne ouverte a une nouvelle
 * direction : couloir (C1/C2/C3), virage (I2) ou intersection a 3 branches (I3).
 * Cote graphe, la cellule support recoit une branche supplementaire et devient
 * donc I3 (depuis C/I2) ou I4 (depuis I3). Cote monde, la salle est d'abord posee
 * dans sa variante FERMEE (son type d'origine), puis la quete la remplace par
 * l'intersection ouverte (openFinSecret) : pas de mur a percer.
 *
 * La zone cachee derriere le passage est volontairement minimale : un tout petit
 * chemin de caverne (2 cellules) qui mene directement a Fin1 puis Fin2.
 */
final class FinalPhase {
    private FinalPhase() {}

    static final int PATH_CELLS = 2;

    static boolean placeFinSecret(Map<Point, Set<Point>> adj0, Map<Point, RoomType> labels0,
                                  Map<Point, Set<Point>> adj1, Map<Point, RoomType> labels1,
                                  Set<Point> blocked0, Set<Point> blocked1, Random rng,
                                  Map<Point, Integer> rotationsOut,
                                  List<FinWallEntry> finWallsOut,
                                  Set<Point> finZoneCellsOut) {
        List<Point> candidates = new ArrayList<>();
        for (var e : labels0.entrySet()) {
            if (isCaveAttach(e.getValue())) candidates.add(e.getKey());
        }
        if (labels1 != null && adj1 != null) {
            for (var e : labels1.entrySet()) {
                if (isCaveAttach(e.getValue())) candidates.add(e.getKey());
            }
        }
        Collections.shuffle(candidates, rng);
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        for (Point p : candidates) {
            boolean level1 = p.level() != 0;
            Map<Point, Set<Point>> baseAdj = level1 ? adj1 : adj0;
            Map<Point, RoomType> labels = level1 ? labels1 : labels0;
            Set<Point> blocked = level1 ? blocked1 : blocked0;
            if (baseAdj == null || labels == null) continue;
            // Ne jamais accrocher le passage secret sur le couloir d'approche du
            // Temple (virage cave deg 2 exige entre PorteDonjon et Temple) : le
            // transformer en I3 casserait cette topologie et la validation P4.
            if (touchesTempleFootprint(p, baseAdj, labels, rotationsOut)) continue;
            List<Integer> validDirs = new ArrayList<>(4);
            for (int ai = 0; ai < 4; ai++) {
                Point s1 = p.move(dirs[ai][0], dirs[ai][1]);
                if (s1.isOutOfBounds() || blocked.contains(s1.atLevel(0))) continue;
                if (DungeonConstraints.colinearRunAfterEdge(p, s1, baseAdj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                validDirs.add(ai);
            }
            Collections.shuffle(validDirs, rng);
            for (int ai : validDirs) {
                for (int attempt = 0; attempt < 8; attempt++) {
                    if (tryBuildZone(p, ai, baseAdj, labels, blocked, rng,
                            rotationsOut, finWallsOut, finZoneCellsOut)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }


    /** Vrai si la cellule p touche l'empreinte du Temple (dont l'entree peut etre non etiquetee). */
    private static boolean touchesTempleFootprint(Point p, Map<Point, Set<Point>> adj,
                                                  Map<Point, RoomType> labels,
                                                  Map<Point, Integer> rotationsOut) {
        Point anchor = null;
        for (var e : labels.entrySet()) {
            if (e.getValue() == RoomType.TEMPLE) { anchor = e.getKey(); break; }
        }
        if (anchor == null) return false;
        int rot = rotationsOut != null ? rotationsOut.getOrDefault(anchor, 0) : 0;
        Set<Point> nbs = adj.getOrDefault(p, Set.of());
        for (Point fp : DungeonRoomPlacement.footprint(anchor, RoomType.TEMPLE.size, rot)) {
            if (nbs.contains(fp)) return true;
        }
        return false;
    }

    private static boolean isCaveAttach(RoomType t) {
        return t == RoomType.C1 || t == RoomType.C2 || t == RoomType.C3
                || t == RoomType.I2 || t == RoomType.I3;
    }

    private static boolean tryBuildZone(Point p, int ai, Map<Point, Set<Point>> baseAdj,
                                        Map<Point, RoomType> labels, Set<Point> planarBlocked,
                                        Random rng, Map<Point, Integer> rotationsOut,
                                        List<FinWallEntry> finWallsOut,
                                        Set<Point> finZoneCellsOut) {
        int level = p.level();
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        Point s1 = p.move(dirs[ai][0], dirs[ai][1]);
        Map<Point, Set<Point>> extra = new HashMap<>();
        Set<Point> treeCells = new HashSet<>();
        if (!cellOnlyTouches(s1, planarBlocked, treeCells, extra)) return false;
        treeCells.add(s1);
        addExtra(extra, p, s1);

        // Petit chemin : PATH_CELLS cellules (s1 inclus), avec eventuel virage.
        List<Point> path = new ArrayList<>();
        path.add(s1);
        Point prev = p, cur = s1;
        int curDir = ai;
        for (int i = 1; i < PATH_CELLS; i++) {
            List<Integer> ds = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            int prefer = curDir;
            ds.sort((a, b) -> Integer.compare(b == prefer ? 0 : 1, a == prefer ? 0 : 1));
            boolean added = false;
            for (int di : ds) {
                if ((di + 2) % 4 == direction(prev, cur)) continue;
                Point next = cur.move(dirs[di][0], dirs[di][1]);
                if (!cellOnlyTouches(next, planarBlocked, treeCells, extra)) continue;
                if (colinearRunCombined(baseAdj, extra, cur, next) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                treeCells.add(next);
                addExtra(extra, cur, next);
                path.add(next);
                prev = cur; cur = next; curDir = di;
                added = true;
                break;
            }
            if (!added) return false;
        }
        Point trunkEnd = path.get(PATH_CELLS - 1);

        // Fin1 + Fin2 au bout du petit chemin.
        Size3D finSize = RoomType.FIN_1.size;
        List<Integer> finDirs = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
        Collections.shuffle(finDirs, rng);
        DungeonRoomPlacement.Oriented finOrient = null;
        Point anchor2 = null;
        List<Point> fp1 = null, fp2 = null;
        for (int di : finDirs) {
            DungeonRoomPlacement.Oriented o1 = DungeonRoomPlacement.orientFromParent(
                    trunkEnd, di, finSize, 3, 0, 0);
            Point a2 = DungeonRoomPlacement.nextAlongLocalZ(o1.anchor(), finSize, o1.rotation());
            List<Point> f1 = DungeonRoomPlacement.footprint(o1.anchor(), finSize, o1.rotation());
            List<Point> f2 = DungeonRoomPlacement.footprint(a2, finSize, o1.rotation());
            if (canPlaceFinFootprint(o1.entrance(), f1, f2, planarBlocked, treeCells, extra)) {
                finOrient = o1; anchor2 = a2; fp1 = f1; fp2 = f2;
                break;
            }
        }
        if (finOrient == null) return false;

        // Commit : aretes, empreintes Fin1/Fin2, labels, rotations.
        for (var e : extra.entrySet()) {
            baseAdj.computeIfAbsent(e.getKey(), k -> new HashSet<>()).addAll(e.getValue());
            for (Point nb : e.getValue()) {
                baseAdj.computeIfAbsent(nb, k -> new HashSet<>()).add(e.getKey());
            }
        }
        DungeonRoomPlacement.meshFootprintOnLayer(baseAdj, finOrient.anchor(), finSize, finOrient.rotation());
        DungeonRoomPlacement.meshFootprintOnLayer(baseAdj, anchor2, finSize, finOrient.rotation());
        DungeonRoomPlacement.connect(baseAdj, trunkEnd, finOrient.entrance());
        DungeonRoomPlacement.connectAdjacentFootprints(baseAdj, fp1, fp2);

        RoomType preType = labels.get(p);
        RoomType postType = preType == RoomType.I3 ? RoomType.I4 : RoomType.I3;
        labels.put(p, postType);
        for (Point c : treeCells) {
            Shape sh = DungeonLabels.shapeOf(baseAdj.getOrDefault(c, Set.of()));
            labels.put(c, DungeonLabels.shapeLabel(sh, Theme.P12, rng));
        }
        labels.put(finOrient.anchor(), RoomType.FIN_1);
        labels.put(anchor2, RoomType.FIN_2);
        rotationsOut.put(finOrient.anchor(), finOrient.rotation());
        rotationsOut.put(anchor2, finOrient.rotation());
        finWallsOut.add(new FinWallEntry(p.x(), p.y(), ai, level, preType.id));
        if (finZoneCellsOut != null) {
            finZoneCellsOut.addAll(treeCells);
            finZoneCellsOut.add(finOrient.anchor());
            finZoneCellsOut.add(anchor2);
        }
        return true;
    }

    private static int direction(Point from, Point to) {
        int dx = to.x() - from.x(), dy = to.y() - from.y();
        if (dx == 1) return 0;
        if (dx == -1) return 2;
        if (dy == 1) return 1;
        return 3;
    }

    private static void addExtra(Map<Point, Set<Point>> extra, Point a, Point b) {
        extra.computeIfAbsent(a, k -> new HashSet<>()).add(b);
        extra.computeIfAbsent(b, k -> new HashSet<>()).add(a);
    }

    private static int colinearRunCombined(Map<Point, Set<Point>> base, Map<Point, Set<Point>> extra,
                                           Point from, Point to) {
        int dx = to.x() - from.x(), dy = to.y() - from.y();
        if (Math.abs(dx) + Math.abs(dy) != 1) return Integer.MAX_VALUE;
        int back = 0;
        Point cur = from;
        while (back < 16) {
            Point prev = cur.move(-dx, -dy);
            if (!hasEdge(cur, prev, base, extra)) break;
            back++; cur = prev;
        }
        int forward = 0;
        cur = to;
        while (forward < 16) {
            Point next = cur.move(dx, dy);
            if (!hasEdge(cur, next, base, extra)) break;
            forward++; cur = next;
        }
        return back + 1 + forward;
    }

    private static boolean hasEdge(Point a, Point b, Map<Point, Set<Point>> base,
                                   Map<Point, Set<Point>> extra) {
        return base.getOrDefault(a, Set.of()).contains(b) || extra.getOrDefault(a, Set.of()).contains(b);
    }

    /** Cellule libre (les salles existantes voisines sont tolérées comme ailleurs dans l'algo). */
    private static boolean cellOnlyTouches(Point cell, Set<Point> planarBlocked,
                                           Set<Point> treeCells, Map<Point, Set<Point>> extra) {
        if (cell.isOutOfBounds()) return false;
        if (planarBlocked.contains(cell.atLevel(0))) return false;
        if (treeCells.contains(cell) || extra.containsKey(cell)) return false;
        return true;
    }

    private static boolean canPlaceFinFootprint(Point entrance,
                                                List<Point> fp1, List<Point> fp2,
                                                Set<Point> planarBlocked, Set<Point> treeCells,
                                                Map<Point, Set<Point>> extra) {
        Set<Point> fp = new HashSet<>(fp1);
        fp.addAll(fp2);
        if (fp.size() != fp1.size() + fp2.size()) return false;
        if (!fp.contains(entrance)) return false;
        for (Point c : fp) {
            if (c.isOutOfBounds()) return false;
            if (planarBlocked.contains(c.atLevel(0))) return false;
            if (treeCells.contains(c)) return false;
            if (extra.containsKey(c)) return false;
        }
        return true;
    }
}
