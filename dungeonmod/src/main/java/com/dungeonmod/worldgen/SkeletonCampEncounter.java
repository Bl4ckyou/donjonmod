package com.dungeonmod.worldgen;

import com.dungeonmod.entity.DungeonSkeletonEntity;
import com.dungeonmod.entity.boss.BossGate;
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
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Première rencontre avec les squelettes dans la salle Campement (Ca3, P2 →
 * P3). À l'entrée d'un joueur : petite cinématique avec portraits des
 * squelettes présents (lieutenant, mini, archer), salle verrouillée, groupe
 * figé puis libéré. Quand tous sont vaincus, le coffre de miniboss de la salle
 * apparaît (RoomRewardManager) et la grille vers P3 s'ouvre.
 */
public final class SkeletonCampEncounter {
    private SkeletonCampEncounter() {}

    public static final int CUTSCENE_TICKS = 160;
    public static final DungeonSkeletonEntity.Variant[] CAMP_PORTRAIT_VARIANTS = {
        DungeonSkeletonEntity.Variant.LIEUTENANT,
        DungeonSkeletonEntity.Variant.MINI,
        DungeonSkeletonEntity.Variant.ARCHER
    };

    private static final class CampState {
        final ServerWorld world;
        final int wx, wy, wz, rot;
        final long startTime;
        final List<BlockPos> gateBlocks;
        final List<UUID> mobs = new ArrayList<>();
        final List<UUID> participants = new ArrayList<>();
        boolean mobsFrozen = true;
        boolean cutsceneOpen = true;
        boolean gateOpened = false;

        CampState(ServerWorld world, int wx, int wy, int wz, int rot, long startTime, List<BlockPos> gateBlocks) {
            this.world = world; this.wx = wx; this.wy = wy; this.wz = wz; this.rot = rot;
            this.startTime = startTime;
            this.gateBlocks = gateBlocks;
        }
    }

    private static CampState active = null;

    public static void clear() {
        active = null;
    }

    public static boolean isActive() {
        return active != null;
    }

    private static int cell() {
        return StructureLibrary.CELL;
    }

    private static DungeonPlacer.RoomEntry findCampRoom() {
        DungeonPlacer.RoomEntry found = null;
        for (DungeonPlacer.RoomEntry room : DungeonPlacer.lastRooms) {
            if ("Ca3".equals(room.typeKey) && room.level == 0) found = room;
        }
        return found;
    }

    private static List<BlockPos> gateBlocks(DungeonPlacer.RoomEntry room) {
        List<BlockPos> out = new ArrayList<>();
        int cell = cell();
        for (int lx = 4; lx <= 5; lx++) {
            for (int ly = 1; ly <= 3; ly++) {
                int rx = StructureLibrary.rotateX(lx, 8, room.rot, cell, cell);
                int rz = StructureLibrary.rotateZ(lx, 8, room.rot, cell, cell);
                out.add(new BlockPos(room.worldX + rx, room.worldY + ly, room.worldZ + rz));
            }
        }
        return out;
    }

    private static boolean inRoom(ServerPlayerEntity p, DungeonPlacer.RoomEntry room) {
        int cell = cell();
        return p.getX() >= room.worldX && p.getX() < room.worldX + cell
            && p.getZ() >= room.worldZ && p.getZ() < room.worldZ + cell
            && p.getY() >= room.worldY - 1.0 && p.getY() < room.worldY + 8.0;
    }

    private static ServerPlayerEntity findVisitor(ServerWorld world, DungeonPlacer.RoomEntry room) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            if (inRoom(p, room)) return p;
        }
        return null;
    }

    public static void tick(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            if (!DungeonWorldManager.isDungeonWorld(world)) continue;
            DungeonPlacer.RoomEntry room = findCampRoom();
            if (room == null) continue;
            if (active == null) {
                List<BlockPos> gate = gateBlocks(room);
                if (!BossGate.hasBars(world, gate)) continue;
                ServerPlayerEntity visitor = findVisitor(world, room);
                if (visitor != null) start(world, room, gate);
                continue;
            }
            if (active.world == world) tickActive(world);
        }
    }

    private static void start(ServerWorld world, DungeonPlacer.RoomEntry room, List<BlockPos> gate) {
        int cell = cell();
        BlockPos corner = new BlockPos(room.worldX, room.worldY, room.worldZ);
        RoomRewardManager.registerRoom(world, corner, "Ca3", cell, cell, true);

        CampState state = new CampState(world, room.worldX, room.worldY, room.worldZ, room.rot,
            world.getTime(), gate);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isSpectator() && p.isAlive() && inRoom(p, room)) state.participants.add(p.getUuid());
        }
        if (state.participants.isEmpty()) return;

        double cx = room.worldX + cell / 2.0;
        double cz = room.worldZ + cell / 2.0;
        double cy = room.worldY;
        float yaw = room.rot * 90.0f;
        for (UUID id : state.participants) {
            ServerPlayerEntity p = serverPlayer(world, id);
            if (p == null) continue;
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                BossCutscenePayload.SCENE_SKELETON_CAMP, 0, cx, cy, cz, yaw,
                cx, cy + 1.5, cz, yaw + 180.0f, CUTSCENE_TICKS, ""));
        }

        BlockPos anchor = new BlockPos(room.worldX + cell / 2, room.worldY + 1, room.worldZ + cell / 2);
        // Si des squelettes existent déjà (sauvegarde rechargée en plein combat), on les adopte.
        Box box = new Box(room.worldX, room.worldY, room.worldZ,
            room.worldX + cell, room.worldY + 8, room.worldZ + cell);
        List<DungeonSkeletonEntity> existing = world.getEntitiesByClass(DungeonSkeletonEntity.class, box, e -> !e.isRemoved());
        if (!existing.isEmpty()) {
            for (DungeonSkeletonEntity e : existing) {
                state.mobs.add(e.getUuid());
                RoomRewardManager.registerMob(world, corner, e.getUuid(), e.getBlockPos());
                freeze(e);
            }
        } else {
            spawnCampMob(world, state, corner, anchor, DungeonSkeletonEntity.Variant.LIEUTENANT,
                DungeonSpawns.findSkeletonGroundSpot(world, room.worldX, room.worldZ, room.worldY, cell, cell, 3));
            spawnCampMob(world, state, corner, anchor, DungeonSkeletonEntity.Variant.LIEUTENANT,
                DungeonSpawns.findSkeletonGroundSpot(world, room.worldX, room.worldZ, room.worldY, cell, cell, 3));
            for (int i = 0; i < 3; i++) {
                spawnCampMob(world, state, corner, anchor, DungeonSkeletonEntity.Variant.MINI,
                    DungeonSpawns.findSkeletonGroundSpot(world, room.worldX, room.worldZ, room.worldY, cell, cell, 2));
            }
            BlockPos high = DungeonSpawns.findSkeletonHighSpot(world, room.worldX, room.worldZ, room.worldY, cell, cell);
            BlockPos archerSpot = high != null ? high
                : DungeonSpawns.findSkeletonGroundSpot(world, room.worldX, room.worldZ, room.worldY, cell, cell, 3);
            spawnCampMob(world, state, corner, anchor, DungeonSkeletonEntity.Variant.ARCHER, archerSpot);
        }
        active = state;
    }

    private static void spawnCampMob(ServerWorld world, CampState state, BlockPos corner, BlockPos anchor,
                                     DungeonSkeletonEntity.Variant variant, BlockPos spot) {
        if (spot == null) return;
        UUID id = DungeonSpawns.spawnSkeleton(world, variant,
            spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, anchor, corner, 11);
        state.mobs.add(id);
        Entity entity = world.getEntity(id);
        if (entity instanceof DungeonSkeletonEntity skeleton) {
            skeleton.setLeashRadius(11);
            freeze(skeleton);
        }
    }

    private static void freeze(DungeonSkeletonEntity skeleton) {
        skeleton.setAiDisabled(true);
        skeleton.setInvulnerable(true);
        skeleton.setVelocity(Vec3d.ZERO);
        skeleton.velocityModified = true;
    }

    private static void unfreeze(DungeonSkeletonEntity skeleton) {
        skeleton.setAiDisabled(false);
        skeleton.setInvulnerable(false);
    }

    private static void tickActive(ServerWorld world) {
        CampState state = active;
        if (state == null) return;
        int elapsed = (int) (world.getTime() - state.startTime);

        if (state.cutsceneOpen && elapsed >= CUTSCENE_TICKS) {
            state.cutsceneOpen = false;
            for (UUID id : state.participants) {
                ServerPlayerEntity p = serverPlayer(world, id);
                if (p != null) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
            }
            for (UUID id : state.mobs) {
                Entity e = world.getEntity(id);
                if (e instanceof DungeonSkeletonEntity sk) unfreeze(sk);
            }
            world.playSound(null, state.wx + 5.5, state.wy + 1.5, state.wz + 5.5,
                SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.7f, 1.5f);
        }

        // Les participants restent dans la salle pendant la cinématique et le combat.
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
        if (!anyAlive && !state.gateOpened) {
            state.gateOpened = true;
            BossGate.removeBars(world, state.gateBlocks);
            Vec3d center = Vec3d.ZERO;
            for (BlockPos p : state.gateBlocks) center = center.add(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            if (!state.gateBlocks.isEmpty()) center = center.multiply(1.0 / state.gateBlocks.size());
            world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 24, 1.0, 1.1, 1.0, 0.03);
            world.spawnParticles(ParticleTypes.POOF, center.x, center.y, center.z, 16, 0.8, 0.9, 0.8, 0.03);
            world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_IRON_DOOR_OPEN,
                SoundCategory.BLOCKS, 1.6f, 0.7f);
            for (UUID id : state.participants) {
                ServerPlayerEntity p = serverPlayer(world, id);
                if (p != null) {
                    ServerPlayNetworking.send(p, BossCutscenePayload.stop());
                    p.sendMessage(Text.literal("§aLes squelettes du campement sont vaincus ! La porte vers le donjon s'ouvre."), false);
                }
            }
            active = null;
        }
    }

    private static void keepInside(ServerPlayerEntity p, CampState state) {
        int cell = cell();
        double minX = state.wx + 1.2, maxX = state.wx + cell - 1.2;
        double minZ = state.wz + 1.2, maxZ = state.wz + cell - 1.2;
        boolean outside = p.getX() < minX || p.getX() > maxX || p.getZ() < minZ || p.getZ() > maxZ
            || p.getY() < state.wy - 1.0 || p.getY() > state.wy + 7.0;
        if (!outside) return;
        double x = Math.max(minX, Math.min(maxX, p.getX()));
        double z = Math.max(minZ, Math.min(maxZ, p.getZ()));
        double y = Math.max(state.wy, Math.min(state.wy + 6.0, p.getY()));
        p.teleportTo(new TeleportTarget(state.world, new Vec3d(x, y, z), Vec3d.ZERO,
            p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.sendMessage(Text.literal("§cImpossible de quitter le campement tant que les squelettes sont là !"), true);
    }

    private static ServerPlayerEntity serverPlayer(ServerWorld world, UUID id) {
        return world.getServer().getPlayerManager().getPlayer(id);
    }
}
