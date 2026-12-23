package com.dungeonmod.entity.boss;

import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cinématiques serveur du Cyclope : arrivée (rugissement d'accueil) et défaite
 * (il marche au centre, s'assoit en tailleur face à la porte puis devient marchand).
 */
public final class CyclopsCutscene {
    private CyclopsCutscene() {}

    public static final int INTRO_TICKS = 52;
    public static final int WALK_TICKS = 40;
    public static final int SIT_TICKS = 60;
    public static final int HOLD_TICKS = 30;
    public static final int DURATION_TICKS = WALK_TICKS + SIT_TICKS + HOLD_TICKS;

    private static final double ENTRANCE_INSET = 3.2;

    private static final List<ServerPlayerEntity> PENDING = new ArrayList<>();
    private static int elapsed = 0;
    private static int duration = 1;

    public static void startIntro(OgreEntity ogre) {
        begin(ogre, BossCutscenePayload.SCENE_CYCLOPS_INTRO, INTRO_TICKS);
    }

    public static void start(OgreEntity ogre) {
        begin(ogre, BossCutscenePayload.SCENE_CYCLOPS, DURATION_TICKS);
    }

    private static void begin(OgreEntity ogre, int scene, int ticks) {
        if (!(ogre.getWorld() instanceof ServerWorld world)) return;
        BossRoom room = ogre.getRoom();
        if (room == null || !room.isDefined()) return;

        double cx = room.centerX();
        double cz = room.centerZ();
        double cy = ogre.getY();
        float doorYaw = room.facingYaw();
        double rad = Math.toRadians(doorYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);

        Vec3d center = new Vec3d(cx, cy, cz);
        Vec3d entrance = new Vec3d(cx + dirX * ENTRANCE_INSET, cy, cz + dirZ * ENTRANCE_INSET);
        float entranceYaw = doorYaw + 180.0f;

        PENDING.clear();
        elapsed = 0;
        duration = Math.max(1, ticks);
        for (ServerPlayerEntity p : new ArrayList<>(world.getPlayers())) {
            if (p.isSpectator() || p.squaredDistanceTo(ogre) > 40.0 * 40.0) continue;
            PENDING.add(p);
        }
        // Regroupe tous les joueurs dans la salle : devant le Cyclope pour la mort/ÉNIGME
        // comme pour l'accueil, afin qu'ils soient tous visibles et enfermés ensemble.
        double sx = -dirZ, sz = dirX;
        int n = PENDING.size();
        for (int i = 0; i < n; i++) {
            ServerPlayerEntity p = PENDING.get(i);
            double lateral = (i - (n - 1) * 0.5) * 1.05;
            Vec3d spot = findFrontSpot(world, center, dirX, dirZ, sx, sz, 2.35, lateral, ogre.getY());
            float faceYaw = (float) (Math.toDegrees(Math.atan2(center.z - spot.z, center.x - spot.x)) - 90.0);
            p.teleportTo(new TeleportTarget(world, spot, Vec3d.ZERO, faceYaw, 0.0f, TeleportTarget.NO_OP));
        }
        for (ServerPlayerEntity player : PENDING) {
            ServerPlayNetworking.send(player, BossCutscenePayload.start(
                scene, ogre.getId(), center.x, center.y, center.z, doorYaw,
                entrance.x, entrance.y, entrance.z, entranceYaw, duration, ""));
        }
    }

    private static Vec3d findFrontSpot(ServerWorld sw, Vec3d center, double dirX, double dirZ,
                                       double sideX, double sideZ, double dist, double lateral, double groundY) {
        for (int ring = 0; ring < 5; ring++) {
            double d = dist - ring * 0.35;
            double l = lateral + ((ring % 2 == 0) ? 0.0 : (ring % 4 == 1 ? 0.5 : -0.5));
            double px = center.x + dirX * d + sideX * l;
            double pz = center.z + dirZ * d + sideZ * l;
            int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
            int by = (int) Math.floor(groundY);
            for (int fy = by - 1; fy >= by - 2; fy--) {
                var fb = new BlockPos(bx, fy, bz);
                var fs = sw.getBlockState(fb);
                if (fs.isAir()) continue;
                double top = fy + fs.getCollisionShape(sw, fb).getMax(net.minecraft.util.math.Direction.Axis.Y);
                var feet = new BlockPos(bx, (int) Math.floor(top + 0.01), bz);
                if (sw.getBlockState(feet).isAir() && sw.getBlockState(feet.up()).isAir()
                    && sw.getBlockState(feet.up(2)).isAir()) {
                    return new Vec3d(bx + 0.5, top, bz + 0.5);
                }
            }
        }
        return new Vec3d(center.x + dirX * Math.max(1.2, dist - 1.2), groundY,
            center.z + dirZ * Math.max(1.2, dist - 1.2));
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        elapsed++;
        if (elapsed < duration) {
            for (ServerPlayerEntity player : PENDING) {
                if (player.isRemoved()) continue;
                player.setVelocity(Vec3d.ZERO);
                player.velocityModified = true;
                player.fallDistance = 0;
            }
            return;
        }
        for (ServerPlayerEntity player : PENDING) {
            if (!player.isRemoved()) ServerPlayNetworking.send(player, BossCutscenePayload.stop());
        }
        PENDING.clear();
        elapsed = 0;
    }

    public static void removePlayer(UUID playerId) {
        PENDING.removeIf(p -> p.getUuid().equals(playerId));
        if (PENDING.isEmpty()) elapsed = 0;
    }

    public static void clear() {
        for (ServerPlayerEntity player : PENDING) {
            if (!player.isRemoved()) ServerPlayNetworking.send(player, BossCutscenePayload.stop());
        }
        PENDING.clear();
        elapsed = 0;
    }
}
