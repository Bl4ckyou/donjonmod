package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Shape;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.DungeonGenerator.TavernResult;
import com.dungeonmod.worldgen.DungeonGenerator.TreeResult;

import java.util.*;

final class CavePhase {
    private CavePhase() {}

    static boolean hasPrisonCandidate(Map<Point, Set<Point>> adj, Point startPoint) {
        for (var e : adj.entrySet()) {
            if (e.getValue().size() != 1 || e.getKey().equals(startPoint)) continue;
            Point leaf = e.getKey();
            Point parent = adj.get(leaf).iterator().next();
            if (adj.get(parent).size() == 2) {
                Set<Point> pn = new HashSet<>(adj.get(parent)); pn.remove(leaf);
                Point gp = pn.iterator().next();
                int pdx = parent.x() - gp.x();
                int pdy = parent.y() - gp.y();
                int cdx = leaf.x() - parent.x();
                int cdy = leaf.y() - parent.y();
                if (pdx == cdx && pdy == cdy) return true;
            }
        }
        return false;
    }

    static TreeResult generatePart1Tree(Random rng) {
        TreeResult tr = DungeonTreeBuilder.generateRawTree(DungeonGenerator.PART1_TARGET_MIN, DungeonGenerator.PART1_TARGET_MAX, DungeonGenerator.PART1_MAX_I3, DungeonGenerator.PART1_MAX_I4, DungeonGenerator.PART1_STRAIGHT_WEIGHT, null, null, DungeonGenerator.MAX_COLINEAR_RUN, rng);
        // (B) "pas de cul-droit" applique a la SOURCE, uniquement sur l'arbre P1 (avant labeling) :
        // chaque cul dont le parent est droit est deplace sur un lateral libre du parent.
        if (tr != null && tr.adj != null) DungeonTreeBuilder.fixStraightLeaves(tr.adj, new HashSet<>(tr.adj.keySet()), Set.of(tr.startPoint));
        return tr;
    }

    static Map<Point, RoomType> analyzePart1(Point startPoint, Map<Point, Set<Point>> adj, Random rng) {
        DungeonLabelState labelState = new DungeonLabelState();
        labelState.setTheme(adj.keySet(), Theme.P12);
        List<Point> leaves = new ArrayList<>();
        for (var e : adj.entrySet()) if (e.getValue().size() == 1 && !e.getKey().equals(startPoint)) leaves.add(e.getKey());
        if (leaves.size() < 5) return null;
        Collections.shuffle(leaves, rng);

        Point prison = findPrisonLeaf(leaves, adj);
        if (prison == null) return null;

        List<Point> others = new ArrayList<>();
        for (Point l : leaves) if (!l.equals(prison)) others.add(l);

        Map<Point, Integer> depthFromStart = new HashMap<>();
        {
            Deque<Point> dq = new ArrayDeque<>();
            dq.add(startPoint);
            depthFromStart.put(startPoint, 0);
            while (!dq.isEmpty()) {
                Point cur = dq.poll();
                int d0 = depthFromStart.get(cur);
                for (Point nb : adj.getOrDefault(cur, Set.of())) {
                    if (!depthFromStart.containsKey(nb)) {
                        depthFromStart.put(nb, d0 + 1);
                        dq.add(nb);
                    }
                }
            }
        }
        Point porte = pickDoorLeaf(others, adj, depthFromStart, startPoint);
        others.remove(porte);
        labelState.putSpecial(startPoint, RoomType.START);
        labelState.putSpecial(porte, RoomType.DOOR_1);
        labelState.putSpecial(prison, RoomType.PRISON);
        Point prisonParent = adj.get(prison).iterator().next();
        labelState.putSpecial(prisonParent, RoomType.MONSTER_2);
        labelState.putSpecial(others.get(0), RoomType.LOOT_1);

        Set<Point> monsters = new HashSet<>();
        monsters.add(prisonParent);
        List<Point> freeLeaves = new ArrayList<>();
        for (int i = 1; i < others.size(); i++) freeLeaves.add(others.get(i));
        Collections.shuffle(freeLeaves, rng);

        Point m1 = DungeonConstraints.firstFar(adj, freeLeaves, monsters, DungeonGenerator.MONSTER_MIN_DIST);
        if (m1 == null) return null;
        labelState.putSpecial(m1, RoomType.MONSTER_1);
        monsters.add(m1);
        freeLeaves.remove(m1);
        boolean isM4 = rng.nextBoolean();

        List<Point> cNodes = new ArrayList<>(), i2Nodes = new ArrayList<>(), i3Nodes = new ArrayList<>(), i4Nodes = new ArrayList<>();
        for (var e : adj.entrySet()) {
            if (labelState.hasSpecial(e.getKey())) continue;
            int deg = e.getValue().size();
            if (deg == 2) {
                List<Point> nb = new ArrayList<>(e.getValue());
                if (isStraight(nb.get(0), nb.get(1))) cNodes.add(e.getKey());
                else i2Nodes.add(e.getKey());
            } else if (deg == 3) i3Nodes.add(e.getKey());
            else if (deg == 4) i4Nodes.add(e.getKey());
        }

        boolean secondMonsterPlaced = false;
        for (int variant = 0; variant < 2 && !secondMonsterPlaced; variant++) {
            boolean tryCorridor = (variant == 0) == isM4;
            if (tryCorridor) {
                List<Point> validC = new ArrayList<>();
                for (Point n : cNodes) {
                    if (!labelState.hasSpecial(n)
                            && DungeonConstraints.isFarFromAll(adj, n, monsters, DungeonGenerator.MONSTER_MIN_DIST)) {
                        validC.add(n);
                    }
                }
                if (!validC.isEmpty()) {
                    Point mPoint = validC.get(rng.nextInt(validC.size()));
                    if (rng.nextBoolean()) {
                        labelState.putSpecial(prisonParent, RoomType.MONSTER_4);
                        labelState.putSpecial(mPoint, RoomType.MONSTER_2);
                        monsters.add(mPoint);
                    } else {
                        labelState.putSpecial(mPoint, RoomType.MONSTER_4);
                        monsters.add(mPoint);
                    }
                    secondMonsterPlaced = true;
                }
            } else {
                Point m3 = DungeonConstraints.firstFar(adj, freeLeaves, monsters, DungeonGenerator.MONSTER_MIN_DIST);
                if (m3 != null) {
                    labelState.putSpecial(m3, RoomType.MONSTER_3);
                    monsters.add(m3);
                    freeLeaves.remove(m3);
                    secondMonsterPlaced = true;
                }
            }
        }
        if (!secondMonsterPlaced) return null;

        boolean wellPlaced = false;
        for (Point n : cNodes) {
            if (!labelState.hasSpecial(n)) { labelState.putSpecial(n, RoomType.WELL); wellPlaced = true; break; }
        }
        if (!wellPlaced) return null;
        if (!placeOrcBranch(adj, labelState, rng)) { DungeonGenerator.fail("P1:orcNull"); return null; }

        List<Point> genericOrder = new ArrayList<>();
        genericOrder.addAll(freeLeaves);
        genericOrder.addAll(cNodes);
        genericOrder.addAll(i2Nodes);
        genericOrder.addAll(i3Nodes);
        genericOrder.addAll(i4Nodes);
        Map<Point, RoomType> finalLabels = labelState.buildLabels(adj, rng, genericOrder);

        if (!validatePart1SpecialShapes(finalLabels, adj)) return null;
        if (!DungeonConstraints.enforceDeadEndAfterTurn(finalLabels, adj, rng)) return null;
        if (!validatePart1SpecialShapes(finalLabels, adj)) return null;
        return finalLabels;
    }

    private static Point findPrisonLeaf(List<Point> leaves, Map<Point, Set<Point>> adj) {
        for (Point leaf : leaves) {
            Point parent = adj.get(leaf).iterator().next();
            if (adj.get(parent).size() != 2) continue;
            Point gp = adj.get(parent).stream().filter(q -> !q.equals(leaf)).findFirst().orElse(null);
            if (gp == null) continue;
            if (parent.x() - gp.x() == leaf.x() - parent.x()
                    && parent.y() - gp.y() == leaf.y() - parent.y()) {
                return leaf;
            }
        }
        return null;
    }

    /** Bonus pour une porte dont le chemin taverne peut partir bien droit. */
    private static int straightExitBonus(Point leaf, Map<Point, Set<Point>> adj) {
        Point par = adj.get(leaf).iterator().next();
        Point outward = new Point(2 * leaf.x() - par.x(), 2 * leaf.y() - par.y());
        boolean outFree = !outward.isOutOfBounds() && !adj.containsKey(outward);
        boolean straightOk = outFree
                && DungeonConstraints.colinearRunAfterEdge(leaf, outward, adj) <= DungeonGenerator.MAX_COLINEAR_RUN;
        return straightOk ? 1000 : (outFree ? 100 : 0);
    }

    /**
     * Vrai si la chaîne avant la porte contient un couloir droit remplaçable
     * par M5 (même règle que {@code placeMonster5OnDoorPaths}, vérifiée à la
     * source pour ne pas rejeter un arbre P1 faute de place M5).
     */
    private static boolean hasM5CorridorBeforeDoor(Point leaf, Map<Point, Set<Point>> adj, Point startPoint) {
        Set<Point> doorAdj = adj.getOrDefault(leaf, Set.of());
        if (doorAdj.size() != 1) return false;
        Point cur = doorAdj.iterator().next();
        Point prev = leaf;
        List<Point> between = new ArrayList<>();
        for (int step = 1; step <= 5 && cur != null; step++) {
            between.add(cur);
            if (step >= 2 && !cur.equals(startPoint)) {
                Set<Point> nb = adj.getOrDefault(cur, Set.of());
                if (nb.size() == 2) {
                    List<Point> nbs = new ArrayList<>(nb);
                    if (isStraight(nbs.get(0), nbs.get(1))) {
                        boolean gapOk = true;
                        for (int i = 0; i < between.size() - 1; i++) {
                            Point mid = between.get(i);
                            if (mid.equals(startPoint) || adj.getOrDefault(mid, Set.of()).size() != 2) {
                                gapOk = false;
                                break;
                            }
                        }
                        if (gapOk) return true;
                    }
                }
            }
            Point next = null;
            Set<Point> nb = adj.getOrDefault(cur, Set.of());
            if (nb.size() == 2) {
                for (Point q : nb) if (!q.equals(prev)) { next = q; break; }
            }
            prev = cur;
            cur = next;
        }
        return false;
    }

    private static Point pickDoorLeaf(List<Point> leaves, Map<Point, Set<Point>> adj,
                                      Map<Point, Integer> depthFromStart, Point startPoint) {
        Point best = null;
        int bestScore = -1;
        // 1) Feuilles profondes dont le parent est un couloir droit.
        for (Point leaf : leaves) {
            int depth = depthFromStart.getOrDefault(leaf, 0);
            if (depth < 3) continue;
            Point par = adj.get(leaf).iterator().next();
            if (par.equals(startPoint)) continue;
            Set<Point> pnb = adj.get(par);
            if (pnb == null || pnb.size() != 2) continue;
            List<Point> pnbs = new ArrayList<>(pnb);
            if (!isStraight(pnbs.get(0), pnbs.get(1))) continue;
            int score = depth + 10 + straightExitBonus(leaf, adj)
                    + (hasM5CorridorBeforeDoor(leaf, adj, startPoint) ? 400 : 0);
            if (score > bestScore) { bestScore = score; best = leaf; }
        }
        // 2) Repli : n'importe quelle autre feuille, en gardant le meilleur score.
        if (best == null) {
            for (Point leaf : leaves) {
                int score = depthFromStart.getOrDefault(leaf, 0) + straightExitBonus(leaf, adj)
                        + (hasM5CorridorBeforeDoor(leaf, adj, startPoint) ? 400 : 0);
                if (score > bestScore) { bestScore = score; best = leaf; }
            }
        }
        return best != null ? best : leaves.get(0);
    }

    /** Salle Orc (P1) : branche laterale derriere une PorteDonjon puis la salle Orc. */
    private static boolean placeOrcBranch(Map<Point, Set<Point>> adj, DungeonLabelState labelState, Random rng) {
        List<Point> candidates = new ArrayList<>(adj.keySet());
        Collections.shuffle(candidates, rng);
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        for (Point p : candidates) {
            if (labelState.hasSpecial(p)) continue;
            if (adj.getOrDefault(p, Set.of()).size() != 2) continue;
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, rng);
            for (int ai : order) {
                int[] d = dirs[ai];
                Point door = p.move(d[0], d[1]);
                Point orc = door.move(d[0], d[1]);
                if (door.isOutOfBounds() || orc.isOutOfBounds()) continue;
                if (adj.containsKey(door) || adj.containsKey(orc)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(p, door, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                adj.put(door, new HashSet<>());
                adj.put(orc, new HashSet<>());
                adj.get(p).add(door); adj.get(door).add(p);
                adj.get(door).add(orc); adj.get(orc).add(door);
                labelState.putSpecial(door, RoomType.DOOR_DONJON);
                labelState.putSpecial(orc, RoomType.ORC);
                return true;
            }
        }
        return false;
    }

    private static boolean validatePart1SpecialShapes(Map<Point, RoomType> labels, Map<Point, Set<Point>> adj) {
        for (var e : labels.entrySet()) {
            RoomType label = e.getValue();
            if (label == null) continue;
            Shape shape = DungeonLabels.shapeOf(adj.getOrDefault(e.getKey(), Set.of()));
            if (label == RoomType.START || label == RoomType.DOOR_1
                    || label == RoomType.PRISON || label == RoomType.LOOT_1
                    || label == RoomType.MONSTER_1 || label == RoomType.MONSTER_3) {
                if (shape != Shape.DEAD_END) return false;
            } else if (label == RoomType.MONSTER_2 || label == RoomType.MONSTER_4
                    || label == RoomType.WELL) {
                if (shape != Shape.STRAIGHT) return false;
            }
        }
        return true;
    }

    /** Stats de recherche : longueur de taverne qui reussit, et pas d'ancetre M5 qui reussit. */
    static final Map<Integer, Integer> TAVERN_LEN_OK = new LinkedHashMap<>();
    static final Map<Integer, Integer> M5_STEP_OK = new LinkedHashMap<>();

    static String searchReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("TAVERN[maxLen ok:");
        for (var e : TAVERN_LEN_OK.entrySet()) sb.append(" L").append(e.getKey()).append("=").append(e.getValue());
        sb.append("]  M5[step ok:");
        for (var e : M5_STEP_OK.entrySet()) sb.append(" s").append(e.getKey()).append("=").append(e.getValue());
        sb.append("]");
        return sb.toString();
    }

    static TavernResult placeTavernAndPath(Map<Point, Set<Point>> adj, Point porte, Random rng) {
        Point parent = adj.get(porte).iterator().next();
        int baseDx = porte.x() - parent.x(), baseDy = porte.y() - parent.y();
        boolean reachedSearch = false; // un chemin a-t-il ete construit (on a cherche le 2x2) ?
        boolean doorBlocked = false;   // la case devant la porte est occupee

        for (int maxLen = 2; maxLen <= 7; maxLen++) {
            int dx = baseDx, dy = baseDy;
            int cx = porte.x(), cy = porte.y();
            List<Point> pathCells = new ArrayList<>();
            Map<Point, Set<Point>> tmpAdj = DungeonTreeBuilder.copyAdj(adj);
            Point curTmp = porte;

            boolean failed = false;
            for (int i = 0; i < maxLen; i++) {
                Point straight = new Point(cx + dx, cy + dy);
                // La porte coupe la ligne droite : au 1er pas on ne compte pas la run arriere du couloir.
                boolean straightOk = !straight.isOutOfBounds() && !tmpAdj.containsKey(straight)
                        && (i == 0 || DungeonConstraints.colinearRunAfterEdge(curTmp, straight, tmpAdj) <= DungeonGenerator.MAX_COLINEAR_RUN);
                if (i == 0 && !straightOk) { doorBlocked = true; failed = true; break; }
                boolean goStraight = (i == 0) || (straightOk && rng.nextFloat() < 0.35f);
                int ndx = dx, ndy = dy;
                if (!goStraight) {
                    int[][] perp = {{dy, -dx}, {-dy, dx}};
                    boolean turned = false;
                    int startP = rng.nextInt(2);
                    for (int k = 0; k < 2; k++) {
                        int[] turn = perp[(startP + k) % 2];
                        Point t = new Point(cx + turn[0], cy + turn[1]);
                        if (t.isOutOfBounds() || tmpAdj.containsKey(t)) continue;
                        if (DungeonConstraints.colinearRunAfterEdge(curTmp, t, tmpAdj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                        ndx = turn[0]; ndy = turn[1];
                        dx = ndx; dy = ndy;
                        turned = true; break;
                    }
                    if (!turned) {
                        if (!straightOk) { failed = true; break; }
                        ndx = dx; ndy = dy;
                        goStraight = true;
                    }
                } else {
                    ndx = dx; ndy = dy;
                }
                Point next = new Point(cx + ndx, cy + ndy);
                if (tmpAdj.containsKey(next) || next.isOutOfBounds()) { failed = true; break; }
                if (i > 0 && DungeonConstraints.colinearRunAfterEdge(curTmp, next, tmpAdj) > DungeonGenerator.MAX_COLINEAR_RUN) { failed = true; break; }
                tmpAdj.putIfAbsent(curTmp, new HashSet<>());
                tmpAdj.putIfAbsent(next, new HashSet<>());
                tmpAdj.get(curTmp).add(next);
                tmpAdj.get(next).add(curTmp);
                pathCells.add(next);
                curTmp = next;
                cx = next.x(); cy = next.y();
            }
            if (failed || pathCells.size() < 2) { if (!failed) DungeonGenerator.fail("tavern:pathTooShort"); continue; }
            reachedSearch = true;

            Point t1 = new Point(cx + dx, cy + dy);
            Point lastPath = pathCells.get(pathCells.size() - 1);
            if (t1.isOutOfBounds() || adj.containsKey(t1)
                    || DungeonConstraints.colinearRunAfterEdge(lastPath, t1, tmpAdj) > DungeonGenerator.MAX_COLINEAR_RUN) {
                int[][] perp = {{dy, -dx}, {-dy, dx}};
                boolean okT = false;
                for (int[] turn : perp) {
                    Point cand = new Point(cx + turn[0], cy + turn[1]);
                    if (cand.isOutOfBounds() || adj.containsKey(cand) || tmpAdj.containsKey(cand)) continue;
                    if (DungeonConstraints.colinearRunAfterEdge(lastPath, cand, tmpAdj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                    t1 = cand; dx = turn[0]; dy = turn[1]; okT = true; break;
                }
                if (!okT) continue;
            }

            DungeonCompositeRooms.Placement tavern = planTavernAt(adj, tmpAdj, t1, dx, dy);
            if (tavern == null) {
                int rdx = dx, rdy = dy;
                for (int rot = 0; rot < 3 && tavern == null; rot++) {
                    int ndx = -rdy, ndy = rdx; // quart de tour horaire
                    rdx = ndx; rdy = ndy;
                    Point rt = new Point(cx + rdx, cy + rdy);
                    if (rt.isOutOfBounds() || adj.containsKey(rt) || tmpAdj.containsKey(rt)) continue;
                    if (DungeonConstraints.colinearRunAfterEdge(lastPath, rt, tmpAdj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                    tavern = planTavernAt(adj, tmpAdj, rt, rdx, rdy);
                }
            }
            if (tavern == null) continue;

            Set<Point> pathSet = new HashSet<>();
            Point cur = porte;
            for (Point cell : pathCells) {
                pathSet.add(cell); adj.put(cell, new HashSet<>()); adj.get(cell).add(cur); adj.get(cur).add(cell); cur = cell;
            }
            DungeonCompositeRooms.place(adj, cur, tavern);

            TAVERN_LEN_OK.merge(maxLen, 1, Integer::sum);
            TavernResult tr = new TavernResult();
            tr.tavern = tavern.labelPoints();
            tr.exitPoint = tavern.exitPoint(); tr.pathSet = pathSet;
            return tr;
        }
        DungeonGenerator.fail(reachedSearch ? "tavern:noFit" : (doorBlocked ? "tavern:doorStraightBlocked" : "tavern:noPath"));
        return null;
    }

    private static DungeonCompositeRooms.Placement planTavernAt(Map<Point, Set<Point>> adj,
                                                               Map<Point, Set<Point>> tmpAdj,
                                                               Point anchor, int dx, int dy) {
        Point pT2 = anchor.move(dx, dy);
        Point pExit = anchor.move(-dy * 2, dx * 2);
        if (pT2.isOutOfBounds() || pExit.isOutOfBounds()
                || adj.containsKey(pT2) || adj.containsKey(pExit)
                || tmpAdj.containsKey(pT2) || tmpAdj.containsKey(pExit)) return null;
        return DungeonCompositeRooms.plan(adj, anchor, dx, dy, DungeonCompositeRooms.TAVERN);
    }

    private static Point findPointByValue(Map<Point, RoomType> map, RoomType value) {
        if (map == null || value == null) return null;
        for (var e : map.entrySet()) if (value == e.getValue()) return e.getKey();
        return null;
    }

    private static boolean isStraight(Point p1, Point p2) {
        return p1.x() == p2.x() || p1.y() == p2.y();
    }

    static int placeMonster5OnDoorPaths(Map<Point, RoomType> labels, Map<Point, Set<Point>> adj,
                                                 Point startPoint) {
        int placed = 0;
        Point door = findPointByValue(labels, RoomType.DOOR_1);
        if (door == null) { DungeonGenerator.fail("P4:noM5:noDoor"); return 0; }
        if (hasM5WithGapBeforeDoor(door, labels, adj, startPoint)) placed++;
        else {
            Point candidate = findM5WithGapBeforeDoor(door, labels, adj, startPoint);
            if (candidate != null) { labels.put(candidate, RoomType.MONSTER_5); placed++; }
            else DungeonGenerator.fail("P4:noM5:noSpot");
        }
        return placed;
    }

    private static boolean hasM5WithGapBeforeDoor(Point door, Map<Point, RoomType> labels,
                                                   Map<Point, Set<Point>> adj, Point startPoint) {
        Map<Point, Point> parent = bfsParents(startPoint, adj);
        Point p1 = parent.get(door);
        Point p2 = p1 != null ? parent.get(p1) : null;
        Point p3 = p2 != null ? parent.get(p2) : null;
        for (Point cand : new Point[]{p2, p3}) {
            if (cand != null && labels.get(cand) == RoomType.MONSTER_5) return true;
        }
        return false;
    }

    private static Map<Point, Point> bfsParents(Point start, Map<Point, Set<Point>> adj) {
        Map<Point, Point> parent = new HashMap<>();
        if (start == null) return parent;
        Deque<Point> q = new ArrayDeque<>();
        Set<Point> seen = new HashSet<>();
        q.add(start); seen.add(start);
        while (!q.isEmpty()) {
            Point cur = q.poll();
            for (Point nb : adj.getOrDefault(cur, Set.of())) {
                if (seen.add(nb)) { parent.put(nb, cur); q.add(nb); }
            }
        }
        return parent;
    }

    private static Point findM5WithGapBeforeDoor(Point door, Map<Point, RoomType> labels,
                                                  Map<Point, Set<Point>> adj, Point startPoint) {
        if (startPoint == null || door == null) return null;
        Map<Point, Point> parent = bfsParents(startPoint, adj);
        Point p1 = parent.get(door);
        // Recherche ELARGIE : p2, p3, p4... le long du chemin d'acces (jusqu'au gap max de
        // gapCellsAreCorridors), pour trouver une cellule de couloir DROITE quand p2/p3 sont
        // des virages. Meme regle (M5 sur couloir droit), juste plus de candidates.
        Point cand = p1 != null ? parent.get(p1) : null;
        int steps = 0;
        while (cand != null && steps < 5) {
            if (cand.equals(startPoint)) { DungeonGenerator.fail("P4:noM5:candStart"); }
            else if (!isReplaceableStraightCorridor(cand, labels, adj)) { /* sous-compteurs internes */ }
            else if (!DungeonConstraints.isFarFromAll(adj, cand, DungeonConstraints.monsterPoints(labels), DungeonGenerator.MONSTER_MIN_DIST)) { DungeonGenerator.fail("P4:noM5:tooClose"); }
            else if (!gapCellsAreCorridors(cand, door, parent, labels, adj)) { DungeonGenerator.fail("P4:noM5:gapNotCorridor"); }
            else { M5_STEP_OK.merge(steps, 1, Integer::sum); return cand; }
            cand = parent.get(cand); steps++;
        }
        return null;
    }

    private static boolean isReplaceableStraightCorridor(Point cand, Map<Point, RoomType> labels,
                                                          Map<Point, Set<Point>> adj) {
        Set<Point> nb = adj.getOrDefault(cand, Set.of());
        if (nb.size() != 2) { DungeonGenerator.fail("P4:noM5:deg"); return false; }
        List<Point> nbs = new ArrayList<>(nb);
        if (!isStraight(nbs.get(0), nbs.get(1))) { DungeonGenerator.fail("P4:noM5:turn"); return false; }
        RoomType lbl = labels.get(cand);
        if (lbl != null && (lbl == RoomType.MONSTER_2 || lbl == RoomType.PRISON
                || lbl == RoomType.START || lbl == RoomType.LOOT_1
                || lbl == RoomType.MONSTER_1 || lbl == RoomType.MONSTER_3
                || lbl == RoomType.FOUNTAIN || lbl == RoomType.OGRE
                || lbl == RoomType.DOOR_1 || lbl == RoomType.DOOR_2
                || lbl.isTavern() || lbl.isCamp())) {
            DungeonGenerator.fail("P4:noM5:labelSpecial");
            return false;
        }
        boolean ok = lbl == null
                || RoomType.CORRIDORS_P1_P2.contains(lbl)
                || lbl == RoomType.WELL
                || lbl == RoomType.MONSTER_4
                || lbl == RoomType.MONSTER_5
                || lbl == RoomType.I2;
        if (!ok) DungeonGenerator.fail("P4:noM5:labelOther");
        return ok;
    }

    private static boolean gapCellsAreCorridors(Point from, Point door, Map<Point, Point> parent,
                                                 Map<Point, RoomType> labels, Map<Point, Set<Point>> adj) {
        Point cur = parent.get(door);
        int guard = 0;
        while (cur != null && !cur.equals(from) && guard++ < 8) {
            Set<Point> nb = adj.getOrDefault(cur, Set.of());
            if (nb.size() != 2) return false;
            Shape sh = DungeonLabels.shapeOf(nb);
            if (sh != Shape.STRAIGHT && sh != Shape.TURN) return false;
            RoomType lbl = labels.get(cur);
            if (lbl != null) {
                boolean okGap = RoomType.CORRIDORS_P1_P2.contains(lbl)
                        || lbl == RoomType.I2
                        || lbl == RoomType.WELL;
                if (!okGap) return false;
            }
            cur = parent.get(cur);
        }
        return cur != null && cur.equals(from);
    }
}
