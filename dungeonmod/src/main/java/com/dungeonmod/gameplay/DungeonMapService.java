package com.dungeonmod.gameplay;

import com.dungeonmod.network.DungeonMapPayload;
import com.dungeonmod.worldgen.DungeonGenerator;
import com.dungeonmod.worldgen.DungeonPlacer;
import com.dungeonmod.worldgen.DungeonWorldManager;
import com.dungeonmod.worldgen.RoomType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Découverte progressive et synchronisation de la Carte du donjon.
 * Chaque joueur mémorise uniquement la salle qu'il occupe réellement ; les puits
 * déjà découverts servent de points de voyage. Seules les arêtes d'adjacence
 * réelles entre salles découvertes sont envoyées au client.
 */
public final class DungeonMapService {
    private DungeonMapService() {}

    private static final int MAX_LEVEL = 1;
    private static final Set<String> WELL_TYPES = Set.of("puit", "PuitDJ", "PuitG");

    private static int cell() { return DungeonPlacer.getCellSize(); }

    private static long roomKey(int level, int gridX, int gridZ) {
        return ((long) (level + 64) << 52)
             | ((long) (gridX + 100000) << 26)
             | ((long) (gridZ + 100000) & 0x3FFFFFFL);
    }

    private static long cellKey(int level, int x, int z) {
        return ((long) (level + 64) << 52)
             | ((long) (x + 100000) << 26)
             | ((long) (z + 100000) & 0x3FFFFFFL);
    }

    private static void ensureRun(PlayerModState state) {
        long key = DungeonPlacer.getLastSeed()
            ^ ((long) DungeonPlacer.getLastOriginX() << 32)
            ^ ((long) DungeonPlacer.getLastOriginZ() << 16)
            ^ DungeonPlacer.getLastOriginY();
        if (state.mapRunKey != key) {
            state.mapRunKey = key;
            state.mapDiscovered.clear();
        }
    }

    /** Appelé périodiquement : révèle les salles autour du joueur dans le donjon actif. */
    public static void track(ServerPlayerEntity player) {
        if (player == null || !DungeonPlacer.hasGeneratedDungeon()) return;
        ServerWorld world = player.getServerWorld();
        if (world == null || !DungeonWorldManager.isDungeonWorld(world)) return;
        PlayerModState state = PlayerModState.of(player);
        ensureRun(state);

        int originX = DungeonPlacer.getLastOriginX();
        int originZ = DungeonPlacer.getLastOriginZ();
        int originY = DungeonPlacer.getLastOriginY();
        int px = Math.floorDiv((int) Math.floor(player.getX()) - originX, cell());
        int pz = Math.floorDiv((int) Math.floor(player.getZ()) - originZ, cell());
        int level = playerLevel(player.getY(), originY);

        for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
            RoomType rt = RoomType.byId(room.typeKey);
            int w = rt != null ? DungeonPlacer.roomWidth(rt, room.rot) : 1;
            int d = rt != null ? DungeonPlacer.roomDepth(rt, room.rot) : 1;
            int h = rt != null ? rt.size.y() : 1;
            if (level < room.level || level > room.level + h - 1) continue;
            int rx = Math.floorDiv(room.worldX - originX, cell());
            int rz = Math.floorDiv(room.worldZ - originZ, cell());
            // On ne découvre QUE la salle où se trouve réellement le joueur :
            // pas les salles voisines, pas de révélation en diagonale.
            if (px >= rx && px < rx + w && pz >= rz && pz < rz + d) {
                state.mapDiscovered.add(roomKey(level, rx, rz));
            }
        }
    }

    private static int playerLevel(double y, int originY) {
        int level = (int) Math.floor((y - originY) / DungeonGenerator.LEVEL_HEIGHT);
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    /** Ouvre la carte : met à jour la découverte puis envoie l'instantané au client. */
    public static void openMap(ServerPlayerEntity player) {
        if (player == null) return;
        track(player);
        ServerPlayNetworking.send(player, buildPayload(player));
    }

    private static DungeonMapPayload buildPayload(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        boolean active = world != null && DungeonWorldManager.isDungeonWorld(world)
                && DungeonPlacer.hasGeneratedDungeon();
        if (!active) {
            return new DungeonMapPayload(false, 0, 0, 0, 0, 0, 0, 0,
                List.of(), List.of(), List.of(), List.of());
        }
        PlayerModState state = PlayerModState.of(player);
        ensureRun(state);
        int originX = DungeonPlacer.getLastOriginX();
        int originZ = DungeonPlacer.getLastOriginZ();
        int originY = DungeonPlacer.getLastOriginY();
        int px = Math.floorDiv((int) Math.floor(player.getX()) - originX, cell());
        int pz = Math.floorDiv((int) Math.floor(player.getZ()) - originZ, cell());
        int playerLevel = playerLevel(player.getY(), originY);

        List<DungeonMapPayload.Room> rooms = new ArrayList<>();
        List<DungeonMapPayload.Well> wells = new ArrayList<>();
        Map<String, GroupBox> grouped = new LinkedHashMap<>();
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int wellId = 0;
        for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
            RoomType rt = RoomType.byId(room.typeKey);
            int w = rt != null ? DungeonPlacer.roomWidth(rt, room.rot) : 1;
            int d = rt != null ? DungeonPlacer.roomDepth(rt, room.rot) : 1;
            int h = rt != null ? rt.size.y() : 1;
            int rx = Math.floorDiv(room.worldX - originX, cell());
            int rz = Math.floorDiv(room.worldZ - originZ, cell());
            int baseLevel = Math.max(0, Math.min(MAX_LEVEL, room.level));
            for (int lvl = room.level; lvl <= Math.min(MAX_LEVEL, room.level + h - 1); lvl++) {
                if (lvl < 0) continue;
                if (!state.mapDiscovered.contains(roomKey(lvl, rx, rz))) continue;
                String gid = groupKey(rt);
                String gkey;
                String boxType;
                if (gid != null) {
                    gkey = lvl + ":G:" + gid;
                    boxType = gid;
                } else {
                    // Salle simple : cle unique par position (ne jamais fusionner
                    // deux salles distinctes du meme type, ex. deux puits ou couloirs).
                    gkey = lvl + ":R:" + rx + ":" + rz;
                    boxType = rt != null ? rt.id : room.typeKey;
                }
                GroupBox box = grouped.get(gkey);
                if (box == null) {
                    box = new GroupBox(lvl, boxType, rx, rz, room.zone);
                    grouped.put(gkey, box);
                }
                box.include(rx, rz, w, d);
            }
            if (WELL_TYPES.contains(room.typeKey)
                    && state.mapDiscovered.contains(roomKey(baseLevel, rx, rz))) {
                wells.add(new DungeonMapPayload.Well(wellId++, rx, rz, w, d,
                    baseLevel, room.typeKey, true));
            }
        }
        for (GroupBox box : grouped.values()) {
            int bw = box.maxX - box.minX + 1;
            int bd = box.maxZ - box.minZ + 1;
            rooms.add(new DungeonMapPayload.Room(box.minX, box.minZ, bw, bd, box.level, box.typeKey, true, box.zone));
            minX = Math.min(minX, box.minX);
            minZ = Math.min(minZ, box.minZ);
            maxX = Math.max(maxX, box.maxX);
            maxZ = Math.max(maxZ, box.maxZ);
        }
        if (rooms.isEmpty()) {
            minX = minZ = maxX = maxZ = 0;
        }
        // Arêtes réelles du graphe, uniquement si les deux cellules sont découvertes
        // (aucune information sur les salles inconnues n'est envoyée au client).
        Set<Long> discoveredCells = new java.util.HashSet<>();
        for (DungeonMapPayload.Room r : rooms) {
            for (int dz = 0; dz < r.d(); dz++) {
                for (int dx = 0; dx < r.w(); dx++) {
                    discoveredCells.add(cellKey(r.level(), r.x() + dx, r.z() + dz));
                }
            }
        }
        List<DungeonMapPayload.Edge> edges = new ArrayList<>();
        List<DungeonMapPayload.Exit> exits = new ArrayList<>();
        Set<String> seenExits = new java.util.HashSet<>();
        for (DungeonPlacer.AdjEdge e : DungeonPlacer.lastAdjEdges) {
            if (e.level() < 0 || e.level() > MAX_LEVEL) continue;
            boolean d1 = discoveredCells.contains(cellKey(e.level(), e.x1(), e.z1()));
            boolean d2 = discoveredCells.contains(cellKey(e.level(), e.x2(), e.z2()));
            if (d1 && d2) {
                edges.add(new DungeonMapPayload.Edge(e.level(), e.x1(), e.z1(), e.x2(), e.z2()));
            } else if (d1 != d2) {
                // Une seule extrémité connue : on signale juste la continuation
                // (direction), jamais la salle inconnue elle-même.
                int kx = d1 ? e.x1() : e.x2();
                int kz = d1 ? e.z1() : e.z2();
                int ux = d1 ? e.x2() : e.x1();
                int uz = d1 ? e.z2() : e.z1();
                int dx = Integer.signum(ux - kx), dz = Integer.signum(uz - kz);
                String key = e.level() + "|" + kx + "|" + kz + "|" + dx + "|" + dz;
                if (seenExits.add(key)) {
                    exits.add(new DungeonMapPayload.Exit(e.level(), kx, kz, dx, dz));
                }
            }
        }
        return new DungeonMapPayload(true, px, pz, playerLevel,
            minX, minZ, maxX, maxZ, List.copyOf(rooms), List.copyOf(wells),
            List.copyOf(edges), List.copyOf(exits));
    }

    private static final class GroupBox {
        final int level;
        final String typeKey;
        final String zone;
        int minX, minZ, maxX, maxZ;
        GroupBox(int level, String typeKey, int x, int z, String zone) {
            this.level = level;
            this.typeKey = typeKey;
            this.zone = zone;
            this.minX = x; this.minZ = z;
            this.maxX = x; this.maxZ = z;
        }
        void include(int x, int z, int w, int d) {
            minX = Math.min(minX, x);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x + w - 1);
            maxZ = Math.max(maxZ, z + d - 1);
        }
    }

    /** Regroupe les morceaux d'une même grande salle sous une seule carte. */
    private static String groupKey(RoomType rt) {
        if (rt == null) return "?";
        if (rt.isTavern()) return RoomType.TAVERN_1.id;
        if (rt.isCamp()) return RoomType.CAMP_1.id;
        if (rt.isCampCentral()) return RoomType.CAMP_CENTRAL_1.id;
        if (rt.isIntendant()) return RoomType.INTENDANT_1.id;
        if (rt.isPrisonCentral()) return RoomType.PRISON_C1.id;
        if (rt == RoomType.CHAPEL_1 || rt == RoomType.CHAPEL_2) return RoomType.CHAPEL_1.id;
        if (rt == RoomType.CRYPT_1 || rt == RoomType.CRYPT_2) return RoomType.CRYPT_1.id;
        if (rt == RoomType.BIB_1 || rt == RoomType.BIB_2) return RoomType.BIB_1.id;
        if (rt == RoomType.FIN_1 || rt == RoomType.FIN_2) return RoomType.FIN_1.id;
        if (rt == RoomType.GOBLIN_THRONE_1 || rt == RoomType.GOBLIN_THRONE_2) return RoomType.GOBLIN_THRONE_1.id;
        return null;
    }

    /** Téléporte le joueur vers un puits découvert (validation serveur). */
    public static boolean teleportToWell(ServerPlayerEntity player, int wellId) {
        if (player == null) return false;
        ServerWorld world = player.getServerWorld();
        if (world == null || !DungeonWorldManager.isDungeonWorld(world)
                || !DungeonPlacer.hasGeneratedDungeon()) {
            return false;
        }
        track(player);
        PlayerModState state = PlayerModState.of(player);
        int originX = DungeonPlacer.getLastOriginX();
        int originZ = DungeonPlacer.getLastOriginZ();
        // Les ids sont attribués dans le même ordre que buildPayload : uniquement
        // aux puits déjà découverts (sinon un puits inconnu décalait tous les suivants).
        int id = 0;
        for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
            if (!WELL_TYPES.contains(room.typeKey)) continue;
            int rx = Math.floorDiv(room.worldX - originX, cell());
            int rz = Math.floorDiv(room.worldZ - originZ, cell());
            int wellLevel = Math.max(0, Math.min(MAX_LEVEL, room.level));
            if (!state.mapDiscovered.contains(roomKey(wellLevel, rx, rz))) continue;
            if (id == wellId) {
                double tx = room.worldX + cell() / 2.0;
                double ty = room.worldY + 4.0; // même hauteur de sécurité que /donjon aller
                double tz = room.worldZ + cell() / 2.0;
                player.teleportTo(new TeleportTarget(world, new Vec3d(tx, ty, tz),
                    Vec3d.ZERO, player.getYaw(), player.getPitch(), TeleportTarget.NO_OP));
                player.sendMessage(Text.literal("§6Voyage vers le puits."), true);
                return true;
            }
            id++;
        }
        return false;
    }
}
