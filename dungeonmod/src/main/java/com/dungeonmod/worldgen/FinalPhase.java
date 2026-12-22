package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.FinWallEntry;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Shape;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.RoomType.Size3D;

import java.util.*;

/**
 * P5 / zone secrète de la Salle Fin.
 *
 * S'accroche aléatoirement sur n'importe quel couloir de caverne (C1/C2/C3),
 * sur les deux étages : P1/P2, le chemin Bibliothèque→Hub, le chemin
 * Chapelle/Crypte, etc. Le couloir choisi devient une intersection et un mur
 * secret cache une petite zone de type P1 :
 *   - un petit arbre de couloirs de caverne avec quelques salles monstre
 *     (M1/M3) et une salle loot (Loot1) ;
 *   - au bout du tronc, la salle finale en deux moitiés Fin1 puis Fin2
 *     (2×1×4 chacune, posées bout à bout dans le bon sens).
 * Le mur est construit côté monde par DungeonPlacer (openFinSecret pour la quête).
 */
final class FinalPhase {
    private FinalPhase() {}

    private static final int TRUNK_CELLS = 5;

    static boolean placeFinSecret(Map<Point, Set<Point>> adj0, Map<Point, RoomType> labels0,
                                  Map<Point, Set<Point>> adj1, Map<Point, RoomType> labels1,
                                  Set<Point> blocked0, Set<Point> blocked1, Random rng,
                                  Map<Point, Integer> rotationsOut,
                                  List<FinWallEntry> finWallsOut) {
        List<Point> candidates = new ArrayList<>();
        for (var e : labels0.entrySet()) {
            RoomType t = e.getValue();
            if ((t == RoomType.C1 || t == RoomType.C2 || t == RoomType.C3)
                    && isStraightCorridor(e.getKey(), adj0)) {
                candidates.add(e.getKey());
            }
        }
        if (labels1 != null && adj1 != null) {
            for (var e : labels1.entrySet()) {
                RoomType t = e.getValue();
                if ((t == RoomType.C1 || t == RoomType.C2 || t == RoomType.C3)
                        && isStraightCorridor(e.getKey(), adj1)) {
                    candidates.add(e.getKey());
                }
            }
        }
        Collections.shuffle(candidates, rng);
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        for (Point p : candidates) {
            boolean level1 = p.level() != 0;
            Map<Point, Set<Point>> baseAdj = level1 ? adj1 : adj0;
            Map<Point, RoomType> labels = level1 ? labels1 : labels0;
            Set<Point> blocked = level1 ? blocked1 : blocked0;
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, rng);
            for (int ai : order) {
                for (int attempt = 0; attempt < 8; attempt++) {
                    if (tryBuildZone(p, ai, baseAdj, labels, blocked, rng,
                            rotationsOut, finWallsOut)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isStraightCorridor(Point p, Map<Point, Set<Point>> adj) {
        Set<Point> nb = adj.getOrDefault(p, Set.of());
        if (nb.size() != 2) return false;
        Iterator<Point> it = nb.iterator();
        Point a = it.next(), b = it.next();
        return a.x() == b.x() || a.y() == b.y();
    }

    private static boolean tryBuildZone(Point p, int ai, Map<Point, Set<Point>> baseAdj,
                                        Map<Point, RoomType> labels, Set<Point> planarBlocked,
                                        Random rng, Map<Point, Integer> rotationsOut,
                                        List<FinWallEntry> finWallsOut) {
        int level = p.level();
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        Point s1 = p.move(dirs[ai][0], dirs[ai][1]);
        Map<Point, Set<Point>> extra = new HashMap<>();
        Set<Point> treeCells = new HashSet<>();
        if (!cellOnlyTouches(s1, p, planarBlocked, treeCells, extra)) { DungeonGenerator.fail("P5:s1"); return false; }
        treeCells.add(s1);
        addExtra(extra, p, s1);

        int nearestMonster = nearestDistance(p, baseAdj, labels, false);
        int nearestOgre = level == 0 ? nearestDistance(p, baseAdj, labels, true) : Integer.MAX_VALUE;

        // Tronc : 5 cellules (s1 inclus), avec virages pour rester sous la limite colinéaire.
        List<Point> trunk = new ArrayList<>();
        trunk.add(s1);
        Point prev = p, cur = s1;
        int curDir = ai;
        for (int i = 1; i < TRUNK_CELLS; i++) {
            List<Integer> ds = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            int prefer = curDir;
            ds.sort((a, b) -> Integer.compare(b == prefer ? 0 : 1, a == prefer ? 0 : 1));
            if (rng.nextFloat() < 0.25f) Collections.shuffle(ds, rng);
            boolean added = false;
            for (int di : ds) {
                if ((di + 2) % 4 == direction(prev, cur)) continue;
                Point next = cur.move(dirs[di][0], dirs[di][1]);
                if (!cellOnlyTouches(next, cur, planarBlocked, treeCells, extra)) continue;
                if (colinearRunCombined(baseAdj, extra, cur, next) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                treeCells.add(next);
                addExtra(extra, cur, next);
                trunk.add(next);
                prev = cur; cur = next; curDir = di;
                added = true;
                break;
            }
            if (!added) { DungeonGenerator.fail("P5:trunk"); return false; }
        }
        Point trunkEnd = trunk.get(TRUNK_CELLS - 1);

        // Fin1 + Fin2 au bout du tronc.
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
            if (canPlaceFinFootprint(trunkEnd, o1.entrance(), f1, f2, planarBlocked, treeCells, extra)) {
                finOrient = o1; anchor2 = a2; fp1 = f1; fp2 = f2;
                break;
            }
        }
        if (finOrient == null) { DungeonGenerator.fail("P5:finRooms"); return false; }
        Set<Point> finCells = new HashSet<>(fp1);
        finCells.addAll(fp2);

        // 4 branches (1 ou 2 cellules) sur les 4 premiers noeuds du tronc.
        List<Point> branchRoots = new ArrayList<>(trunk.subList(0, TRUNK_CELLS - 1));
        Collections.shuffle(branchRoots, rng);
        List<Point> leaves = new ArrayList<>();
        List<Point> allTreeCells = new ArrayList<>(treeCells);
        for (Point root : branchRoots) {
            List<Integer> ds = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(ds, rng);
            boolean placed = false;
            for (int di : ds) {
                Point leaf = root.move(dirs[di][0], dirs[di][1]);
                if (finCells.contains(leaf)) continue;
                if (!cellOnlyTouches(leaf, root, planarBlocked, treeCells, extra)) continue;
                if (colinearRunCombined(baseAdj, extra, root, leaf) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                treeCells.add(leaf);
                addExtra(extra, root, leaf);
                leaves.add(leaf);
                placed = true;
                if (rng.nextBoolean()) {
                    Point leaf2 = leaf.move(dirs[di][0], dirs[di][1]);
                    if (!finCells.contains(leaf2)
                            && cellOnlyTouches(leaf2, leaf, planarBlocked, treeCells, extra)
                            && colinearRunCombined(baseAdj, extra, leaf, leaf2) <= DungeonGenerator.MAX_COLINEAR_RUN) {
                        treeCells.add(leaf2);
                        addExtra(extra, leaf, leaf2);
                        leaves.remove(leaf);
                        leaves.add(leaf2);
                    }
                }
                break;
            }
            if (!placed) { DungeonGenerator.fail("P5:branch"); return false; }
        }
        if (leaves.size() != 4) { DungeonGenerator.fail("P5:leaves"); return false; }

        // Verifie l'espacement des futurs monstres avec les monstres existants
        // et l'Ogre (sur l'etage 0).
        // Distance dans l'arbre P5 depuis p (BFS local).
        Map<Point, Integer> dTree = treeDistancesFromP(p, extra, treeCells);

        Collections.shuffle(leaves, rng);
        Point lootLeaf = leaves.get(0);
        List<Point> mobLeaves = new ArrayList<>(leaves.subList(1, 4));
        for (Point leaf : mobLeaves) {
            int depth = dTree.getOrDefault(leaf, 99);
            if (nearestMonster < Integer.MAX_VALUE
                    && nearestMonster + depth < DungeonGenerator.MONSTER_MIN_DIST) { DungeonGenerator.fail("P5:spacingM"); return false; }
            if (level == 0 && nearestOgre < Integer.MAX_VALUE
                    && nearestOgre + depth < DungeonGenerator.OGRE_MIN_MONSTER_DIST) { DungeonGenerator.fail("P5:spacingO"); return false; }
        }
        for (int i = 0; i < mobLeaves.size(); i++) {
            for (int j = i + 1; j < mobLeaves.size(); j++) {
                if (treeDistance(mobLeaves.get(i), mobLeaves.get(j), extra) < DungeonGenerator.MONSTER_MIN_DIST) {
                    DungeonGenerator.fail("P5:spacingPair");
                    return false;
                }
            }
        }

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
        labels.put(p, RoomType.I3);
        labels.put(lootLeaf, RoomType.LOOT_1);
        labels.put(mobLeaves.get(0), RoomType.MONSTER_1);
        labels.put(mobLeaves.get(1), RoomType.MONSTER_3);
        labels.put(mobLeaves.get(2), (rng.nextBoolean() ? RoomType.MONSTER_1 : RoomType.MONSTER_3));

        Set<Point> special = new HashSet<>();
        special.add(lootLeaf);
        special.addAll(mobLeaves);
        for (Point c : treeCells) {
            if (special.contains(c)) continue;
            Set<Point> nbs = combinedNeighbors(c, baseAdj, extra);
            Shape sh = DungeonLabels.shapeOf(nbs);
            labels.put(c, DungeonLabels.shapeLabel(sh, Theme.P12, rng));
        }
        // Note : extra est deja injecte dans baseAdj ; les shapes ci-dessus ont
        // ete calculees avec extra, equivalent.
        labels.put(finOrient.anchor(), RoomType.FIN_1);
        labels.put(anchor2, RoomType.FIN_2);
        rotationsOut.put(finOrient.anchor(), finOrient.rotation());
        rotationsOut.put(anchor2, finOrient.rotation());
        finWallsOut.add(new FinWallEntry(p.x(), p.y(), ai, level));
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

    private static Set<Point> combinedNeighbors(Point c, Map<Point, Set<Point>> base,
                                                Map<Point, Set<Point>> extra) {
        Set<Point> out = new HashSet<>(base.getOrDefault(c, Set.of()));
        out.addAll(extra.getOrDefault(c, Set.of()));
        return out;
    }

    private static boolean hasEdge(Point a, Point b, Map<Point, Set<Point>> base,
                                   Map<Point, Set<Point>> extra) {
        return base.getOrDefault(a, Set.of()).contains(b) || extra.getOrDefault(a, Set.of()).contains(b);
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

    /** Cellule libre (les salles existantes voisines sont tolérées comme ailleurs dans l'algo). */
    private static boolean cellOnlyTouches(Point cell, Point allowedParent, Set<Point> planarBlocked,
                                           Set<Point> treeCells, Map<Point, Set<Point>> extra) {
        if (cell.isOutOfBounds()) return false;
        if (planarBlocked.contains(cell.atLevel(0))) return false;
        if (treeCells.contains(cell) || extra.containsKey(cell)) return false;
        return true;
    }

    private static boolean canPlaceFinFootprint(Point parent, Point entrance,
                                                List<Point> fp1, List<Point> fp2,
                                                Set<Point> planarBlocked, Set<Point> treeCells,
                                                Map<Point, Set<Point>> extra) {
        Set<Point> fp = new HashSet<>(fp1);
        fp.addAll(fp2);
        if (fp.size() != fp1.size() + fp2.size()) return false;
        for (Point c : fp) {
            if (c.isOutOfBounds()) return false;
            if (planarBlocked.contains(c.atLevel(0))) return false;
            if (treeCells.contains(c)) return false;
            if (extra.containsKey(c)) return false;
        }
        // Seule l'empreinte doit etre libre ; les murs des salles voisines suffisent
        // (meme tolerance que pour les autres branches de l'algorithme).
        return true;
    }

    private static Map<Point, Integer> treeDistancesFromP(Point p, Map<Point, Set<Point>> extra,
                                                          Set<Point> treeCells) {
        Map<Point, Integer> dist = new HashMap<>();
        Deque<Point> q = new ArrayDeque<>();
        dist.put(p, 0); q.add(p);
        while (!q.isEmpty()) {
            Point c = q.poll();
            int dc = dist.get(c);
            for (Point nb : extra.getOrDefault(c, Set.of())) {
                if (nb.equals(p)) continue;
                if (!treeCells.contains(nb)) continue;
                if (dist.containsKey(nb)) continue;
                dist.put(nb, dc + 1);
                q.add(nb);
            }
        }
        return dist;
    }

    /** Distance dans l'arbre P5 entre deux cellules (chemin par p si besoin). */
    private static int treeDistance(Point a, Point b, Map<Point, Set<Point>> extra) {
        Map<Point, Integer> d = new HashMap<>();
        Deque<Point> q = new ArrayDeque<>();
        d.put(a, 0); q.add(a);
        while (!q.isEmpty()) {
            Point c = q.poll();
            if (c.equals(b)) return d.get(c);
            int dc = d.get(c);
            for (Point nb : extra.getOrDefault(c, Set.of())) {
                if (d.containsKey(nb)) continue;
                d.put(nb, dc + 1); q.add(nb);
            }
        }
        return Integer.MAX_VALUE;
    }

    /** Distance BFS dans le graphe existant entre p et le monstre/Ogre le plus proche. */
    private static int nearestDistance(Point p, Map<Point, Set<Point>> base,
                                       Map<Point, RoomType> labels, boolean ogre) {
        if (labels == null || base == null) return Integer.MAX_VALUE;
        Map<Point, Integer> d = new HashMap<>();
        Deque<Point> q = new ArrayDeque<>();
        d.put(p, 0); q.add(p);
        while (!q.isEmpty()) {
            Point c = q.poll();
            int dc = d.get(c);
            RoomType t = labels.get(c);
            if (c != p && t != null) {
                if (ogre && t == RoomType.OGRE) return dc;
                if (!ogre && t.isMonster()) return dc;
            }
            for (Point nb : base.getOrDefault(c, Set.of())) {
                if (d.containsKey(nb)) continue;
                d.put(nb, dc + 1); q.add(nb);
            }
        }
        return Integer.MAX_VALUE;
    }
}
