package com.dungeonmod.entity.boss;

import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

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
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(ogre) > 40.0 * 40.0) continue;
            PENDING.add(player);
            ServerPlayNetworking.send(player, BossCutscenePayload.start(
                scene, ogre.getId(), center.x, center.y, center.z, doorYaw,
                entrance.x, entrance.y, entrance.z, entranceYaw, duration, ""));
        }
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
        PENDING.clear();
        elapsed = 0;
    }
}
