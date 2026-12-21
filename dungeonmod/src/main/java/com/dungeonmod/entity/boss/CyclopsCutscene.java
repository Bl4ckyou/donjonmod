package com.dungeonmod.entity.boss;

import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mini-cinématique de défaite du Cyclope (serveur) :
 * le boss marche au centre, s'assoit et regarde la porte ; les joueurs suivent
 * la scène avec une caméra dédiée puis sont téléportés à l'entrée de la salle.
 */
public final class CyclopsCutscene {
    private CyclopsCutscene() {}

    /** Durées partagées entre le serveur (téléport/caméra) et le mouvement du boss. */
    public static final int WALK_TICKS = 40;
    public static final int SIT_TICKS = 60;
    public static final int HOLD_TICKS = 30;
    public static final int DURATION_TICKS = WALK_TICKS + SIT_TICKS + HOLD_TICKS;

    /** Distance du centre de la salle vers la porte où le joueur est déposé. */
    private static final double ENTRANCE_INSET = 3.2;

    private record Pending(ServerPlayerEntity player, ServerWorld world, Vec3d entrance, float entranceYaw) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static int elapsed = 0;

    public static void start(OgreEntity ogre) {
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
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(ogre) > 40.0 * 40.0) continue;
            PENDING.add(new Pending(player, world, entrance, entranceYaw));
            ServerPlayNetworking.send(player, BossCutscenePayload.start(
                ogre.getId(), center.x, center.y, center.z, doorYaw,
                entrance.x, entrance.y, entrance.z, entranceYaw, DURATION_TICKS,
                "« Arghh... »"));
        }
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        elapsed++;
        if (elapsed < DURATION_TICKS) {
            for (Pending pending : PENDING) {
                ServerPlayerEntity player = pending.player();
                if (player.isRemoved()) continue;
                player.setVelocity(Vec3d.ZERO);
                player.velocityModified = true;
                player.fallDistance = 0;
            }
            return;
        }
        for (Pending pending : PENDING) {
            ServerPlayerEntity player = pending.player();
            if (player.isRemoved()) continue;
            player.teleportTo(new TeleportTarget(
                pending.world(), pending.entrance(), Vec3d.ZERO,
                pending.entranceYaw(), 0.0f, TeleportTarget.NO_OP));
            ServerPlayNetworking.send(player, BossCutscenePayload.stop());
        }
        PENDING.clear();
        elapsed = 0;
    }

    public static void removePlayer(UUID playerId) {
        PENDING.removeIf(pending -> pending.player().getUuid().equals(playerId));
        if (PENDING.isEmpty()) elapsed = 0;
    }

    public static void clear() {
        PENDING.clear();
        elapsed = 0;
    }
}
