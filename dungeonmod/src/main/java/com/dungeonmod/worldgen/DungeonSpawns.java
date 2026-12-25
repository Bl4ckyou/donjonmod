package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.AraigneeEntity;
import com.dungeonmod.entity.AraigneeMiniEntity;
import com.dungeonmod.entity.DungeonSkeletonEntity;
import com.dungeonmod.entity.GoblinEntity;
import com.dungeonmod.entity.GoblinKingEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.MinotaurEntity;
import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.entity.StoneThrowerGoblinEntity;
import com.dungeonmod.entity.TerrifieurEntity;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.loot.RoomRewardManager;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Spawn des entités et enregistrement des récompenses de salles d'un donjon généré. */
final class DungeonSpawns {

    private static final int CELL = StructureLibrary.CELL;

    private DungeonSpawns() {}

    static void spawnGoblins(ServerWorld world, List<RoomCell> cells, int ox, int oy, int oz,
                             Set<Point> p2M5Cells, int startX, int startY,
                             Set<Point> p1MonsterCells, Set<Point> p2MonsterCells,
                             Point p1PrisonAdjacent) {
        Map<BlockPos, String> p2KeyRooms = pickP2KeyRooms(world, cells, ox, oy, oz, startX, startY, p2MonsterCells);
        Map<String, RoomCell> cellByKey = new HashMap<>();
        for (RoomCell c : cells) cellByKey.put(c.cx + "," + c.cz + "," + c.level, c);

        // Camp central P3 : les 4 salles CC forment un seul ensemble (3 généraux + escorte).
        List<RoomCell> ccCells = new ArrayList<>();
        for (RoomCell c : cells) if (c.typeKey != null && c.typeKey.startsWith("CC")) ccCells.add(c);
        BlockPos ccCorner = null;
        int ccWidth = CELL, ccDepth = CELL;
        if (!ccCells.isEmpty()) {
            int minCx = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE;
            int minCz = Integer.MAX_VALUE, maxCz = Integer.MIN_VALUE;
            for (RoomCell c : ccCells) {
                minCx = Math.min(minCx, c.cx); maxCx = Math.max(maxCx, c.cx);
                minCz = Math.min(minCz, c.cz); maxCz = Math.max(maxCz, c.cz);
            }
            ccCorner = new BlockPos(ox + minCx * CELL, oy, oz + minCz * CELL);
            ccWidth = (maxCx - minCx + 1) * CELL;
            ccDepth = (maxCz - minCz + 1) * CELL;
            RoomRewardManager.registerRoom(world, ccCorner, "CAMP_CENTRAL", ccWidth, ccDepth, true);
            RoomRewardManager.registerChestCenter(world, ccCorner,
                ccCorner.getX() + ccWidth / 2.0, oy + 1.0, ccCorner.getZ() + ccDepth / 2.0);
        }

        for (RoomCell rc : cells) {
            int wx = ox + rc.cx * CELL;
            int wy = oy + rc.level * DungeonGenerator.LEVEL_HEIGHT;
            int wz = oz + rc.cz * CELL;
            BlockPos roomCorner = new BlockPos(wx, wy, wz);
            Point gp = new Point(rc.cx + startX, rc.cz + startY, rc.level);
            boolean isP2 = rc.level == 0 && p2MonsterCells.contains(gp);

            if (isMonsterRoom(rc.typeKey)) {
                String lootKey = "M";
                if (p1PrisonAdjacent != null && gp.equals(p1PrisonAdjacent)) {
                    lootKey = "M2_PRISON";
                } else if ("M5".equals(rc.typeKey) && rc.level == 0 && !p2M5Cells.contains(gp)) {
                    lootKey = "M5_P1";
                } else if (isP2 && p2KeyRooms.containsKey(roomCorner)) {
                    lootKey = p2KeyRooms.get(roomCorner);
                }
                RoomRewardManager.registerRoom(world, roomCorner, lootKey, CELL, CELL, "M5".equals(rc.typeKey));
            }

            if ("Fin1".equals(rc.typeKey) || "Fin2".equals(rc.typeKey)) {
                RoomType rt = RoomType.byId(rc.typeKey);
                if (rt != null) {
                    int width = DungeonRoomPlacement.rotatedWidth(rt.size, rc.rot) * CELL;
                    int depth = DungeonRoomPlacement.rotatedDepth(rt.size, rc.rot) * CELL;
                    spawnFinRoom(world, rc, wx, wz, wy, roomCorner, width, depth);
                }
            }
            if ("M1".equals(rc.typeKey) || "M2".equals(rc.typeKey)) {
                int normals = 3 + (isP2 ? 2 : 0);
                for (int i = 0; i < normals; i++) spawnNormalAt(world, wx, wz, wy, roomCorner);
            } else if ("M5".equals(rc.typeKey)) {
                spawnBigGoblin(world, rc, wx, wz, wy, roomCorner, isP2);
            } else if ("TroneG2".equals(rc.typeKey)) {
                RoomCell trone1 = findAdjacentCell(cellByKey, rc, "TroneG1");
                if (trone1 != null) spawnGoblinKing(world, rc, trone1, ox, oy, oz);
            } else if ("Ogre".equals(rc.typeKey)) {
                spawnOgre(world, rc, wx, wz, wy);
            } else if ("Centrale".equals(rc.typeKey) && rc.level == 0) {
                spawnMinotaur(world, rc, wx, wz, wy);
            } else if ("Int3".equals(rc.typeKey) && rc.level == 0) {
                spawnAraigneeWing(world, rc, cells, ox, oy, oz);
            } else if ("M3".equals(rc.typeKey) || "M4".equals(rc.typeKey)) {
                int normals = 2 + (isP2 ? ("M3".equals(rc.typeKey) ? 2 : 1) : 0);
                int throwers = 2 + (isP2 ? 1 : 0);
                for (int i = 0; i < normals; i++) spawnNormalAt(world, wx, wz, wy, roomCorner);
                for (int i = 0; i < throwers; i++) spawnThrowerOnPlatform(world, wx, wz, wy, roomCorner);
            } else if (rc.typeKey.startsWith("MJ")) {
                spawnDonjonSkeletonRoom(world, rc, wx, wz, wy, roomCorner);
            } else if (rc.typeKey.startsWith("CC")) {
                spawnCampCentralSkeletonRoom(world, rc, wx, wz, wy, ccCorner, ccWidth, ccDepth);
            } else if (isDungeonCorridor(rc.typeKey) && rc.level == 0) {
                // Couloirs et intersections du donjon P3 : 25 % de chance qu'un
                // Terrifieur y hante les lieux (jamais compté dans les récompenses).
                if (world.random.nextDouble() < TerrifieurEntity.CORRIDOR_SPAWN_CHANCE) spawnTerrifieur(world, wx, wz, wy);
            } else if (rc.typeKey.equals("MG1") || rc.typeKey.equals("MG2") || rc.typeKey.equals("MG3")) {
                // Maisons gobelines = salles monstres du royaume : 3 ou 4 gobelins.
                int count = 3 + world.random.nextInt(2);
                for (int i = 0; i < count; i++) {
                    spawnVillageGoblinAt(world, wx, wz, wy, world.random.nextFloat() < 0.25f);
                }
            } else if (rc.typeKey.equals("CG1") || rc.typeKey.equals("GI2")
                    || rc.typeKey.equals("GI3") || rc.typeKey.equals("GI4") || rc.typeKey.equals("CDG")) {
                // Couloirs / intersections gobelins : 30 % de chance d'1 ou 2 gobelins.
                if (world.random.nextFloat() < 0.30f) {
                    int count = 1 + world.random.nextInt(2);
                    for (int i = 0; i < count; i++) {
                        spawnVillageGoblinAt(world, wx, wz, wy, world.random.nextFloat() < 0.25f);
                    }
                }
            } else if ("TresorG".equals(rc.typeKey)) {
                // Trésor gobelin gardé par quelques gobelins.
                spawnVillageGoblinAt(world, wx, wz, wy, false);
                spawnVillageGoblinAt(world, wx, wz, wy, false);
                spawnVillageGoblinAt(world, wx, wz, wy, true);
            }
        }
    }

    /** Couloirs droits et intersections du donjon P3 (thème DJ). */
    private static boolean isDungeonCorridor(String typeKey) {
        return "CJ1".equals(typeKey) || "CJ2".equals(typeKey) || "CJ3".equals(typeKey)
            || "IJ2".equals(typeKey) || "IJ3".equals(typeKey) || "IJ4".equals(typeKey);
    }

    /** Terrifieur : spectre flottant, sans nom, sans coffre ni butin. */
    private static void spawnTerrifieur(ServerWorld world, int wx, int wz, int oy) {
        BlockPos spot = findSkeletonGroundSpot(world, wx, wz, oy, CELL, CELL, 3);
        if (spot == null) return;
        var terrifier = new TerrifieurEntity(TerrifieurEntity.TYPE, world);
        terrifier.setPosition(spot.getX() + 0.5, spot.getY() + TerrifieurEntity.HOVER_HEIGHT, spot.getZ() + 0.5);
        float yaw = world.random.nextFloat() * 360.0f;
        terrifier.setYaw(yaw);
        terrifier.setBodyYaw(yaw);
        terrifier.setHeadYaw(yaw);
        terrifier.prepareSpawn(spot, 8);
        world.spawnEntity(terrifier);
    }

    private static boolean isMonsterRoom(String typeKey) {
        return "M1".equals(typeKey) || "M2".equals(typeKey) || "M3".equals(typeKey)
            || "M4".equals(typeKey) || "M5".equals(typeKey)
            || (typeKey != null && typeKey.startsWith("MJ"));
    }

    /** Tirage P2 : deux salles M distinctes reçoivent chacune une clé. */
    private static Map<BlockPos, String> pickP2KeyRooms(ServerWorld world, List<RoomCell> cells, int ox, int oy, int oz,
                                                        int startX, int startY, Set<Point> p2MonsterCells) {
        List<RoomCell> candidates = new ArrayList<>();
        for (RoomCell rc : cells) {
            if (rc.level != 0 || !isMonsterRoom(rc.typeKey)) continue;
            if (p2MonsterCells.contains(new Point(rc.cx + startX, rc.cz + startY))) candidates.add(rc);
        }
        Collections.shuffle(candidates, new java.util.Random());

        Map<BlockPos, String> keyRooms = new HashMap<>();
        if (!candidates.isEmpty()) {
            RoomCell k1 = candidates.get(0);
            keyRooms.put(new BlockPos(ox + k1.cx * CELL, oy, oz + k1.cz * CELL), "M_P2_Key1");
        }
        if (candidates.size() >= 2) {
            RoomCell k2 = candidates.get(1);
            keyRooms.put(new BlockPos(ox + k2.cx * CELL, oy, oz + k2.cz * CELL), "M_P2_Key2");
        }
        return keyRooms;
    }

    /** Salle M5 (P1 et P2) : Grand Gobelin, le miniboss gobelin « classique ». */
    private static void spawnBigGoblin(ServerWorld world, RoomCell rc, int wx, int wz, int oy,
                                       BlockPos roomCorner, boolean isP2) {
        int rx = StructureLibrary.rotateX(4, 4, rc.rot);
        int rz = StructureLibrary.rotateZ(4, 4, rc.rot);
        double bx = wx + rx + 0.5, bz = wz + rz + 0.5;
        var boss = new GoblinMinibossEntity(GoblinMinibossEntity.TYPE, world);
        boss.setPosition(bx, oy + 1.0, bz);
        boss.setPersistent();
        boss.setCustomName(Text.literal("§cGrand Gobelin"));
        boss.setCustomNameVisible(false);
        boss.setRoomAnchor(wx + CELL / 2.0, oy, wz + CELL / 2.0);
        world.spawnEntity(boss);
        RoomRewardManager.registerMob(world, roomCorner, boss.getUuid(), new BlockPos((int) bx, oy + 1, (int) bz));

        if (isP2) {
            for (int i = 0; i < 5; i++) spawnNormalAt(world, wx, wz, oy, roomCorner);
        }
    }

    private static RoomCell findAdjacentCell(Map<String, RoomCell> byKey, RoomCell rc, String type) {
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            RoomCell n = byKey.get((rc.cx + d[0]) + "," + (rc.cz + d[1]) + "," + rc.level);
            if (n != null && type.equals(n.typeKey)) return n;
        }
        return null;
    }

    private static BlockPos localPos(int wx, int wz, int oy, RoomCell rc, int lx, int ly, int lz) {
        return new BlockPos(
            wx + StructureLibrary.rotateX(lx, lz, rc.rot, CELL, CELL),
            oy + ly,
            wz + StructureLibrary.rotateZ(lx, lz, rc.rot, CELL, CELL));
    }

    /** Dégage l'allée centrale du Trône (x=3..7) sans toucher aux décors latéraux. */
    private static void clearArenaLane(ServerWorld world, RoomCell rc, int wx, int wy, int wz) {
        for (int lx = 3; lx <= 7; lx++) {
            for (int lz = 1; lz <= CELL - 2; lz++) {
                for (int ly = 1; ly <= 6; ly++) {
                    clearBlockWithoutSpill(world, localPos(wx, wz, wy, rc, lx, ly, lz));
                }
            }
        }
    }

    /** Dégage une ouverture entre deux salles (ou l'entrée) sur toute sa largeur. */
    private static void clearArenaOpening(ServerWorld world, RoomCell rc, int wx, int wy, int wz,
                                          int x0, int x1, int y0, int y1, int lz) {
        for (int lx = x0; lx <= x1; lx++) {
            for (int ly = y0; ly <= y1; ly++) {
                clearBlockWithoutSpill(world, localPos(wx, wz, wy, rc, lx, ly, lz));
            }
        }
    }

    /**
     * Retire un bloc sans faire déborder le contenu d'un tonneau/coffre au sol
     * (on vide d'abord l'inventaire si le bloc en contient un).
     */
    private static void clearBlockWithoutSpill(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return;
        var be = world.getBlockEntity(pos);
        if (be instanceof net.minecraft.inventory.Inventory inv) {
            inv.clear();
            world.removeBlockEntity(pos);
        }
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
    }

    /** Tapis rouge royal au centre de l'allée (sans bloquer le Roi ni les invocations). */
    private static void placeRoyalAisle(ServerWorld world, RoomCell rc, int wx, int wy, int wz) {
        for (int lz = 1; lz <= CELL - 2; lz++) {
            BlockPos pos = localPos(wx, wz, wy, rc, 5, 1, lz);
            BlockPos below = pos.down();
            if (!world.getBlockState(pos).isAir()) continue;
            BlockState floor = world.getBlockState(below);
            if (floor.isAir() || !floor.isSideSolidFullSquare(world, below, net.minecraft.util.math.Direction.UP)) continue;
            world.setBlockState(pos, Blocks.RED_CARPET.getDefaultState(), 3);
        }
    }

    /** Construit un trône gobelin dans la salle Trône 2 (autour de la place du roi). */
    private static void buildGoblinThrone(ServerWorld world, RoomCell rc, int wx, int wz, int oy) {
        var planks = Blocks.DARK_OAK_PLANKS.getDefaultState();
        var log = Blocks.DARK_OAK_LOG.getDefaultState();
        var red = Blocks.RED_WOOL.getDefaultState();
        var gold = Blocks.GOLD_BLOCK.getDefaultState();
        // Dossier : z=1, x=3..7, y=1..5
        for (int x = 3; x <= 7; x++) {
            world.setBlockState(localPos(wx, wz, oy, rc, x, 1, 1), planks, 3);
            if (x == 3 || x == 7) {
                for (int y = 2; y <= 4; y++) world.setBlockState(localPos(wx, wz, oy, rc, x, y, 1), log, 3);
                world.setBlockState(localPos(wx, wz, oy, rc, x, 5, 1), gold, 3);
            } else {
                for (int y = 2; y <= 4; y++) world.setBlockState(localPos(wx, wz, oy, rc, x, y, 1), red, 3);
                world.setBlockState(localPos(wx, wz, oy, rc, x, 5, 1), x == 5 ? gold : planks, 3);
            }
        }
        // Assise et accoudoirs : z=2..3
        world.setBlockState(localPos(wx, wz, oy, rc, 4, 1, 2), planks, 3);
        world.setBlockState(localPos(wx, wz, oy, rc, 5, 1, 2), red, 3);
        world.setBlockState(localPos(wx, wz, oy, rc, 6, 1, 2), planks, 3);
        for (int z = 2; z <= 3; z++) {
            for (int y = 1; y <= 2; y++) {
                world.setBlockState(localPos(wx, wz, oy, rc, 3, y, z), log, 3);
                world.setBlockState(localPos(wx, wz, oy, rc, 7, y, z), log, 3);
            }
        }
        world.setBlockState(localPos(wx, wz, oy, rc, 3, 3, 2), gold, 3);
        world.setBlockState(localPos(wx, wz, oy, rc, 7, 3, 2), gold, 3);
    }

    /** Grand Trône gobelin : Roi Gobelin + porte de la salle 1 + configuration de la cinématique. */
    private static void spawnGoblinKing(ServerWorld world, RoomCell rc2, RoomCell rc1, int ox, int oy, int oz) {
        int wx1 = ox + rc1.cx * CELL, wz1 = oz + rc1.cz * CELL;
        int wy1 = oy + rc1.level * DungeonGenerator.LEVEL_HEIGHT;
        int wx2 = ox + rc2.cx * CELL, wz2 = oz + rc2.cz * CELL;
        int wy2 = oy + rc2.level * DungeonGenerator.LEVEL_HEIGHT;

        int[] ports2 = StructureLibrary.getWorldPorts("TroneG2", rc2.rot);
        float yaw = ports2.length > 0 ? ports2[0] * 90.0f - 90.0f : 0.0f;

        BlockPos seatBlock = localPos(wx2, wz2, wy2, rc2, 5, 2, 2);
        BlockPos standBlock = localPos(wx2, wz2, wy2, rc2, 5, 4, 4);
        // Le Roi fait 4 blocs : sa pose assise (échelle 64/57) pose le bassin ~0,25
        // bloc plus bas que l'ancien gabarit ; on surélève légèrement l'assise pour
        // qu'il soit posé sur le bloc de siège sans y entrer.
        Vec3d seatPos = new Vec3d(seatBlock.getX() + 0.5, wy2 + 1.25, seatBlock.getZ() + 0.5);
        Vec3d standPos = new Vec3d(standBlock.getX() + 0.5, wy2 + 1.0, standBlock.getZ() + 0.5);

        // Détermine le côté de Trône 1 relié à Trône 2 ; la porte est l'autre ouverture.
        int dx = rc2.cx - rc1.cx, dz = rc2.cz - rc1.cz;
        int cxL = StructureLibrary.rotateX(4, 4, rc1.rot, CELL, CELL);
        int czL = StructureLibrary.rotateZ(4, 4, rc1.rot, CELL, CELL);
        int nxL = StructureLibrary.rotateX(4, 0, rc1.rot, CELL, CELL);
        int nzL = StructureLibrary.rotateZ(4, 0, rc1.rot, CELL, CELL);
        int sxL = StructureLibrary.rotateX(4, 9, rc1.rot, CELL, CELL);
        int szL = StructureLibrary.rotateZ(4, 9, rc1.rot, CELL, CELL);
        boolean northIsT2 = ((nxL - cxL) * dx + (nzL - czL) * dz)
            > ((sxL - cxL) * dx + (szL - czL) * dz);

        // Dégage seulement l'allée centrale : les ruines et décorations d'origine
        // restent sur les côtés (tonneaux, tonneaux de butin, murets, lanternes…)
        // tout en laissant au Roi (hitbox 2,4) un couloir large et praticable.
        clearArenaLane(world, rc1, wx1, wy1, wz1);
        clearArenaLane(world, rc2, wx2, wy2, wz2);
        clearArenaOpening(world, rc1, wx1, wy1, wz1, 2, 7, 1, 4, northIsT2 ? 0 : 9);
        clearArenaOpening(world, rc2, wx2, wy2, wz2, 2, 7, 1, 4, northIsT2 ? 9 : 0);
        placeRoyalAisle(world, rc1, wx1, wy1, wz1);
        placeRoyalAisle(world, rc2, wx2, wy2, wz2);

        buildGoblinThrone(world, rc2, wx2, wz2, wy2);

        List<BlockPos> gateCandidates = new ArrayList<>();
        if (northIsT2) {
            // Reliée à Trône 2 au nord -> porte au sud (ouverture étroite x=4..5, y=1..3).
            for (int lx = 4; lx <= 5; lx++)
                for (int ly = 1; ly <= 3; ly++)
                    gateCandidates.add(localPos(wx1, wz1, wy1, rc1, lx, ly, 9));
        } else {
            // Reliée à Trône 2 au sud -> porte au nord (ouverture large x=2..7, y=1..4).
            for (int lx = 2; lx <= 7; lx++)
                for (int ly = 1; ly <= 4; ly++)
                    gateCandidates.add(localPos(wx1, wz1, wy1, rc1, lx, ly, 0));
        }
        // L'ouverture de porte est dégagée (aucun pilier décoratif au milieu) :
        // la palissade remplit toute l'ouverture à la fermeture et la rouvre proprement.
        List<BlockPos> gateBlocks = new ArrayList<>();
        for (BlockPos gp : gateCandidates) {
            world.setBlockState(gp, Blocks.AIR.getDefaultState(), 3);
            gateBlocks.add(gp);
        }
        Vec3d gateCenter = Vec3d.ZERO;
        for (BlockPos gp : gateBlocks) gateCenter = gateCenter.add(gp.getX() + 0.5, gp.getY() + 0.5, gp.getZ() + 0.5);
        if (!gateBlocks.isEmpty()) gateCenter = gateCenter.multiply(1.0 / gateBlocks.size());

        BossRoom hall = new BossRoom(
            Math.min(wx1, wx2), Math.max(wx1, wx2) + CELL,
            Math.min(wz1, wz2), Math.max(wz1, wz2) + CELL, yaw);
        BossRoom ante = new BossRoom(wx1, wx1 + CELL, wz1, wz1 + CELL, yaw);

        var king = new GoblinKingEntity(GoblinKingEntity.TYPE, world);
        king.setPersistent();
        king.setCustomName(Text.literal("§cRoi Gobelin"));
        king.setCustomNameVisible(false);
        king.configureThrone(hall, ante, seatPos, standPos, yaw, gateBlocks, gateCenter);
        world.spawnEntity(king);
    }

    private static void spawnOgre(ServerWorld world, RoomCell rc, int wx, int wz, int oy) {
        int rx = StructureLibrary.rotateX(4, 4, rc.rot);
        int rz = StructureLibrary.rotateZ(4, 4, rc.rot);
        var ogre = new OgreEntity(OgreEntity.TYPE, world);
        ogre.setPosition(wx + rx + 0.5, oy + 1.0, wz + rz + 0.5);
        ogre.setPersistent();
        ogre.setCustomName(Text.literal("§eCyclope"));
        ogre.setCustomNameVisible(false);
        int[] ports = StructureLibrary.getWorldPorts(rc.typeKey, rc.rot);
        // ports: 0=Est(+X), 1=Sud(+Z), 2=Ouest(-X), 3=Nord(-Z) -> yaw Minecraft.
        float facing = ports.length > 0 ? ports[0] * 90.0f - 90.0f : 0f;
        ogre.setRoom(wx, wx + CELL, wz, wz + CELL, facing);
        List<BlockPos> gateBlocks = new ArrayList<>();
        int gcx = StructureLibrary.rotateX(0, 4, rc.rot, 10, 10);
        int gcz = StructureLibrary.rotateZ(0, 4, rc.rot, 10, 10);
        for (int gy = 1; gy <= 4; gy++) {
            gateBlocks.add(new BlockPos(wx + gcx, oy + gy, wz + gcz));
        }
        ogre.setGate(gateBlocks, wx + gcx + 0.5, oy + 2.5, wz + gcz + 0.5);
        world.spawnEntity(ogre);
    }

    private static void spawnMinotaur(ServerWorld world, RoomCell rc, int wx, int wz, int oy) {
        RoomType rt = RoomType.byId(rc.typeKey);
        int width = rt != null ? DungeonRoomPlacement.rotatedWidth(rt.size, rc.rot) * CELL : 2 * CELL;
        int depth = rt != null ? DungeonRoomPlacement.rotatedDepth(rt.size, rc.rot) * CELL : 2 * CELL;
        int cx = wx + width / 2;
        int cz = wz + depth / 2;
        int sy = findBossSpawnY(world, cx, oy, cz);
        var boss = new MinotaurEntity(MinotaurEntity.TYPE, world);
        boss.setGroundY(sy);
        boss.setPosition(cx + 0.5, sy + MinotaurEntity.DROP_HEIGHT, cz + 0.5);
        boss.setPersistent();
        boss.setCustomName(Text.literal("§cMinotaure"));
        boss.setCustomNameVisible(false);
        int[] ports = StructureLibrary.getWorldPorts(rc.typeKey, rc.rot);
        float facing = ports.length > 0 ? ports[0] * 90.0f - 90.0f : 0f;
        boss.setRoom(wx, wx + width, wz, wz + depth, facing);
        List<BlockPos> gateBlocks = new ArrayList<>();
        for (int gx = 13; gx <= 15; gx++) {
            for (int gy = 1; gy <= 4; gy++) {
                int rx = StructureLibrary.rotateX(gx, 0, rc.rot, 20, 20);
                int rz = StructureLibrary.rotateZ(gx, 0, rc.rot, 20, 20);
                gateBlocks.add(new BlockPos(wx + rx, oy + gy, wz + rz));
            }
        }
        int gcx = StructureLibrary.rotateX(14, 0, rc.rot, 20, 20);
        int gcz = StructureLibrary.rotateZ(14, 0, rc.rot, 20, 20);
        boss.setGate(gateBlocks, wx + gcx + 0.5, oy + 2.5, wz + gcz + 0.5);
        List<BlockPos> baseBars = new ArrayList<>();
        for (int bx = wx; bx < wx + width; bx++) {
            for (int bz = wz; bz < wz + depth; bz++) {
                for (int by = oy; by < oy + 20; by++) {
                    BlockPos pos = new BlockPos(bx, by, bz);
                    if (world.getBlockState(pos).isOf(Blocks.IRON_BARS)) baseBars.add(pos.toImmutable());
                }
            }
        }
        boss.setRoomBars(baseBars);
        world.spawnEntity(boss);
    }

    /**
     * Aile de l'Intendant : l'Araignée géante est tapie au plafond de Int3
     * (salle du piano), avec ses mini-araignées dormantes. La salle de boss
     * couvre les trois salles Int1 → Int2 → Int3, et la porte en fer déjà
     * présente dans Int1 (qui donne sur le couloir P3) est la porte scellée
     * par la cinématique puis rouverte à la mort du boss.
     */
    private static void spawnAraigneeWing(ServerWorld world, RoomCell rc3, List<RoomCell> cells,
                                          int ox, int oy, int oz) {
        RoomCell rc1 = null, rc2 = null;
        for (RoomCell c : cells) {
            if ("Int1".equals(c.typeKey)) rc1 = c;
            else if ("Int2".equals(c.typeKey)) rc2 = c;
        }
        if (rc1 == null || rc2 == null) return;
        int wx1 = ox + rc1.cx * CELL, wy1 = oy + rc1.level * DungeonGenerator.LEVEL_HEIGHT, wz1 = oz + rc1.cz * CELL;
        int wx2 = ox + rc2.cx * CELL, wz2 = oz + rc2.cz * CELL;
        int wx3 = ox + rc3.cx * CELL, wy3 = oy + rc3.level * DungeonGenerator.LEVEL_HEIGHT, wz3 = oz + rc3.cz * CELL;

        int minX = Math.min(wx1, Math.min(wx2, wx3));
        int maxX = Math.max(wx1, Math.max(wx2, wx3)) + CELL;
        int minZ = Math.min(wz1, Math.min(wz2, wz3));
        int maxZ = Math.max(wz1, Math.max(wz2, wz3)) + CELL;

        int cx = wx3 + CELL / 2;
        int cz = wz3 + CELL / 2;
        int groundY = findBossSpawnY(world, cx, oy, cz);
        if (groundY <= oy) groundY = oy + 2;

        // Piano : le pupitre (lectern) sur les escaliers de quartz, coin nord-est local de Int3.
        int prx = StructureLibrary.rotateX(8, 4, rc3.rot, CELL, CELL);
        int prz = StructureLibrary.rotateZ(8, 4, rc3.rot, CELL, CELL);
        BlockPos pianoPos = new BlockPos(wx3 + prx, wy3 + 3, wz3 + prz);

        // Porte en fer de Int1 (moitiés basses) : scannée après pose des salles.
        List<BlockPos> doorLowers = new ArrayList<>();
        for (int x = wx1; x < wx1 + CELL; x++) {
            for (int z = wz1; z < wz1 + CELL; z++) {
                for (int y = oy - 1; y <= oy + 5; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState st = world.getBlockState(pos);
                    if (st.isOf(Blocks.IRON_DOOR)
                        && st.get(net.minecraft.block.DoorBlock.HALF) == net.minecraft.block.enums.DoubleBlockHalf.LOWER) {
                        doorLowers.add(pos.toImmutable());
                    }
                }
            }
        }
        double dcx = 0.0, dcy = 0.0, dcz = 0.0;
        for (BlockPos p : doorLowers) { dcx += p.getX() + 0.5; dcy += p.getY() + 1.0; dcz += p.getZ() + 0.5; }
        if (!doorLowers.isEmpty()) {
            dcx /= doorLowers.size(); dcy /= doorLowers.size(); dcz /= doorLowers.size();
        } else {
            dcx = wx1; dcy = groundY; dcz = wz1 + CELL / 2.0;
        }
        Vec3d doorCenter = new Vec3d(dcx, dcy, dcz);

        // Points sûrs au sol dans chaque salle (centres dégagés, meubles évités).
        Vec3d int3Point = safeFloor(world, wx3 + 5.0, wz3 + 5.0, groundY, 3.2);
        if (int3Point == null) int3Point = new Vec3d(cx + 0.5, groundY, cz + 0.5);
        Vec3d int2Gather = safeFloor(world, wx2 + 5.0, wz2 + 5.0, groundY, 3.5);
        if (int2Gather == null) int2Gather = new Vec3d(wx2 + 5.5, groundY, wz2 + 5.5);
        Vec3d int1Point = safeFloor(world, wx1 + 5.0, wz1 + 5.0, groundY, 3.5);
        if (int1Point == null) int1Point = new Vec3d(wx1 + 5.5, groundY, wz1 + 5.5);

        Vec3d doorway12 = findDoorway(world, wx1, wz1, wx2, wz2, groundY);
        Vec3d doorway23 = findDoorway(world, wx2, wz2, wx3, wz3, groundY);

        // Axe de la pièce du piano : du centre vers le piano.
        double pdx = pianoPos.getX() + 0.5 - int3Point.x;
        double pdz = pianoPos.getZ() + 0.5 - int3Point.z;
        double plen = Math.hypot(pdx, pdz);
        if (plen < 0.01) { pdx = 0; pdz = 1; plen = 1; }
        pdx /= plen; pdz /= plen;
        float facing = (float) Math.toDegrees(Math.atan2(-pdx, pdz));
        BossRoom wing = new BossRoom(minX, maxX, minZ, maxZ, facing);

        Vec3d pianoFocus = new Vec3d(pianoPos.getX() + 0.5, groundY + 1.35, pianoPos.getZ() + 0.5);
        double ceilingY = computeWingCeiling(world, int3Point, int2Gather, groundY);

        // Direction « vers l'intérieur de Int1 » depuis la porte.
        double ix = int1Point.x - dcx, iz = int1Point.z - dcz;
        double ilen = Math.hypot(ix, iz);
        if (ilen < 0.01) { ix = 1; iz = 0; ilen = 1; }
        ix /= ilen; iz /= ilen;
        double isx = -iz, isz = ix;

        Vec3d doorFront = safeFloor(world, dcx + ix * 1.9, dcz + iz * 1.9, groundY, 1.2);
        if (doorFront == null) doorFront = int1Point;

        // Nettoyage d'anciens blocs de lumière éventuels dans l'aile.
        for (int x = minX; x < maxX; x++) {
            for (int z = minZ; z < maxZ; z++) {
                for (int y = groundY; y <= groundY + 10; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.getBlockState(pos).isOf(Blocks.LIGHT)) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
                    }
                }
            }
        }

        // Caméra qui cadre la porte en fer (plan d'ouverture de la cinématique).
        Vec3d camDoorFloor = safeFloor(world, dcx + ix * 2.45 + isx * 0.75,
            dcz + iz * 2.45 + isz * 0.75, groundY, 1.3);
        if (camDoorFloor == null) camDoorFloor = int1Point;
        Vec3d camDoor = new Vec3d(camDoorFloor.x, groundY + 1.05, camDoorFloor.z);

        // Caméras hautes et reculées (coins de salle) : l'araignée passe toujours
        // sous la caméra, jamais dedans ; aucun mur entre la caméra et l'action.
        Vec3d camPiano = pickCameraAnchor(world, wx3, wz3, groundY, groundY + 3.4,
            int3Point.add(0.0, 1.0, 0.0), int3Point, pianoFocus);
        if (camPiano == null) camPiano = new Vec3d(int3Point.x, groundY + 3.2, int3Point.z);
        Vec3d camInt2 = pickCameraAnchor(world, wx2, wz2, groundY, groundY + 3.4,
            int2Gather.add(0.0, 1.0, 0.0), int2Gather, doorway12, doorway23);
        if (camInt2 == null) camInt2 = new Vec3d(int2Gather.x, groundY + 3.2, int2Gather.z);
        Vec3d camInt1 = pickCameraAnchor(world, wx1, wz1, groundY, groundY + 3.4,
            int1Point.add(0.0, 1.0, 0.0), doorCenter, doorFront, int1Point, doorway12);
        if (camInt1 == null) camInt1 = new Vec3d(int1Point.x, groundY + 3.2, int1Point.z);

        Vec3d[] scene = new Vec3d[AraigneeEntity.SCENE_COUNT];
        scene[AraigneeEntity.SCENE_INT1_CENTER] = int1Point;
        scene[AraigneeEntity.SCENE_INT2_GATHER] = int2Gather;
        scene[AraigneeEntity.SCENE_INT3_CENTER] = int3Point;
        scene[AraigneeEntity.SCENE_DOOR] = doorCenter;
        scene[AraigneeEntity.SCENE_DOORWAY12] = doorway12;
        scene[AraigneeEntity.SCENE_DOORWAY23] = doorway23;
        scene[AraigneeEntity.SCENE_DOOR_FRONT] = doorFront;
        scene[AraigneeEntity.SCENE_CAM_PIANO] = camPiano;
        scene[AraigneeEntity.SCENE_CAM_INT2] = camInt2;
        scene[AraigneeEntity.SCENE_CAM_INT1] = camInt1;
        scene[AraigneeEntity.SCENE_CAM_DOOR] = camDoor;
        scene[AraigneeEntity.SCENE_PIANO] = pianoFocus;
        scene[AraigneeEntity.SCENE_CEILING] = new Vec3d(0.0, ceilingY, 0.0);
        scene[AraigneeEntity.SCENE_POV_ANCHOR] = pickCeilingAnchor(world, int2Gather, groundY, ceilingY);

        var boss = new AraigneeEntity(AraigneeEntity.TYPE, world);
        boss.configureWing(wing, pianoPos, scene, doorLowers, doorCenter, groundY, ceilingY);
        boss.setPosition(int3Point.x, ceilingY - boss.getHeight(), int3Point.z);
        boss.setInvisible(true);
        boss.setPersistent();
        world.spawnEntity(boss);

        // Trois mini-araignées tapies dans la salle du piano, réveillées par le boss.
        List<Vec3d> spots = new ArrayList<>();
        for (int attempt = 0; attempt < 120 && spots.size() < 3; attempt++) {
            int rx = wx3 + 1 + world.random.nextInt(CELL - 2);
            int rz = wz3 + 1 + world.random.nextInt(CELL - 2);
            if (!isStandable(world, rx, groundY, rz)) continue;
            double sx = rx + 0.5, sz = rz + 0.5;
            if (Math.hypot(sx - pianoPos.getX() - 0.5, sz - pianoPos.getZ() - 0.5) < 1.7) continue;
            if (Math.hypot(sx - camPiano.x, sz - camPiano.z) < 1.8) continue;
            boolean tooClose = false;
            for (Vec3d o : spots) if (Math.hypot(o.x - sx, o.z - sz) < 1.5) { tooClose = true; break; }
            if (tooClose) continue;
            spots.add(new Vec3d(sx, groundY, sz));
        }
        for (Vec3d sp : spots) {
            var mini = new AraigneeMiniEntity(AraigneeMiniEntity.TYPE, world);
            mini.setPosition(sp.x, sp.y, sp.z);
            mini.setYaw(world.random.nextFloat() * 360.0f);
            mini.setBodyYaw(mini.getYaw());
            mini.setHeadYaw(mini.getYaw());
            mini.setDormant(true);
            mini.setPersistent();
            mini.linkBoss(boss.getUuid());
            world.spawnEntity(mini);
        }
    }

    /** Vrai si le bloc peut accueillir des pieds (air ou tapis ras) sans collision gênante. */
    private static boolean feetClear(ServerWorld world, BlockPos pos) {
        BlockState st = world.getBlockState(pos);
        var shape = st.getCollisionShape(world, pos);
        return shape.isEmpty() || shape.getMax(net.minecraft.util.math.Direction.Axis.Y) <= 0.30;
    }

    private static boolean headClear(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }

    /** Colonne où une créature peut se tenir debout (pieds à y, tête à y+1, sol solide dessous). */
    private static boolean isStandable(ServerWorld world, int x, int y, int z) {
        BlockPos feet = new BlockPos(x, y, z);
        if (!feetClear(world, feet) || !headClear(world, feet.up())) return false;
        BlockPos below = feet.down();
        return world.getBlockState(below).isSideSolidFullSquare(world, below, net.minecraft.util.math.Direction.UP);
    }

    /** Point au sol praticable le plus proche possible de (prefX, prefZ). */
    private static Vec3d safeFloor(ServerWorld world, double prefX, double prefZ, int groundY, double maxRadius) {
        int cx = (int) Math.floor(prefX), cz = (int) Math.floor(prefZ);
        int r = (int) Math.ceil(maxRadius) + 1;
        Vec3d best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int x = cx + dx, z = cz + dz;
                double px = x + 0.5, pz = z + 0.5;
                double d = Math.hypot(px - prefX, pz - prefZ);
                if (d > maxRadius + 0.75 || d >= bestD) continue;
                if (!isStandable(world, x, groundY, z)) continue;
                best = new Vec3d(px, groundY, pz);
                bestD = d;
            }
        }
        return best;
    }

    private static boolean doorPassable(ServerWorld world, int x, int groundY, int z) {
        BlockPos feet = new BlockPos(x, groundY, z);
        return feetClear(world, feet) && headClear(world, feet.up());
    }

    /** Trouve le centre du passage ouvert entre deux cellules adjacentes (Int1/Int2 ou Int2/Int3). */
    private static Vec3d findDoorway(ServerWorld world, int wxA, int wzA, int wxB, int wzB, int groundY) {
        if (wxA != wxB) {
            int b = Math.max(wxA, wxB);
            int zLo = Math.max(wzA, wzB), zHi = Math.min(wzA, wzB) + CELL;
            int bestStart = -1, bestLen = 0, bestDist = Integer.MAX_VALUE;
            int runStart = -1;
            double overlapMid = (zLo + zHi) / 2.0;
            for (int z = zLo; z <= zHi; z++) {
                boolean ok = z < zHi && doorPassable(world, b - 1, groundY, z) && doorPassable(world, b, groundY, z);
                if (ok && runStart < 0) runStart = z;
                if ((!ok || z == zHi) && runStart >= 0) {
                    int end = z - 1, len = end - runStart + 1;
                    int dist = (int) Math.abs((runStart + end + 1) / 2.0 - overlapMid);
                    if (len > bestLen || (len == bestLen && dist < bestDist)) {
                        bestLen = len; bestStart = runStart; bestDist = dist;
                    }
                    runStart = -1;
                }
            }
            if (bestStart >= 0) {
                double zc = (bestStart + bestStart + bestLen) / 2.0;
                return new Vec3d(b, groundY, zc);
            }
            return new Vec3d(b, groundY, overlapMid);
        } else {
            int b = Math.max(wzA, wzB);
            int xLo = Math.max(wxA, wxB), xHi = Math.min(wxA, wxB) + CELL;
            int bestStart = -1, bestLen = 0, bestDist = Integer.MAX_VALUE;
            int runStart = -1;
            double overlapMid = (xLo + xHi) / 2.0;
            for (int x = xLo; x <= xHi; x++) {
                boolean ok = x < xHi && doorPassable(world, x, groundY, b - 1) && doorPassable(world, x, groundY, b);
                if (ok && runStart < 0) runStart = x;
                if ((!ok || x == xHi) && runStart >= 0) {
                    int end = x - 1, len = end - runStart + 1;
                    int dist = (int) Math.abs((runStart + end + 1) / 2.0 - overlapMid);
                    if (len > bestLen || (len == bestLen && dist < bestDist)) {
                        bestLen = len; bestStart = runStart; bestDist = dist;
                    }
                    runStart = -1;
                }
            }
            if (bestStart >= 0) {
                double xc = (bestStart + bestStart + bestLen) / 2.0;
                return new Vec3d(xc, groundY, b);
            }
            return new Vec3d(overlapMid, groundY, b);
        }
    }

    /** Point au-dessus des joueurs d'Int2 dont la colonne est libre jusqu'au plafond. */
    private static Vec3d pickCeilingAnchor(ServerWorld world, Vec3d gather, int groundY, double ceilingY) {
        int cx = (int) Math.floor(gather.x), cz = (int) Math.floor(gather.z);
        Vec3d best = null;
        double bestD = Double.MAX_VALUE;
        int top = (int) Math.floor(ceilingY) - 1;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                double px = cx + dx + 0.5, pz = cz + dz + 0.5;
                double d = Math.hypot(px - gather.x, pz - gather.z);
                if (d > 2.6 || d >= bestD) continue;
                boolean clear = true;
                outer:
                for (double ox : new double[]{-0.85, 0.0, 0.85}) {
                    for (double oz : new double[]{-0.85, 0.0, 0.85}) {
                        for (int y = groundY + 2; y <= top; y++) {
                            BlockPos p = BlockPos.ofFloored(px + ox, y, pz + oz);
                            if (!world.getBlockState(p).getCollisionShape(world, p).isEmpty()) {
                                clear = false;
                                break outer;
                            }
                        }
                    }
                }
                if (!clear) continue;
                bestD = d;
                best = new Vec3d(px, gather.y, pz);
            }
        }
        return best != null ? best : gather;
    }

    /**
     * Ancre de caméra haute et dégagée dans une salle : on essaie plusieurs
     * hauteurs sous le plafond, on exige une ligne de vue libre vers le centre
     * de l'action et on préfère les coins les plus éloignés des points à éviter.
     */
    private static Vec3d pickCameraAnchor(ServerWorld world, int wx, int wz, int groundY,
                                         double camY, Vec3d focus, Vec3d... avoid) {
        Vec3d best = null;
        double bestScore = -1.0e9;
        int base = (int) Math.floor(camY);
        for (int dy = 0; dy >= -2; dy--) {
            int cy = base + dy;
            double y = cy + 0.5;
            if (y <= groundY + 1.8 || y > groundY + 4.6) continue;
            for (int x = wx + 1; x <= wx + CELL - 2; x++) {
                for (int z = wz + 1; z <= wz + CELL - 2; z++) {
                    BlockPos camBlock = new BlockPos(x, cy, z);
                    if (!headClear(world, camBlock)) continue;
                    if (!cameraSurroundClear(world, x, cy, z)) continue;
                    double px = x + 0.5, pz = z + 0.5;
                    Vec3d pos = new Vec3d(px, y, pz);
                    if (!clearLine(world, pos, focus)) continue;
                    double minDist = Double.MAX_VALUE;
                    for (Vec3d a : avoid) {
                        if (a == null) continue;
                        minDist = Math.min(minDist, Math.hypot(px - a.x, pz - a.z));
                    }
                    if (minDist == Double.MAX_VALUE) minDist = 4.0;
                    double focusDist = Math.hypot(px - focus.x, pz - focus.z);
                    double score = Math.min(minDist, 5.2)
                        + 0.18 * (y - groundY)
                        + 0.10 * Math.min(focusDist, 4.5)
                        + dy * 0.8;
                    if (score > bestScore) {
                        bestScore = score;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    /** La caméra doit flotter dans un volume dégagé (pas collée à une poutre ou un mur). */
    private static boolean cameraSurroundClear(ServerWorld world, int x, int cy, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos p = new BlockPos(x + dx, cy + dy, z + dz);
                    if (!world.getBlockState(p).getCollisionShape(world, p).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    /** Vrai si le segment caméra → cible ne traverse aucun bloc plein. */
    private static boolean clearLine(ServerWorld world, Vec3d from, Vec3d to) {
        for (int i = 1; i <= 14; i++) {
            double t = 0.12 + 0.76 * (i / 14.0);
            BlockPos p = BlockPos.ofFloored(
                MathHelper.lerp(t, from.x, to.x),
                MathHelper.lerp(t, from.y, to.y),
                MathHelper.lerp(t, from.z, to.z));
            if (!world.getBlockState(p).getCollisionShape(world, p).isEmpty()) return false;
        }
        return true;
    }

    private static double dist2(double px, double pz, Vec3d p) {
        if (p == null) return 100.0;
        return (px - p.x) * (px - p.x) + (pz - p.z) * (pz - p.z);
    }

    /** Plafond sûr commun aux salles Int2/Int3 (le plus bas des deux). */
    private static double computeWingCeiling(ServerWorld world, Vec3d int3Point, Vec3d int2Gather, int groundY) {
        double c3 = scanCeilingY(world, (int) Math.floor(int3Point.x), (int) Math.floor(int3Point.z), groundY);
        double c2 = scanCeilingY(world, (int) Math.floor(int2Gather.x), (int) Math.floor(int2Gather.z), groundY);
        double[] arr = {c3, c2};
        double min = Double.MAX_VALUE;
        for (double c : arr) {
            if (c < groundY + 3.5 || c > groundY + 9.0) c = groundY + 5.5;
            min = Math.min(min, c);
        }
        return min;
    }

    /** Hauteur (Y) de la face inférieure du premier obstacle au-dessus du sol. */
    private static double scanCeilingY(ServerWorld world, int cx, int cz, int groundY) {
        for (int y = groundY + 2; y <= groundY + 12; y++) {
            BlockPos pos = new BlockPos(cx, y, cz);
            BlockState st = world.getBlockState(pos);
            if (st.isAir()) continue;
            var shape = st.getCollisionShape(world, pos);
            if (shape.isEmpty()) continue;
            double bottom = y + shape.getMin(net.minecraft.util.math.Direction.Axis.Y);
            if (bottom > groundY + 1.5) return bottom;
        }
        return groundY + 6.0;
    }

    /** Cherche une colonne d'air de 3 blocs au-dessus d'un sol solide dans la salle. */
    private static int findBossSpawnY(ServerWorld world, int cx, int oy, int cz) {
        for (int y = oy + 1; y <= oy + 8; y++) {
            if (!world.getBlockState(new BlockPos(cx, y - 1, cz)).isSolid()) continue;
            boolean clear = true;
            for (int dy = 0; dy < 3; dy++) {
                if (world.getBlockState(new BlockPos(cx, y + dy, cz)).isSolid()) { clear = false; break; }
            }
            if (clear) return y;
        }
        return oy + 1;
    }

    /** Spot aléatoire : bloc d'air à oy+yLevel avec un bloc solide en dessous. */
    private static BlockPos findRandomSpawnSpot(ServerWorld world, int wx, int wz, int oy, int yLevel) {
        return findRandomSpawnSpot(world, wx, wz, oy, CELL, CELL, yLevel);
    }

    private static BlockPos findRandomSpawnSpot(ServerWorld world, int wx, int wz, int oy,
                                                 int width, int depth, int yLevel) {
        for (int attempt = 0; attempt < 120; attempt++) {
            int rx = wx + world.random.nextInt(width);
            int rz = wz + world.random.nextInt(depth);
            BlockPos p = new BlockPos(rx, oy + yLevel, rz);
            if (!world.getBlockState(p).isAir()) continue;
            if (world.getBlockState(p.down()).isAir()) continue;
            return p;
        }
        return null;
    }

    /** Salle Fin : quelques gobelins + coffre de recompense a la cle dans la grande salle. */
    private static void spawnFinRoom(ServerWorld world, RoomCell rc, int wx, int wz, int oy,
                                     BlockPos roomCorner, int width, int depth) {
        int count = "Fin1".equals(rc.typeKey) ? 2 : 3;
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            BlockPos spot = findRandomSpawnSpot(world, wx, wz, oy, width, depth, 1);
            if (spot == null) continue;
            double mx = spot.getX() + 0.5, mz = spot.getZ() + 0.5;
            double my = spot.getY();
            java.util.UUID id = spawnNormalGoblin(world, mx, my, mz);
            RoomRewardManager.registerMob(world, roomCorner, id,
                new BlockPos((int) mx, (int) my, (int) mz));
            spawned++;
        }
        if (spawned > 0) RoomRewardManager.registerRoom(world, roomCorner, "M", width, depth);
    }

    /** Gobelin normal sur un spot aléatoire au sol, 1 bloc au-dessus du sol. */
    private static void spawnNormalAt(ServerWorld world, int wx, int wz, int oy, BlockPos roomCorner) {
        BlockPos spot = findRandomSpawnSpot(world, wx, wz, oy, 1);
        if (spot == null) return;
        double mx = spot.getX() + 0.5, mz = spot.getZ() + 0.5;
        double my = spot.getY();
        RoomRewardManager.registerMob(world, roomCorner,
            spawnNormalGoblin(world, mx, my, mz),
            new BlockPos((int) mx, (int) my, (int) mz));
    }

    /**
     * Cherche la plateforme de la salle M : dalle en bois (spruce_slab) à la
     * hauteur oy+3 avec de l'air au-dessus. Les dalles andesite/stone à la
     * même hauteur (escaliers, bords) sont exclues.
     */
    private static BlockPos findPlatformSpot(ServerWorld world, int wx, int wz, int oy) {
        for (int attempt = 0; attempt < 60; attempt++) {
            int rx = wx + world.random.nextInt(CELL);
            int rz = wz + world.random.nextInt(CELL);
            BlockPos plat = new BlockPos(rx, oy + 3, rz);
            BlockState st = world.getBlockState(plat);
            if (!(st.getBlock() instanceof SlabBlock)) continue;
            if (!st.isIn(BlockTags.WOODEN_SLABS)) continue;
            if (!world.getBlockState(plat.up()).isAir()) continue;
            return plat;
        }
        return null;
    }

    /** Lanceur posé sur la plateforme réelle de la salle. */
    private static void spawnThrowerOnPlatform(ServerWorld world, int wx, int wz, int oy, BlockPos roomCorner) {
        BlockPos plat = findPlatformSpot(world, wx, wz, oy);
        if (plat == null) return;
        double px = plat.getX() + 0.5, pz = plat.getZ() + 0.5;
        int py = plat.getY() + 1;
        RoomRewardManager.registerMob(world, roomCorner,
            spawnStoneThrower(world, px, py, pz),
            new BlockPos((int) px, py, (int) pz));
    }

    private static UUID spawnNormalGoblin(ServerWorld world, double x, double y, double z) {
        var goblin = new GoblinEntity(GoblinEntity.TYPE, world);
        goblin.setPosition(x, y, z);
        goblin.setPersistent();
        goblin.setCustomName(Text.literal("§aGobelin"));
        goblin.setCustomNameVisible(false);

        var attr = goblin.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (attr != null) attr.setBaseValue(com.dungeonmod.gameplay.StealthEffects.BASE_IDLE_RANGE);
        double buff = DungeonMod.goblinBuffMultiplier();
        var hpAttr = goblin.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        double baseHealth = com.dungeonmod.entity.GoblinEntity.BASE_MAX_HEALTH;
        double baseDamage = com.dungeonmod.entity.GoblinEntity.BASE_ATTACK_DAMAGE;
        if (hpAttr != null) { hpAttr.setBaseValue(baseHealth * buff); goblin.setHealth((float) (baseHealth * buff)); }
        var dmgAttr = goblin.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(baseDamage * buff);
        var speedAttr = goblin.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speedAttr != null) speedAttr.setBaseValue(speedAttr.getBaseValue() * 1.4);

        registerGoblin(goblin, x, y, z, DungeonMod.TEXTURE_GOBELIN_1);
        goblin.addCommandTag("dg_" + (int) x + "_" + (int) y + "_" + (int) z);
        world.spawnEntity(goblin);
        return goblin.getUuid();
    }

    private static UUID spawnStoneThrower(ServerWorld world, double x, double y, double z) {
        return spawnStoneThrower(world, x, y, z, true);
    }

    private static UUID spawnStoneThrower(ServerWorld world, double x, double y, double z, boolean onPlatform) {
        var goblin = new StoneThrowerGoblinEntity(StoneThrowerGoblinEntity.THROWER_TYPE, world);
        goblin.setPosition(x, y, z);
        goblin.setPersistent();
        goblin.setCustomName(Text.literal("§aGobelin"));
        goblin.setCustomNameVisible(false);

        var attr = goblin.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (attr != null) attr.setBaseValue(6.0);
        double buff = DungeonMod.goblinBuffMultiplier();
        var hpAttr = goblin.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        double baseHealth = com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_MAX_HEALTH;
        double baseDamage = com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_ATTACK_DAMAGE;
        if (hpAttr != null) { hpAttr.setBaseValue(baseHealth * buff); goblin.setHealth((float) (baseHealth * buff)); }
        var dmgAttr = goblin.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(baseDamage * buff);

        if (onPlatform) goblin.setPlatformPos(new BlockPos((int) x, (int) y, (int) z));

        registerGoblin(goblin, x, y, z, DungeonMod.TEXTURE_GOBELIN_2);
        goblin.addCommandTag("dg_" + (int) x + "_" + (int) y + "_" + (int) z);
        world.spawnEntity(goblin);
        return goblin.getUuid();
    }

    /** Gobelin du royaume gobelin : pas de coffre de salle, respawn d'ancre normal. */
    private static void spawnVillageGoblinAt(ServerWorld world, int wx, int wz, int oy, boolean thrower) {
        BlockPos spot = findRandomSpawnSpot(world, wx, wz, oy, 1);
        if (spot == null) return;
        double x = spot.getX() + 0.5, y = spot.getY(), z = spot.getZ() + 0.5;
        if (thrower) spawnStoneThrower(world, x, y, z, false);
        else spawnNormalGoblin(world, x, y, z);
    }

    // ------------------------------------------------------------------
    // Squelettes du donjon P3 (MJ1..MJ5) et du Camp central (CC1..CC4)
    // ------------------------------------------------------------------

    private static void spawnDonjonSkeletonRoom(ServerWorld world, RoomCell rc, int wx, int wz, int oy,
                                                BlockPos roomCorner) {
        BlockPos anchor = new BlockPos(wx + CELL / 2, oy + 1, wz + CELL / 2);
        boolean leaf = "MJ1".equals(rc.typeKey) || "MJ3".equals(rc.typeKey) || "MJ5".equals(rc.typeKey);
        spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.NORMAL, 2, wx, wz, oy, anchor, roomCorner, 14);
        spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.MINI, 2, wx, wz, oy, anchor, roomCorner, 14);
        if (leaf) {
            spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.LIEUTENANT, 1, wx, wz, oy, anchor, roomCorner, 14);
        } else {
            spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.SPEARMAN, 1, wx, wz, oy, anchor, roomCorner, 14);
        }
        int archers = ("MJ3".equals(rc.typeKey) || "MJ4".equals(rc.typeKey)) ? 3 : 1;
        spawnArchers(world, rc, wx, wz, oy, anchor, roomCorner, 14, archers);
    }

    private static void spawnCampCentralSkeletonRoom(ServerWorld world, RoomCell rc, int wx, int wz, int oy,
                                                     BlockPos ccCorner, int ccWidth, int ccDepth) {
        if (ccCorner == null) return;
        BlockPos anchor = new BlockPos(wx + CELL / 2, oy + 1, wz + CELL / 2);
        int leash = Math.max(ccWidth, ccDepth) + 2;
        // Les 3 généraux partagent le Camp central : leur barre de vie n'est
        // visible que pour les joueurs présents dans le composite CC1..CC4.
        BossRoom campRoom = new BossRoom(ccCorner.getX(), ccCorner.getX() + ccWidth,
            ccCorner.getZ(), ccCorner.getZ() + ccDepth, 0f);
        switch (rc.typeKey) {
            case "CC1" -> {
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.GENERAL, 1, wx, wz, oy, anchor, ccCorner, leash,
                    campRoom);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.NORMAL, 2, wx, wz, oy, anchor, ccCorner, leash);
                spawnArchers(world, rc, wx, wz, oy, anchor, ccCorner, leash, 2);
            }
            case "CC2" -> {
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.GENERAL, 1, wx, wz, oy, anchor, ccCorner, leash,
                    campRoom);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.MINI, 2, wx, wz, oy, anchor, ccCorner, leash);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.SPEARMAN, 1, wx, wz, oy, anchor, ccCorner, leash);
                spawnArchers(world, rc, wx, wz, oy, anchor, ccCorner, leash, 2);
            }
            case "CC3" -> {
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.GENERAL, 1, wx, wz, oy, anchor, ccCorner, leash,
                    campRoom);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.LIEUTENANT, 1, wx, wz, oy, anchor, ccCorner, leash);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.NORMAL, 1, wx, wz, oy, anchor, ccCorner, leash);
                spawnArchers(world, rc, wx, wz, oy, anchor, ccCorner, leash, 2);
            }
            default -> {
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.LIEUTENANT, 1, wx, wz, oy, anchor, ccCorner, leash);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.MINI, 2, wx, wz, oy, anchor, ccCorner, leash);
                spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.SPEARMAN, 1, wx, wz, oy, anchor, ccCorner, leash);
                spawnArchers(world, rc, wx, wz, oy, anchor, ccCorner, leash, 2);
            }
        }
    }

    private static void spawnArchers(ServerWorld world, RoomCell rc, int wx, int wz, int oy,
                                     BlockPos anchor, BlockPos roomCorner, int leash, int count) {
        List<BlockPos> platforms = findSkeletonPlatformSpots(world, rc.typeKey, wx, wz, oy, rc.rot, count);
        for (BlockPos platform : platforms) {
            UUID id = spawnSkeleton(world, DungeonSkeletonEntity.Variant.ARCHER,
                platform.getX() + 0.5, platform.getY(), platform.getZ() + 0.5, platform, roomCorner, leash);
            if (world.getEntity(id) instanceof DungeonSkeletonEntity archer) archer.setPlatformArcher(true);
        }
        int remaining = count - platforms.size();
        if (remaining > 0) {
            spawnGroundSkeletons(world, DungeonSkeletonEntity.Variant.ARCHER, remaining, wx, wz, oy,
                anchor, roomCorner, leash);
        }
    }

    private static void spawnGroundSkeletons(ServerWorld world, DungeonSkeletonEntity.Variant variant, int count,
                                             int wx, int wz, int oy, BlockPos anchor, BlockPos roomCorner, int leash) {
        spawnGroundSkeletons(world, variant, count, wx, wz, oy, anchor, roomCorner, leash, null);
    }

    private static void spawnGroundSkeletons(ServerWorld world, DungeonSkeletonEntity.Variant variant, int count,
                                             int wx, int wz, int oy, BlockPos anchor, BlockPos roomCorner, int leash,
                                             BossRoom roomBounds) {
        for (int i = 0; i < count; i++) {
            BlockPos spot = findSkeletonGroundSpot(world, wx, wz, oy, CELL, CELL, 3);
            if (spot == null) continue;
            spawnSkeleton(world, variant, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5,
                anchor, roomCorner, leash, roomBounds);
        }
    }

    static UUID spawnSkeleton(ServerWorld world, DungeonSkeletonEntity.Variant variant,
                              double x, double y, double z, BlockPos anchor, BlockPos roomCorner, int leash) {
        return spawnSkeleton(world, variant, x, y, z, anchor, roomCorner, leash, null);
    }

    static UUID spawnSkeleton(ServerWorld world, DungeonSkeletonEntity.Variant variant,
                              double x, double y, double z, BlockPos anchor, BlockPos roomCorner, int leash,
                              BossRoom roomBounds) {
        EntityType<DungeonSkeletonEntity> type = switch (variant) {
            case NORMAL -> DungeonSkeletonEntity.TYPE;
            case MINI -> DungeonSkeletonEntity.MINI_TYPE;
            case LIEUTENANT -> DungeonSkeletonEntity.LIEUTENANT_TYPE;
            case SPEARMAN -> DungeonSkeletonEntity.SPEARMAN_TYPE;
            case ARCHER -> DungeonSkeletonEntity.ARCHER_TYPE;
            case GENERAL -> DungeonSkeletonEntity.GENERAL_TYPE;
        };
        var skeleton = new DungeonSkeletonEntity(type, world, variant);
        skeleton.setPosition(x, y, z);
        skeleton.prepareSpawn(anchor, leash, roomBounds);
        world.spawnEntity(skeleton);
        if (roomCorner != null) {
            RoomRewardManager.registerMob(world, roomCorner, skeleton.getUuid(),
                new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
        }
        return skeleton.getUuid();
    }

    static BlockPos findSkeletonGroundSpot(ServerWorld world, int wx, int wz, int oy,
                                           int width, int depth, int minAir) {
        for (int attempt = 0; attempt < 160; attempt++) {
            int rx = wx + world.random.nextInt(width);
            int rz = wz + world.random.nextInt(depth);
            BlockPos p = new BlockPos(rx, oy + 1, rz);
            if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(),
                    net.minecraft.util.math.Direction.UP)) continue;
            if (!world.getBlockState(p).isAir()) continue;
            boolean clear = true;
            for (int dy = 0; dy < minAir; dy++) {
                if (!world.getBlockState(p.up(dy)).isAir()) { clear = false; break; }
            }
            if (clear) return p;
        }
        // Repli déterministe : première colonne libre intérieure.
        for (int rx = 1; rx < width - 1; rx++) {
            for (int rz = 1; rz < depth - 1; rz++) {
                BlockPos p = new BlockPos(wx + rx, oy + 1, wz + rz);
                if (!world.getBlockState(p).isAir()) continue;
                if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(),
                        net.minecraft.util.math.Direction.UP)) continue;
                return p;
            }
        }
        return null;
    }

    /**
     * Spots de plateformes en hauteur relevés dans les NBT des salles donjon :
     * coordonnées locales (lx, ly, lz) du bloc d'air où poser les pieds de
     * l'archer, juste au-dessus d'une dalle/plateforme intérieure.
     * MJ3/MJ4 : 3 archers sur les grandes plateformes ; CC1/CC2/CC3/CC4 : deux
     * archers par salle sur les plateformes disponibles ; MJ1/MJ2/MJ5 : une
     * seule plateforme décorative sans surface -> archer au sol.
     */
    private static final Map<String, int[][]> ARCHER_PLATFORM_SPOTS = Map.of(
        "MJ3", new int[][]{{2, 4, 2}, {4, 4, 2}, {3, 4, 7}, {1, 4, 7}, {5, 4, 2}},
        "MJ4", new int[][]{{3, 4, 2}, {7, 4, 2}, {8, 4, 5}, {8, 4, 7}, {6, 4, 7}},
        "CC1", new int[][]{{7, 4, 2}, {4, 4, 2}, {2, 4, 4}, {1, 4, 6}},
        "CC2", new int[][]{{7, 4, 5}, {8, 4, 7}, {7, 4, 8}, {8, 4, 4}},
        "CC3", new int[][]{{1, 4, 7}, {1, 4, 8}},
        "CC4", new int[][]{{1, 4, 6}, {8, 4, 7}, {2, 4, 7}, {7, 4, 8}}
    );

    private static List<BlockPos> findSkeletonPlatformSpots(ServerWorld world, String typeKey, int wx, int wz,
                                                           int oy, int rot, int wanted) {
        List<BlockPos> valid = new ArrayList<>();
        if (typeKey == null) return valid;
        int[][] spots = ARCHER_PLATFORM_SPOTS.get(typeKey);
        if (spots == null || spots.length == 0) return valid;
        int start = spots.length > 1 ? world.random.nextInt(spots.length) : 0;
        for (int i = 0; i < spots.length && valid.size() < wanted; i++) {
            int[] local = spots[(start + i) % spots.length];
            int rx = StructureLibrary.rotateX(local[0], local[2], rot, CELL, CELL);
            int rz = StructureLibrary.rotateZ(local[0], local[2], rot, CELL, CELL);
            BlockPos p = new BlockPos(wx + rx, oy + local[1], wz + rz);
            if (!world.getBlockState(p).isAir() || !world.getBlockState(p.up()).isAir()) continue;
            BlockPos below = p.down();
            var shape = world.getBlockState(below).getCollisionShape(world, below);
            if (shape.isEmpty()
                    || shape.getMax(net.minecraft.util.math.Direction.Axis.Y) < 0.4) continue;
            valid.add(p);
        }
        return valid;
    }

    private static void registerGoblin(net.minecraft.entity.mob.ZombieEntity zombie,
                                       double x, double y, double z, Identifier texture) {
        com.dungeonmod.util.GoblinSkins.register(zombie, texture);
        DungeonMod.zombieSpawns.put(zombie.getUuid(), new BlockPos((int) x, (int) y, (int) z));
    }
}
