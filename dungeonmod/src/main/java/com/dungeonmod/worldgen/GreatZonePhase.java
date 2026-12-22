package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Shape;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.DungeonGenerator.TreeResult;

import java.util.*;

final class GreatZonePhase {
    private GreatZonePhase() {}

    private static void removeNodesClean(Map<Point, Set<Point>> adj, Collection<Point> nodes) {
        for (Point n : nodes) {
            Set<Point> ns = adj.remove(n);
            if (ns != null) for (Point nb : ns) { Set<Point> back = adj.get(nb); if (back != null) back.remove(n); }
        }
    }

    /** Empreintes des salles multi-cellules deja posees (ex. Centrale 2x2). */
    private static Set<Point> multiCellFootprintBlocked(DungeonLabelState labelState) {
        Set<Point> blocked = new HashSet<>();
        for (var e : labelState.specials().entrySet()) {
            RoomType rt = e.getValue();
            if (rt != null && rt.size.cells() > 1) {
                blocked.addAll(DungeonRoomPlacement.footprint(e.getKey(), rt.size));
            }
        }
        return blocked;
    }

    private static void growMiniTree(Point root, int pDir, Map<Point, Set<Point>> adj, Set<Point> occupied, Random rng) {
        DungeonPhase.growMiniTreeBounded(root, pDir, adj, occupied, rng);
    }

    private static void growSplitBranches(Point e, Map<Point, Set<Point>> adj, Set<Point> occupied, Random rng) {
        List<Integer> ad = new ArrayList<>();
        for (int d = 0; d < 4; d++) {
            Point n = e.move(DungeonGenerator.DIR_OFFSET[d]);
            if (!n.isOutOfBounds() && !occupied.contains(n)) {
                boolean isBack = adj.get(e).stream().anyMatch(nb -> nb.equals(n));
                if (!isBack) ad.add(d);
            }
        }
        Collections.shuffle(ad, rng);
        for (int b = 0; b < Math.min(2, ad.size()); b++) {
            int bDir = ad.get(b); Point bk = e.move(DungeonGenerator.DIR_OFFSET[bDir]);
            if (DungeonConstraints.colinearRunAfterEdge(e, bk, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
            DungeonTreeBuilder.addEdge(adj, occupied, e, bk);
            int bl = 3 + rng.nextInt(4); int cDir = bDir; Point c = bk;
            for (int s = 0; s < bl; s++) {
                boolean mustTurn = DungeonConstraints.colinearRunAfterEdge(c, c.move(DungeonGenerator.DIR_OFFSET[cDir]), adj) > DungeonGenerator.MAX_COLINEAR_RUN;
                if (mustTurn || rng.nextFloat() < 0.3f) cDir = (cDir + (rng.nextBoolean() ? 1 : 3)) % 4;
                Point nn = c.move(DungeonGenerator.DIR_OFFSET[cDir]);
                if (nn.isOutOfBounds() || occupied.contains(nn)) break;
                if (DungeonConstraints.colinearRunAfterEdge(c, nn, adj) > DungeonGenerator.MAX_COLINEAR_RUN) {
                    boolean ok = false;
                    for (int side : new int[]{1, 3}) {
                        int td = (cDir + side) % 4; Point cand = c.move(DungeonGenerator.DIR_OFFSET[td]);
                        if (cand.isOutOfBounds() || occupied.contains(cand)) continue;
                        if (DungeonConstraints.colinearRunAfterEdge(c, cand, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                        cDir = td; nn = cand; ok = true; break;
                    }
                    if (!ok) break;
                }
                DungeonTreeBuilder.addEdge(adj, occupied, c, nn); c = nn;
            }
        }
    }

    private static TreeResult generateTrunkTree(int targetMin, int targetMax, Point startPt, Set<Point> blocked, int maxI3, int maxI4, Random rng) {
        Map<Point, Set<Point>> adj = new HashMap<>();
        Set<Point> occupied = new HashSet<>(blocked != null ? blocked : new HashSet<>());
        Point start = startPt != null ? startPt : new Point(DungeonGenerator.GRID_SIZE / 2, DungeonGenerator.GRID_SIZE / 2);
        adj.put(start, new HashSet<>()); occupied.add(start);
        List<int[]> dirs = new ArrayList<>(Arrays.asList(DungeonGenerator.DIR_OFFSET));
        Collections.shuffle(dirs, rng);
        int dir = -1;
        for (int[] d : dirs) {
            Point target = start.move(d);
            if (!target.isOutOfBounds() && !occupied.contains(target)) {
                for (int i = 0; i < 4; i++) if (DungeonGenerator.DIR_OFFSET[i][0] == d[0] && DungeonGenerator.DIR_OFFSET[i][1] == d[1]) { dir = i; break; }
                break;
            }
        }
        if (dir < 0) { TreeResult tr = new TreeResult(); tr.startPoint = start; tr.startKey = start.key(); tr.startX = start.x(); tr.startY = start.y(); tr.adj = adj; return tr; }
        Point c = start.move(DungeonGenerator.DIR_OFFSET[dir]); DungeonTreeBuilder.addEdge(adj, occupied, start, c);
        List<Point> trunkCells = new ArrayList<>(); trunkCells.add(c);
        int trunkTarget = 8 + rng.nextInt(5);
        for (int t = 1; t < trunkTarget; t++) {
            int runIfStraight = DungeonConstraints.colinearRunAfterEdge(c, c.move(DungeonGenerator.DIR_OFFSET[dir]), adj);
            boolean forceTurn = runIfStraight > DungeonGenerator.MAX_COLINEAR_RUN;
            boolean maybeTurn = runIfStraight >= 2 && rng.nextFloat() < 0.35f;
            if (forceTurn || maybeTurn) dir = (dir + (rng.nextBoolean() ? 1 : 3)) % 4;
            Point n = c.move(DungeonGenerator.DIR_OFFSET[dir]);
            if (n.isOutOfBounds() || occupied.contains(n) || DungeonConstraints.colinearRunAfterEdge(c, n, adj) > DungeonGenerator.MAX_COLINEAR_RUN) {
                int od = dir; boolean found = false;
                for (int a = 0; a < 4; a++) {
                    int td = (od + a) % 4; Point cand = c.move(DungeonGenerator.DIR_OFFSET[td]);
                    if (cand.isOutOfBounds() || occupied.contains(cand)) continue;
                    if (DungeonConstraints.colinearRunAfterEdge(c, cand, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                    dir = td; n = cand; found = true; break;
                }
                if (!found) break;
            }
            DungeonTreeBuilder.addEdge(adj, occupied, c, n); trunkCells.add(n); c = n;
            if (t < trunkTarget - 1 && rng.nextFloat() < 0.5) { int pDir = (dir + (rng.nextBoolean() ? 1 : 3)) % 4; growMiniTree(n, pDir, adj, occupied, rng); }
        }
        Point endPoint = trunkCells.get(trunkCells.size() - 1); growSplitBranches(endPoint, adj, occupied, rng);
        int targetSize = targetMin + rng.nextInt(targetMax - targetMin + 1);
        int ci3 = 0, ci4 = 0;
        for (Set<Point> nb : adj.values()) { int d = nb.size(); if (d == 3) ci3++; else if (d == 4) ci4++; }
        while (adj.size() < targetSize) {
            List<Point[]> candidates = new ArrayList<>();
            for (Point node : adj.keySet()) {
                if (node.equals(start)) continue;
                int deg = adj.get(node).size(); if (deg >= 4) continue;
                if (deg == 2 && ci3 >= maxI3) continue;
                if (deg == 3 && ci4 >= maxI4) continue;
                for (int[] d : DungeonGenerator.DIR_OFFSET) {
                    Point next = node.move(d);
                    if (next.isOutOfBounds() || occupied.contains(next)) continue;
                    if (DungeonConstraints.colinearRunAfterEdge(node, next, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                    if (deg >= 2) {
                        boolean skip = false;
                        for (Point n1 : adj.get(node)) for (Point n2 : adj.get(node)) {
                            if (n1.equals(n2)) continue;
                            if (node.x() - n1.x() == n2.x() - node.x() && node.y() - n1.y() == n2.y() - node.y()) {
                                Set<Point> a1 = adj.get(n1), a2 = adj.get(n2);
                                if ((a1 != null && a1.size() >= 3) || (a2 != null && a2.size() >= 3)) { skip = true; break; }
                            }
                        }
                        if (skip) continue;
                    }
                    int w = trunkCells.contains(node) ? 3 : 1;
                    for (int wi = 0; wi < w; wi++) candidates.add(new Point[]{node, next});
                }
            }
            if (candidates.isEmpty()) break;
            Point[] choice = candidates.get(rng.nextInt(candidates.size()));
            DungeonTreeBuilder.addEdge(adj, occupied, choice[0], choice[1]);
            int nd = adj.get(choice[0]).size(); if (nd == 3) ci3++; else if (nd == 4) ci4++;
        }
        // (B) "pas de cul-droit" a la source, sur l'arbre P3 (BUMP, start protege).
        DungeonTreeBuilder.fixStraightLeavesBump(adj, occupied, Set.of(start));
        TreeResult tr = new TreeResult(); tr.startPoint = start; tr.startKey = start.key(); tr.startX = start.x(); tr.startY = start.y(); tr.adj = adj; return tr;
    }

    private static boolean isStraight(Point p1, Point p2) { return p1.x() == p2.x() || p1.y() == p2.y(); }

    /**
     * Accroche un composite (Prison centrale ou Intendant) sur un cul-de-sac
     * libre de l'arbre P3, à n'importe quel endroit du biome donjon.
     */
    private static boolean placeLeafComposite(Map<Point, Set<Point>> adj, List<Point> leaves,
                                              DungeonLabelState labelState, Random rng,
                                              DungeonCompositeRooms.Spec spec) {
        // Empreintes des salles multi-cellules deja posees (ex. Centrale 2x2) :
        // le composite ne doit pas empieter dessus meme si ces cellules ne sont
        // pas des noeuds d'adjacence.
        Set<Point> footprintBlocked = multiCellFootprintBlocked(labelState);
        List<Point> candidates = new ArrayList<>(leaves);
        Collections.shuffle(candidates, rng);
        for (Point pk : candidates) {
            if (labelState.hasSpecial(pk)) continue;
            Set<Point> nb = adj.get(pk);
            if (nb == null || nb.size() != 1) continue;
            Point parent = nb.iterator().next();
            int dx = pk.x() - parent.x(), dy = pk.y() - parent.y();
            if (!DungeonCompositeRooms.isPlacementFree(adj, pk, dx, dy, spec, Set.of(pk))) continue;
            DungeonCompositeRooms.Placement placement = DungeonCompositeRooms.plan(
                    adj, pk, dx, dy, spec, Set.of(pk));
            if (placement == null) continue;
            boolean overlap = false;
            for (Point cell : placement.occupiedCells()) {
                if (footprintBlocked.contains(cell)) { overlap = true; break; }
            }
            if (overlap) continue;
            DungeonCompositeRooms.place(adj, null, placement);
            Set<Point> labeled = new HashSet<>();
            for (var e : placement.labelPoints().entrySet()) {
                labelState.putSpecial(e.getValue(), e.getKey());
                labeled.add(e.getValue());
            }
            // Les sorties sans salle attitrée (ex. Camp central) deviennent de
            // simples cellules génériques donjon, prolongées/culs-de-sac.
            for (Point cell : placement.occupiedCells()) {
                if (!labeled.contains(cell)) labelState.setTheme(cell, Theme.DJ);
            }
            leaves.remove(pk);
            return true;
        }
        return false;
    }

    /**
     * Place le Camp central comme point de passage de l'arbre P3 : accroché sur
     * un cul-de-sac, ses deux sorties deviennent le départ de deux nouvelles
     * branches qui continuent P3 (salles/couloirs génériques étiquetés ensuite
     * par le flux normal). Le placement est transactionnel (rollback si une
     * branche ne peut pas être tracée).
     */
    private static boolean placeCampCentralWithBranches(Map<Point, Set<Point>> adj,
                                                        DungeonLabelState labelState, Random rng,
                                                        Point root) {
        Set<Point> blocked = multiCellFootprintBlocked(labelState);
        List<Point> candidates = new ArrayList<>();
        for (var e : adj.entrySet()) {
            Point n = e.getKey();
            if (n.equals(root) || labelState.hasSpecial(n) || blocked.contains(n)) continue;
            if (e.getValue().size() == 1) candidates.add(n);
        }
        if (candidates.isEmpty()) return false;
        // Favorise un point plutôt profond dans l'arbre pour que le Camp central
        // soit un carrefour central de P3 plutôt qu'une simple feuille de bord.
        Map<Point, Integer> depth = new HashMap<>();
        Queue<Point> q = new ArrayDeque<>();
        q.add(root); depth.put(root, 0);
        while (!q.isEmpty()) {
            Point cur = q.poll();
            int d = depth.get(cur);
            for (Point nb : adj.getOrDefault(cur, Set.of())) {
                if (!depth.containsKey(nb)) { depth.put(nb, d + 1); q.add(nb); }
            }
        }
        int maxDepth = 0;
        for (int d : depth.values()) maxDepth = Math.max(maxDepth, d);
        List<Point> deep = new ArrayList<>(), others = new ArrayList<>();
        for (Point c : candidates) {
            if (depth.getOrDefault(c, 0) >= maxDepth / 2) deep.add(c); else others.add(c);
        }
        Collections.shuffle(deep, rng);
        Collections.shuffle(others, rng);
        deep.addAll(others);
        candidates = deep;

        for (Point pk : candidates) {
            Set<Point> nb = adj.get(pk);
            if (nb == null || nb.size() != 1) continue;
            Point parent = nb.iterator().next();
            int dx = pk.x() - parent.x(), dy = pk.y() - parent.y();
            if (!DungeonCompositeRooms.isPlacementFree(adj, pk, dx, dy,
                    DungeonCompositeRooms.CAMP_CENTRAL, Set.of(pk))) continue;
            DungeonCompositeRooms.Placement placement = DungeonCompositeRooms.plan(
                    adj, pk, dx, dy, DungeonCompositeRooms.CAMP_CENTRAL, Set.of(pk));
            if (placement == null) continue;
            boolean hitsFootprint = false;
            for (Point cell : placement.occupiedCells()) {
                if (blocked.contains(cell)) { hitsFootprint = true; break; }
            }
            if (hitsFootprint) continue;

            Set<Point> before = new HashSet<>(adj.keySet());
            DungeonCompositeRooms.place(adj, null, placement);
            Set<Point> occupied = new HashSet<>(adj.keySet());
            boolean branchesOk = true;
            for (Point exit : placement.exitPoints()) {
                int added = growP3Branch(exit, adj, occupied, blocked, rng);
                if (added < 2) { branchesOk = false; break; }
            }
            if (branchesOk) {
                for (var e : placement.labelPoints().entrySet()) {
                    labelState.putSpecial(e.getValue(), e.getKey());
                }
                // Les cellules ajoutees (sorties et branches) restent en theme donjon.
                List<Point> addedForTheme = new ArrayList<>();
                for (Point n : adj.keySet()) if (!before.contains(n)) addedForTheme.add(n);
                labelState.setTheme(addedForTheme, Theme.DJ);
                return true;
            }
            // Rollback : retire toutes les cellules ajoutées par le composite et ses branches.
            List<Point> added = new ArrayList<>();
            for (Point n : new HashSet<>(adj.keySet())) if (!before.contains(n)) added.add(n);
            removeNodesClean(adj, added);
        }
        return false;
    }

    /** Trace une branche P3 depuis une sortie de composite, en évitant le retour et les collisions. */
    private static int growP3Branch(Point exit, Map<Point, Set<Point>> adj,
                                    Set<Point> occupied, Set<Point> blocked, Random rng) {
        Set<Point> nb = adj.get(exit);
        if (nb == null || nb.isEmpty()) return 0;
        Point prev = nb.iterator().next();
        int dir = 0;
        int ddx = exit.x() - prev.x(), ddy = exit.y() - prev.y();
        for (int i = 0; i < DungeonGenerator.DIR_OFFSET.length; i++) {
            if (DungeonGenerator.DIR_OFFSET[i][0] == ddx && DungeonGenerator.DIR_OFFSET[i][1] == ddy) { dir = i; break; }
        }
        int len = 3 + rng.nextInt(3);
        Point cur = exit;
        int added = 0;
        for (int step = 0; step < len; step++) {
            int[] tryOrder = {dir, (dir + 1) % 4, (dir + 3) % 4, (dir + 2) % 4};
            boolean placed = false;
            for (int td : tryOrder) {
                Point nn = cur.move(DungeonGenerator.DIR_OFFSET[td]);
                if (nn.isOutOfBounds() || occupied.contains(nn) || blocked.contains(nn)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(cur, nn, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                DungeonTreeBuilder.addEdge(adj, occupied, cur, nn);
                cur = nn; dir = td; added++;
                placed = true;
                break;
            }
            if (!placed) break;
        }
        return added;
    }

    private static boolean validatePart3SpecialShapes(Map<Point, RoomType> labels, Map<Point, Set<Point>> adj) {
        for (var e : labels.entrySet()) {
            RoomType label = e.getValue();
            if (label == null) continue;
            Shape shape = DungeonLabels.shapeOf(adj.getOrDefault(e.getKey(), Set.of()));
            if (label == RoomType.SHOP || label == RoomType.BLACK_MARKET || label == RoomType.GARDEN || label == RoomType.STATUE
                    || label == RoomType.LOOT_DJ_1 || label == RoomType.LOOT_DJ_3
                    || label == RoomType.MONSTER_DJ_1 || label == RoomType.MONSTER_DJ_3 || label == RoomType.MONSTER_DJ_5) {
                if (shape != Shape.DEAD_END) return false;
            } else if (label == RoomType.LOOT_DJ_2 || label == RoomType.MONSTER_DJ_2 || label == RoomType.MONSTER_DJ_4
                    || label == RoomType.WELL_DJ) {
                if (shape != Shape.STRAIGHT) return false;
            }
        }
        return true;
    }

    static TreeResult generatePart3Tree(Point startPoint, Set<Point> blocked, Random rng) {
        return generateTrunkTree(45, 58, startPoint, blocked, DungeonGenerator.PART3_MAX_IJ3, DungeonGenerator.PART3_MAX_IJ4, rng);
    }

    /** Stats hub : par longueur de couloir, nb de fois "atteinte" et nb de succes. */
    static final Map<Integer, Integer> HUB_REACH = new LinkedHashMap<>();
    static final Map<Integer, Integer> HUB_OK = new LinkedHashMap<>();

    static String hubReport() {
        StringBuilder sb = new StringBuilder();
        List<Integer> keys = new ArrayList<>(HUB_REACH.keySet());
        Collections.sort(keys);
        for (int k : keys) {
            int r = HUB_REACH.getOrDefault(k, 0), o = HUB_OK.getOrDefault(k, 0);
            sb.append("L").append(k).append(":reach=").append(r).append(" ok=").append(o)
              .append(String.format(java.util.Locale.ROOT, "(%.1f%%)", r == 0 ? 0.0 : 100.0 * o / r)).append("  ");
        }
        return sb.toString();
    }

    /**
     * Chemin Bibliothèque -> Hub puis empreinte 2x2 de la Centrale. Les deux
     * orientations du virage sont essayées (avec rollback) avant d'abandonner.
     */
    private static boolean placeHub(Map<Point, Set<Point>> adj, Point[] bibNodes,
                                    int ddx, int ddz, int cdx, int cdz, Random rng,
                                    DungeonLabelState labelState, List<Point> hubPathNodes,
                                    Map<Point, Integer> rotationsOut) {
        if (bibNodes == null || bibNodes.length < 2) return false;
        Point b2 = bibNodes[1];
        int corridorLen = 4;
        HUB_REACH.merge(corridorLen, 1, Integer::sum);
        int firstTurn = rng.nextInt(2);
        int[][] perp = {{ddx, ddz}, {-ddx, -ddz}};
        for (int attempt = 0; attempt < 2; attempt++) {
            int ti = attempt == 0 ? firstTurn : 1 - firstTurn;
            List<Point> corrNodes = new ArrayList<>();
            int cx = b2.x(), cz = b2.y();
            Point prev = b2;
            boolean ok = true;
            int mid = corridorLen / 2;
            for (int i = 0; i < corridorLen && ok; i++) {
                if (i == mid) {
                    Point t = new Point(cx + perp[ti][0], cz + perp[ti][1]);
                    if (adj.containsKey(t) || t.isOutOfBounds()) { ok = false; break; }
                    corrNodes.add(t);
                    adj.put(t, new HashSet<>());
                    adj.get(t).add(prev); adj.get(prev).add(t);
                    cx = t.x(); cz = t.y(); prev = t;
                }
                Point next = new Point(cx + cdx, cz + cdz);
                if (adj.containsKey(next) || next.isOutOfBounds()) { ok = false; break; }
                corrNodes.add(next);
                adj.put(next, new HashSet<>());
                adj.get(next).add(prev); adj.get(prev).add(next);
                cx = next.x(); cz = next.y(); prev = next;
            }
            if (!ok || corrNodes.size() < 3) { removeNodesClean(adj, corrNodes); continue; }

            Point wKey = new Point(cx + 1, cz);
            if (adj.containsKey(wKey) || wKey.isOutOfBounds()) { removeNodesClean(adj, corrNodes); continue; }
            adj.put(wKey, new HashSet<>());
            adj.get(wKey).add(prev); adj.get(prev).add(wKey);
            corrNodes.add(wKey);

            int hx2 = cx, hz2 = cz + 1;
            if (hz2 + 1 >= DungeonGenerator.GRID_SIZE) { removeNodesClean(adj, corrNodes); continue; }
            Point hubKey = new Point(hx2, hz2);
            if (!DungeonRoomPlacement.isFootprintFree(adj, hubKey, RoomType.CENTRALE.size, null)) {
                removeNodesClean(adj, corrNodes);
                continue;
            }
            // La cellule du hub orthogonale a wKey evite une arete diagonale.
            Point hubEntry = new Point(hx2 + 1, hz2);
            adj.put(hubKey, new HashSet<>());
            adj.putIfAbsent(hubEntry, new HashSet<>());
            adj.get(hubKey).add(hubEntry); adj.get(hubEntry).add(hubKey);
            adj.get(hubEntry).add(wKey); adj.get(wKey).add(hubEntry);
            labelState.setTheme(corrNodes, Theme.P12);
            labelState.putSpecial(hubKey, RoomType.CENTRALE);
            // La Centrale est une grande salle multi-cellules : sa rotation est
            // imposee explicitement comme Temple/Arbre (elle ne passe pas par la
            // regle des ports violets, qui est prevue pour les salles 1x1).
            // Orientation 0 : entree basse du NBT au nord de la cellule (1,0),
            // en face du couloir P3, et sorties P4 alignees sur les marqueurs.
            rotationsOut.put(hubKey, 0);
            HUB_OK.merge(corridorLen, 1, Integer::sum);
            hubPathNodes.addAll(corrNodes);
            return true;
        }
        return false;
    }

    static Map<Point, RoomType> analyzePart3(Map<Point, Set<Point>> adj, Point campExit,
                                                     Map<Point, RoomType> existingLabels, Random rng,
                                                     Map<Point, Integer> rotationsOut) {
        DungeonLabelState labelState = new DungeonLabelState();
        labelState.putSpecials(existingLabels);
        labelState.setTheme(campExit, Theme.DJ);
        Map<Point, RoomType> specials = labelState.specials();

        Set<Point> allLabeled = new HashSet<>(specials.keySet());
        allLabeled.add(campExit);
        List<Point> bfsP3 = new ArrayList<>();
        Set<Point> seen = new HashSet<>(); Queue<Point> q = new LinkedList<>();
        q.add(campExit); seen.add(campExit);
        while (!q.isEmpty()) {
            Point n = q.poll();
            if (!allLabeled.contains(n)) bfsP3.add(n);
            for (Point nb : adj.get(n)) { if (!seen.contains(nb)) { seen.add(nb); q.add(nb); } }
        }
        labelState.setTheme(bfsP3, Theme.DJ);

        Point[] bibNodes = null;
        List<Point> shuffled = new ArrayList<>(bfsP3); Collections.shuffle(shuffled, rng);
        for (Point src : shuffled) {
            for (int[] d : DungeonGenerator.DIR_OFFSET) {
                Point[] chainKeys = new Point[2]; boolean chainOk = true; Point curr = src;
                for (int i = 0; i < 2; i++) {
                    Point next = curr.move(d);
                    if (next.isOutOfBounds() || adj.containsKey(next)) { chainOk = false; break; }
                    chainKeys[i] = next; curr = next;
                }
                if (chainOk) {
                    // LOOK-AHEAD : la DROITE de BIB2 (direction imposee, calculee par candidat) doit
                    // avoir la place du couloir du hub. Sinon -> on essaie un autre BIB (jamais d'autre sens).
                    int adx = chainKeys[1].x() - chainKeys[0].x(), adz = chainKeys[1].y() - chainKeys[0].y();
                    int pcx, pcz;
                    if (adx == 1 && adz == 0) { pcx = 0; pcz = 1; }
                    else if (adx == -1 && adz == 0) { pcx = 0; pcz = -1; }
                    else if (adx == 0 && adz == 1) { pcx = -1; pcz = 0; }
                    else { pcx = 1; pcz = 0; }
                    boolean rightFree = true; Point probe = chainKeys[1];
                    for (int k = 0; k < 4 && rightFree; k++) {
                        probe = probe.move(pcx, pcz);
                        if (probe.isOutOfBounds() || adj.containsKey(probe)) rightFree = false;
                    }
                    if (!rightFree) continue;
                    adj.put(chainKeys[0], new HashSet<>()); adj.get(src).add(chainKeys[0]); adj.get(chainKeys[0]).add(src);
                    adj.put(chainKeys[1], new HashSet<>()); adj.get(chainKeys[0]).add(chainKeys[1]); adj.get(chainKeys[1]).add(chainKeys[0]);
                    bibNodes = chainKeys; break;
                }
            }
            if (bibNodes != null) break;
        }
        if (bibNodes == null) { DungeonGenerator.fail("P3:bibNull"); return null; }

        Point shopNode = null;
        shuffled = new ArrayList<>(bfsP3); Collections.shuffle(shuffled, rng);
        for (Point p : shuffled) {
            for (int[] d : DungeonGenerator.DIR_OFFSET) {
                Point next = p.move(d);
                if (!next.isOutOfBounds() && !adj.containsKey(next)) {
                    adj.put(next, new HashSet<>()); adj.get(p).add(next); adj.get(next).add(p);
                    shopNode = next; break;
                }
            }
            if (shopNode != null) break;
        }
        if (shopNode == null) { DungeonGenerator.fail("P3:shopNull"); return null; }

        labelState.putSpecial(bibNodes[0], RoomType.BIB_1); labelState.putSpecial(bibNodes[1], RoomType.BIB_2);
        Point b2 = bibNodes[1]; Point b1 = bibNodes[0];
        int ddx = b2.x() - b1.x(), ddz = b2.y() - b1.y();
        int cdx, cdz;
        if (ddx == 1 && ddz == 0) { cdx = 0; cdz = 1; }
        else if (ddx == -1 && ddz == 0) { cdx = 0; cdz = -1; }
        else if (ddx == 0 && ddz == 1) { cdx = -1; cdz = 0; }
        else if (ddx == 0 && ddz == -1) { cdx = 1; cdz = 0; }
        else { cdx = 0; cdz = 1; }

        List<Point> hubPathNodes = new ArrayList<>();
        List<Point> placedAux = new ArrayList<>();
        if (shopNode != null) placedAux.add(shopNode);
        if (bibNodes != null) { placedAux.add(bibNodes[0]); placedAux.add(bibNodes[1]); }
        boolean hubOk = placeHub(adj, bibNodes, ddx, ddz, cdx, cdz, rng, labelState, hubPathNodes, rotationsOut);
        if (!hubOk) {
            removeNodesClean(adj, placedAux);
            DungeonGenerator.fail("P3:hubNull");
            return null;
        }
        if (shopNode != null) labelState.putSpecial(shopNode, RoomType.SHOP);

        // Camp central : carrefour au milieu de l'arbre P3, ses deux sorties
        // engendrent deux nouvelles branches qui portent la suite de P3.
        if (!placeCampCentralWithBranches(adj, labelState, rng, campExit)) {
            DungeonGenerator.fail("P3:campCentralNull");
            return null;
        }

        Set<Point> allNodes = new HashSet<>(adj.keySet());
        List<Point> leaves = new ArrayList<>(), internals = new ArrayList<>();
        for (Point n : allNodes) {
            if (n.equals(campExit) || labelState.hasSpecial(n)) continue;
            // Seules les cellules P3 (theme DJ) recoivent les labels/speciaux donjon :
            // le chemin caverne Bib2 -> Hub (theme P12) et les empreintes multi-cellules
            // ne doivent pas etre ecrases par un monstre/loot DJ.
            if (labelState.themeOf(n) != Theme.DJ) continue;
            if (adj.get(n).size() == 1) leaves.add(n);
            else if (adj.get(n).size() >= 2) internals.add(n);
        }

        List<Point> cjList = new ArrayList<>(), ij2List = new ArrayList<>(), ij3List = new ArrayList<>(), ij4List = new ArrayList<>();
        for (Point node : internals) {
            int deg = adj.get(node).size();
            if (deg == 2) { List<Point> nb = new ArrayList<>(adj.get(node)); if (isStraight(nb.get(0), nb.get(1))) cjList.add(node); else ij2List.add(node); }
            else if (deg == 3) ij3List.add(node); else if (deg == 4) ij4List.add(node);
        }

        if (!placeLeafComposite(adj, leaves, labelState, rng, DungeonCompositeRooms.INTENDANT)) {
            DungeonGenerator.fail("P3:intendantNull");
            return null;
        }
        if (!placeLeafComposite(adj, leaves, labelState, rng, DungeonCompositeRooms.PRISON_CENTRAL)) {
            DungeonGenerator.fail("P3:prisonNull");
            return null;
        }

        // P3 donjon : les trois variantes de loot donjon sont toutes placées ici
        // (Lootdj1/3 sur des culs-de-sac, Lootdj2 sur un couloir droit).
        int targetM3 = 5 + rng.nextInt(2);
        // 2 feuilles loot DJ + 3 feuilles speciales (Jardin, Statue, Marchand Noir).
        int leafReserved = 5;
        if (leaves.size() < leafReserved || cjList.size() < 2) { DungeonGenerator.fail("P3:leavesNull"); return null; }
        int leafLoot = 2;
        int availLeafM = Math.max(0, leaves.size() - leafReserved);
        int leafM3 = Math.min(targetM3, availLeafM);
        int corrM3 = targetM3 - leafM3;
        while (corrM3 > cjList.size() - 2) { corrM3--; leafM3++; }
        if (leafM3 > availLeafM || corrM3 < 0) { DungeonGenerator.fail("P3:leavesNull"); return null; }

        Collections.shuffle(leaves, rng);
        int li = 0;
        labelState.putSpecial(leaves.get(li++), RoomType.LOOT_DJ_1);
        labelState.putSpecial(leaves.get(li++), RoomType.LOOT_DJ_3);

        Set<Point> mjSet = DungeonConstraints.monsterPoints(specials);
        int placedLeafM3 = 0;
        List<RoomType> leafPool = new ArrayList<>(RoomType.LEAF_MONSTERS_DJ);
        Collections.shuffle(leafPool, rng);
        while (placedLeafM3 < leafM3 && li < leaves.size()) {
            Point cand = leaves.get(li++);
            if (!DungeonConstraints.isFarFromAll(adj, cand, mjSet, DungeonGenerator.MONSTER_MIN_DIST)) continue;
            RoomType type = placedLeafM3 < leafPool.size()
                    ? leafPool.get(placedLeafM3)
                    : RoomType.LEAF_MONSTERS_DJ.get(rng.nextInt(RoomType.LEAF_MONSTERS_DJ.size()));
            labelState.putSpecial(cand, type); mjSet.add(cand); placedLeafM3++;
        }
        if (placedLeafM3 < leafM3) { DungeonGenerator.fail("P3:monstersNull"); return null; }

        List<Point> restLeaves = new ArrayList<>();
        for (int i = leafLoot; i < leaves.size(); i++) {
            if (!labelState.hasSpecial(leaves.get(i))) restLeaves.add(leaves.get(i));
        }
        restLeaves.sort(Comparator.comparingInt(lp -> -Math.abs(lp.x() - campExit.x()) - Math.abs(lp.y() - campExit.y())));
        if (restLeaves.size() < 3) { DungeonGenerator.fail("P3:restLeavesNull"); return null; }
        labelState.putSpecial(restLeaves.get(0), RoomType.GARDEN);
        labelState.putSpecial(restLeaves.get(1), RoomType.STATUE);
        labelState.putSpecial(restLeaves.get(2), RoomType.BLACK_MARKET);

        Collections.shuffle(cjList, rng);
        int mjPlaced = 0; List<Point> remCJ = new ArrayList<>();
        List<RoomType> corrPool = new ArrayList<>(RoomType.CORRIDOR_MONSTERS_DJ);
        Collections.shuffle(corrPool, rng);
        for (Point n : cjList) {
            if (mjPlaced < corrM3) {
                if (DungeonConstraints.isFarFromAll(adj, n, mjSet, DungeonGenerator.MONSTER_MIN_DIST)) {
                    RoomType type = mjPlaced < corrPool.size()
                            ? corrPool.get(mjPlaced)
                            : RoomType.CORRIDOR_MONSTERS_DJ.get(rng.nextInt(RoomType.CORRIDOR_MONSTERS_DJ.size()));
                    labelState.putSpecial(n, type); mjSet.add(n); mjPlaced++;
                } else remCJ.add(n);
            } else remCJ.add(n);
        }
        if (mjPlaced < corrM3) { DungeonGenerator.fail("P3:monstersNull"); return null; }
        if (remCJ.size() < 2) { DungeonGenerator.fail("P3:corridorsNull"); return null; }
        labelState.putSpecial(remCJ.get(0), RoomType.LOOT_DJ_2);
        labelState.putSpecial(remCJ.get(1), RoomType.WELL_DJ);

        List<Point> genericOrder = new ArrayList<>();
        genericOrder.add(campExit); genericOrder.addAll(restLeaves); genericOrder.addAll(remCJ);
        genericOrder.addAll(ij2List); genericOrder.addAll(ij3List); genericOrder.addAll(ij4List);
        Map<Point, RoomType> finalLabels = labelState.buildLabels(adj, rng, genericOrder);

        if (!validatePart3SpecialShapes(finalLabels, adj)) { DungeonGenerator.fail("P3:shapes1"); return null; }
        if (!DungeonConstraints.enforceDeadEndAfterTurn(finalLabels, adj, rng)) { DungeonGenerator.fail("P3:deadEnd"); return null; }
        if (!validatePart3SpecialShapes(finalLabels, adj)) { DungeonGenerator.fail("P3:shapes2"); return null; }
        return finalLabels;
    }
}
