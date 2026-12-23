package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.NpcSpawnHelper;
import com.dungeonmod.loot.DungeonLoot;
import com.dungeonmod.loot.RoomRewardManager;
import com.dungeonmod.worldgen.DungeonGenerator.DungeonResult;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Orchestration de la génération d'un donjon : conversion du graphe en salles,
 * placement dans le monde, spawns et API publique (commandes, persistance).
 * Les plans NBT/ports sont dans {@link StructureLibrary}, le mapping dans
 * {@link DungeonLayoutMapper}, les spawns dans {@link DungeonSpawns} et la
 * sauvegarde disque dans {@link DungeonPersistence}.
 */
public class DungeonPlacer {

    private static final int CELL = StructureLibrary.CELL;

    // ===================== Constantes de Compatibilité (DungeonCommand) =====================
    public static final int CENTRALE = 47;

    public static final String[] TYPE_NAMES = {
        "Couloir","I3","I2","CulSac","M1","Depart","M2","Prison","Loot1","Fontaine",
        "Puits","Porte2","T1","T2","T3","T4","I4","Porte","CJ1","CJ2","CJ3",
        "IJ2","IJ3","IJ4","MJ1","MJ2","Lootdj1","Lootdj2","Ca1","Ca2","Ca3","Ca4",
        "Bib1","Bib2","Shop","Porte3","CulDJ","M3","M4","Ogre","MJ3","MJ4","MJ5","PuitDJ","Jardin","Lootdj3","Statue","Centrale","MarchandNoir","Chapelle1","Chapelle2","Crypte1","Crypte2","PrisonC1","PrisonC2","PrisonC3","PrisonC4","PorteGob","CG1","GI2","GI3","GI4","PuitG","MarchG","ArmG","CDG","MG1","MG2","MG3","TresorG","M5",
        "CC1","CC2","CC3","CC4","Int1","Int2","Int3","Arbre","Orc","PorteDonjon","Temple","TroneG1","TroneG2","Fin1","Fin2"
    };

    public static final Map<String, Integer> LABEL_TO_TYPE = new HashMap<>();
    static {
        for (int i = 0; i < TYPE_NAMES.length; i++) {
            LABEL_TO_TYPE.put(TYPE_NAMES[i], i);
        }
    }

    // ===================== Entrées persistées / état du dernier donjon =====================

    public static class Bib2Entry {
        public int worldX, worldY, worldZ, rot;
        public boolean isOpen;
        public Bib2Entry(int x, int y, int z, int rot) { this.worldX = x; this.worldY = y; this.worldZ = z; this.rot = rot; }
    }

    /** Passage P5 transformable : salle pre-type posee, puis intersection ouverte par quete. */
    public static class FinDoorEntry {
        public int worldX, worldY, worldZ;
        public String preType, openType;
        public int preRot, openRot;
        public boolean open;
        public FinDoorEntry(int x, int y, int z, String preType, int preRot, String openType, int openRot) {
            this.worldX = x; this.worldY = y; this.worldZ = z;
            this.preType = preType; this.preRot = preRot;
            this.openType = openType; this.openRot = openRot;
        }
    }

    public static class SpecialRoomEntry {
        public int worldX, worldZ, type;
        /** Y de téléportation dans la salle ; -1 si inconnu (ancienne sauvegarde). */
        public int teleportY;
        public String typeKey;

        public SpecialRoomEntry(int worldX, int worldZ, int teleportY, String typeKey) {
            this.worldX = worldX; this.worldZ = worldZ; this.teleportY = teleportY;
            this.typeKey = typeKey;
            this.type = LABEL_TO_TYPE.getOrDefault(typeKey, 0);
        }

        public SpecialRoomEntry(int worldX, int worldZ, int teleportY, int type) {
            this.worldX = worldX; this.worldZ = worldZ; this.teleportY = teleportY; this.type = type;
            this.typeKey = (type >= 0 && type < TYPE_NAMES.length) ? TYPE_NAMES[type] : "CulSac";
        }
    }

    public static class RoomEntry {
        public final int worldX, worldY, worldZ, level, rot;
        public final String typeKey;
        /** Cellule du chemin secret P5 (musique sombre meme rattachee au niveau 0). */
        public final boolean deepCave;
        /** Zone cartographique réelle (phase du générateur). */
        public final String zone;
        public RoomEntry(int worldX, int worldY, int worldZ, int level, String typeKey) {
            this(worldX, worldY, worldZ, level, typeKey, 0, false, level != 0 ? "SANCTUARY" : "CAVE");
        }
        public RoomEntry(int worldX, int worldY, int worldZ, int level, String typeKey, int rot) {
            this(worldX, worldY, worldZ, level, typeKey, rot, false, level != 0 ? "SANCTUARY" : "CAVE");
        }
        public RoomEntry(int worldX, int worldY, int worldZ, int level, String typeKey, int rot, boolean deepCave) {
            this(worldX, worldY, worldZ, level, typeKey, rot, deepCave, level != 0 ? "SANCTUARY" : "CAVE");
        }
        public RoomEntry(int worldX, int worldY, int worldZ, int level, String typeKey, int rot,
                         boolean deepCave, String zone) {
            this.worldX = worldX; this.worldY = worldY; this.worldZ = worldZ;
            this.level = level; this.typeKey = typeKey; this.rot = rot;
            this.deepCave = deepCave;
            this.zone = zone != null ? zone : (level != 0 ? "SANCTUARY" : "CAVE");
        }
    }

    public static final List<Bib2Entry> lastBib2Positions = new ArrayList<>();
    /** Toutes les salles placées (couloirs compris) pour connaître la zone sous le joueur. */
    public static final List<RoomEntry> lastRooms = new ArrayList<>();
    public static final List<BlockPos> lastPuitPositions = new ArrayList<>();
    public static final List<SpecialRoomEntry> lastSpecialRooms = new ArrayList<>();
    /** Vraies aretes d'adjacence du graphe (coordonnees de grille, par etage). */
    public record AdjEdge(int level, int x1, int z1, int x2, int z2) {}
    public static final List<AdjEdge> lastAdjEdges = new ArrayList<>();
    /** Passages transformables P5 (salle fermee -> intersection ouverte par quete). */
    public static final List<FinDoorEntry> lastFinDoors = new ArrayList<>();

    static long lastSeed = 0;
    static boolean hasGenerated = false;
    static int lastDepartX, lastDepartZ, lastOriginY;
    static int lastOriginX, lastOriginZ;
    static Identifier lastWorldKey = null;

    // ===================== Getters =====================
    public static long getLastSeed() { return lastSeed; }
    public static int getLastOriginX() { return lastOriginX; }
    public static int getLastOriginZ() { return lastOriginZ; }
    public static int getLastDepartX() { return lastDepartX; }
    public static int getLastDepartZ() { return lastDepartZ; }
    public static int getLastOriginY() { return lastOriginY; }
    public static Identifier getLastWorldKey() { return lastWorldKey; }

    /** Efface l'état en mémoire du donjon actif (fin de run / arrêt serveur). */
    public static void clearActiveDungeonState() {
        lastSpecialRooms.clear();
        lastAdjEdges.clear();
        lastRooms.clear();
        lastBib2Positions.clear();
        lastPuitPositions.clear();
        lastFinDoors.clear();
        lastSeed = 0;
        hasGenerated = false;
        lastWorldKey = null;
        lastOriginX = lastOriginY = lastOriginZ = 0;
        lastDepartX = lastDepartZ = 0;
    }
    /** Zone logique d'un bloc dans le monde : l'overworld/lobby renvoie LOBBY. */
    public static DungeonZone zoneAt(ServerWorld world, BlockPos pos) {
        if (world == null || !DungeonWorldManager.isDungeonWorld(world)) {
            return DungeonZone.LOBBY;
        }
        RoomEntry best = null;
        int bestVolume = Integer.MAX_VALUE;
        for (RoomEntry room : lastRooms) {
            RoomType rt = RoomType.byId(room.typeKey);
            int sx = rt != null ? DungeonRoomPlacement.rotatedWidth(rt.size, room.rot) : 1;
            int sy = rt != null ? rt.size.y() : 1;
            int sz = rt != null ? DungeonRoomPlacement.rotatedDepth(rt.size, room.rot) : 1;
            int maxX = room.worldX + sx * CELL;
            int maxY = room.worldY + sy * DungeonGenerator.LEVEL_HEIGHT;
            int maxZ = room.worldZ + sz * CELL;
            if (pos.getX() >= room.worldX && pos.getX() < maxX
                && pos.getY() >= room.worldY && pos.getY() < maxY
                && pos.getZ() >= room.worldZ && pos.getZ() < maxZ) {
                // En cas de boites qui se recouvrent (grande salle + voisinage),
                // on garde la salle la plus specifique (plus petit volume).
                int volume = sx * sy * sz;
                if (volume < bestVolume) {
                    bestVolume = volume;
                    best = room;
                }
            }
        }
        if (best != null) {
            DungeonZone zone = DungeonZone.fromRoomType(best.typeKey);
            // Les cellules de caverne de l'etage P4 et du chemin P5 sont "profondes" :
            // musique sombre, alors que P1/P2 restent en exploration.
            if (zone == DungeonZone.CAVE && (best.level >= 1 || best.deepCave)) {
                return DungeonZone.DEEP_CAVE;
            }
            return zone;
        }
        // Anciennes sauvegardes sans toutes les salles, ou position hors salle :
        // l'étage supérieur est le donjon P4, sinon la grotte P1/P2.
        boolean upper = pos.getY() >= lastOriginY + DungeonGenerator.LEVEL_HEIGHT / 2;
        return upper ? DungeonZone.DUNGEON : DungeonZone.CAVE;
    }

    public static boolean hasGeneratedDungeon() { return hasGenerated; }
    public static int getCellSize() { return CELL; }
    public static int roomWidth(RoomType type, int rot) {
        return type != null ? DungeonRoomPlacement.rotatedWidth(type.size, rot) : 1;
    }
    public static int roomDepth(RoomType type, int rot) {
        return type != null ? DungeonRoomPlacement.rotatedDepth(type.size, rot) : 1;
    }
    public static int getStructSizeX() { return StructureLibrary.getStructSizeX(); }
    public static int getStructSizeZ() { return StructureLibrary.getStructSizeZ(); }
    public static Map<String, Integer> getLabelToType() { return LABEL_TO_TYPE; }
    public static String[] getRoomTypeNames() { return TYPE_NAMES; }

    public static BlockState[][][] getCentraleData() { return StructureLibrary.getCentraleData(); }

    public static int[] getRoomPorts(int type) {
        return StructureLibrary.getRoomPorts(type, TYPE_NAMES);
    }

    public static void initTestHub() { StructureLibrary.loadAll(); }

    public static void placeCentraleTest(ServerWorld world, int ox, int oy, int oz, int entreeDir) {
        BlockState[][][] centraleData = StructureLibrary.getData("Centrale");
        if (centraleData == null) return;
        int dir = Math.floorMod(entreeDir, 4);
        // L'entree basse du NBT salle_centrale est au NORD de la cellule (1,0) du
        // carre 2x2. On tourne donc la Centrale pour que cette entree regarde
        // exactement entreeDir, puis on pose le couloir dans l'axe associe.
        int rot = Math.floorMod(dir - 3, 4);
        StructureLibrary.placeRoom(world, ox, oy, oz, centraleData, rot, null);
        int cellX, cellZ;
        switch (rot) {
            case 1 -> { cellX = 1; cellZ = 1; }
            case 2 -> { cellX = 0; cellZ = 1; }
            case 3 -> { cellX = 0; cellZ = 0; }
            default -> { cellX = 1; cellZ = 0; }
        }
        int[] dx = {1, 0, -1, 0};
        int[] dz = {0, 1, 0, -1};
        int cx = ox + (cellX + dx[dir]) * CELL, cz = oz + (cellZ + dz[dir]) * CELL;
        BlockState[][][] couloirData = StructureLibrary.getData("C1");
        if (couloirData != null) {
            // C1 a ses ports locaux N/S : la rotation (entreeDir + 1) ouvre vers le hub.
            StructureLibrary.placeRoom(world, cx, oy, cz, couloirData, (dir + 1) % 4, null);
        }
    }

    // ===================== Main Public Generation API =====================

    public static boolean generateRandomCave(ServerWorld world, BlockPos origin, int maxRooms) {
        return generateRandomCave(world, origin, maxRooms, 0);
    }

    public static boolean generateRandomCave(ServerWorld world, BlockPos origin, int maxRooms, long seed) {
        StructureLibrary.loadAll();
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        DungeonResult result = seed != 0 ? generateWithSeed(seed) : generateValidDungeon();
        if (result == null) {
            System.out.println("[DungeonPlacer] ECHEC de génération.");
            return false;
        }

        if (result.topLabels != null) {
            Point hubPoint = null;
            for (var e : result.topLabels.entrySet()) {
                if (e.getValue() == RoomType.CENTRALE) { hubPoint = e.getKey(); break; }
            }
            BlockState[][][] centrale = StructureLibrary.getData("Centrale");
            if (hubPoint != null && centrale != null) {
                for (var e : StructureLibrary.detectCentraleExits(centrale, hubPoint.x(), hubPoint.y(), hubPoint.level(), new Random()).entrySet()) {
                    RoomType rt = RoomType.byId(e.getValue());
                    if (rt != null && !result.topLabels.containsKey(e.getKey())) result.topLabels.put(e.getKey(), rt);
                }
            }
        }

        try {
            DungeonVisualizer.renderToHtml(result.adj, result.labels, result.p4Adj, result.topLabels,
                    result.startPoint, lastSeed, result.roomRotations, "dungeon_viz.html");
        } catch (Exception e) {
            System.out.println("[DungeonPlacer] Erreur visualisation: " + e.getMessage());
        }

        List<RoomCell> cells = DungeonLayoutMapper.convert(result);
        Set<Point> p5PathCells = computeP5PathCells(result);
        resetGenerationState(world);
        captureAdjEdges(result);

        lastOriginX = ox; lastOriginZ = oz; lastDepartX = 0; lastDepartZ = 0; lastOriginY = oy;
        lastWorldKey = world.getRegistryKey().getValue();

        for (RoomCell rc : cells) {
            int wy = oy + rc.level * DungeonGenerator.LEVEL_HEIGHT;
            int wx = ox + rc.cx * CELL, wz = oz + rc.cz * CELL;

            BlockState[][][] data = getData(rc.typeKey, rc.corrIdx);
            StructureLibrary.placeRoom(world, wx, wy, wz, data, rc.rot, rc.typeKey);

            RoomType rcType = RoomType.byId(rc.typeKey);
            int rcW = rcType != null ? DungeonRoomPlacement.rotatedWidth(rcType.size, rc.rot) * CELL : CELL;
            int rcD = rcType != null ? DungeonRoomPlacement.rotatedDepth(rcType.size, rc.rot) * CELL : CELL;
            int rcH = rcType != null ? rcType.size.y() * DungeonGenerator.LEVEL_HEIGHT : CELL;
            NpcSpawnHelper.scanRoom(world, wx, wy, wz, rcW, rcH, rcD, LABEL_TO_TYPE.getOrDefault(rc.typeKey, 0));

            Point roomPoint = new Point(rc.cx + result.startX, rc.cz + result.startY, rc.level);
            lastRooms.add(new RoomEntry(wx, wy, wz, rc.level, rc.typeKey, rc.rot,
                    p5PathCells.contains(roomPoint), rc.zone));
            if ("D".equals(rc.typeKey)) { lastDepartX = wx + CELL / 2; lastDepartZ = wz + CELL / 2; }

            if (!isCorridorOrIntersection(rc.typeKey)) {
                int teleportY = wy + ("Centrale".equals(rc.typeKey) ? 5 : 4);
                int spX = wx + (rcW - CELL) / 2;
                int spZ = wz + (rcD - CELL) / 2;
                lastSpecialRooms.add(new SpecialRoomEntry(spX, spZ, teleportY, rc.typeKey));
            }

            if ("Bib2".equals(rc.typeKey)) {
                lastBib2Positions.add(new Bib2Entry(wx, wy, wz, rc.rot));
            }
            if (rc.openTypeKey != null) {
                lastFinDoors.add(new FinDoorEntry(wx, wy, wz, rc.typeKey, rc.rot,
                        rc.openTypeKey, rc.openRot));
            }

            if ("puit".equals(rc.typeKey) || "PuitDJ".equals(rc.typeKey) || "PuitG".equals(rc.typeKey)) {
                lastPuitPositions.add(new BlockPos(wx, wy, wz));
            }
        }

        System.out.println("[DungeonPlacer] Donjon généré: " + cells.size() + " salles.");

        DungeonMod.lastDepartPos = new BlockPos(lastDepartX, oy + 1, lastDepartZ);
        DungeonMod.addDungeon("TestGen_" + System.currentTimeMillis(), origin, result.adj.size(), result.adj.size(), world.getRegistryKey().getValue(), 0, null);

        DungeonSpawns.spawnGoblins(world, cells, ox, oy, oz, result.p2Monster5Cells, result.startX, result.startY,
            result.p1MonsterCells, result.p2MonsterCells, result.p1PrisonAdjacent);
        hasGenerated = true;
        saveToDisk(world.getServer());
        return true;
    }

    /** Cellules de la composante secrete P5 (chemin + Fin), hors cellule support. */
    private static Set<Point> computeP5PathCells(DungeonResult result) {
        Set<Point> out = new HashSet<>();
        if (result == null || result.finWalls == null || result.unifiedAdj == null) return out;
        for (DungeonGenerator.FinWallEntry w : result.finWalls) {
            Point wall = new Point(w.cellX, w.cellZ, w.level);
            Point s1 = wall.move(DungeonGenerator.DIR_OFFSET[Math.floorMod(w.dir, 4)]);
            Deque<Point> q = new ArrayDeque<>();
            if (result.unifiedAdj.containsKey(s1)) {
                out.add(s1);
                q.add(s1);
            }
            while (!q.isEmpty()) {
                Point cur = q.poll();
                for (Point nb : result.unifiedAdj.getOrDefault(cur, Set.of())) {
                    if (nb.equals(wall)) continue;
                    if (out.add(nb)) q.add(nb);
                }
            }
        }
        return out;
    }

    private static void resetGenerationState(ServerWorld world) {
        DungeonMod.customZombies.clear();
        DungeonMod.zombieTextures.clear();
        DungeonMod.zombieSpawns.clear();
        lastSpecialRooms.clear();
        lastAdjEdges.clear();
        lastRooms.clear();
        lastBib2Positions.clear();
        lastPuitPositions.clear();
        lastFinDoors.clear();
        RoomRewardManager.clear(world);
        DungeonLoot.resetOneTimeItems();
    }

    /** Capture l'adjacence REELLE du graphe (et non le simple voisinage geometrique). */
    private static void captureAdjEdges(DungeonResult result) {
        lastAdjEdges.clear();
        if (result == null || result.unifiedAdj == null) return;
        Set<String> seen = new HashSet<>();
        for (var entry : result.unifiedAdj.entrySet()) {
            Point a = entry.getKey();
            if (a.level() < 0 || a.level() > 1) continue;
            for (Point b : entry.getValue()) {
                if (a.level() != b.level()) continue;
                int dx = Math.abs(a.x() - b.x());
                int dz = Math.abs(a.y() - b.y());
                if (dx + dz != 1) continue;
                int ax = a.x() - result.startX, az = a.y() - result.startY;
                int bx = b.x() - result.startX, bz = b.y() - result.startY;
                if (ax > bx || (ax == bx && az > bz)) {
                    int tx = ax; ax = bx; bx = tx;
                    int tz = az; az = bz; bz = tz;
                }
                String key = a.level() + "|" + ax + "|" + az + "|" + bx + "|" + bz;
                if (seen.add(key)) lastAdjEdges.add(new AdjEdge(a.level(), ax, az, bx, bz));
            }
        }
    }

    private static boolean isCorridorOrIntersection(String typeKey) {
        RoomType rt = RoomType.byId(typeKey);
        return rt != null && rt.isGeneric();
    }

    private static BlockState[][][] getData(String typeKey, int corrIdx) {
        RoomType rt = RoomType.byId(typeKey);
        if (rt != null && rt.isGenericStraight()) {
            String prefix = rt.theme == DungeonGenerator.Theme.GOBLIN ? "CG1"
                     : rt.theme == DungeonGenerator.Theme.DJ ? "CJ"
                     : "C";
            if ("CG1".equals(prefix)) return StructureLibrary.getData("CG1");
            return StructureLibrary.getData(prefix + ((corrIdx % 3) + 1));
        }
        return StructureLibrary.getData(typeKey);
    }

    // ===================== P5 / Mur secret de la Salle Fin =====================

    /** Ouvre le passage P5 : chaque salle fermee devient son intersection (quete/evenement). */
    public static boolean openFinSecret(ServerWorld world) {
        if (lastFinDoors.isEmpty()) return false;
        boolean changed = false;
        for (FinDoorEntry entry : lastFinDoors) {
            if (entry.open) continue;
            BlockState[][][] data = StructureLibrary.getData(entry.openType);
            if (data == null) continue;
            StructureLibrary.replaceRoom(world, entry.worldX, entry.worldY, entry.worldZ,
                    data, entry.openRot);
            entry.open = true;
            changed = true;
        }
        return changed;
    }

    // ===================== Interactivité & Passage Secret =====================

    public static boolean toggleBib2(ServerWorld world, BlockPos clickedPos) {
        int sizeX = StructureLibrary.getStructSizeX();
        int sizeY = StructureLibrary.getStructSizeY();
        int sizeZ = StructureLibrary.getStructSizeZ();
        for (Bib2Entry entry : lastBib2Positions) {
            if (clickedPos.getX() < entry.worldX || clickedPos.getX() >= entry.worldX + sizeX
                || clickedPos.getY() < entry.worldY || clickedPos.getY() >= entry.worldY + sizeY
                || clickedPos.getZ() < entry.worldZ || clickedPos.getZ() >= entry.worldZ + sizeZ) {
                continue;
            }

            BlockState[][][] targetData = StructureLibrary.getData(entry.isOpen ? "Bib2" : "Bib2Open");
            if (targetData == null) return false;
            StructureLibrary.replaceRoom(world, entry.worldX, entry.worldY, entry.worldZ, targetData, entry.rot);
            entry.isOpen = !entry.isOpen;
            return true;
        }
        return false;
    }

    // ===================== Sauvegarde & Restauration disque =====================

    public static void saveToDisk(MinecraftServer server) {
        DungeonPersistence.save(server);
    }

    public static boolean loadFromDisk(MinecraftServer server) {
        return DungeonPersistence.load(server);
    }

    // ===================== Génération & aléas =====================

    /**
     * Mode joueur (/donjon generer) : on ne livre jamais volontairement une
     * génération nulle au joueur. generateDungeon(0) fait déjà ses retries
     * internes ; ici on relance des batches complets si un batch revient null,
     * avec une limite haute pour ne pas bloquer le thread serveur à l'infini.
     */
    private static DungeonResult generateValidDungeon() {
        final int maxPlayerBatches = 100;
        for (int attempt = 1; attempt <= maxPlayerBatches; attempt++) {
            DungeonResult result = generateWithSeed(0);
            if (result != null) {
                if (attempt > 1) {
                    System.out.println("[DungeonPlacer] Donjon valide obtenu apres " + attempt
                            + " batch(s) joueur — seed: " + lastSeed);
                }
                return result;
            }
            if (attempt == 1 || attempt % 5 == 0) {
                System.out.println("[DungeonPlacer] Batch joueur " + attempt + " nul, retry...");
            }
        }
        System.out.println("[DungeonPlacer] ECHEC: aucun donjon valide apres " + maxPlayerBatches
                + " batch(s) joueur.");
        return null;
    }

    private static DungeonResult generateWithSeed(long seed) {
        DungeonResult result = DungeonGenerator.generateDungeon(seed);
        if (result != null) lastSeed = DungeonGenerator.getLastSeed();
        return result;
    }
}
