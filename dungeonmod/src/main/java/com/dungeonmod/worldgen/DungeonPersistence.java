package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.loot.RoomRewardManager;
import com.dungeonmod.worldgen.DungeonPlacer.SpecialRoomEntry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** Sauvegarde/restauration sur disque de l'état du dernier donjon généré. */
final class DungeonPersistence {

    private static final String SAVE_FILE = "dungeonmod_last.nbt";

    private DungeonPersistence() {}

    private static Path getSaveFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve(SAVE_FILE);
    }

    static void save(MinecraftServer server) {
        try {
            NbtCompound root = new NbtCompound();
            root.putBoolean("active", DungeonPlacer.hasGenerated);
            root.putLong("seed", DungeonPlacer.lastSeed);
            root.putInt("originX", DungeonPlacer.lastOriginX);
            root.putInt("originY", DungeonPlacer.lastOriginY);
            root.putInt("originZ", DungeonPlacer.lastOriginZ);
            root.putInt("departX", DungeonPlacer.lastDepartX);
            root.putInt("departZ", DungeonPlacer.lastDepartZ);
            if (DungeonPlacer.lastWorldKey != null) {
                root.putString("worldKey", DungeonPlacer.lastWorldKey.toString());
            }

            NbtList rooms = new NbtList();
            for (SpecialRoomEntry sr : DungeonPlacer.lastSpecialRooms) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", sr.worldX);
                t.putInt("z", sr.worldZ);
                t.putInt("type", sr.type);
                t.putInt("y", sr.teleportY);
                if (sr.typeKey != null) t.putString("typeKey", sr.typeKey);
                rooms.add(t);
            }
            root.put("rooms", rooms);

            NbtList allRooms = new NbtList();
            for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", room.worldX);
                t.putInt("y", room.worldY);
                t.putInt("z", room.worldZ);
                t.putInt("level", room.level);
                t.putInt("rot", room.rot);
                t.putString("type", room.typeKey);
                t.putString("zone", room.zone);
                if (room.deepCave) t.putBoolean("deepCave", true);
                allRooms.add(t);
            }
            if (!allRooms.isEmpty()) root.put("allRooms", allRooms);

            NbtList adjEdges = new NbtList();
            for (DungeonPlacer.AdjEdge e : DungeonPlacer.lastAdjEdges) {
                NbtCompound t = new NbtCompound();
                t.putInt("level", e.level());
                t.putInt("x1", e.x1()); t.putInt("z1", e.z1());
                t.putInt("x2", e.x2()); t.putInt("z2", e.z2());
                adjEdges.add(t);
            }
            if (!adjEdges.isEmpty()) root.put("adjEdges", adjEdges);

            NbtList bib2List = new NbtList();
            for (DungeonPlacer.Bib2Entry e : DungeonPlacer.lastBib2Positions) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", e.worldX); t.putInt("y", e.worldY); t.putInt("z", e.worldZ);
                t.putInt("rot", e.rot);
                t.putBoolean("open", e.isOpen);
                bib2List.add(t);
            }
            if (!bib2List.isEmpty()) root.put("bib2", bib2List);

            NbtList goblins = new NbtList();
            for (Map.Entry<UUID, Identifier> e : DungeonMod.zombieTextures.entrySet()) {
                NbtCompound g = new NbtCompound();
                g.putUuid("uuid", e.getKey());
                g.putString("tex", e.getValue().toString());
                BlockPos sp = DungeonMod.zombieSpawns.get(e.getKey());
                if (sp != null) {
                    g.putInt("sx", sp.getX());
                    g.putInt("sy", sp.getY());
                    g.putInt("sz", sp.getZ());
                }
                goblins.add(g);
            }
            root.put("goblins", goblins);

            // Positions des puits (compas réparé) — persistées pour survivre à un relog
            NbtList puits = new NbtList();
            for (BlockPos p : DungeonPlacer.lastPuitPositions) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", p.getX());
                t.putInt("y", p.getY());
                t.putInt("z", p.getZ());
                puits.add(t);
            }
            root.put("puits", puits);

            // Passages P5 transformables : salle posee + etat ouvert/ferme
            NbtList finDoors = new NbtList();
            for (DungeonPlacer.FinDoorEntry e : DungeonPlacer.lastFinDoors) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", e.worldX); t.putInt("y", e.worldY); t.putInt("z", e.worldZ);
                t.putString("preType", e.preType); t.putInt("preRot", e.preRot);
                t.putString("openType", e.openType); t.putInt("openRot", e.openRot);
                t.putBoolean("open", e.open);
                finDoors.add(t);
            }
            if (!finDoors.isEmpty()) root.put("finDoors", finDoors);

            // Buff d'ancre cumulé des gobelins (+30 % par ancre posée)
            root.putInt("goblinBuffStacks", DungeonMod.goblinBuffStacks);
            root.putInt("goblinKillCount", DungeonMod.goblinKillCount);

            // Gobelins morts à respawn (positions)
            NbtList deadGoblins = new NbtList();
            for (Map.Entry<BlockPos, Boolean> e : DungeonMod.deadGoblins.entrySet()) {
                NbtCompound t = new NbtCompound();
                t.putInt("x", e.getKey().getX());
                t.putInt("y", e.getKey().getY());
                t.putInt("z", e.getKey().getZ());
                t.putBoolean("thrower", e.getValue());
                deadGoblins.add(t);
            }
            root.put("deadGoblins", deadGoblins);

            // Salles déjà récompensées (coffre de salle M) — persiste pour ne pas respawn
            root.put("roomRewards", RoomRewardManager.writeToNbt(
                DungeonWorldManager.getCurrentDungeonWorld(server)));

            NbtIo.write(root, getSaveFile(server));
        } catch (Exception e) {
            System.out.println("[DungeonPlacer] Échec sauvegarde disque: " + e.getMessage());
        }
    }

    /** Migre les anciens noms de textures (avant la réorganisation des ressources). */
    private static Identifier migrateTexture(Identifier id) {
        String path = id.getPath();
        if ("textures/entity/gobelin_1.png".equals(path)) return DungeonMod.TEXTURE_GOBELIN_1;
        if ("textures/entity/gobelin_2.png".equals(path)) return DungeonMod.TEXTURE_GOBELIN_2;
        return id;
    }

    static boolean load(MinecraftServer server) {
        try {
            Path file = getSaveFile(server);
            if (!Files.exists(file)) return false;
            NbtCompound root = NbtIo.read(file);
            DungeonPlacer.lastSeed = root.getLong("seed");
            DungeonPlacer.lastOriginX = root.getInt("originX");
            DungeonPlacer.lastOriginY = root.getInt("originY");
            DungeonPlacer.lastOriginZ = root.getInt("originZ");
            DungeonPlacer.lastDepartX = root.getInt("departX");
            DungeonPlacer.lastDepartZ = root.getInt("departZ");
            DungeonPlacer.lastWorldKey = root.contains("worldKey")
                ? Identifier.of(root.getString("worldKey"))
                : Identifier.of("minecraft", "overworld");

            DungeonPlacer.lastSpecialRooms.clear();
            DungeonPlacer.lastAdjEdges.clear();
            DungeonPlacer.lastRooms.clear();
            DungeonPlacer.lastBib2Positions.clear();
            DungeonPlacer.lastPuitPositions.clear();
            DungeonPlacer.lastFinDoors.clear();

            NbtList rooms = root.getList("rooms", 10);
            for (int i = 0; i < rooms.size(); i++) {
                NbtCompound t = rooms.getCompound(i);
                int teleportY = t.contains("y") ? t.getInt("y") : -1;
                if (t.contains("typeKey")) {
                    DungeonPlacer.lastSpecialRooms.add(new SpecialRoomEntry(
                        t.getInt("x"), t.getInt("z"), teleportY, t.getString("typeKey")));
                } else {
                    DungeonPlacer.lastSpecialRooms.add(
                        new SpecialRoomEntry(t.getInt("x"), t.getInt("z"), teleportY, t.getInt("type")));
                }
            }

            if (root.contains("allRooms")) {
                NbtList allRooms = root.getList("allRooms", 10);
                for (int i = 0; i < allRooms.size(); i++) {
                    NbtCompound t = allRooms.getCompound(i);
                    int lvl = t.getInt("level");
                    String zone = t.contains("zone") ? t.getString("zone")
                            : (lvl != 0 ? "SANCTUARY" : "CAVE");
                    DungeonPlacer.lastRooms.add(new DungeonPlacer.RoomEntry(
                        t.getInt("x"), t.getInt("y"), t.getInt("z"),
                        lvl, t.getString("type"), t.contains("rot") ? t.getInt("rot") : 0,
                        t.contains("deepCave") && t.getBoolean("deepCave"), zone));
                }
            } else {
                // Compatibilité : ancienne sauvegarde avec les seules salles spéciales.
                for (SpecialRoomEntry sr : DungeonPlacer.lastSpecialRooms) {
                    int wy = sr.teleportY > 0 ? sr.teleportY - 4 : DungeonPlacer.lastOriginY;
                    int level = wy >= DungeonPlacer.lastOriginY + 5 ? 1 : 0;
                    DungeonPlacer.lastRooms.add(new DungeonPlacer.RoomEntry(
                        sr.worldX, wy, sr.worldZ, level, sr.typeKey));
                }
            }

            if (root.contains("bib2")) {
                NbtList bib2List = root.getList("bib2", 10);
                for (int i = 0; i < bib2List.size(); i++) {
                    NbtCompound t = bib2List.getCompound(i);
                    var e = new DungeonPlacer.Bib2Entry(t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getInt("rot"));
                    e.isOpen = t.getBoolean("open");
                    DungeonPlacer.lastBib2Positions.add(e);
                }
            }

            if (root.contains("adjEdges")) {
                NbtList adjEdges = root.getList("adjEdges", 10);
                for (int i = 0; i < adjEdges.size(); i++) {
                    NbtCompound t = adjEdges.getCompound(i);
                    DungeonPlacer.lastAdjEdges.add(new DungeonPlacer.AdjEdge(
                        t.getInt("level"), t.getInt("x1"), t.getInt("z1"),
                        t.getInt("x2"), t.getInt("z2")));
                }
            }

            DungeonMod.customZombies.clear();
            DungeonMod.zombieTextures.clear();
            DungeonMod.zombieSpawns.clear();
            NbtList goblins = root.getList("goblins", 10);
            for (int i = 0; i < goblins.size(); i++) {
                NbtCompound g = goblins.getCompound(i);
                UUID uuid = g.getUuid("uuid");
                String tex = g.getString("tex");
                if (uuid == null || tex.isEmpty()) continue;
                DungeonMod.customZombies.add(uuid);
                DungeonMod.zombieTextures.put(uuid, migrateTexture(Identifier.of(tex)));
                if (g.contains("sx")) {
                    DungeonMod.zombieSpawns.put(uuid, new BlockPos(g.getInt("sx"), g.getInt("sy"), g.getInt("sz")));
                }
            }

            if (root.contains("puits")) {
                NbtList puits = root.getList("puits", 10);
                for (int i = 0; i < puits.size(); i++) {
                    NbtCompound t = puits.getCompound(i);
                    DungeonPlacer.lastPuitPositions.add(new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z")));
                }
            }

            if (root.contains("finDoors")) {
                NbtList finDoors = root.getList("finDoors", 10);
                for (int i = 0; i < finDoors.size(); i++) {
                    NbtCompound t = finDoors.getCompound(i);
                    DungeonPlacer.FinDoorEntry e = new DungeonPlacer.FinDoorEntry(
                            t.getInt("x"), t.getInt("y"), t.getInt("z"),
                            t.getString("preType"), t.getInt("preRot"),
                            t.getString("openType"), t.getInt("openRot"));
                    e.open = t.getBoolean("open");
                    DungeonPlacer.lastFinDoors.add(e);
                }
            }

            if (DungeonWorldManager.DUNGEON_WORLD_ID.equals(DungeonPlacer.lastWorldKey)
                && DungeonPlacer.lastSeed != 0) {
                DungeonWorldManager.reopenDungeonWorld(server, DungeonPlacer.lastSeed);
            }
            if (root.contains("roomRewards")) {
                RoomRewardManager.readFromNbt(
                    DungeonWorldManager.getCurrentDungeonWorld(server), root.getList("roomRewards", 10));
            }
            if (root.contains("goblinBuffStacks")) {
                DungeonMod.goblinBuffStacks = root.getInt("goblinBuffStacks");
            }
            if (root.contains("goblinKillCount")) {
                DungeonMod.goblinKillCount = root.getInt("goblinKillCount");
            }

            DungeonMod.deadGoblins.clear();
            if (root.contains("deadGoblins")) {
                NbtList deadG = root.getList("deadGoblins", 10);
                for (int i = 0; i < deadG.size(); i++) {
                    NbtCompound t = deadG.getCompound(i);
                    DungeonMod.deadGoblins.put(
                        new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z")),
                        t.getBoolean("thrower"));
                }
            }

            DungeonPlacer.hasGenerated = root.contains("active")
                ? root.getBoolean("active")
                : DungeonPlacer.lastSeed != 0;
            if (DungeonPlacer.hasGenerated) {
                DungeonMod.lastDepartPos = new BlockPos(
                    DungeonPlacer.lastDepartX, DungeonPlacer.lastOriginY + 1, DungeonPlacer.lastDepartZ);
            }
            return true;
        } catch (Exception e) {
            System.out.println("[DungeonPlacer] Échec chargement disque: " + e.getMessage());
            return false;
        }
    }
}
