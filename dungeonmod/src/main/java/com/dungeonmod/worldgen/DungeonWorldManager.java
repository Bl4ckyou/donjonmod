package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeWorldConfig;
import xyz.nucleoid.fantasy.RuntimeWorldHandle;
import xyz.nucleoid.fantasy.util.VoidChunkGenerator;

/**
 * Gère l'instance de donjon courante dans une dimension temporaire Fantasy
 * (monde vide séparé de l'overworld). L'état est porté par une data attachment
 * sur l'overworld du serveur : aucune Map statique inter-serveurs.
 */
public final class DungeonWorldManager {

    public static final int ORIGIN_Y = 100;
    private static final BlockPos DEFAULT_ORIGIN = new BlockPos(0, ORIGIN_Y, 0);

    private static final AttachmentType<ServerState> STATE = AttachmentRegistry.createDefaulted(
        Identifier.of(DungeonMod.MOD_ID, "dungeon_world_state"),
        ServerState::new
    );

    private static final class ServerState {
        RuntimeWorldHandle handle;
        Identifier worldId;
        int generationIndex;
    }

    private DungeonWorldManager() {}

    private static ServerState state(MinecraftServer server) {
        return ((AttachmentTarget) (Object) server.getOverworld()).getAttachedOrCreate(STATE);
    }

    public static BlockPos defaultOrigin() {
        return DEFAULT_ORIGIN;
    }

    /** Crée une nouvelle instance temporaire (monde vide + règles donjon) et supprime l'ancienne. */
    public static ServerWorld openFreshDungeonWorld(MinecraftServer server, long seed) {
        ServerState state = state(server);
        closeCurrent(server, state);

        int index = ++state.generationIndex;
        RuntimeWorldConfig config = buildConfig(server, seed);
        Identifier dimensionId = Identifier.of(DungeonMod.MOD_ID,
            "dungeon_" + index + "_" + (System.currentTimeMillis() % 100000));
        RuntimeWorldHandle handle = Fantasy.get(server).openTemporaryWorld(dimensionId, config);
        handle.setTickWhenEmpty(true);

        state.handle = handle;
        state.worldId = handle.getRegistryKey().getValue();
        return handle.asWorld();
    }

    /** Monde de donjon actif, ou null s'il n'y en a pas / plus. */
    public static ServerWorld getCurrentDungeonWorld(MinecraftServer server) {
        ServerState state = state(server);
        if (state.handle == null) return null;
        ServerWorld world = server.getWorld(state.handle.getRegistryKey());
        if (world == null) {
            state.handle = null;
            state.worldId = null;
        }
        return world;
    }

    public static boolean isDungeonWorld(ServerWorld world) {
        Identifier id = world.getRegistryKey().getValue();
        return id.getNamespace().equals(DungeonMod.MOD_ID) && id.getPath().startsWith("dungeon_");
    }

    public static Identifier getCurrentWorldId(MinecraftServer server) {
        ServerState state = state(server);
        return state.handle != null ? state.worldId : null;
    }

    public static void close(MinecraftServer server) {
        closeCurrent(server, state(server));
    }

    private static void closeCurrent(MinecraftServer server, ServerState state) {
        if (state.handle == null) return;
        if (state.worldId != null) {
            DungeonMod.removeDungeonsInWorld(state.worldId);
        }
        state.handle.delete();
        state.handle = null;
        state.worldId = null;
    }

    private static RuntimeWorldConfig buildConfig(MinecraftServer server, long seed) {
        RuntimeWorldConfig config = new RuntimeWorldConfig()
            .setDimensionType(Fantasy.DEFAULT_DIM_TYPE)
            .setGenerator(new VoidChunkGenerator(server))
            .setSeed(seed != 0 ? seed : server.getOverworld().getSeed())
            .setDifficulty(server.getOverworld().getDifficulty())
            .setShouldTickTime(false)
            .setTimeOfDay(18000)
            .setSunny(Integer.MAX_VALUE)
            .setGameRule(GameRules.DO_MOB_SPAWNING, false)
            .setGameRule(GameRules.DO_MOB_LOOT, false)
            .setGameRule(GameRules.DO_TILE_DROPS, false)
            .setGameRule(GameRules.DO_ENTITY_DROPS, false)
            .setGameRule(GameRules.DO_INSOMNIA, false)
            .setGameRule(GameRules.DO_MOB_GRIEFING, false)
            .setGameRule(GameRules.DO_FIRE_TICK, false)
            .setGameRule(GameRules.DO_VINES_SPREAD, false)
            .setGameRule(GameRules.DROWNING_DAMAGE, false)
            .setGameRule(GameRules.FALL_DAMAGE, true)
            .setGameRule(GameRules.FIRE_DAMAGE, true)
            .setGameRule(GameRules.FREEZE_DAMAGE, false)
            .setGameRule(GameRules.KEEP_INVENTORY, false)
            .setGameRule(GameRules.NATURAL_REGENERATION, false)
            .setGameRule(GameRules.DISABLE_RAIDS, true)
            .setGameRule(GameRules.DO_PATROL_SPAWNING, false)
            .setGameRule(GameRules.DO_TRADER_SPAWNING, false)
            .setGameRule(GameRules.DO_WARDEN_SPAWNING, false);
        return config;
    }
}
