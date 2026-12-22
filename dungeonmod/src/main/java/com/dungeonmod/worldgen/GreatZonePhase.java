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
     * Salle Orc : sur le chemin bibliotheque -> hub, une petite branche laterale
     * derriere une PorteDonjon (couloir droit) puis la salle Orc en cul-de-sac.
     */
    private static boolean placeOrcBranch(Map<Point, Set<Point>> adj, List<Point> pathNodes,
                                          DungeonLabelState labelState, Random rng) {
        if (pathNodes == null || pathNodes.isEmpty()) return false;
        List<Point> candidates = new ArrayList<>(pathNodes);
        Collections.shuffle(candidates, rng);
        int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (Point p : candidates) {
            if (adj.getOrDefault(p, Set.of()).size() != 2) continue;
            List<int[]> order = new ArrayList<>(Arrays.asList(dirs));
            Collections.shuffle(order, rng);
            for (int[] d : order) {
                Point door = p.move(d);
                Point orc = door.move(d);
                if (door.isOutOfBounds() || orc.isOutOfBounds()) continue;
                if (adj.containsKey(door) || adj.containsKey(orc)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(p, door, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                adj.put(door, new HashSet<>()); adj.put(orc, new HashSet<>());
                adj.get(p).add(door); adj.get(door).add(p);
                adj.get(door).add(orc); adj.get(orc).add(door);
                labelState.putSpecial(door, RoomType.DOOR_DONJON);
                labelState.putSpecial(orc, RoomType.ORC);
                return true;
            }
        }
        return false;
    }

    /**
     * Temple P3 : petite branche laterale derriere une PorteDonjon, un couloir
     * de caverne (Theme P12) puis la salle Temple 2x2x2 (variante fermee par
     * defaut ; TempleOpen reste en cache pour un evenement/quetes).
     */
    private static boolean placeTempleBranch(Map<Point, Set<Point>> adj, List<Point> pathNodes,
                                             DungeonLabelState labelState, Random rng,
                                             Map<Point, Integer> rotationsOut) {
        if (pathNodes == null || pathNodes.isEmpty()) return false;
        List<Point> candidates = new ArrayList<>(pathNodes);
        Collections.shuffle(candidates, rng);
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        RoomType.Size3D size = RoomType.TEMPLE.size;
        for (Point p : candidates) {
            if (labelState.hasSpecial(p)) continue;
            if (adj.getOrDefault(p, Set.of()).size() != 2) continue;
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, rng);
            for (int ai : order) {
                int[] d1 = dirs[ai];
                Point door = p.move(d1[0], d1[1]);
                if (door.isOutOfBounds() || adj.containsKey(door)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(p, door, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                // Porte dans l'axe de p, puis couloir de caverne qui tourne : la porte
                // reste droite et la ligne p->porte->couloir->Temple ne depasse pas 3.
                Point corr = door.move(d1[0], d1[1]);
                if (corr.isOutOfBounds() || adj.containsKey(corr)) continue;
                for (int turn : new int[]{1, 3}) {
                    int ai2 = (ai + turn) % 4;
                    int[] d2 = dirs[ai2];
                    DungeonRoomPlacement.Oriented o = DungeonRoomPlacement.orientFromParent(
                            corr, ai2, size, 3, 0, 0);
                    List<Point> fp = DungeonRoomPlacement.footprint(o.anchor(), size, o.rotation());
                    if (fp.contains(p) || fp.contains(door) || fp.contains(corr)) continue;
                    if (!DungeonRoomPlacement.isFootprintFree(adj, o.anchor(), size, o.rotation(), Set.of())) continue;
                    DungeonRoomPlacement.meshFootprintOnLayer(adj, o.anchor(), size, o.rotation());
                    DungeonRoomPlacement.connect(adj, p, door);
                    DungeonRoomPlacement.connect(adj, door, corr);
                    DungeonRoomPlacement.connect(adj, corr, o.entrance());
                    labelState.putSpecial(door, RoomType.DOOR_DONJON);
                    labelState.setTheme(corr, Theme.P12);
                    labelState.putSpecial(o.anchor(), RoomType.TEMPLE);
                    rotationsOut.put(o.anchor(), o.rotation());
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean validatePart3SpecialShapes(Map<Point, RoomType> labels, Map<Point, Set<Point>> adj) {
        for (var e : labels.entrySet()) {
            RoomType label = e.getValue();
            if (label == null) continue;
            Shape shape = DungeonLabels.shapeOf(adj.getOrDefault(e.getKey(), Set.of()));
            if (label == RoomType.SHOP || label == RoomType.GARDEN || label == RoomType.STATUE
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
        return generateTrunkTree(35, 45, startPoint, blocked, DungeonGenerator.PART3_MAX_IJ3, DungeonGenerator.PART3_MAX_IJ4, rng);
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
                                    DungeonLabelState labelState, List<Point> hubPathNodes) {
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

        Set<Point> allNodes = new HashSet<>(adj.keySet());
        List<Point> leaves = new ArrayList<>(), internals = new ArrayList<>();
        for (Point n : allNodes) {
            if (n.equals(campExit)) continue;
            if (adj.get(n).size() == 1 && !labelState.hasSpecial(n)) leaves.add(n);
            else if (adj.get(n).size() >= 2 && !labelState.hasSpecial(n)) internals.add(n);
        }

        List<Point> cjList = new ArrayList<>(), ij2List = new ArrayList<>(), ij3List = new ArrayList<>(), ij4List = new ArrayList<>();
        for (Point node : internals) {
            int deg = adj.get(node).size();
            if (deg == 2) { List<Point> nb = new ArrayList<>(adj.get(node)); if (isStraight(nb.get(0), nb.get(1))) cjList.add(node); else ij2List.add(node); }
            else if (deg == 3) ij3List.add(node); else if (deg == 4) ij4List.add(node);
        }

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
        boolean hubOk = placeHub(adj, bibNodes, ddx, ddz, cdx, cdz, rng, labelState, hubPathNodes);
        if (!hubOk) {
            removeNodesClean(adj, placedAux);
            DungeonGenerator.fail("P3:hubNull");
            return null;
        }
        if (!placeOrcBranch(adj, hubPathNodes, labelState, rng)) { DungeonGenerator.fail("P3:orcNull"); return null; }
        // Temple : uniquement dans l'arbre P3 pur (pas sur le chemin Bib -> Hub).
        List<Point> templeCandidates = new ArrayList<>(bfsP3);
        if (!placeTempleBranch(adj, templeCandidates, labelState, rng, rotationsOut)) {
            DungeonGenerator.fail("P3:templeNull");
            return null;
        }
        cjList.remove(bibNodes[0]);
        if (shopNode != null) { labelState.putSpecial(shopNode, RoomType.SHOP); leaves.remove(shopNode); }
        leaves.remove(bibNodes[1]); leaves.remove(bibNodes[0]);

        List<RoomType> p3LootList = new ArrayList<>(RoomType.LOOT_P3_P4);
        Collections.shuffle(p3LootList, rng);
        RoomType p3LootA = p3LootList.get(0), p3LootB = p3LootList.get(1);
        int leafLoot, corrLoot;
        if (p3LootA == RoomType.LOOT_DJ_2 || p3LootB == RoomType.LOOT_DJ_2) { leafLoot = 1; corrLoot = 1; }
        else { leafLoot = 2; corrLoot = 0; }

        int targetM3 = 5 + rng.nextInt(2);
        int availLeafM = Math.max(0, leaves.size() - leafLoot - 2);
        if (availLeafM + cjList.size() < targetM3 || leaves.size() < leafLoot + 2) { DungeonGenerator.fail("P3:leavesNull"); return null; }
        int leafM3 = Math.min(targetM3, availLeafM);
        int corrM3 = targetM3 - leafM3;
        if (corrM3 > cjList.size()) { corrM3 = cjList.size(); leafM3 = targetM3 - corrM3; }

        Collections.shuffle(leaves, rng); int li = leafLoot;
        Map<Point, RoomType> p3LootAssign = new HashMap<>();
        if (leafLoot == 2) { p3LootAssign.put(leaves.get(0), p3LootA); p3LootAssign.put(leaves.get(1), p3LootB); }
        else { RoomType leafType = p3LootA == RoomType.LOOT_DJ_2 ? p3LootB : p3LootA; p3LootAssign.put(leaves.get(0), leafType); }
        for (var e : p3LootAssign.entrySet()) labelState.putSpecial(e.getKey(), e.getValue());

        Set<Point> mjSet = DungeonConstraints.monsterPoints(specials);
        int placedLeafM3 = 0;
        List<RoomType> leafPool = new ArrayList<>(RoomType.LEAF_MONSTERS_P3_P4);
        Collections.shuffle(leafPool, rng);
        while (placedLeafM3 < leafM3 && li < leaves.size()) {
            Point cand = leaves.get(li++);
            if (!DungeonConstraints.isFarFromAll(adj, cand, mjSet, DungeonGenerator.MONSTER_MIN_DIST)) continue;
            RoomType type = placedLeafM3 < 3 ? leafPool.get(placedLeafM3) : RoomType.LEAF_MONSTERS_P3_P4.get(rng.nextInt(3));
            labelState.putSpecial(cand, type); mjSet.add(cand); placedLeafM3++;
        }
        if (placedLeafM3 < leafM3) { DungeonGenerator.fail("P3:monstersNull"); return null; }

        List<Point> restLeaves = new ArrayList<>();
        for (int i = leafLoot; i < leaves.size(); i++) if (!labelState.hasSpecial(leaves.get(i))) restLeaves.add(leaves.get(i));
        restLeaves.sort(Comparator.comparingInt(lp -> -Math.abs(lp.x() - campExit.x()) - Math.abs(lp.y() - campExit.y())));
        if (restLeaves.size() < 2) { DungeonGenerator.fail("P3:restLeavesNull"); return null; }
        labelState.putSpecial(restLeaves.get(0), RoomType.GARDEN);
        labelState.putSpecial(restLeaves.get(1), RoomType.STATUE);

        if (cjList.size() < corrM3 + corrLoot + 1) { DungeonGenerator.fail("P3:corridorsNull"); return null; }
        Collections.shuffle(cjList, rng);
        int mjPlaced = 0; List<Point> remCJ = new ArrayList<>();
        List<RoomType> corrPool = new ArrayList<>(RoomType.CORRIDOR_MONSTERS_P3_P4);
        Collections.shuffle(corrPool, rng);
        for (Point n : cjList) {
            if (mjPlaced < corrM3) {
                if (DungeonConstraints.isFarFromAll(adj, n, mjSet, DungeonGenerator.MONSTER_MIN_DIST)) {
                    RoomType type = mjPlaced < 2 ? corrPool.get(mjPlaced) : RoomType.CORRIDOR_MONSTERS_P3_P4.get(rng.nextInt(2));
                    labelState.putSpecial(n, type); mjSet.add(n); mjPlaced++;
                } else remCJ.add(n);
            } else remCJ.add(n);
        }
        int lc = 0;
        if (corrLoot == 1 && lc < remCJ.size()) { RoomType corrType = p3LootA == RoomType.LOOT_DJ_2 ? p3LootA : p3LootB; labelState.putSpecial(remCJ.get(lc), corrType); lc++; }
        if (remCJ.size() > lc) labelState.putSpecial(remCJ.get(lc), RoomType.WELL_DJ); else lc--;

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
