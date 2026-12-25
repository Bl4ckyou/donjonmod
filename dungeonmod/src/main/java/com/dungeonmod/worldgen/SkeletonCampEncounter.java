package com.dungeonmod.worldgen;

import com.dungeonmod.entity.DungeonSkeletonEntity;
import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.loot.RoomRewardManager;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rencontres scénarisées des squelettes :
 * <ul>
 *   <li><b>Campement</b> (composite Ca1..Ca4, P2 → P3) : dès l'entrée dans Ca1,
 *       présentation visuelle des squelettes un par un (chacun joue son
 *       attaque, aucun texte), grille refermée derrière le joueur à l'entrée du
 *       campement. Le groupe (1 lieutenant, 2 normaux, 2 lanciers, 2 minis) est
 *       figé pendant la présentation puis libéré ; tous, minis compris, doivent
 *       être vaincus pour ouvrir l'entrée et la sortie vers P3 et faire
 *       apparaître le coffre de miniboss (Épée au centre).</li>
 *   <li><b>Camp central</b> (composite CC1..CC4) : petite visite caméra du camp
 *       la première fois qu'un joueur y entre ; aucune grille, le joueur reste
 *       libre.</li>
 * </ul>
 */
public final class SkeletonCampEncounter {
    private SkeletonCampEncounter() {}

    public static final int INTRO_TICKS = 12;
    public static final int GATE_TICKS = 26;
    public static final int GATE_CLOSE_DELAY = 4;
    public static final int SHOT_TICKS = 24;
    public static final int OUTRO_TICKS = 10;
    public static final int CUTSCENE_TICKS = INTRO_TICKS + GATE_TICKS + 4 * SHOT_TICKS + OUTRO_TICKS;
    public static final int CAMP_CENTRAL_TOUR_TICKS = 150;

    /** Toute la troupe du campement (7 squelettes) qui doit être vaincue. */
    public static final DungeonSkeletonEntity.Variant[] CAMP_SPAWN_VARIANTS = {
        DungeonSkeletonEntity.Variant.LIEUTENANT,
        DungeonSkeletonEntity.Variant.NORMAL,
        DungeonSkeletonEntity.Variant.NORMAL,
        DungeonSkeletonEntity.Variant.SPEARMAN,
        DungeonSkeletonEntity.Variant.SPEARMAN,
        DungeonSkeletonEntity.Variant.MINI,
        DungeonSkeletonEntity.Variant.MINI
    };

    /** Présentation : un seul représentant de chaque type (4 plans). */
    public static final DungeonSkeletonEntity.Variant[] CAMP_PRESENTATION_VARIANTS = {
        DungeonSkeletonEntity.Variant.LIEUTENANT,
        DungeonSkeletonEntity.Variant.NORMAL,
        DungeonSkeletonEntity.Variant.SPEARMAN,
        DungeonSkeletonEntity.Variant.MINI
    };

    /** Emplacements intérieurs précis du campement (coordonnées locales des NBT Ca1..Ca4). */
    private record CampSpawn(String roomKey, int lx, int ly, int lz, DungeonSkeletonEntity.Variant variant) {}
    private static final CampSpawn[] CAMP_SPAWNS = {
        new CampSpawn("Ca1", 4, 1, 4, DungeonSkeletonEntity.Variant.NORMAL),
        new CampSpawn("Ca2", 8, 1, 1, DungeonSkeletonEntity.Variant.NORMAL),
        new CampSpawn("Ca3", 4, 1, 4, DungeonSkeletonEntity.Variant.LIEUTENANT),
        new CampSpawn("Ca3", 3, 1, 3, DungeonSkeletonEntity.Variant.SPEARMAN),
        new CampSpawn("Ca3", 6, 1, 4, DungeonSkeletonEntity.Variant.SPEARMAN),
        new CampSpawn("Ca3", 3, 1, 5, DungeonSkeletonEntity.Variant.MINI),
        new CampSpawn("Ca4", 4, 1, 6, DungeonSkeletonEntity.Variant.MINI)
    };

    private static final class Rect {
        final int minX, minZ, maxX, maxZ, y, width, depth;
        Rect(int minX, int minZ, int maxX, int maxZ, int y) {
            this.minX = minX; this.minZ = minZ; this.maxX = maxX; this.maxZ = maxZ; this.y = y;
            this.width = maxX - minX; this.depth = maxZ - minZ;
        }
        double centerX() { return (minX + maxX) / 2.0; }
        double centerZ() { return (minZ + maxZ) / 2.0; }
        boolean contains(Entity e) { return contains(e.getX(), e.getY(), e.getZ()); }
        boolean contains(double x, double y, double z) {
            return x >= minX && x < maxX && z >= minZ && z < maxZ && y >= this.y - 1.0 && y < this.y + 8.0;
        }
    }

    private static final class CampState {
        final ServerWorld world;
        final Rect rect;
        final RoomEntry ca1;
        final RoomEntry rewardRoom;
        final long startTime;
        final List<BlockPos> entranceGate = new ArrayList<>();
        final List<BlockPos> exitGate = new ArrayList<>();
        final List<UUID> mobs = new ArrayList<>();
        final List<UUID> presentationOrder = new ArrayList<>();
        final List<UUID> participants = new ArrayList<>();
        final List<BlockPos> usedSpawnSpots = new ArrayList<>();
        boolean cutsceneOpen = true;
        boolean gatesOpened = false;
        boolean entranceGateClosed = false;
        int nextPresentation = 0;

        CampState(ServerWorld world, Rect rect, RoomEntry ca1, RoomEntry rewardRoom, long startTime) {
            this.world = world; this.rect = rect; this.ca1 = ca1; this.rewardRoom = rewardRoom;
            this.startTime = startTime;
        }
    }

    private record RoomEntry(int worldX, int worldY, int worldZ, int rot, String typeKey) {}

    private static CampState active = null;
    private static BlockPos lastCompletedRewardCorner = null;
    private static boolean centralTourDone = false;
    private static final List<UUID> tourParticipants = new ArrayList<>();
    private static final List<UUID> tourFrozenMobs = new ArrayList<>();
    private static ServerWorld tourWorld = null;
    private static long tourEndTime = 0L;

    public static void clear() {
        if (tourWorld != null) endCentralTour(tourWorld, false);
        active = null;
        lastCompletedRewardCorner = null;
        centralTourDone = false;
        tourParticipants.clear();
        tourFrozenMobs.clear();
        tourWorld = null;
        tourEndTime = 0L;
    }

    public static boolean isActive() {
        return active != null;
    }

    /** Vrai si le joueur subit actuellement une cinématique du campement ou du camp central. */
    public static boolean isPlayerInCutscene(ServerPlayerEntity player) {
        if (player == null) return false;
        if (active != null && active.world == player.getServerWorld()
                && active.cutsceneOpen && active.participants.contains(player.getUuid())) {
            return true;
        }
        return tourWorld != null && tourWorld == player.getServerWorld()
            && player.getWorld().getTime() < tourEndTime
            && tourParticipants.contains(player.getUuid());
    }

    private static int cell() {
        return StructureLibrary.CELL;
    }

    private static List<RoomEntry> findRooms(String prefix) {
        List<RoomEntry> out = new ArrayList<>();
        for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
            if (room.level == 0 && room.typeKey != null && room.typeKey.startsWith(prefix)) {
                out.add(new RoomEntry(room.worldX, room.worldY, room.worldZ, room.rot, room.typeKey));
            }
        }
        return out;
    }

    private static Rect compositeRect(List<RoomEntry> rooms) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, y = 0;
        for (RoomEntry r : rooms) {
            minX = Math.min(minX, r.worldX());
            minZ = Math.min(minZ, r.worldZ());
            maxX = Math.max(maxX, r.worldX() + cell());
            maxZ = Math.max(maxZ, r.worldZ() + cell());
            y = r.worldY();
        }
        return new Rect(minX, minZ, maxX, maxZ, y);
    }

    private static RoomEntry findRoom(List<RoomEntry> rooms, String key) {
        for (RoomEntry r : rooms) if (key.equals(r.typeKey())) return r;
        return null;
    }

    private static boolean inRoom(ServerPlayerEntity p, RoomEntry room) {
        int c = cell();
        return p.getX() >= room.worldX() && p.getX() < room.worldX() + c
            && p.getZ() >= room.worldZ() && p.getZ() < room.worldZ() + c
            && p.getY() >= room.worldY() - 1.0 && p.getY() < room.worldY() + 8.0;
    }

    private static ServerPlayerEntity findVisitor(ServerWorld world, Rect rect) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            if (rect.contains(p.getX(), p.getY(), p.getZ())) return p;
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Campement (Ca1..Ca4)
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            if (!DungeonWorldManager.isDungeonWorld(world)) continue;
            tickCamp(world);
            tickCampCentralTour(world);
        }
    }

    private static void tickCamp(ServerWorld world) {
        List<RoomEntry> caRooms = findRooms("Ca");
        if (caRooms.size() < 2) return;
        Rect rect = compositeRect(caRooms);
        RoomEntry ca1 = findRoom(caRooms, "Ca1");
        if (ca1 == null) ca1 = caRooms.get(0);
        RoomEntry ca3 = findRoom(caRooms, "Ca3");
        RoomEntry rewardRoom = ca3 != null ? ca3 : ca1;
        BlockPos rewardCorner = new BlockPos(rewardRoom.worldX(), rewardRoom.worldY(), rewardRoom.worldZ());

        if (active == null) {
            if (rewardCorner.equals(lastCompletedRewardCorner)
                    || RoomRewardManager.isRewarded(world, rewardCorner)) return;
            ServerPlayerEntity visitor = null;
            for (ServerPlayerEntity p : world.getPlayers()) {
                if (!p.isSpectator() && p.isAlive() && inRoom(p, ca1)
                        && p.getX() > ca1.worldX() + 0.8 && p.getX() < ca1.worldX() + cell() - 0.8
                        && p.getZ() > ca1.worldZ() + 0.8 && p.getZ() < ca1.worldZ() + cell() - 0.8) {
                    visitor = p;
                    break;
                }
            }
            if (visitor == null) return;
            // Comme pour les autres boss : on attend que tous les joueurs du
            // donjon soient rassemblés dans le campement avant de lancer la
            // cinématique et le combat.
            BossRoom campRoom = new BossRoom(rect.minX, rect.maxX, rect.minZ, rect.maxZ, 0f);
            if (!BossGate.allInside(world, campRoom, rect.y, 8.0)) return;
            start(world, rect, ca1, ca3, rewardRoom, rewardCorner, caRooms);
            return;
        }
        if (active.world == world) tickActive(world);
    }

    private static List<BlockPos> boundaryDoorBlocks(ServerWorld world, RoomEntry room, int dir) {
        List<BlockPos> out = new ArrayList<>();
        int c = cell();
        // On balaie toute la hauteur de l'ouverture (y compris le haut de
        // l'arche) pour que la grille ferme complètement et touche le plafond.
        for (int ly = 1; ly <= 5; ly++) {
            int y = room.worldY() + ly;
            if (dir == 0 || dir == 2) { // E / W
                int x = dir == 0 ? room.worldX() + c - 1 : room.worldX();
                for (int z = room.worldZ() + 1; z < room.worldZ() + c - 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.getBlockState(pos).isAir()) out.add(pos);
                }
            } else { // S (1) / N (3)
                int z = dir == 1 ? room.worldZ() + c - 1 : room.worldZ();
                for (int x = room.worldX() + 1; x < room.worldX() + c - 1; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.getBlockState(pos).isAir()) out.add(pos);
                }
            }
        }
        return out;
    }

    private static Set<String> cellKeys(List<RoomEntry> rooms) {
        Set<String> set = new HashSet<>();
        int ox = DungeonPlacer.getLastOriginX(), oz = DungeonPlacer.getLastOriginZ();
        for (RoomEntry r : rooms) {
            int cx = Math.floorDiv(r.worldX() - ox, cell());
            int cz = Math.floorDiv(r.worldZ() - oz, cell());
            set.add(cx + "," + cz);
        }
        return set;
    }

    /** Direction (0=E,1=S,2=W,3=N) de la porte extérieure d'une salle du groupe. */
    private static int externalDir(RoomEntry room, Set<String> group, Rect rect) {
        int ox = DungeonPlacer.getLastOriginX(), oz = DungeonPlacer.getLastOriginZ();
        int cx = Math.floorDiv(room.worldX() - ox, cell());
        int cz = Math.floorDiv(room.worldZ() - oz, cell());
        for (DungeonPlacer.AdjEdge e : DungeonPlacer.lastAdjEdges) {
            if (e.level() != 0) continue;
            int nx, nz;
            if (e.x1() == cx && e.z1() == cz) { nx = e.x2(); nz = e.z2(); }
            else if (e.x2() == cx && e.z2() == cz) { nx = e.x1(); nz = e.z1(); }
            else continue;
            if (group.contains(nx + "," + nz)) continue;
            int dx = nx - cx, dz = nz - cz;
            if (dx > 0) return 0;
            if (dx < 0) return 2;
            if (dz > 0) return 1;
            return 3;
        }
        // Repli géométrique : côté du composite le plus éloigné du centre.
        double dx = (room.worldX() + cell() / 2.0) - rect.centerX();
        double dz = (room.worldZ() + cell() / 2.0) - rect.centerZ();
        if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? 0 : 2;
        return dz >= 0 ? 1 : 3;
    }

    private static List<BlockPos> exitGateBlocks(RoomEntry ca3) {
        List<BlockPos> out = new ArrayList<>();
        if (ca3 == null) return out;
        int c = cell();
        for (int lx = 4; lx <= 5; lx++) {
            for (int ly = 1; ly <= 4; ly++) {
                int rx = StructureLibrary.rotateX(lx, 8, ca3.rot(), c, c);
                int rz = StructureLibrary.rotateZ(lx, 8, ca3.rot(), c, c);
                out.add(new BlockPos(ca3.worldX() + rx, ca3.worldY() + ly, ca3.worldZ() + rz));
            }
        }
        return out;
    }

    private static void start(ServerWorld world, Rect rect, RoomEntry ca1, RoomEntry ca3,
                              RoomEntry rewardRoom, BlockPos rewardCorner, List<RoomEntry> caRooms) {
        RoomRewardManager.registerRoom(world, rewardCorner, "CAMP", cell(), cell(), true);

        CampState state = new CampState(world, rect, ca1, rewardRoom, world.getTime());
        state.entranceGate.addAll(boundaryDoorBlocks(world, ca1, externalDir(ca1, cellKeys(caRooms), rect)));
        state.exitGate.addAll(exitGateBlocks(ca3));

        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isSpectator() && p.isAlive() && rect.contains(p.getX(), p.getY(), p.getZ())) {
                state.participants.add(p.getUuid());
            }
        }
        if (state.participants.isEmpty()) return;

        // Adoption d'éventuels squelettes déjà sur place (sauvegarde rechargée).
        Box box = new Box(rect.minX, rect.y, rect.minZ, rect.maxX, rect.y + 8, rect.maxZ);
        List<DungeonSkeletonEntity> existing = world.getEntitiesByClass(DungeonSkeletonEntity.class, box,
            e -> !e.isRemoved());
        BlockPos anchor = new BlockPos((int) rect.centerX(), rect.y + 1, (int) rect.centerZ());
        int leash = Math.max(rect.width, rect.depth) + 2;
        if (!existing.isEmpty()) {
            existing.sort((a, b) -> Integer.compare(a.getVariant().ordinal(), b.getVariant().ordinal()));
            for (DungeonSkeletonEntity e : existing) {
                adoptMob(world, state, rewardCorner, e);
            }
        } else {
            Map<String, RoomEntry> byKey = new HashMap<>();
            for (RoomEntry r : caRooms) byKey.put(r.typeKey(), r);
            for (CampSpawn spawn : CAMP_SPAWNS) {
                RoomEntry room = byKey.getOrDefault(spawn.roomKey(), ca1);
                BlockPos spot = resolveCampSpot(world, room, spawn.lx(), spawn.ly(), spawn.lz(), state.usedSpawnSpots);
                if (spot == null) continue;
                state.usedSpawnSpots.add(spot);
                double x = spot.getX() + 0.5, z = spot.getZ() + 0.5;
                float yaw = (float) (Math.toDegrees(Math.atan2(rect.centerZ() - z, rect.centerX() - x)) - 90.0);
                UUID id = DungeonSpawns.spawnSkeleton(world, spawn.variant(), x, spot.getY(), z,
                    anchor, rewardCorner, leash);
                Entity entity = world.getEntity(id);
                if (entity instanceof DungeonSkeletonEntity skeleton) {
                    skeleton.setYaw(yaw);
                    skeleton.setBodyYaw(yaw);
                    skeleton.setHeadYaw(yaw);
                    skeleton.setLeashRadius(leash);
                    state.mobs.add(id);
                    freeze(skeleton);
                }
            }
        }
        if (state.mobs.isEmpty()) return;
        buildPresentationOrder(world, state);

        // La grille sera refermée pendant le plan caméra qui la vise.
        double cx = rect.centerX(), cz = rect.centerZ();
        Vec3d gc = state.entranceGate.isEmpty()
            ? new Vec3d(ca1.worldX() + cell() / 2.0, rect.y + 2.0, ca1.worldZ() + cell() / 2.0)
            : centerOf(state.entranceGate);
        int[] focusIds = state.presentationOrder.stream().mapToInt(u -> {
            Entity e = world.getEntity(u);
            return e != null ? e.getId() : -1;
        }).filter(id -> id >= 0).toArray();
        float yaw = (float) (ca1.rot() * 90.0f);
        for (UUID id : state.participants) {
            ServerPlayerEntity p = serverPlayer(world, id);
            if (p == null) continue;
            ServerPlayNetworking.send(p, BossCutscenePayload.startWithFocus(
                BossCutscenePayload.SCENE_SKELETON_CAMP, 0,
                cx, rect.y + 1.5, cz, yaw, gc.x, gc.y, gc.z, yaw,
                CUTSCENE_TICKS, focusIds));
        }
        active = state;
    }

    private static void adoptMob(ServerWorld world, CampState state, BlockPos rewardCorner, DungeonSkeletonEntity skeleton) {
        state.mobs.add(skeleton.getUuid());
        RoomRewardManager.registerMob(world, rewardCorner, skeleton.getUuid(), skeleton.getBlockPos());
        freeze(skeleton);
    }

    private static void buildPresentationOrder(ServerWorld world, CampState state) {
        state.presentationOrder.clear();
        for (DungeonSkeletonEntity.Variant wanted : CAMP_PRESENTATION_VARIANTS) {
            for (UUID id : state.mobs) {
                Entity e = world.getEntity(id);
                if (e instanceof DungeonSkeletonEntity sk && sk.getVariant() == wanted) {
                    state.presentationOrder.add(id);
                    break;
                }
            }
        }
    }

    private static BlockPos resolveCampSpot(ServerWorld world, RoomEntry room, int lx, int ly, int lz,
                                            List<BlockPos> used) {
        int c = cell();
        BlockPos preferred = campLocal(room, lx, ly, lz, c);
        if (isFreeCampSpot(world, preferred, used)) return preferred;
        // Repli : uniquement l'intérieur de la salle (marge 2 blocs), jamais la
        // porte d'entrée où se place la grille.
        List<BlockPos> candidates = new ArrayList<>();
        for (int z = 2; z <= c - 3; z++) {
            for (int x = 2; x <= c - 3; x++) {
                BlockPos p = campLocal(room, x, 1, z, c);
                if (isFreeCampSpot(world, p, used)) candidates.add(p);
            }
        }
        if (candidates.isEmpty()) return null;
        return candidates.get(world.random.nextInt(candidates.size()));
    }

    private static BlockPos campLocal(RoomEntry room, int lx, int ly, int lz, int cell) {
        int rx = StructureLibrary.rotateX(lx, lz, room.rot(), cell, cell);
        int rz = StructureLibrary.rotateZ(lx, lz, room.rot(), cell, cell);
        return new BlockPos(room.worldX() + rx, room.worldY() + ly, room.worldZ() + rz);
    }

    private static boolean isFreeCampSpot(ServerWorld world, BlockPos p, List<BlockPos> used) {
        if (!world.getBlockState(p).isAir() || !world.getBlockState(p.up()).isAir()
                || !world.getBlockState(p.up(2)).isAir()) return false;
        BlockPos below = p.down();
        var shape = world.getBlockState(below).getCollisionShape(world, below);
        if (shape.isEmpty() || shape.getMax(net.minecraft.util.math.Direction.Axis.Y) < 0.4) return false;
        for (BlockPos u : used) if (u.getSquaredDistance(p) < 2.0 * 2.0) return false;
        return true;
    }

    private static void freeze(DungeonSkeletonEntity skeleton) {
        skeleton.clearPresentationAnim();
        skeleton.setAiDisabled(true);
        skeleton.setInvulnerable(true);
        skeleton.setVelocity(Vec3d.ZERO);
        skeleton.velocityModified = true;
    }

    private static void unfreeze(DungeonSkeletonEntity skeleton) {
        skeleton.wakeFromPresentation();
    }

    private static void tickActive(ServerWorld world) {
        CampState state = active;
        if (state == null) return;
        int elapsed = (int) (world.getTime() - state.startTime);

        if (state.cutsceneOpen) {
            if (!state.entranceGateClosed && !state.entranceGate.isEmpty()
                    && elapsed >= INTRO_TICKS + GATE_CLOSE_DELAY) {
                closeEntranceGate(state);
            }
            int shotsStart = INTRO_TICKS + GATE_TICKS;
            while (state.nextPresentation < state.presentationOrder.size()
                    && elapsed >= shotsStart + state.nextPresentation * SHOT_TICKS + 2) {
                Entity e = world.getEntity(state.presentationOrder.get(state.nextPresentation));
                if (e instanceof DungeonSkeletonEntity sk && sk.isAlive()) sk.playPresentationAttack();
                state.nextPresentation++;
            }
            if (elapsed >= CUTSCENE_TICKS) {
                state.cutsceneOpen = false;
                for (UUID id : state.participants) {
                    ServerPlayerEntity p = serverPlayer(world, id);
                    if (p != null) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
                }
                for (UUID id : state.mobs) {
                    Entity e = world.getEntity(id);
                    if (e instanceof DungeonSkeletonEntity sk) unfreeze(sk);
                }
                world.playSound(null, state.rect.centerX(), state.rect.y + 1.5, state.rect.centerZ(),
                    SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.7f, 1.5f);
            }
        }

        // Les participants restent dans le campement pendant la présentation et le combat.
        for (UUID id : state.participants) {
            ServerPlayerEntity p = serverPlayer(world, id);
            if (p == null || !p.isAlive()) continue;
            keepInside(p, state);
            if (state.cutsceneOpen) {
                p.setVelocity(Vec3d.ZERO);
                p.velocityModified = true;
                p.fallDistance = 0;
            }
        }
        if (state.cutsceneOpen) return;

        boolean anyAlive = false;
        for (UUID id : state.mobs) {
            Entity e = world.getEntity(id);
            if (e instanceof LivingEntity le && le.isAlive() && !le.isRemoved()) {
                anyAlive = true;
                break;
            }
        }
        if (!anyAlive && !state.gatesOpened) {
            state.gatesOpened = true;
            Set<BlockPos> toOpen = new HashSet<>(state.entranceGate);
            toOpen.addAll(state.exitGate);
            BossGate.removeBars(world, new ArrayList<>(toOpen));
            openGateFx(world, state.entranceGate);
            openGateFx(world, state.exitGate);
            for (UUID id : state.participants) {
                ServerPlayerEntity p = serverPlayer(world, id);
                if (p != null) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
            }
            lastCompletedRewardCorner = new BlockPos(state.rewardRoom.worldX(), state.rewardRoom.worldY(),
                state.rewardRoom.worldZ());
            active = null;
        }
    }

    private static void closeEntranceGate(CampState state) {
        state.entranceGateClosed = true;
        BossGate.placeBars(state.world, state.entranceGate);
        Vec3d gc = centerOf(state.entranceGate);
        state.world.playSound(null, gc.x, gc.y, gc.z, SoundEvents.BLOCK_IRON_DOOR_CLOSE,
            SoundCategory.BLOCKS, 1.3f, 0.7f);
        state.world.spawnParticles(ParticleTypes.CLOUD, gc.x, gc.y, gc.z, 14, 0.7, 0.9, 0.7, 0.03);
    }

    private static void openGateFx(ServerWorld world, List<BlockPos> blocks) {
        if (blocks.isEmpty()) return;
        Vec3d center = centerOf(blocks);
        world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 20, 0.9, 1.0, 0.9, 0.03);
        world.spawnParticles(ParticleTypes.POOF, center.x, center.y, center.z, 12, 0.7, 0.8, 0.7, 0.03);
        world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_IRON_DOOR_OPEN,
            SoundCategory.BLOCKS, 1.6f, 0.7f);
    }

    private static Vec3d centerOf(List<BlockPos> blocks) {
        Vec3d c = Vec3d.ZERO;
        for (BlockPos p : blocks) c = c.add(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        return blocks.isEmpty() ? c : c.multiply(1.0 / blocks.size());
    }

    private static void keepInside(ServerPlayerEntity p, CampState state) {
        Rect r = state.rect;
        double minX = r.minX + 1.2, maxX = r.maxX - 1.2;
        double minZ = r.minZ + 1.2, maxZ = r.maxZ - 1.2;
        boolean outside = p.getX() < minX || p.getX() > maxX || p.getZ() < minZ || p.getZ() > maxZ
            || p.getY() < r.y - 1.0 || p.getY() > r.y + 7.0;
        if (!outside) return;
        double x = Math.max(minX, Math.min(maxX, p.getX()));
        double z = Math.max(minZ, Math.min(maxZ, p.getZ()));
        double y = Math.max(r.y, Math.min(r.y + 6.0, p.getY()));
        p.teleportTo(new TeleportTarget(state.world, new Vec3d(x, y, z), Vec3d.ZERO,
            p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
    }

    // ------------------------------------------------------------------
    // Camp central (CC1..CC4) : visite caméra unique, sans verrouillage
    // ------------------------------------------------------------------

    private static void endCentralTour(ServerWorld world, boolean notify) {
        if (notify) {
            for (UUID id : tourParticipants) {
                ServerPlayerEntity p = serverPlayer(world, id);
                if (p != null) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
            }
        }
        for (UUID id : tourFrozenMobs) {
            Entity e = world.getEntity(id);
            if (e instanceof DungeonSkeletonEntity sk) unfreeze(sk);
        }
        tourFrozenMobs.clear();
        tourParticipants.clear();
        tourWorld = null;
    }

    private static void tickCampCentralTour(ServerWorld world) {
        if (tourWorld == world && !tourParticipants.isEmpty() && world.getTime() >= tourEndTime) {
            endCentralTour(world, true);
        }
        if (centralTourDone) return;
        List<RoomEntry> ccRooms = findRooms("CC");
        if (ccRooms.size() < 2) return;
        Rect rect = compositeRect(ccRooms);
        ServerPlayerEntity visitor = findVisitor(world, rect);
        if (visitor == null) return;
        centralTourDone = true;
        tourWorld = world;
        tourParticipants.clear();
        tourFrozenMobs.clear();
        // Les monstres du Camp central restent sages pendant la visite caméra.
        Box box = new Box(rect.minX, rect.y, rect.minZ, rect.maxX, rect.y + 8, rect.maxZ);
        for (DungeonSkeletonEntity sk : world.getEntitiesByClass(DungeonSkeletonEntity.class, box,
                e -> !e.isRemoved())) {
            sk.setTarget(null);
            freeze(sk);
            tourFrozenMobs.add(sk.getUuid());
        }
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isSpectator() && p.isAlive() && rect.contains(p.getX(), p.getY(), p.getZ())) {
                tourParticipants.add(p.getUuid());
                ServerPlayNetworking.send(p, BossCutscenePayload.startWithFocus(
                    BossCutscenePayload.SCENE_CAMP_CENTRAL, 0,
                    rect.centerX(), rect.y + 1.5, rect.centerZ(), 0.0f,
                    rect.centerX(), rect.y + 1.5, rect.centerZ(), 0.0f,
                    CAMP_CENTRAL_TOUR_TICKS, new int[0]));
            }
        }
        tourEndTime = world.getTime() + CAMP_CENTRAL_TOUR_TICKS;
    }

    private static ServerPlayerEntity serverPlayer(ServerWorld world, UUID id) {
        return world.getServer().getPlayerManager().getPlayer(id);
    }
}
