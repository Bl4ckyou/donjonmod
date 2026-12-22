package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.DungeonResult;
import com.dungeonmod.worldgen.DungeonGenerator.Point;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

/** Convertit le graphe logique du générateur en cellules de salles orientées. */
final class DungeonLayoutMapper {

    private static final Set<String> P4_EXT_EXCLUSIONS = Set.of("Chapelle2", "Crypte2", "PrisonC2", "PrisonC3", "PrisonC4");
    private static final Set<String> GOBLIN_VILLAGE_ROOMS = Set.of(
        "CG1", "GI2", "GI3", "GI4", "CDG", "PuitG", "MarchG", "ArmG", "MG1", "MG2", "MG3", "TresorG");

    private DungeonLayoutMapper() {}

    static List<RoomCell> convert(DungeonResult g) {
        Map<Point, Integer> entryDirs = computeEntryDirections(g);
        Random rng = new Random();
        List<RoomCell> cells = new ArrayList<>();

        for (var e : g.labels.entrySet()) {
            Point p = e.getKey();
            String typeKey = e.getValue() != null ? e.getValue().id : null;
            if (typeKey == null || !StructureLibrary.hasData(typeKey)) continue;

            Integer forcedRot = g.roomRotations != null ? g.roomRotations.get(p) : null;
            int rot;
            if (forcedRot != null) {
                rot = forcedRot;
            } else {
                int[] requiredDirs = requiredDirections(p, g.adj.get(p));
                int[] structPorts = StructureLibrary.getPorts(typeKey);
                if (structPorts == null) structPorts = new int[]{3};
                rot = findRotation(requiredDirs, structPorts);
                rot = applyPurplePortRotation(rot, typeKey, entryDirs.getOrDefault(p, -1),
                        requiredDirs, structPorts);
            }

            int x = p.x(), y = p.y();
            int corrIdx = typeKey.startsWith("C") ? rng.nextInt(3) : Math.floorMod(x * 31 + y * 17, 3);
            cells.add(new RoomCell(x - g.startX, y - g.startY, typeKey, rot, corrIdx));
        }

        if (g.topLabels != null && g.p4Adj != null) {
            for (var e : g.topLabels.entrySet()) {
                Point p = e.getKey();
                String typeKey = e.getValue() != null ? e.getValue().id : null;
                if (typeKey == null || "Centrale".equals(typeKey)) continue;

                Integer forcedRot = g.roomRotations != null ? g.roomRotations.get(p) : null;
                int rot;
                if (forcedRot != null) {
                    rot = forcedRot;
                } else {
                    int[] requiredDirs = requiredDirections(p, g.p4Adj.get(p));
                    int[] structPorts = collectPorts(typeKey);
                    rot = findRotation(requiredDirs, structPorts);
                    rot = applyP4SpecialRotation(rot, typeKey, p, g);
                }

                int x = p.x(), y = p.y();
                int corrIdx = typeKey.startsWith("CJ") || typeKey.startsWith("CG") ? rng.nextInt(3) : 0;
                cells.add(new RoomCell(x - g.startX, y - g.startY, typeKey, rot, corrIdx, p.level()));
            }
        }
        return cells;
    }

    /** Direction d'entrée de chaque salle depuis son parent BFS (0=E,1=S,2=O,3=N,-1=racine). */
    private static Map<Point, Integer> computeEntryDirections(DungeonResult g) {
        Map<Point, Integer> entryDirMap = new HashMap<>();
        Point start = g.startPoint != null ? g.startPoint : Point.parse(g.startKey);
        Queue<Point> queue = new LinkedList<>();
        Set<Point> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        entryDirMap.put(start, -1);

        while (!queue.isEmpty()) {
            Point p = queue.poll();
            Set<Point> nbs = g.adj.get(p);
            if (nbs == null) continue;
            for (Point nb : nbs) {
                if (visited.contains(nb)) continue;
                visited.add(nb);
                int nx = nb.x(), ny = nb.y();
                int cx = p.x(), cy = p.y();
                entryDirMap.put(nb, nx > cx ? 0 : nx < cx ? 2 : ny > cy ? 1 : 3);
                queue.add(nb);
            }
        }
        return entryDirMap;
    }

    private static int[] requiredDirections(Point p, Set<Point> neighbors) {
        if (neighbors == null) return new int[0];
        boolean north = false, south = false, east = false, west = false;
        for (Point nb : neighbors) {
            int dx = nb.x() - p.x(), dz = nb.y() - p.y();
            if (dx == 1) east = true;
            else if (dx == -1) west = true;
            else if (dz == 1) south = true;
            else if (dz == -1) north = true;
        }
        return dirsArray(north, south, east, west);
    }

    private static int[] dirsArray(boolean north, boolean south, boolean east, boolean west) {
        int count = (north ? 1 : 0) + (south ? 1 : 0) + (east ? 1 : 0) + (west ? 1 : 0);
        int[] dirs = new int[count];
        int i = 0;
        if (north) dirs[i++] = 3;
        if (south) dirs[i++] = 1;
        if (east) dirs[i++] = 0;
        if (west) dirs[i] = 2;
        return dirs;
    }

    /** Première rotation (0..3) dont les ports couvrent toutes les directions requises. */
    private static int findRotation(int[] requiredDirs, int[] structPorts) {
        for (int r = 0; r < 4; r++) {
            boolean ok = true;
            for (int rd : requiredDirs) {
                boolean found = false;
                for (int sp : structPorts) {
                    if ((sp + r) % 4 == rd) { found = true; break; }
                }
                if (!found) { ok = false; break; }
            }
            if (ok) return r;
        }
        return 0;
    }

    private static int applyPurplePortRotation(int rot, String typeKey, int entryDir,
                                              int[] requiredDirs, int[] structPorts) {
        int[] purplePorts = StructureLibrary.getPurplePorts(typeKey);
        if (purplePorts == null || purplePorts.length != 1 || entryDir < 0) return rot;

        int targetDir;
        if ("T4".equals(typeKey)) targetDir = (entryDir + 3) % 4;
        else if ("Ca3".equals(typeKey)) targetDir = (entryDir + 1) % 4;
        else if ("Chapelle2".equals(typeKey)) targetDir = entryDir;
        else targetDir = (entryDir + 2) % 4;

        int candidate = rotationForPort(purplePorts[0], targetDir, rot);
        // Le marqueur violet oriente la porte vers le parent, mais ne doit jamais
        // casser les ports exiges par le graphe (ex. place centrale du camp).
        return candidate == rot || coversRequired(requiredDirs, structPorts, candidate) ? candidate : rot;
    }

    private static boolean coversRequired(int[] requiredDirs, int[] structPorts, int rotation) {
        for (int rd : requiredDirs) {
            boolean found = false;
            for (int sp : structPorts) {
                if ((sp + rotation) % 4 == rd) { found = true; break; }
            }
            if (!found) return false;
        }
        return true;
    }

    private static int[] collectPorts(String typeKey) {
        Set<Integer> portSet = new HashSet<>();
        int[] white = StructureLibrary.getWhitePrisonPorts(typeKey);
        if (white != null) for (int port : white) portSet.add(port);
        int[] purple = StructureLibrary.getPurplePorts(typeKey);
        if (purple != null) for (int port : purple) portSet.add(port);
        int[] ports = StructureLibrary.getPorts(typeKey);
        if (ports != null) for (int port : ports) portSet.add(port);
        if (portSet.isEmpty()) return new int[]{3};
        return portSet.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Recadrage explicite des structures spéciales de la partie 4. */
    private static int applyP4SpecialRotation(int rot, String typeKey, Point p, DungeonResult g) {
        RoomType rt = RoomType.byId(typeKey);
        if (rt == null) return rot;
        boolean special = rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2
            || rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2
            || rt.isPrisonCentral() || rt == RoomType.GOBLIN_DOOR;
        if (!special) return rot;

        int[] purplePorts = StructureLibrary.getPurplePorts(typeKey);
        if (purplePorts == null || purplePorts.length != 1) return rot;

        String targetLabel = "Chapelle2".equals(typeKey) ? "Chapelle1" : null;
        int targetDir = -1;
        int x = p.x(), z = p.y();
        Set<Point> nbs = g.p4Adj.get(p);
        if (nbs != null) {
            for (Point nb : nbs) {
                RoomType nlType = g.topLabels.get(nb);
                String nl = nlType != null ? nlType.id : null;
                if (nl == null) continue;
                if (targetLabel != null && !nl.equals(targetLabel)) continue;
                if (P4_EXT_EXCLUSIONS.contains(nl)) continue;
                if ("PorteGob".equals(typeKey) && GOBLIN_VILLAGE_ROOMS.contains(nl)) continue;

                int dx = nb.x() - x;
                int dz = nb.y() - z;
                targetDir = dx == 1 ? 0 : dx == -1 ? 2 : dz == 1 ? 1 : dz == -1 ? 3 : -1;
                break;
            }
        }
        return targetDir >= 0 ? rotationForPort(purplePorts[0], targetDir, rot) : rot;
    }

    private static int rotationForPort(int localPort, int targetDir, int fallback) {
        for (int r = 0; r < 4; r++) {
            if ((localPort + r) % 4 == targetDir) return r;
        }
        return fallback;
    }
}
