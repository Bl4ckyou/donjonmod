package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.GoblinEntity;
import com.dungeonmod.entity.GoblinKingEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.MinotaurEntity;
import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.entity.StoneThrowerGoblinEntity;
import com.dungeonmod.loot.RoomRewardManager;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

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
                RoomRewardManager.registerRoom(world, roomCorner, lootKey);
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
                spawnGoblinKing(world, rc, wx, wz, wy);
            } else if ("Ogre".equals(rc.typeKey)) {
                spawnOgre(world, rc, wx, wz, wy);
            } else if ("Centrale".equals(rc.typeKey) && rc.level == 0) {
                spawnMinotaur(world, rc, wx, wz, wy);
            } else if ("M3".equals(rc.typeKey) || "M4".equals(rc.typeKey)) {
                int normals = 2 + (isP2 ? ("M3".equals(rc.typeKey) ? 2 : 1) : 0);
                int throwers = 2 + (isP2 ? 1 : 0);
                for (int i = 0; i < normals; i++) spawnNormalAt(world, wx, wz, wy, roomCorner);
                for (int i = 0; i < throwers; i++) spawnThrowerOnPlatform(world, wx, wz, wy, roomCorner);
            }
        }
    }

    private static boolean isMonsterRoom(String typeKey) {
        return "M1".equals(typeKey) || "M2".equals(typeKey) || "M3".equals(typeKey)
            || "M4".equals(typeKey) || "M5".equals(typeKey);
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

    /** Seconde salle du Trône gobelin : le Roi Gobelin (miniboss, 5 blocs). */
    private static void spawnGoblinKing(ServerWorld world, RoomCell rc, int wx, int wz, int oy) {
        int rx = StructureLibrary.rotateX(5, 5, rc.rot);
        int rz = StructureLibrary.rotateZ(5, 5, rc.rot);
        double bx = wx + rx + 0.5, bz = wz + rz + 0.5;
        var king = new GoblinKingEntity(GoblinKingEntity.TYPE, world);
        king.setPosition(bx, oy + 1.0, bz);
        king.setPersistent();
        king.setCustomName(Text.literal("§cRoi Gobelin"));
        king.setCustomNameVisible(false);
        king.setRoomAnchor(wx + rx, oy, wz + rz);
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
        if (attr != null) attr.setBaseValue(5.0);
        double buff = DungeonMod.goblinBuffMultiplier();
        var hpAttr = goblin.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (hpAttr != null) { hpAttr.setBaseValue(10.0 * buff); goblin.setHealth((float) (10.0 * buff)); }
        var dmgAttr = goblin.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(2.0 * buff);
        var speedAttr = goblin.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speedAttr != null) speedAttr.setBaseValue(speedAttr.getBaseValue() * 1.4);

        registerGoblin(goblin, x, y, z, DungeonMod.TEXTURE_GOBELIN_1);
        goblin.addCommandTag("dg_" + (int) x + "_" + (int) y + "_" + (int) z);
        world.spawnEntity(goblin);
        return goblin.getUuid();
    }

    private static UUID spawnStoneThrower(ServerWorld world, double x, double y, double z) {
        var goblin = new StoneThrowerGoblinEntity(StoneThrowerGoblinEntity.THROWER_TYPE, world);
        goblin.setPosition(x, y, z);
        goblin.setPersistent();
        goblin.setCustomName(Text.literal("§aGobelin"));
        goblin.setCustomNameVisible(false);

        var attr = goblin.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (attr != null) attr.setBaseValue(8.0);
        double buff = DungeonMod.goblinBuffMultiplier();
        var hpAttr = goblin.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (hpAttr != null) { hpAttr.setBaseValue(14.0 * buff); goblin.setHealth((float) (14.0 * buff)); }
        var dmgAttr = goblin.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (dmgAttr != null) dmgAttr.setBaseValue(dmgAttr.getBaseValue() * buff);

        goblin.setPlatformPos(new BlockPos((int) x, (int) y, (int) z));

        registerGoblin(goblin, x, y, z, DungeonMod.TEXTURE_GOBELIN_2);
        goblin.addCommandTag("dg_" + (int) x + "_" + (int) y + "_" + (int) z);
        world.spawnEntity(goblin);
        return goblin.getUuid();
    }

    private static void registerGoblin(net.minecraft.entity.mob.ZombieEntity zombie,
                                       double x, double y, double z, Identifier texture) {
        com.dungeonmod.util.GoblinSkins.register(zombie, texture);
        DungeonMod.zombieSpawns.put(zombie.getUuid(), new BlockPos((int) x, (int) y, (int) z));
    }
}
