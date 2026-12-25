package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.DungeonGenerator.Theme;
import com.dungeonmod.worldgen.DungeonGenerator.TreeResult;

import java.util.*;

final class UpperFloorPhase {
    private UpperFloorPhase() {}

    private static final int P4_MAX_IJ3 = 2;
    private static final int P4_MAX_IJ4 = 1;
    /** P4 est desormais le biome grotte (P12), plus le donjon (DJ). */
    private static final Theme P4_THEME = Theme.P12;

    private static void putSpecial(DungeonLabelState labelState, Map<Point, RoomType> workingLabels,
                                   Point point, RoomType label) {
        labelState.putSpecial(point, label); workingLabels.put(point, label);
    }

    private static void putGeneric(DungeonLabelState labelState, Map<Point, RoomType> workingLabels,
                                   Point point, Theme theme, Set<Point> neighbors, Random rng) {
        labelState.setTheme(point, theme);
        workingLabels.put(point, DungeonLabels.labelForNeighbors(neighbors, theme, rng));
    }

    private static void putGenericWorking(DungeonLabelState labelState, Map<Point, RoomType> workingLabels,
                                          Point point, Theme theme, RoomType workingLabel) {
        labelState.setTheme(point, theme); workingLabels.put(point, workingLabel);
    }

    private static void labelTreeNodes(DungeonLabelState labelState, Map<Point, Set<Point>> tr,
                                       Map<Point, RoomType> topLabels, Point startPoint, Random rng) {
        List<Point> lf = new ArrayList<>(), co = new ArrayList<>(), i3 = new ArrayList<>(), i4 = new ArrayList<>();
        for (Point k : tr.keySet()) { int d = tr.get(k).size(); if (d == 1) lf.add(k); else if (d == 2) co.add(k); else if (d == 3) i3.add(k); else if (d == 4) i4.add(k); }
        if (tr.get(startPoint).size() == 1) putGenericWorking(labelState, topLabels, startPoint, P4_THEME, RoomType.pickC(rng));
        else putGeneric(labelState, topLabels, startPoint, P4_THEME, tr.get(startPoint), rng);
        for (Point k : i3) if (!topLabels.containsKey(k)) putGeneric(labelState, topLabels, k, P4_THEME, tr.get(k), rng);
        for (Point k : i4) if (!topLabels.containsKey(k)) putGeneric(labelState, topLabels, k, P4_THEME, tr.get(k), rng);
        for (Point k : co) if (!topLabels.containsKey(k)) putGeneric(labelState, topLabels, k, P4_THEME, tr.get(k), rng);
        for (Point k : lf) if (!topLabels.containsKey(k)) putGeneric(labelState, topLabels, k, P4_THEME, tr.get(k), rng);
        for (Point ip : i4) {
            for (Point nb : tr.get(ip)) {
                RoomType lbl = topLabels.get(nb);
                if (lbl == null || !lbl.isCaveCorridor()) continue;
                List<Point> nAd = new ArrayList<>(tr.get(nb));
                if (nAd.size() != 2) continue;
                Point a0 = nAd.get(0), a1 = nAd.get(1);
                if ((a1.x() - a0.x()) * (nb.x() - ip.x()) + (a1.y() - a0.y()) * (nb.y() - ip.y()) == 0)
                    putGenericWorking(labelState, topLabels, nb, P4_THEME, RoomType.I2);
            }
        }
    }

    /**
     * Village gobelin accroché à un cul-de-sac de l'étage. Chaque candidat est
     * construit de façon transactionnelle (état local) : si l'arbre ou le trône
     * échoue, on essaie un autre cul-de-sac sans polluer le reste de P4.
     */
    private static boolean placeGoblinVillage(DungeonLabelState labelState, Map<Point, Set<Point>> adj,
                                               Map<Point, RoomType> topLabels, Map<Point, Set<Point>> gt,
                                               Set<Point> globalOccupied, Set<Point> goblinCells, Random rng) {
        List<Point> candidates = new ArrayList<>();
        for (Point k : gt.keySet()) if (topLabels.get(k) == RoomType.CUL) candidates.add(k);
        Collections.shuffle(candidates, rng);
        for (Point gLeaf : candidates) {
            Set<Point> gLeafAdj = gt.get(gLeaf);
            if (gLeafAdj == null || gLeafAdj.size() != 1) continue;
            Point parent = gLeafAdj.iterator().next();
            int dx = gLeaf.x() - parent.x(), dy = gLeaf.y() - parent.y();
            Point firstGob = gLeaf.move(dx, dy);
            if (firstGob.isOutOfBounds() || globalOccupied.contains(firstGob)) continue;

            DungeonLabelState trial = new DungeonLabelState();
            trial.absorbLabels(topLabels);
            Map<Point, RoomType> trialLabels = new HashMap<>(topLabels);
            Set<Point> trialOccupied = new HashSet<>(globalOccupied);
            trialOccupied.add(firstGob);
            putSpecial(trial, trialLabels, gLeaf, RoomType.GOBLIN_DOOR);

            Map<Point, Set<Point>> ga = new HashMap<>();
            ga.put(gLeaf, new HashSet<>());
            ga.put(firstGob, new HashSet<>());
            ga.get(gLeaf).add(firstGob);
            ga.get(firstGob).add(gLeaf);
            TreeResult gobRaw = DungeonTreeBuilder.generateRawTree(20, 25, 3, 1, 2, firstGob,
                    trialOccupied, DungeonGenerator.MAX_COLINEAR_RUN, rng);
            if (gobRaw.adj.size() < 6) continue;
            for (var e : gobRaw.adj.entrySet()) {
                ga.putIfAbsent(e.getKey(), new HashSet<>());
                ga.get(e.getKey()).addAll(e.getValue());
            }
            if (ga.get(gLeaf).size() > 2) {
                Point keepNb = null;
                for (Point nb : ga.get(gLeaf)) {
                    if (!nb.equals(parent)) { keepNb = nb; break; }
                }
                for (Point nb : new ArrayList<>(ga.get(gLeaf))) {
                    if (!nb.equals(parent) && !nb.equals(keepNb)) {
                        ga.get(nb).remove(gLeaf);
                        ga.get(gLeaf).remove(nb);
                    }
                }
            }
            trial.setTheme(ga.keySet(), Theme.GOBLIN);

            List<Point> gl = new ArrayList<>(), gco = new ArrayList<>(), gi3 = new ArrayList<>(), gi4 = new ArrayList<>();
            for (Point k : ga.keySet()) {
                if (k.equals(gLeaf)) continue;
                int d = ga.get(k).size();
                if (d == 1) gl.add(k);
                else if (d == 2) gco.add(k);
                else if (d == 3) gi3.add(k);
                else if (d == 4) gi4.add(k);
            }
            for (Point k : gi3) if (!trialLabels.containsKey(k)) putGeneric(trial, trialLabels, k, Theme.GOBLIN, ga.get(k), rng);
            for (Point k : gi4) if (!trialLabels.containsKey(k)) putGeneric(trial, trialLabels, k, Theme.GOBLIN, ga.get(k), rng);
            for (Point k : gco) {
                List<Point> nb2 = new ArrayList<>(ga.get(k));
                if (isStraight(nb2.get(0), nb2.get(1))) {
                    putSpecial(trial, trialLabels, k, RoomType.GOBLIN_WELL);
                    break;
                }
            }
            Collections.shuffle(gl, rng);
            int gli = 0;
            if (gli < gl.size()) putSpecial(trial, trialLabels, gl.get(gli++), RoomType.GOBLIN_MARCH);
            if (gli < gl.size()) putSpecial(trial, trialLabels, gl.get(gli++), RoomType.GOBLIN_ARMORY);
            if (gli < gl.size()) putSpecial(trial, trialLabels, gl.get(gli++), RoomType.GOBLIN_TREASURE);

            // Trône : salle 1 (passage droit) -> salle 2 (cul-de-sac). Juste AVANT
            // la salle du roi, le predecesseur doit obligatoirement etre un couloir
            // ou une intersection gobeline generique (CG1, GI2 ou GI3).
            boolean thronePlaced = false;
            Point throneBefore = null;
            List<Point> leavesForThrone = new ArrayList<>(gl);
            Collections.shuffle(leavesForThrone, rng);
            for (Point leaf : leavesForThrone) {
                if (trial.hasSpecial(leaf)) continue;
                Point par = ga.get(leaf).size() == 1 ? ga.get(leaf).iterator().next() : null;
                if (par == null || trial.hasSpecial(par)) continue;
                if (ga.getOrDefault(par, Set.of()).size() != 2) continue;
                List<Point> pnb = new ArrayList<>(ga.get(par));
                if (!isStraight(pnb.get(0), pnb.get(1))) continue;
                Point gp = null;
                for (Point nb : pnb) if (!nb.equals(leaf)) { gp = nb; break; }
                if (gp == null || gp.equals(gLeaf) || trial.hasSpecial(gp)) continue;
                int gd = ga.getOrDefault(gp, Set.of()).size();
                if (gd != 2 && gd != 3) continue;
                putSpecial(trial, trialLabels, par, RoomType.GOBLIN_THRONE_1);
                putSpecial(trial, trialLabels, leaf, RoomType.GOBLIN_THRONE_2);
                throneBefore = gp;
                thronePlaced = true;
                break;
            }
            if (!thronePlaced) continue;
            for (Point k : gco) if (!trialLabels.containsKey(k)) putGeneric(trial, trialLabels, k, Theme.GOBLIN, ga.get(k), rng);
            for (Point k : gl) if (!trialLabels.containsKey(k)) putGeneric(trial, trialLabels, k, Theme.GOBLIN, ga.get(k), rng);

            List<Point> hl = new ArrayList<>();
            for (Point k : ga.keySet()) {
                if (k.equals(gLeaf) || k.equals(throneBefore)) continue;
                RoomType v = trialLabels.get(k);
                if (v == RoomType.CG1 || v == RoomType.GI2 || v == RoomType.CDG || v == RoomType.GI3 || v == RoomType.GI4) {
                    hl.add(k);
                }
            }
            Collections.shuffle(hl, rng);
            Set<Point> hs = new HashSet<>();
            int hMax = 3 + rng.nextInt(3);
            for (Point k : hl) {
                if (hs.size() >= hMax) break;
                int dk = ga.get(k).size();
                if (dk == 2) {
                    List<Point> nb2 = new ArrayList<>(ga.get(k));
                    if (isStraight(nb2.get(0), nb2.get(1))) continue;
                }
                boolean treeAdj = ga.getOrDefault(k, Set.of()).stream().anyMatch(hs::contains);
                if (treeAdj) continue;
                boolean adjSpecial = ga.getOrDefault(k, Set.of()).stream().anyMatch(nb -> {
                    RoomType vl = trialLabels.get(nb);
                    return vl == RoomType.GOBLIN_WELL || vl == RoomType.GOBLIN_MARCH
                            || vl == RoomType.GOBLIN_ARMORY || vl == RoomType.GOBLIN_TREASURE;
                });
                if (adjSpecial) continue;
                hs.add(k);
            }
            for (Point k : hs) {
                int d = ga.get(k).size();
                if (d == 3) putSpecial(trial, trialLabels, k, RoomType.GOBLIN_HOUSE_3);
                else if (d == 2) {
                    List<Point> nb2 = new ArrayList<>(ga.get(k));
                    if (!isStraight(nb2.get(0), nb2.get(1))) putSpecial(trial, trialLabels, k, RoomType.GOBLIN_HOUSE_2);
                } else if (d == 1) putSpecial(trial, trialLabels, k, RoomType.GOBLIN_HOUSE_1);
            }

            // Commit atomique.
            for (var e : ga.entrySet()) {
                adj.putIfAbsent(e.getKey(), new HashSet<>());
                adj.get(e.getKey()).addAll(e.getValue());
            }
            globalOccupied.addAll(ga.keySet());
            goblinCells.addAll(ga.keySet());
            goblinCells.add(gLeaf);
            topLabels.clear();
            topLabels.putAll(trialLabels);
            labelState.replaceWith(trial);
            return true;
        }
        return false;
    }

    // Stats par variante de chapelle (diagnostic) : cle = L<pathLen>T<turnAt>D<turnDir>.
    static final Map<String, Integer> CHAPEL_TRY = new LinkedHashMap<>();
    static final Map<String, Integer> CHAPEL_OK = new LinkedHashMap<>();

    private static void chapelTry(int pathLen, int turnAt, int turnDir) {
        CHAPEL_TRY.merge("L" + pathLen + "T" + turnAt + "D" + turnDir, 1, Integer::sum);
    }

    private static void chapelOk(int pathLen, int turnAt, int turnDir) {
        CHAPEL_OK.merge("L" + pathLen + "T" + turnAt + "D" + turnDir, 1, Integer::sum);
    }

    static String chapelReport() {
        StringBuilder sb = new StringBuilder();
        List<String> keys = new ArrayList<>(CHAPEL_TRY.keySet());
        Collections.sort(keys);
        for (String k : keys) {
            int t = CHAPEL_TRY.getOrDefault(k, 0), o = CHAPEL_OK.getOrDefault(k, 0);
            sb.append(k).append(":try=").append(t).append(" ok=").append(o)
              .append(String.format(java.util.Locale.ROOT, "(%.2f%%)", t == 0 ? 0.0 : 100.0 * o / t)).append("  ");
        }
        return sb.toString();
    }

    private record ChapelCryptTemplate(DungeonCompositeRooms.Spec spec,
                                       List<DungeonCompositeRooms.LocalPoint> pathLocals,
                                       int forward, int side) {}

    private static final int CHAPEL_PATH_LEN = 3;
    private static final int CHAPEL_TURN_AT = 1;
    private static final ChapelCryptTemplate CHAPEL_TURN_RIGHT = buildChapelCryptTemplate(1);
    private static final ChapelCryptTemplate CHAPEL_TURN_LEFT = buildChapelCryptTemplate(-1);

    /**
     * Gabarit fixe de la chapelle + crypte : chapelle 1→2, couloir de 3 cases
     * qui tourne au premier pas, puis crypte 1→2. Seule l'orientation du virage
     * change (deux variantes).
     */
    private static ChapelCryptTemplate buildChapelCryptTemplate(int turnDir) {
        DungeonCompositeRooms.Builder builder = DungeonCompositeRooms.Spec.builder()
                .name("CHAPEL_CRYPT")
                .entry(0, 0)
                .label(0, 0, RoomType.CHAPEL_1)
                .label(1, 0, RoomType.CHAPEL_2)
                .edge(0, 0, 1, 0);
        List<DungeonCompositeRooms.LocalPoint> pathLocals = new ArrayList<>();
        DungeonCompositeRooms.LocalPoint prev = new DungeonCompositeRooms.LocalPoint(1, 0);
        int forward = 1, side = 0, dForward = 1, dSide = 0;
        for (int step = 0; step < CHAPEL_PATH_LEN; step++) {
            if (step == CHAPEL_TURN_AT) {
                dForward = 0;
                dSide = turnDir;
            }
            forward += dForward;
            side += dSide;
            DungeonCompositeRooms.LocalPoint next = new DungeonCompositeRooms.LocalPoint(forward, side);
            builder.node(forward, side).edge(prev.forward(), prev.side(), forward, side);
            pathLocals.add(next);
            prev = next;
        }
        for (int step = 0; step < 2; step++) {
            forward += dForward;
            side += dSide;
            RoomType label = step == 0 ? RoomType.CRYPT_1 : RoomType.CRYPT_2;
            builder.label(forward, side, label).edge(prev.forward(), prev.side(), forward, side);
            prev = new DungeonCompositeRooms.LocalPoint(forward, side);
        }
        return new ChapelCryptTemplate(builder.exit(forward, side).build(), pathLocals, forward, side);
    }

    private static Set<Point> placeChapelAndCrypt(DungeonLabelState labelState, Map<Point, Set<Point>> adj,
                                             Map<Point, RoomType> topLabels, Map<Point, Set<Point>> ct,
                                             Point cs, Set<Point> globalOccupied, Random rng) {
        for (Point k : ct.keySet()) {
            RoomType leafLabel = topLabels.get(k);
            if (ct.get(k).size() != 1 || k.equals(cs) || leafLabel != RoomType.CUL) continue;
            Point parent = ct.get(k).iterator().next();
            int dx = k.x() - parent.x(), dy = k.y() - parent.y();
            if (k.move(dx, dy).isOutOfBounds() || globalOccupied.contains(k.move(dx, dy))) continue;
            Point preF2 = k.move(dx * 2, dy * 2);
            if (preF2.isOutOfBounds() || adj.containsKey(preF2) || globalOccupied.contains(preF2)) continue;

            boolean logged = false;
            for (int turnDir : new int[]{1, -1}) {
                ChapelCryptTemplate tpl = turnDir == 1 ? CHAPEL_TURN_RIGHT : CHAPEL_TURN_LEFT;
                chapelTry(CHAPEL_PATH_LEN, CHAPEL_TURN_AT, turnDir);
                Point maxCell = k.move(dx * tpl.forward() - dy * tpl.side(),
                        dy * tpl.forward() + dx * tpl.side());
                if (maxCell.isOutOfBounds() || adj.containsKey(maxCell) || globalOccupied.contains(maxCell)) continue;

                DungeonCompositeRooms.Placement placement = DungeonCompositeRooms.plan(
                        adj, k, dx, dy, tpl.spec(), Set.of(k));
                if (placement == null) continue;
                Point blockedCell = null;
                for (Point cell : placement.occupiedCells()) {
                    if (!cell.equals(k) && globalOccupied.contains(cell)) { blockedCell = cell; break; }
                }
                if (blockedCell != null) {
                    if (!logged) {
                        DungeonFailureLog.compositeReject(placement.name(), "GLOBAL_OCCUPIED", k,
                                "cellule=" + blockedCell.key() + " (turnDir=" + turnDir + ")");
                        logged = true;
                    }
                    continue;
                }
                DungeonCompositeRooms.place(adj, null, placement);
                globalOccupied.addAll(placement.occupiedCells());
                chapelOk(CHAPEL_PATH_LEN, CHAPEL_TURN_AT, turnDir);
                for (var e : placement.labelPoints().entrySet()) {
                    putSpecial(labelState, topLabels, e.getValue(), e.getKey());
                }
                for (int step = 0; step < tpl.pathLocals().size(); step++) {
                    Point pathPoint = placement.point(tpl.pathLocals().get(step));
                    RoomType label = step == CHAPEL_TURN_AT - 1 ? RoomType.I2 : RoomType.pickC(rng);
                    putGenericWorking(labelState, topLabels, pathPoint, Theme.P12, label);
                }
                return new HashSet<>(placement.occupiedCells());
            }
            DungeonFailureLog.compositeReject("CHAPEL_CRYPT", "NO_TURN_VARIANT", k, "all turnDir variants");
        }
        return Set.of();
    }

    private static void rebuildFinalLabels(Map<Point, RoomType> topLabels, Map<Point, Set<Point>> adj, Random rng) {
        DungeonLabelState labelState = new DungeonLabelState(); labelState.absorbLabels(topLabels);
        topLabels.clear(); topLabels.putAll(labelState.buildLabels(adj, rng));
    }

    static boolean generatePart4Tree(Map<Point, Set<Point>> adj, Map<Point, RoomType> topLabels,
                                              int hx, int hz, int level, Set<Point> externalBlocked,
                                              Random rng, Map<Point, Integer> rotationsOut) {
        DungeonLabelState labelState = new DungeonLabelState(); labelState.absorbLabels(topLabels);
        Point[] p4Exits = { new Point(hx, hz + 2, level), new Point(hx + 1, hz + 2, level), new Point(hx - 1, hz, level), new Point(hx + 2, hz, level), new Point(hx + 1, hz - 1, level) };
        List<Point> p4List = new ArrayList<>(Arrays.asList(p4Exits)); Collections.shuffle(p4List, rng);
        Set<Point> globalOccupied = new HashSet<>(externalBlocked == null ? Set.of() : externalBlocked);
        Point hubAnchor = new Point(hx, hz, level);
        DungeonRoomPlacement.reserveFootprint(adj, hubAnchor, RoomType.CENTRALE.size);
        globalOccupied.addAll(DungeonRoomPlacement.footprint(hubAnchor, RoomType.CENTRALE.size));
        List<Point> cjKeys = new ArrayList<>(), exitKeys = new ArrayList<>(); List<int[]> cjDirs = new ArrayList<>();
        for (Point pp : p4List) {
            int adx = 0, ady = 0; Point hk = null;
            if (pp.x() == hx && pp.y() == hz+2) { adx = 0; ady = 1; hk = new Point(hx, hz+1, level); }
            else if (pp.x() == hx+1 && pp.y() == hz+2) { adx = 0; ady = 1; hk = new Point(hx+1, hz+1, level); }
            else if (pp.x() == hx-1 && pp.y() == hz) { adx = -1; ady = 0; hk = new Point(hx, hz, level); }
            else if (pp.x() == hx+2 && pp.y() == hz) { adx = 1; ady = 0; hk = new Point(hx+1, hz, level); }
            else if (pp.x() == hx+1 && pp.y() == hz-1) { adx = 0; ady = -1; hk = new Point(hx+1, hz, level); }
            if (hk == null) continue;
            Point cjPt = pp.move(adx, ady);
            if (!cjPt.isOutOfBounds() && !globalOccupied.contains(cjPt)) {
                adj.putIfAbsent(pp, new HashSet<>()); adj.putIfAbsent(cjPt, new HashSet<>()); adj.get(pp).add(hk); adj.get(hk).add(pp);
                adj.get(pp).add(cjPt); adj.get(cjPt).add(pp); globalOccupied.add(pp); globalOccupied.add(cjPt);
                labelState.setTheme(pp, P4_THEME); labelState.setTheme(cjPt, P4_THEME); cjKeys.add(cjPt); cjDirs.add(new int[]{adx, ady}); exitKeys.add(pp);
            }
        }
        Map<Point, List<Point>> reservedChains = new HashMap<>();
        for (int ti = 0; ti < cjKeys.size(); ti++) {
            Point cp = cjKeys.get(ti); int rdx = cjDirs.get(ti)[0], rdy = cjDirs.get(ti)[1]; List<Point> chain = new ArrayList<>();
            Point f1 = cp.move(rdx, rdy);
            if (!f1.isOutOfBounds() && !globalOccupied.contains(f1)) { chain.add(f1); globalOccupied.add(f1);
                Point f2 = f1.move(rdx, rdy); if (!f2.isOutOfBounds() && !globalOccupied.contains(f2)) { chain.add(f2); globalOccupied.add(f2); } }
            reservedChains.put(cp, chain);
        }
        List<Map<Point, Set<Point>>> allTrees = new ArrayList<>(); List<Point> allStarts = new ArrayList<>();
        for (int ti = 0; ti < 5 && ti < cjKeys.size(); ti++) {
            Point startPoint = cjKeys.get(ti); int adx = cjDirs.get(ti)[0], ady = cjDirs.get(ti)[1];
            Map<Point, Set<Point>> tr = new HashMap<>(); tr.put(startPoint, new HashSet<>()); globalOccupied.add(startPoint);
            int ci3 = 0, ci4 = 0, target = 11 + rng.nextInt(5);
            List<Point> chain = reservedChains.getOrDefault(startPoint, List.of()); Point prev = startPoint;
            for (Point f : chain) { tr.put(f, new HashSet<>()); tr.get(prev).add(f); tr.get(f).add(prev); prev = f; }
            while (tr.size() < target) {
                List<Object[]> cands = new ArrayList<>();
                for (Point p : tr.keySet()) { int d = tr.get(p).size(); if (d >= 4) continue; if (d == 2 && ci3 >= P4_MAX_IJ3) continue; if (d == 3 && ci4 >= P4_MAX_IJ4) continue;
                    for (int[] dir : DungeonGenerator.DIR_OFFSET) { Point next = p.move(dir); if (next.isOutOfBounds()) continue; if (!globalOccupied.contains(next)) {
                        if (DungeonConstraints.colinearRunAfterEdge(p, next, tr) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                        if (d >= 2) { boolean sk = false; for (Point m1 : tr.get(p)) for (Point m2 : tr.get(p)) { if (m1.equals(m2)) continue;
                            if (p.x() - m1.x() == m2.x() - p.x() && p.y() - m1.y() == m2.y() - p.y()) { Set<Point> a1 = tr.get(m1), a2 = tr.get(m2); if ((a1 != null && a1.size() >= 3) || (a2 != null && a2.size() >= 3)) { sk = true; break; } } } if (sk) continue; }
                        if (d == 1) { Point op = tr.get(p).iterator().next(); if (p.x() - op.x() == next.x() - p.x() && p.y() - op.y() == next.y() - p.y()) { Point bk = op.move(-(p.x() - op.x()), -(p.y() - op.y())); if (tr.containsKey(bk) && tr.get(bk).contains(op)) continue; } }
                        cands.add(new Object[]{p, next, dir}); } }
                }
                if (cands.isEmpty()) break; List<Object[]> w = new ArrayList<>(); for (Object[] c : cands) { int[] cd = (int[]) c[2]; int wt = (cd[0] == adx && cd[1] == ady) ? 20 : 1; for (int i = 0; i < wt; i++) w.add(c); }
                if (w.isEmpty()) break; Object[] ch = w.get(rng.nextInt(w.size())); Point src = (Point) ch[0], dst = (Point) ch[1];
                globalOccupied.add(dst); tr.put(dst, new HashSet<>()); tr.get(src).add(dst); tr.get(dst).add(src); int nd = tr.get(src).size(); if (nd == 3) ci3++; else if (nd == 4) ci4++;
            }
            DungeonTreeBuilder.fixStraightLeavesBump(tr, globalOccupied, Set.of(startPoint));
            if (tr.size() < 6) continue; allTrees.add(tr); allStarts.add(startPoint); labelTreeNodes(labelState, tr, topLabels, startPoint, rng);
            for (var e : tr.entrySet()) { adj.putIfAbsent(e.getKey(), new HashSet<>()); adj.get(e.getKey()).addAll(e.getValue()); }
        }
        Set<Point> seenTreeCells = new HashSet<>(); for (Map<Point, Set<Point>> t : allTrees) for (Point k : t.keySet()) if (!seenTreeCells.add(k)) { DungeonGenerator.fail("P4:dupCell"); return false; }
        for (Point ek : exitKeys) { if (topLabels.containsKey(ek)) continue; Set<Point> skn = adj.get(ek); if (skn == null) continue; putGeneric(labelState, topLabels, ek, P4_THEME, skn, rng); }
        for (Point cjk : cjKeys) { Set<Point> cn = adj.get(cjk); if (cn == null) continue; putGeneric(labelState, topLabels, cjk, P4_THEME, cn, rng); }
        if (allTrees.size() < 5) { DungeonGenerator.fail("P4:trees<5"); return false; }
        List<Integer> idxs = new ArrayList<>(Arrays.asList(0, 1, 2, 3, 4)); Collections.shuffle(idxs, rng);
        int gIdx = idxs.get(0), cIdx = idxs.get(1); Set<Point> goblinCells = new HashSet<>();
        Set<Point> chapelCells = placeChapelAndCrypt(labelState, adj, topLabels,
                allTrees.get(cIdx), allStarts.get(cIdx), globalOccupied, rng);
        if (!placeGoblinVillage(labelState, adj, topLabels, allTrees.get(gIdx), globalOccupied, goblinCells, rng)) { DungeonGenerator.fail("P4:goblinVillage"); return false; }
        DungeonLabels.reclassifyGeneric(topLabels, adj, rng);
        java.util.function.Predicate<Point> isHubExit = kp -> (kp.x() == hx-1 && kp.y() == hz) || (kp.x() == hx+2 && kp.y() == hz) || (kp.x() == hx+1 && kp.y() == hz-1) || (kp.x() == hx && kp.y() == hz+2) || (kp.x() == hx+1 && kp.y() == hz+2);

        // Monstres de la biome grotte : M1/M3 sur les culs-de-sac, M2/M4/M5 sur les couloirs droits.
        int mjT = 5 + rng.nextInt(6);
        Map<Point, Integer> treeForNode = new HashMap<>();
        for (int ti = 0; ti < allTrees.size(); ti++) for (Point k : allTrees.get(ti).keySet()) treeForNode.put(k, ti);
        Set<Point> mjPlacedKeys = new HashSet<>();
        Map<Integer, Set<RoomType>> mjTypesOnTree = new HashMap<>();
        for (int ti = 0; ti < allTrees.size(); ti++) mjTypesOnTree.put(ti, new HashSet<>());
        List<RoomType> caveMonsters = List.of(RoomType.MONSTER_1, RoomType.MONSTER_2, RoomType.MONSTER_3,
                RoomType.MONSTER_4, RoomType.MONSTER_5);
        for (int attempt = 0; attempt < 80 && mjPlacedKeys.size() < mjT; attempt++) {
            List<Object[]> cands = new ArrayList<>();
            for (Point k : topLabels.keySet()) {
                if (mjPlacedKeys.contains(k) || goblinCells.contains(k)
                        || chapelCells.contains(k) || isHubExit.test(k)) continue;
                RoomType v = topLabels.get(k);
                if (v == null || !(v == RoomType.CUL || v.isCaveCorridor())) continue;
                if (!DungeonConstraints.isFarFromAll(adj, k, mjPlacedKeys, DungeonGenerator.MONSTER_MIN_DIST)) continue;
                int ti = treeForNode.getOrDefault(k, -1);
                Set<RoomType> usedOnTree = mjTypesOnTree.getOrDefault(ti, new HashSet<>());
                List<RoomType> pool = v == RoomType.CUL ? RoomType.CAVE_LEAF_MONSTERS : RoomType.CAVE_CORRIDOR_MONSTERS;
                for (RoomType t : pool) if (!usedOnTree.contains(t)) cands.add(new Object[]{k, t, ti});
            }
            if (cands.isEmpty()) break;
            List<Object[]> priority = new ArrayList<>();
            for (Object[] c : cands) {
                RoomType ct = (RoomType) c[1];
                if (caveMonsters.contains(ct) && !topLabels.containsValue(ct)) priority.add(c);
            }
            List<Object[]> pickFrom = priority.isEmpty() ? cands : priority;
            Object[] ch = pickFrom.get(rng.nextInt(pickFrom.size()));
            Point best = (Point) ch[0]; RoomType bestType = (RoomType) ch[1]; int ti = (int) ch[2];
            putSpecial(labelState, topLabels, best, bestType);
            mjPlacedKeys.add(best);
            if (ti >= 0) mjTypesOnTree.get(ti).add(bestType);
        }
        for (RoomType required : caveMonsters) {
            if (!topLabels.containsValue(required)) { DungeonGenerator.fail("P4:monsters"); return false; }
        }

        // Salle loot grotte + Marchand Noir sur des culs-de-sac libres en P4.
        List<Point> freeCuls = new ArrayList<>();
        for (var e : topLabels.entrySet()) {
            if (e.getValue() == RoomType.CUL && !goblinCells.contains(e.getKey())
                    && !chapelCells.contains(e.getKey()) && !isHubExit.test(e.getKey())) {
                freeCuls.add(e.getKey());
            }
        }
        Collections.shuffle(freeCuls, rng);
        if (freeCuls.size() < 2) { DungeonGenerator.fail("P4:noCul"); return false; }
        putSpecial(labelState, topLabels, freeCuls.get(0), RoomType.LOOT_1);
        putSpecial(labelState, topLabels, freeCuls.get(1), RoomType.BLACK_MARKET);

        // Puits de la grotte sur un couloir caverne libre.
        Point wellKey = null;
        for (var e : topLabels.entrySet()) {
            RoomType v = e.getValue(); Point k = e.getKey();
            if (v != null && v.isCaveCorridor() && !goblinCells.contains(k)
                    && !chapelCells.contains(k) && !isHubExit.test(k)) {
                wellKey = k; break;
            }
        }
        if (wellKey != null) putSpecial(labelState, topLabels, wellKey, RoomType.WELL);

        if (!placeTreeRoom(labelState, adj, topLabels, globalOccupied, rng, rotationsOut)) {
            DungeonGenerator.fail("P4:tree");
            return false;
        }
        if (!placeTempleRoom(labelState, adj, topLabels, globalOccupied, rng, rotationsOut)) {
            DungeonGenerator.fail("P4:temple");
            return false;
        }
        if (!DungeonConstraints.enforceDeadEndAfterTurn(topLabels, adj, rng)) { DungeonGenerator.fail("P4:deadEnd"); return false; }
        rebuildFinalLabels(topLabels, adj, rng);
        boolean hc1 = topLabels.containsValue(RoomType.CHAPEL_1) && topLabels.containsValue(RoomType.CRYPT_1);
        boolean hpg = topLabels.containsValue(RoomType.GOBLIN_DOOR);
        boolean hlt = topLabels.containsValue(RoomType.LOOT_1);
        boolean hmarche = topLabels.containsValue(RoomType.BLACK_MARKET);
        boolean hpuit = topLabels.containsValue(RoomType.WELL);
        int gbc = 0;
        for (RoomType v : topLabels.values()) {
            if (v == RoomType.GOBLIN_WELL || v == RoomType.GOBLIN_MARCH || v == RoomType.GOBLIN_ARMORY || v == RoomType.GOBLIN_TREASURE) gbc++;
        }
        int hmgCount = 0;
        for (RoomType v : topLabels.values()) if (v != null && v.isGoblinHouse()) hmgCount++;
        boolean htrone = topLabels.containsValue(RoomType.GOBLIN_THRONE_1) && topLabels.containsValue(RoomType.GOBLIN_THRONE_2);
        boolean htree = topLabels.containsValue(RoomType.TREE);
        boolean htemple = topLabels.containsValue(RoomType.TEMPLE);
        boolean ok = hc1 && hpg && hlt && hmarche && hpuit && hmgCount >= 3 && htrone && htree && htemple
                && gbc == 4 && mjPlacedKeys.size() >= 5;
        if (!ok) DungeonGenerator.fail("P4:guarantees");
        return ok;
    }

    /**
     * Temple (P4, 2x2x2) : branche derriere une PorteDonjon et un couloir de
     * caverne qui tourne, dans la biome grotte. Variante fermee par defaut.
     */
    private static boolean placeTempleRoom(DungeonLabelState labelState, Map<Point, Set<Point>> adj,
                                           Map<Point, RoomType> topLabels, Set<Point> globalOccupied,
                                           Random rng, Map<Point, Integer> rotationsOut) {
        List<Point> candidates = new ArrayList<>();
        for (var e : topLabels.entrySet()) {
            RoomType v = e.getValue();
            if (v == null || labelState.hasSpecial(e.getKey())) continue;
            if (v.theme != P4_THEME) continue;
            if (v.isCaveCorridor() || v == RoomType.I2) candidates.add(e.getKey());
        }
        Collections.shuffle(candidates, rng);
        RoomType.Size3D size = RoomType.TEMPLE.size;
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        for (Point p : candidates) {
            if (adj.getOrDefault(p, Set.of()).size() != 2) continue;
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, rng);
            for (int ai : order) {
                int[] d1 = dirs[ai];
                Point door = p.move(d1[0], d1[1]);
                if (door.isOutOfBounds() || adj.containsKey(door)) continue;
                if (DungeonConstraints.colinearRunAfterEdge(p, door, adj) > DungeonGenerator.MAX_COLINEAR_RUN) continue;
                Point corr = door.move(d1[0], d1[1]);
                if (corr.isOutOfBounds() || adj.containsKey(corr)) continue;
                for (int turn : new int[]{1, 3}) {
                    int ai2 = (ai + turn) % 4;
                    DungeonRoomPlacement.Oriented o = DungeonRoomPlacement.orientFromParent(
                            corr, ai2, size, 3, 0, 0);
                    List<Point> fp = DungeonRoomPlacement.footprint(o.anchor(), size, o.rotation());
                    if (fp.contains(p) || fp.contains(door) || fp.contains(corr)) continue;
                    if (!DungeonRoomPlacement.isFootprintFree(adj, o.anchor(), size, o.rotation(), Set.of())) continue;
                    if (!DungeonRoomPlacement.isFootprintClearOf(o.anchor(), size, o.rotation(), globalOccupied)) continue;
                    DungeonRoomPlacement.meshFootprintOnLayer(adj, o.anchor(), size, o.rotation());
                    DungeonRoomPlacement.connect(adj, p, door);
                    DungeonRoomPlacement.connect(adj, door, corr);
                    DungeonRoomPlacement.connect(adj, corr, o.entrance());
                    putSpecial(labelState, topLabels, door, RoomType.DOOR_DONJON);
                    RoomType corrLabel = DungeonLabels.shapeLabel(
                            DungeonLabels.shapeOf(adj.getOrDefault(corr, Set.of())), P4_THEME, rng);
                    putGenericWorking(labelState, topLabels, corr, P4_THEME, corrLabel);
                    putSpecial(labelState, topLabels, o.anchor(), RoomType.TEMPLE);
                    rotationsOut.put(o.anchor(), o.rotation());
                    globalOccupied.addAll(fp);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Salle Arbre (P4, 2x2x2) : grande salle a entree unique, accrochee sur une
     * cellule generique de l'etage (de preference un cul-de-sac) avec assez de
     * place pour son empreinte 2x2.
     */
    private static boolean placeTreeRoom(DungeonLabelState labelState, Map<Point, Set<Point>> adj,
                                         Map<Point, RoomType> topLabels, Set<Point> globalOccupied,
                                         Random rng, Map<Point, Integer> rotationsOut) {
        List<Point> leaves = new ArrayList<>();
        List<Point> others = new ArrayList<>();
        for (var e : topLabels.entrySet()) {
            RoomType v = e.getValue();
            if (v == null || !v.isGeneric() || v.theme != P4_THEME) continue;
            if (v == RoomType.CUL) leaves.add(e.getKey());
            else others.add(e.getKey());
        }
        Collections.shuffle(leaves, rng);
        Collections.shuffle(others, rng);
        List<Point> candidates = new ArrayList<>(leaves);
        candidates.addAll(others);
        RoomType.Size3D size = RoomType.TREE.size;
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        for (Point p : candidates) {
            Set<Point> pAdj = adj.getOrDefault(p, Set.of());
            if (pAdj.size() >= 4) continue;
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, rng);
            for (int ai : order) {
                int[] d = dirs[ai];
                Point nb = p.move(d[0], d[1]);
                if (pAdj.contains(nb)) continue;
                DungeonRoomPlacement.Oriented o = DungeonRoomPlacement.orientFromParent(
                        p, ai, size, 3, 0, 0);
                List<Point> fp = DungeonRoomPlacement.footprint(o.anchor(), size, o.rotation());
                if (fp.contains(p)) continue;
                if (!DungeonRoomPlacement.isFootprintFree(adj, o.anchor(), size, o.rotation(), Set.of())) continue;
                if (!DungeonRoomPlacement.isFootprintClearOf(o.anchor(), size, o.rotation(), globalOccupied)) continue;
                DungeonRoomPlacement.meshFootprintOnLayer(adj, o.anchor(), size, o.rotation());
                DungeonRoomPlacement.connect(adj, p, o.entrance());
                globalOccupied.addAll(fp);
                putSpecial(labelState, topLabels, o.anchor(), RoomType.TREE);
                rotationsOut.put(o.anchor(), o.rotation());
                return true;
            }
        }
        return false;
    }

    private static boolean isStraight(Point p1, Point p2) { return p1.x() == p2.x() || p1.y() == p2.y(); }
}
