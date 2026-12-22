package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.CampResult;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Shape;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.DungeonGenerator.TreeResult;

import java.util.*;

final class DungeonPhase {
    private DungeonPhase() {}

    static Map<Point, RoomType> analyzePart2(Map<Point, Set<Point>> adj, Point exitPoint,
                                                    Map<Point, RoomType> existingLabels, Set<Point> pathSet, Random rng) {
        DungeonLabelState labelState = new DungeonLabelState();
        labelState.putSpecials(existingLabels);
        labelState.setTheme(exitPoint, Theme.P12);
        labelState.putSpecial(exitPoint, DungeonLabels.labelForNeighbors(adj.get(exitPoint), Theme.P12, rng));
        Map<Point, RoomType> specials = labelState.specials();

        Set<Point> allLabeled = new HashSet<>(specials.keySet());
        List<Point> p2Nodes = new ArrayList<>();
        Map<Point, Integer> dist = new HashMap<>();
        Set<Point> seen = new HashSet<>(); Queue<Point> q = new LinkedList<>();
        q.add(exitPoint); seen.add(exitPoint); dist.put(exitPoint, 0);
        while (!q.isEmpty()) {
            Point n = q.poll();
            if (!allLabeled.contains(n)) p2Nodes.add(n);
            for (Point nb : adj.get(n)) {
                if (!seen.contains(nb)) {
                    seen.add(nb); q.add(nb); dist.put(nb, dist.get(n) + 1);
                }
            }
        }

        labelState.setTheme(p2Nodes, Theme.P12);

        List<Point> leaves = new ArrayList<>(), internals = new ArrayList<>();
        for (Point n : p2Nodes) { if (adj.get(n).size() == 1) leaves.add(n); else internals.add(n); }

        List<Point> cList = new ArrayList<>(), i2List = new ArrayList<>(), i3List = new ArrayList<>(), i4List = new ArrayList<>();
        for (Point node : internals) {
            int deg = adj.get(node).size();
            if (deg == 2) {
                List<Point> nb = new ArrayList<>(adj.get(node));
                if (isStraight(nb.get(0), nb.get(1))) cList.add(node); else i2List.add(node);
            } else if (deg == 3) i3List.add(node);
            else if (deg == 4) i4List.add(node);
        }
        Collections.shuffle(cList, rng);

        Point existingPorte2 = findPointByValue(specials, RoomType.DOOR_2);
        if (existingPorte2 != null) leaves.remove(existingPorte2);

        if (leaves.size() < 5) return null;
        long availCorr = cList.stream().filter(n -> !pathSet.contains(n) && !labelState.hasSpecial(n)).count();
        if (availCorr < 3) return null;

        Set<Point> monsters = DungeonConstraints.monsterPoints(specials);
        Set<Point> monsterSet = new HashSet<>();

        List<Point> ogreCands = new ArrayList<>(leaves);
        ogreCands.sort(Comparator.comparingInt((Point n) -> -dist.getOrDefault(n, 0)));
        Point ogreLeaf = null;
        for (Point n : ogreCands) {
            if (DungeonConstraints.isFarFromAll(adj, n, monsters, DungeonGenerator.OGRE_MIN_MONSTER_DIST)) { ogreLeaf = n; break; }
        }
        if (ogreLeaf == null) return null;
        labelState.putSpecial(ogreLeaf, RoomType.OGRE); monsterSet.add(ogreLeaf);
        Map<Point, Integer> ogreDist = DungeonConstraints.bfsDistances(adj, ogreLeaf);
        List<Point> remain = new ArrayList<>(leaves);
        remain.remove(ogreLeaf);
        Collections.shuffle(remain, rng);

        if (remain.isEmpty()) return null;
        labelState.putSpecial(remain.get(0), RoomType.FOUNTAIN);

        Point m3Leaf = firstLeafMonster(remain, adj, labelState, ogreDist, monsters);
        if (m3Leaf == null) return null;
        labelState.putSpecial(m3Leaf, RoomType.MONSTER_3); monsterSet.add(m3Leaf); monsters.add(m3Leaf);

        Point m1Leaf = firstLeafMonster(remain, adj, labelState, ogreDist, monsters);
        if (m1Leaf == null) return null;
        labelState.putSpecial(m1Leaf, RoomType.MONSTER_1); monsterSet.add(m1Leaf); monsters.add(m1Leaf);

        Point lootLeaf = null;
        for (Point n : remain) {
            if (labelState.hasSpecial(n)) continue;
            boolean hasAdj = false; for (Point nb : adj.get(n)) if (monsterSet.contains(nb)) { hasAdj = true; break; }
            if (!hasAdj) { lootLeaf = n; break; }
        }
        if (lootLeaf == null) { for (Point n : remain) { if (!labelState.hasSpecial(n)) { lootLeaf = n; break; } } }
        labelState.putSpecial(lootLeaf, RoomType.GARDE_MANGER);

        Point m4Corr = firstCorridorMonster(cList, pathSet, adj, labelState, ogreDist, monsters);
        if (m4Corr == null) return null;
        labelState.putSpecial(m4Corr, RoomType.MONSTER_4); monsterSet.add(m4Corr); monsters.add(m4Corr);

        Point m2Corr = firstCorridorMonster(cList, pathSet, adj, labelState, ogreDist, monsters);
        if (m2Corr == null) return null;
        labelState.putSpecial(m2Corr, RoomType.MONSTER_2); monsterSet.add(m2Corr); monsters.add(m2Corr);

        Point m5Corr = firstCorridorMonster(cList, pathSet, adj, labelState, ogreDist, monsters);
        if (m5Corr == null) return null;
        labelState.putSpecial(m5Corr, RoomType.MONSTER_5); monsterSet.add(m5Corr); monsters.add(m5Corr);

        List<Point> remC = new ArrayList<>();
        for (Point n : cList) { if (!labelState.hasSpecial(n)) remC.add(n); }
        if (remC.isEmpty()) return null;
        Point pn = null;
        for (Point n : remC) {
            if (!pathSet.contains(n)) {
                boolean adjSpecial = false;
                for (Point nb : adj.get(n)) {
                    RoomType lbl = specials.get(nb);
                    if (lbl != null && (lbl == RoomType.OGRE || lbl == RoomType.FOUNTAIN || lbl == RoomType.LOOT_1
                        || lbl == RoomType.GARDE_MANGER
                        || lbl == RoomType.MONSTER_1 || lbl == RoomType.MONSTER_2 || lbl == RoomType.MONSTER_3
                        || lbl == RoomType.MONSTER_4 || lbl == RoomType.MONSTER_5)) {
                        adjSpecial = true; break;
                    }
                }
                if (!adjSpecial) { pn = n; break; }
            }
        }
        if (pn == null) { for (Point n : remC) { if (!pathSet.contains(n)) { pn = n; break; } } }
        if (pn == null) pn = remC.get(0);
        labelState.putSpecial(pn, RoomType.WELL);
        remC.remove(pn);

        List<Point> genericOrder = new ArrayList<>();
        genericOrder.addAll(leaves);
        genericOrder.addAll(remC);
        genericOrder.addAll(i2List);
        genericOrder.addAll(i3List);
        genericOrder.addAll(i4List);
        Map<Point, RoomType> finalLabels = labelState.buildLabels(adj, rng, genericOrder);

        if (!validatePart2SpecialShapes(finalLabels, adj)) return null;
        if (!DungeonConstraints.enforceDeadEndAfterTurn(finalLabels, adj, rng)) return null;
        if (!validatePart2SpecialShapes(finalLabels, adj)) return null;
        return finalLabels;
    }

    /**
     * Transition P2 -> P3 : Porte2 -> Camp central.
     * - une sortie mène au Campement (P2), dont la sortie devient le point de
     *   départ de l'arbre P3 ;
     * - l'autre sortie est un simple prolongement de caverne libre (l'Intendant
     *   est désormais placé indépendamment dans P3).
     */
    static CampResult placeCampAndPath(Map<Point, Set<Point>> adj, Point porte2, Random rng) {
        if (adj.get(porte2) == null || adj.get(porte2).isEmpty()) return null;
        Map<Point, Set<Point>> work = DungeonTreeBuilder.copyAdj(adj);
        Point porteParent = work.get(porte2).iterator().next();
        Set<Point> allPathCells = new HashSet<>();
        Map<RoomType, Point> allNodes = new LinkedHashMap<>();

        DungeonCompositeRooms.Placement central = appendBranch(
            work, porte2, porteParent, DungeonCompositeRooms.CAMP_CENTRAL, rng, allPathCells, 2, true);
        if (central == null) return null;
        allNodes.putAll(central.labelPoints());
        List<Point> exits = central.exitPoints();
        if (exits.size() < 2) return null;

        Point exitCamp = exits.get(0);
        allPathCells.add(exitCamp);
        Point campParent = work.get(exitCamp) == null || work.get(exitCamp).isEmpty()
            ? null : work.get(exitCamp).iterator().next();
        if (campParent == null) return null;
        DungeonCompositeRooms.Placement camp = appendBranch(
            work, exitCamp, campParent, DungeonCompositeRooms.CAMP, rng, allPathCells, 1, false);
        if (camp == null) return null;
        allNodes.putAll(camp.labelPoints());

        Point exitOther = exits.get(1);
        allPathCells.add(exitOther);
        Point otherParent = work.get(exitOther) == null || work.get(exitOther).isEmpty()
            ? null : work.get(exitOther).iterator().next();
        if (otherParent == null || !appendCaveSpur(work, exitOther, otherParent, rng, allPathCells)) return null;

        adj.clear();
        for (var e : work.entrySet()) adj.put(e.getKey(), new HashSet<>(e.getValue()));

        CampResult cr = new CampResult();
        cr.campExit = camp.exitPoint();
        cr.campPathSet = allPathCells;
        cr.campNodes = allNodes;
        return cr;
    }

    /** Prolongement de caverne : 2 cellules dont un virage, fin en cul-de-sac valide. */
    private static boolean appendCaveSpur(Map<Point, Set<Point>> adj, Point start, Point parent,
                                          Random rng, Set<Point> allPathCells) {
        Map<Point, Set<Point>> work = DungeonTreeBuilder.copyAdj(adj);
        int baseDx = start.x() - parent.x(), baseDy = start.y() - parent.y();
        List<int[]> dirs = new ArrayList<>();
        dirs.add(new int[]{baseDx, baseDy});
        for (int[] d : DungeonGenerator.DIR_OFFSET) {
            if ((d[0] != baseDx || d[1] != baseDy) && (d[0] != -baseDx || d[1] != -baseDy)) {
                dirs.add(d);
            }
        }
        Collections.shuffle(dirs, rng);
        for (int[] d1 : dirs) {
            Point a = start.move(d1[0], d1[1]);
            if (a.isOutOfBounds() || work.containsKey(a)) continue;
            if (DungeonConstraints.colinearRunAfterEdge(start, a, work) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
            int[][] perps = {{d1[1], -d1[0]}, {-d1[1], d1[0]}};
            int first = rng.nextInt(2);
            for (int k = 0; k < 2; k++) {
                int[] d2 = perps[(first + k) % 2];
                Point b = a.move(d2[0], d2[1]);
                if (b.isOutOfBounds() || work.containsKey(b) || b.equals(start)) continue;
                Map<Point, Set<Point>> trial = DungeonTreeBuilder.copyAdj(work);
                trial.putIfAbsent(a, new HashSet<>());
                trial.putIfAbsent(b, new HashSet<>());
                trial.get(start).add(a); trial.get(a).add(start);
                trial.get(a).add(b); trial.get(b).add(a);
                if (DungeonConstraints.colinearRunAfterEdge(a, b, trial) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                adj.clear();
                for (var e : trial.entrySet()) adj.put(e.getKey(), new HashSet<>(e.getValue()));
                allPathCells.add(a);
                allPathCells.add(b);
                return true;
            }
        }
        return false;
    }

    /**
     * Ajoute un court chemin depuis {@code start} (dans la direction start-parent)
     * puis place un composite devant l'extremite. Transactionnel : n'affecte
     * {@code adj} qu'en cas de succes complet.
     */
    private static DungeonCompositeRooms.Placement appendBranch(Map<Point, Set<Point>> adj,
            Point start, Point parent, DungeonCompositeRooms.Spec spec, Random rng,
            Set<Point> allPathCells, int minLen, boolean requireFirstStraight) {
        int baseDx = start.x() - parent.x();
        int baseDy = start.y() - parent.y();
        if (baseDx == 0 && baseDy == 0) return null;
        int maxExtra = Math.max(1, 2);
        for (int extra = 0; extra <= maxExtra; extra++) {
            int desiredLen = minLen + extra;
            Map<Point, Set<Point>> work = DungeonTreeBuilder.copyAdj(adj);
            List<Point> path = new ArrayList<>();
            Point cur = start;
            int dx = baseDx, dy = baseDy;
            boolean okPath = true;
            for (int i = 0; i < desiredLen; i++) {
                Point straight = cur.move(dx, dy);
                // Le 1er pas d'une porte doit rester droit (shape DOOR_2 STRAIGHT) et saute
                // le test de colinearite (la porte coupe la ligne). Les noeuds de sortie
                // virtuels, eux, sont de vraies cellules de couloir qui peuvent tourner.
                boolean firstMustStraight = i == 0 && requireFirstStraight;
                boolean colinearOk = firstMustStraight
                        || DungeonConstraints.colinearRunAfterEdge(cur, straight, work) <= DungeonGenerator.MAX_COLINEAR_RUN;
                boolean straightOk = !straight.isOutOfBounds() && !work.containsKey(straight) && colinearOk;
                if (firstMustStraight && !straightOk) { okPath = false; break; }
                boolean goStraight = straightOk && (i == 0 || rng.nextFloat() < 0.72f);
                Point next;
                if (goStraight) {
                    next = straight;
                } else {
                    int[][] perp = {{dy, -dx}, {-dy, dx}};
                    boolean turned = false;
                    int first = rng.nextInt(2);
                    next = null;
                    for (int k = 0; k < 2; k++) {
                        int[] t = perp[(first + k) % 2];
                        Point cand = cur.move(t[0], t[1]);
                        if (cand.isOutOfBounds() || work.containsKey(cand)) continue;
                        if (DungeonConstraints.colinearRunAfterEdge(cur, cand, work) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                        dx = t[0]; dy = t[1]; next = cand; turned = true; break;
                    }
                    if (!turned) { okPath = false; break; }
                }
                work.putIfAbsent(next, new HashSet<>());
                work.get(cur).add(next); work.get(next).add(cur);
                path.add(next);
                cur = next;
            }
            if (!okPath || path.size() < minLen) continue;

            int[][] dirs = {{dx, dy}, {-dy, dx}, {dy, -dx}, {-dx, -dy}};
            int startDir = rng.nextInt(4);
            for (int k = 0; k < 4; k++) {
                int[] d = dirs[(startDir + k) % 4];
                int rdx = d[0], rdy = d[1];
                Point ct = cur.move(rdx, rdy);
                if (ct.isOutOfBounds() || work.containsKey(ct)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(cur, ct, work) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                DungeonCompositeRooms.Placement placement =
                    DungeonCompositeRooms.plan(work, ct, rdx, rdy, spec, Set.of());
                if (placement == null) continue;
                DungeonCompositeRooms.place(work, cur, placement);
                adj.clear();
                for (var e : work.entrySet()) adj.put(e.getKey(), new HashSet<>(e.getValue()));
                allPathCells.addAll(path);
                return placement;
            }
        }
        return null;
    }

    private static boolean monsterSpotOk(Map<Point, Set<Point>> adj, Point n,
                                         Map<Point, Integer> ogreDist, Set<Point> monsters) {
        if (ogreDist.getOrDefault(n, Integer.MAX_VALUE) < DungeonGenerator.OGRE_MIN_MONSTER_DIST) return false;
        return DungeonConstraints.isFarFromAll(adj, n, monsters, DungeonGenerator.MONSTER_MIN_DIST);
    }

    private static Point firstLeafMonster(List<Point> leaves, Map<Point, Set<Point>> adj,
                                          DungeonLabelState labelState, Map<Point, Integer> ogreDist,
                                          Set<Point> monsters) {
        for (Point n : leaves) {
            if (labelState.hasSpecial(n)) continue;
            if (monsterSpotOk(adj, n, ogreDist, monsters)) return n;
        }
        return null;
    }

    private static Point firstCorridorMonster(List<Point> corridors, Set<Point> pathSet,
                                              Map<Point, Set<Point>> adj, DungeonLabelState labelState,
                                              Map<Point, Integer> ogreDist, Set<Point> monsters) {
        for (Point n : corridors) {
            if (pathSet.contains(n) || labelState.hasSpecial(n)) continue;
            if (monsterSpotOk(adj, n, ogreDist, monsters)) return n;
        }
        return null;
    }

    private static boolean validatePart2SpecialShapes(Map<Point, RoomType> labels, Map<Point, Set<Point>> adj) {
        for (var e : labels.entrySet()) {
            RoomType label = e.getValue();
            if (label == null) continue;
            Shape shape = DungeonLabels.shapeOf(adj.getOrDefault(e.getKey(), Set.of()));
            if (label == RoomType.OGRE || label == RoomType.FOUNTAIN
                    || label == RoomType.MONSTER_1 || label == RoomType.MONSTER_3
                    || label == RoomType.LOOT_1 || label == RoomType.GARDE_MANGER) {
                if (shape != Shape.DEAD_END) return false;
            } else if (label == RoomType.MONSTER_2 || label == RoomType.MONSTER_4
                    || label == RoomType.MONSTER_5 || label == RoomType.WELL) {
                if (shape != Shape.STRAIGHT) return false;
            }
        }
        return true;
    }

    private static Point findPointByValue(Map<Point, RoomType> map, RoomType value) {
        if (map == null || value == null) return null;
        for (var e : map.entrySet()) if (value == e.getValue()) return e.getKey();
        return null;
    }

    private static boolean isStraight(Point p1, Point p2) {
        return p1.x() == p2.x() || p1.y() == p2.y();
    }

    static TreeResult generatePart2Tree(Point startPoint, Set<Point> blocked, Random rng) {
        return generatePart2TrunkTree(startPoint, blocked, rng);
    }

    static TreeResult generatePart2TrunkTree(Point startPt, Set<Point> blocked, Random rng) {
        Map<Point, Set<Point>> adj = new HashMap<>();
        Set<Point> occupied = new HashSet<>(blocked != null ? blocked : Set.of());
        Point start = startPt != null ? startPt : new Point(DungeonGenerator.GRID_SIZE / 2, DungeonGenerator.GRID_SIZE / 2);
        adj.put(start, new HashSet<>());
        occupied.add(start);
        List<int[]> dirs = new ArrayList<>(Arrays.asList(DungeonGenerator.DIR_OFFSET));
        Collections.shuffle(dirs, rng);
        int dir = -1;
        for (int[] d : dirs) {
            Point target = start.move(d);
            if (!target.isOutOfBounds() && !occupied.contains(target)) {
                for (int i = 0; i < 4; i++)
                    if (DungeonGenerator.DIR_OFFSET[i][0] == d[0] && DungeonGenerator.DIR_OFFSET[i][1] == d[1]) { dir = i; break; }
                break;
            }
        }
        if (dir < 0) {
            TreeResult tr = new TreeResult(); tr.startPoint = start; tr.startKey = start.key(); tr.startX = start.x(); tr.startY = start.y(); tr.adj = adj; return tr;
        }
        Point c = start.move(DungeonGenerator.DIR_OFFSET[dir]);
        DungeonTreeBuilder.addEdge(adj, occupied, start, c);
        List<Point> trunkCells = new ArrayList<>(); trunkCells.add(c);
        List<Point> branchRoots = new ArrayList<>(); List<Integer> branchDirs = new ArrayList<>();
        int trunkTarget = DungeonGenerator.PART2_TRUNK_MIN + rng.nextInt(DungeonGenerator.PART2_TRUNK_MAX - DungeonGenerator.PART2_TRUNK_MIN + 1);
        for (int t = 1; t < trunkTarget; t++) {
            int runIfStraight = DungeonConstraints.colinearRunAfterEdge(c, c.move(DungeonGenerator.DIR_OFFSET[dir]), adj);
            boolean forceTurn = runIfStraight > DungeonGenerator.MAX_COLINEAR_RUN;
            boolean maybeTurn = runIfStraight >= 2 && rng.nextFloat() < 0.40f;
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
            if (t < trunkTarget - 3 && rng.nextFloat() < 0.55f) {
                int pDir = (dir + (rng.nextBoolean() ? 1 : 3)) % 4;
                // Differe : les mini-arbres du tronc poussent APRES la reservation de trunkEnd,
                // pour ne pas squatter ses voisins (cause de P2:noExit). Ils sont conserves.
                branchRoots.add(n); branchDirs.add(pDir);
            }
        }
        Point trunkEnd = trunkCells.isEmpty() ? start : trunkCells.get(trunkCells.size() - 1);
        // Reserve l'espace autour de trunkEnd (tous les voisins sauf le parent du tronc) :
        // la sequence de Porte2 peut ainsi TOUJOURS demarrer (droit ou virage), sans exempter
        // la limite globale de colinearite. Evite P2:noExit par congestion.
        if (!trunkCells.isEmpty()) {
            Point exitParent = trunkCells.size() >= 2 ? trunkCells.get(trunkCells.size() - 2) : start;
            for (int[] d : DungeonGenerator.DIR_OFFSET) {
                Point nb = trunkEnd.move(d);
                if (nb.equals(exitParent)) continue;
                if (!nb.isOutOfBounds()) occupied.add(nb);
            }
        }
        if (!trunkCells.isEmpty()) { int side = (dir + (rng.nextBoolean() ? 1 : 3)) % 4; growMiniTreeBounded(trunkEnd, side, adj, occupied, rng); }
        // Mini-arbres du tronc differes : pousses APRES la reservation (donc ils respectent
        // les voisins liberes de trunkEnd tout en restant presents dans le donjon).
        for (int bi = 0; bi < branchRoots.size(); bi++) growMiniTreeBounded(branchRoots.get(bi), branchDirs.get(bi), adj, occupied, rng);
        int targetSize = DungeonGenerator.PART2_TARGET_MIN + rng.nextInt(DungeonGenerator.PART2_TARGET_MAX - DungeonGenerator.PART2_TARGET_MIN + 1);
        int ci3 = 0, ci4 = 0;
        for (Set<Point> nb : adj.values()) { int d = nb.size(); if (d == 3) ci3++; else if (d == 4) ci4++; }
        while (adj.size() < targetSize) {
            List<Point[]> candidates = new ArrayList<>();
            for (Point node : adj.keySet()) {
                if (node.equals(start) || node.equals(trunkEnd)) continue;
                int deg = adj.get(node).size(); if (deg >= 4) continue;
                if (deg == 2 && ci3 >= DungeonGenerator.PART2_MAX_I3) continue;
                if (deg == 3 && ci4 >= 1) continue;
                for (int[] d : DungeonGenerator.DIR_OFFSET) {
                    Point next = node.move(d);
                    if (next.isOutOfBounds() || occupied.contains(next)) continue;
                    if (DungeonConstraints.colinearRunAfterEdge(node, next, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                    int w = trunkCells.contains(node) ? 2 : 1;
                    for (int wi = 0; wi < w; wi++) candidates.add(new Point[]{node, next});
                }
            }
            if (candidates.isEmpty()) break;
            Point[] choice = candidates.get(rng.nextInt(candidates.size()));
            DungeonTreeBuilder.addEdge(adj, occupied, choice[0], choice[1]);
            int nd = adj.get(choice[0]).size(); if (nd == 3) ci3++; else if (nd == 4) ci4++;
        }
        // (B) "pas de cul-droit" a la source, sur l'arbre P2 (en protegeant start ET trunkEnd,
        // references ensuite par la sequence de sortie).
        DungeonTreeBuilder.fixStraightLeaves(adj, occupied, Set.of(start, trunkEnd));
        TreeResult tr = new TreeResult(); tr.startPoint = start; tr.startKey = start.key(); tr.startX = start.x(); tr.startY = start.y(); tr.adj = adj; tr.trunkEnd = trunkEnd; tr.trunkEndDir = dir;
        return tr;
    }

    static void growMiniTreeBounded(Point root, int pDir, Map<Point, Set<Point>> adj, Set<Point> occupied, Random rng) {
        Point n = root.move(DungeonGenerator.DIR_OFFSET[pDir]);
        if (n.isOutOfBounds() || occupied.contains(n)) return;
        if (DungeonConstraints.colinearRunAfterEdge(root, n, adj) > DungeonGenerator.MAX_COLINEAR_RUN) return;
        DungeonTreeBuilder.addEdge(adj, occupied, root, n);
        int cDir = pDir; Point c = n;
        int branchLen = 1 + rng.nextInt(3);
        for (int i = 0; i < branchLen; i++) {
            boolean mustTurn = DungeonConstraints.colinearRunAfterEdge(c, c.move(DungeonGenerator.DIR_OFFSET[cDir]), adj) > DungeonGenerator.MAX_COLINEAR_RUN;
            if (mustTurn || rng.nextFloat() < 0.4f) cDir = (cDir + (rng.nextBoolean() ? 1 : 3)) % 4;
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

    /** Rollback d'une tentative d'appendP2ExitSequence : retire noeuds et aretes ajoutes. */
    private static void rollbackAppend(Map<Point, Set<Point>> adj, List<Point> addedNodes, List<Point[]> addedEdges) {
        for (Point[] e : addedEdges) {
            Set<Point> a = adj.get(e[0]); if (a != null) a.remove(e[1]);
            Set<Point> b = adj.get(e[1]); if (b != null) b.remove(e[0]);
        }
        for (Point p : addedNodes) adj.remove(p);
    }

    static Point appendP2ExitSequence(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                              Point trunkEnd, int trunkEndDir, Set<Point> blocked, Random rng) {
        if (trunkEnd == null || trunkEndDir < 0) return null;
        Set<Point> occupied = new HashSet<>(adj.keySet());
        if (blocked != null) occupied.addAll(blocked);
        int dir = trunkEndDir; Point cursor = trunkEnd;
        List<Point> chain = new ArrayList<>();
        // Transaction : en cas d'echec, l'adjacence est laissee INTACTE (essais de plusieurs points).
        List<Point> addedNodes = new ArrayList<>();
        List<Point[]> addedEdges = new ArrayList<>();
        int gap = 1 + rng.nextInt(2); int need = gap;
        for (int i = 0; i < need + 1; i++) {
            Point next = null; int chosenDir = -1;
            int[] tryOrder = (i == 0) ? new int[]{dir, (dir + 1) % 4, (dir + 3) % 4, (dir + 2) % 4} : new int[]{dir, (dir + 1) % 4, (dir + 3) % 4};
            for (int td : tryOrder) {
                Point cand = cursor.move(DungeonGenerator.DIR_OFFSET[td]);
                if (cand.isOutOfBounds() || occupied.contains(cand) || adj.containsKey(cand)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(cursor, cand, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                // A-like : le dernier pas (porte2) doit laisser la case "devant" libre,
                // pour que le chemin du camp demarre TOUT DROIT (porte non pliee).
                if (i == need) {
                    Point beyond = cand.move(DungeonGenerator.DIR_OFFSET[td]);
                    if (beyond.isOutOfBounds() || occupied.contains(beyond) || adj.containsKey(beyond)) continue;
                }
                next = cand; chosenDir = td; break;
            }
            if (next == null) { rollbackAppend(adj, addedNodes, addedEdges); return null; }
            adj.putIfAbsent(cursor, new HashSet<>()); adj.putIfAbsent(next, new HashSet<>());
            adj.get(cursor).add(next); adj.get(next).add(cursor);
            addedNodes.add(next); addedEdges.add(new Point[]{cursor, next});
            occupied.add(next); dir = chosenDir; cursor = next;
            if (i < need) { chain.add(next); }
            else {
                for (Point gp : chain) {
                    if (adj.getOrDefault(gp, Set.of()).size() != 2) { rollbackAppend(adj, addedNodes, addedEdges); return null; }
                    Shape sh = DungeonLabels.shapeOf(adj.get(gp));
                    if (sh != Shape.STRAIGHT && sh != Shape.TURN) { rollbackAppend(adj, addedNodes, addedEdges); return null; }
                }
                DungeonLabelState labelState = new DungeonLabelState();
                labelState.setTheme(chain, Theme.P12);
                labelState.putSpecial(next, RoomType.DOOR_2);
                labels.putAll(labelState.buildLabels(adj, rng, chain));
                return next;
            }
        }
        rollbackAppend(adj, addedNodes, addedEdges);
        return null;
    }
}
