package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;
import com.dungeonmod.worldgen.RoomType.Size3D;

import java.util.*;

/**
 * Reservation/placement GENERIQUE des salles multi-cellules.
 *
 * Une salle est decrite par sa {@link Size3D} (defaut 1x1x1). Son empreinte XZ
 * occupe size.x() x size.z() cellules (permutees si rotation impaire), repetee
 * sur size.y() couches a partir de la couche de l'ancre. Cela permet des salles
 * du type 2x1x4 (Fin1/Fin2) ou 2x2x2 (Centrale, Temple, Arbre) sans logique
 * specifique par salle : on reserve le volume, on maille, et si size.y() > 1 on
 * relie nativement les couches par des aretes verticales.
 *
 * Les cellules reservees sont ajoutees a l'adjacence comme noeuds vides (sans
 * label) : la generation ne les traverse pas, et DungeonPlacer ne les pose pas
 * (il n'itere que les labels) -> un seul NBT est pose a l'ancre.
 */
final class DungeonRoomPlacement {
    private DungeonRoomPlacement() {}

    /** Empreinte XZ non tournee sur la couche de l'ancre (size.x() x size.z() cellules). */
    static List<Point> footprint(Point anchor, Size3D size) {
        return footprint(anchor, size, 0);
    }

    /** Empreinte XZ tournee (rotation 0..3, meme convention que StructureLibrary). */
    static List<Point> footprint(Point anchor, Size3D size, int rotation) {
        int w = rotatedWidth(size, rotation);
        int d = rotatedDepth(size, rotation);
        List<Point> out = new ArrayList<>(w * d);
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++)
                out.add(new Point(anchor.x() + dx, anchor.y() + dz, anchor.level()));
        return out;
    }

    /** Volume complet : empreinte XZ repetee sur size.y() couches. */
    static List<Point> volume(Point anchor, Size3D size) {
        return volume(anchor, size, 0);
    }

    static List<Point> volume(Point anchor, Size3D size, int rotation) {
        List<Point> out = new ArrayList<>();
        for (int dy = 0; dy < size.y(); dy++)
            for (Point p : footprint(anchor, size, rotation))
                out.add(p.atLevel(anchor.level() + dy));
        return out;
    }

    static int rotatedWidth(Size3D size, int rotation) {
        return Math.floorMod(rotation, 2) == 0 ? size.x() : size.z();
    }

    static int rotatedDepth(Size3D size, int rotation) {
        return Math.floorMod(rotation, 2) == 0 ? size.z() : size.x();
    }

    /**
     * Position (offset dans l'empreinte tournee) d'une cellule locale du NBT.
     * Rotation 1 = quart de tour horaire, comme {@link StructureLibrary#rotateX}.
     */
    static int[] rotatedCellOffset(Size3D size, int rotation, int cellX, int cellZ) {
        int w = size.x(), d = size.z();
        return switch (Math.floorMod(rotation, 4)) {
            case 1 -> new int[]{d - 1 - cellZ, cellX};
            case 2 -> new int[]{w - 1 - cellX, d - 1 - cellZ};
            case 3 -> new int[]{cellZ, w - 1 - cellX};
            default -> new int[]{cellX, cellZ};
        };
    }

    /**
     * Oriente une salle pour que sa cellule d'entree locale soit adjacente au
     * parent, du cote {@code toRoomDir} (direction parent -> salle).
     *
     * @param localEntranceDir direction (0=E,1=S,2=O,3=N) de la face d'entree du NBT
     * @param localEntranceX   cellule locale de l'entree (x)
     * @param localEntranceZ   cellule locale de l'entree (z)
     */
    static Oriented orientFromParent(Point parent, int toRoomDir, Size3D size,
                                     int localEntranceDir, int localEntranceX, int localEntranceZ) {
        // La normale de la face d'entree (salle -> parent) est opposee a toRoomDir.
        int faceToParent = (toRoomDir + 2) % 4;
        int rotation = Math.floorMod(faceToParent - localEntranceDir, 4);
        int[] off = rotatedCellOffset(size, rotation, localEntranceX, localEntranceZ);
        int[] step = DungeonGenerator.DIR_OFFSET[toRoomDir];
        Point entrance = parent.move(step[0], step[1]);
        Point anchor = entrance.move(-off[0], -off[1]);
        return new Oriented(anchor, rotation, entrance);
    }

    /** Salle orientee : ancre (coin min de l'empreinte tournee), rotation et cellule d'entree. */
    record Oriented(Point anchor, int rotation, Point entrance) {}

    /** Decalage de l'ancre d'une seconde moitie posee juste apres la premiere le long de +Z local. */
    static Point nextAlongLocalZ(Point anchor, Size3D size, int rotation) {
        int d = size.z();
        return switch (Math.floorMod(rotation, 4)) {
            case 1 -> anchor.move(-d, 0);
            case 2 -> anchor.move(0, -d);
            case 3 -> anchor.move(d, 0);
            default -> anchor.move(0, d);
        };
    }

    /** Vrai si toute l'empreinte est libre (in-bounds, absente de adj hors cellules autorisees). */
    static boolean isFootprintFree(Map<Point, Set<Point>> adj, Point anchor, Size3D size, Set<Point> allowed) {
        return isFootprintFree(adj, anchor, size, 0, allowed);
    }

    static boolean isFootprintFree(Map<Point, Set<Point>> adj, Point anchor, Size3D size, int rotation, Set<Point> allowed) {
        Set<Point> allow = allowed == null ? Set.of() : allowed;
        for (Point p : footprint(anchor, size, rotation)) {
            if (p.isOutOfBounds()) return false;
            if (!allow.contains(p) && adj.containsKey(p)) return false;
        }
        return true;
    }

    /** Vrai si toute l'empreinte est aussi absente d'un ensemble de cellules bloquees. */
    static boolean isFootprintClearOf(Point anchor, Size3D size, int rotation, Set<Point> blocked) {
        if (blocked == null || blocked.isEmpty()) return true;
        for (Point p : footprint(anchor, size, rotation)) if (blocked.contains(p)) return false;
        return true;
    }

    /** Cree les noeuds vides de l'empreinte (reservation sur la couche de l'ancre). */
    static void reserveFootprint(Map<Point, Set<Point>> adj, Point anchor, Size3D size) {
        reserveFootprint(adj, anchor, size, 0);
    }

    static void reserveFootprint(Map<Point, Set<Point>> adj, Point anchor, Size3D size, int rotation) {
        for (Point p : footprint(anchor, size, rotation)) adj.computeIfAbsent(p, k -> new HashSet<>());
    }

    /** Maille l'empreinte sur la seule couche de l'ancre (salles posees sur un niveau). */
    static void meshFootprintOnLayer(Map<Point, Set<Point>> adj, Point anchor, Size3D size, int rotation) {
        int w = rotatedWidth(size, rotation), d = rotatedDepth(size, rotation);
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                Point a = new Point(anchor.x() + dx, anchor.y() + dz, anchor.level());
                adj.computeIfAbsent(a, k -> new HashSet<>());
                if (dx > 0) connect(adj, a, new Point(anchor.x() + dx - 1, anchor.y() + dz, anchor.level()));
                if (dz > 0) connect(adj, a, new Point(anchor.x() + dx, anchor.y() + dz - 1, anchor.level()));
            }
    }

    /** Maille l'empreinte (voisins orthogonaux) sur chaque couche : volume connexe. */
    static void meshFootprint(Map<Point, Set<Point>> adj, Point anchor, Size3D size) {
        for (int dy = 0; dy < size.y(); dy++)
            for (int dx = 0; dx < size.x(); dx++)
                for (int dz = 0; dz < size.z(); dz++) {
                    Point a = new Point(anchor.x() + dx, anchor.y() + dz, anchor.level() + dy);
                    adj.computeIfAbsent(a, k -> new HashSet<>());
                    if (dx > 0) connect(adj, a, new Point(anchor.x() + dx - 1, anchor.y() + dz, anchor.level() + dy));
                    if (dz > 0) connect(adj, a, new Point(anchor.x() + dx, anchor.y() + dz - 1, anchor.level() + dy));
                }
    }

    /**
     * Relie verticalement chaque colonne de l'empreinte sur size.y() couches.
     * C'est le vertical "opt-in" : une salle de size.y() > 1 obtient ses aretes
     * verticales nativement, sans toucher aux regles de forme planaires.
     */
    static void linkVertical(Map<Point, Set<Point>> adj, Point anchor, Size3D size) {
        for (int dx = 0; dx < size.x(); dx++)
            for (int dz = 0; dz < size.z(); dz++)
                for (int dy = 0; dy + 1 < size.y(); dy++) {
                    Point a = new Point(anchor.x() + dx, anchor.y() + dz, anchor.level() + dy);
                    Point b = new Point(anchor.x() + dx, anchor.y() + dz, anchor.level() + dy + 1);
                    connect(adj, a, b);
                }
    }

    /** Connecte deux cellules adjacentes (symetrique). */
    static void connect(Map<Point, Set<Point>> adj, Point a, Point b) {
        adj.computeIfAbsent(a, k -> new HashSet<>());
        adj.computeIfAbsent(b, k -> new HashSet<>());
        adj.get(a).add(b);
        adj.get(b).add(a);
    }

    /**
     * Place une salle multi-cellules orientee depuis {@code parent} dans le sens
     * {@code toRoomDir}, si son empreinte est libre. Ajoute/maille l'empreinte et
     * connecte le parent a la cellule d'entree. Retourne l'ancre ou null.
     */
    static Oriented placeOrientedFromParent(Map<Point, Set<Point>> adj, Point parent, int toRoomDir,
                                            Size3D size, int localEntranceDir, int localEntranceX,
                                            int localEntranceZ) {
        Oriented o = orientFromParent(parent, toRoomDir, size, localEntranceDir, localEntranceX, localEntranceZ);
        if (!isFootprintFree(adj, o.anchor(), size, o.rotation(), Set.of())) return null;
        meshFootprintOnLayer(adj, o.anchor(), size, o.rotation());
        connect(adj, parent, o.entrance());
        return o;
    }

    /** Connecte les cellules de deux empreintes qui se touchent (jointure Fin1/Fin2). */
    static void connectAdjacentFootprints(Map<Point, Set<Point>> adj,
                                          List<Point> first, List<Point> second) {
        Set<Point> secondSet = new HashSet<>(second);
        for (Point a : first) {
            for (int[] d : DungeonGenerator.DIR_OFFSET) {
                Point nb = a.move(d[0], d[1]);
                if (secondSet.contains(nb)) connect(adj, a, nb);
            }
        }
    }
}
