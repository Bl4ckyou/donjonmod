package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.FinWallEntry;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.RoomType.Size3D;

import java.util.*;

/**
 * P5 / Salle Fin : accroche aleatoire sur un couloir de caverne (P1/P2).
 *
 * Le couloir choisi devient une intersection (I3) et une cellule de caverne
 * supplementaire (s1) mene aux deux moities de la salle finale, posees bout a
 * bout dans le bon sens : Fin1 puis Fin2 (20x10x40 chacune, soit 20x10x80 en
 * tout). Un mur scelle l'acces entre s1 et Fin1 ; il est construit cote monde
 * par DungeonPlacer et pourra etre ouvert par une quete/evenement.
 */
final class FinalPhase {
    private FinalPhase() {}

    static boolean placeFinSecret(Map<Point, Set<Point>> adj, Map<Point, RoomType> labels,
                                  Set<Point> caveCorridors, Random rng,
                                  Map<Point, Integer> rotationsOut,
                                  List<FinWallEntry> finWallsOut) {
        if (caveCorridors == null || caveCorridors.isEmpty()) return false;
        List<Point> candidates = new ArrayList<>(caveCorridors);
        Collections.shuffle(candidates, rng);
        int[][] dirs = DungeonGenerator.DIR_OFFSET;
        Size3D size = RoomType.FIN_1.size;
        for (Point p : candidates) {
            RoomType current = labels.get(p);
            if (current != RoomType.C1 && current != RoomType.C2 && current != RoomType.C3) continue;
            Set<Point> pNb = adj.getOrDefault(p, Set.of());
            if (pNb.size() != 2) continue;
            List<Integer> dirOrder = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(dirOrder, rng);
            for (int ai : dirOrder) {
                int[] d = dirs[ai];
                Point s1 = p.move(d[0], d[1]);
                if (s1.isOutOfBounds() || adj.containsKey(s1) || s1.equals(p)) continue;
                // Fin1 : entree locale sur la face nord de la cellule (0,0).
                DungeonRoomPlacement.Oriented o1 = DungeonRoomPlacement.orientFromParent(
                        s1, ai, size, 3, 0, 0);
                Point anchor2 = DungeonRoomPlacement.nextAlongLocalZ(o1.anchor(), size, o1.rotation());
                List<Point> fp1 = DungeonRoomPlacement.footprint(o1.anchor(), size, o1.rotation());
                List<Point> fp2 = DungeonRoomPlacement.footprint(anchor2, size, o1.rotation());
                if (fp1.contains(p) || fp1.contains(s1) || fp2.contains(p) || fp2.contains(s1)) continue;
                if (!DungeonRoomPlacement.isFootprintFree(adj, o1.anchor(), size, o1.rotation(), Set.of())) continue;
                if (!DungeonRoomPlacement.isFootprintFree(adj, anchor2, size, o1.rotation(), Set.of())) continue;
                Set<Point> fp2Set = new HashSet<>(fp2);
                if (fp1.stream().anyMatch(fp2Set::contains)) continue;

                DungeonRoomPlacement.meshFootprintOnLayer(adj, o1.anchor(), size, o1.rotation());
                DungeonRoomPlacement.meshFootprintOnLayer(adj, anchor2, size, o1.rotation());
                DungeonRoomPlacement.connect(adj, p, s1);
                DungeonRoomPlacement.connect(adj, s1, o1.entrance());
                DungeonRoomPlacement.connectAdjacentFootprints(adj, fp1, fp2);

                labels.put(p, RoomType.I3);
                labels.put(s1, RoomType.pickC(rng));
                labels.put(o1.anchor(), RoomType.FIN_1);
                labels.put(anchor2, RoomType.FIN_2);
                rotationsOut.put(o1.anchor(), o1.rotation());
                rotationsOut.put(anchor2, o1.rotation());
                finWallsOut.add(new FinWallEntry(s1.x(), s1.y(), ai));
                return true;
            }
        }
        return false;
    }
}
