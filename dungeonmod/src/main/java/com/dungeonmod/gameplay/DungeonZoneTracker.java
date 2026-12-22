package com.dungeonmod.gameplay;

import com.dungeonmod.network.DungeonZonePayload;
import com.dungeonmod.worldgen.DungeonPlacer;
import com.dungeonmod.worldgen.DungeonZone;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Calcule la zone réelle du donjon autour de chaque joueur et la synchronise au client. */
public final class DungeonZoneTracker {
    private DungeonZoneTracker() {}

    private static final int CHECK_INTERVAL = 5; // 0,25 s : la zone suit le joueur de pres

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % CHECK_INTERVAL != 0) return;
        for (ServerWorld world : server.getWorlds()) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                DungeonMapService.track(player);
                DungeonZone zone = DungeonPlacer.zoneAt(world, player.getBlockPos());
                var state = PlayerModState.of(player);
                if (state.syncedDungeonZone != zone) {
                    state.syncedDungeonZone = zone;
                    ServerPlayNetworking.send(player, new DungeonZonePayload(zone));
                }
            }
        }
    }
}
