package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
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
 * Gère l'instance de donjon persistante (dimension Fantasy dédiée, monde vide).
 * L'état vit dans une data attachment sur l'overworld du serveur, pas dans des
 * champs statiques inter-serveurs. L'instance survit aux redémarrages ; elle
 * n'est supprimée qu'à la mort réelle d'un joueur dans le donjon.
 */
public final class DungeonWorldManager {

    public static final int ORIGIN_Y = 100;
    public static final Identifier DUNGEON_WORLD_ID = Identifier.of(DungeonMod.MOD_ID, "dungeon");
    private static final BlockPos DEFAULT_ORIGIN = new BlockPos(0, ORIGIN_Y, 0);

    private static final AttachmentType<ServerState> STATE = AttachmentRegistry.createDefaulted(
        Identifier.of(DungeonMod.MOD_ID, "dungeon_world_state"),
        ServerState::new
    );

    private static final class ServerState {
        RuntimeWorldHandle handle;
        Identifier worldId;
    }

    private DungeonWorldManager() {}

    private static ServerState state(MinecraftServer server) {
        return ((AttachmentTarget) (Object) server.getOverworld()).getAttachedOrCreate(STATE);
    }

    public static BlockPos defaultOrigin() {
        return DEFAULT_ORIGIN;
    }

    /** Ouvre la dimension persistante du donjon (ou la retrouve si déjà ouverte). */
    public static ServerWorld getOrCreateDungeonWorld(MinecraftServer server, long seed) {
        ServerState state = state(server);
        ServerWorld existing = getCurrentDungeonWorld(server);
        if (existing != null) return existing;

        RuntimeWorldHandle handle = Fantasy.get(server).getOrOpenPersistentWorld(
            DUNGEON_WORLD_ID, buildConfig(server, seed));
        handle.setTickWhenEmpty(true);
        state.handle = handle;
        state.worldId = handle.getRegistryKey().getValue();
        return handle.asWorld();
    }

    /** Réouvre la dimension persistante au démarrage du serveur si un donjon était actif. */
    public static ServerWorld reopenDungeonWorld(MinecraftServer server, long seed) {
        return getOrCreateDungeonWorld(server, seed);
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
        return id.getNamespace().equals(DungeonMod.MOD_ID) && id.getPath().startsWith("dungeon");
    }

    public static Identifier getCurrentWorldId(MinecraftServer server) {
        ServerState state = state(server);
        return state.handle != null ? state.worldId : null;
    }

    /** Nettoie entités/entrées DungeonMod avant de régénérer dans l'instance persistante. */
    public static void prepareForGeneration(ServerWorld world) {
        if (world == null) return;
        MinecraftServer server = world.getServer();
        DungeonMod.removeDungeonsInWorld(world.getRegistryKey().getValue());
        for (Entity entity : world.iterateEntities()) {
            if (entity instanceof PlayerEntity) continue;
            entity.discard();
        }
        com.dungeonmod.loot.RoomRewardManager.clear(world);
        DungeonMod.clearDungeonRuntimeState();
    }

    /** Fin de run : supprime la dimension et remet le donjon à l'état inactif. */
    public static void endRun(MinecraftServer server) {
        ServerState state = state(server);
        if (state.handle != null) {
            ServerWorld world = server.getWorld(state.handle.getRegistryKey());
            if (world != null) {
                DungeonMod.removeDungeonsInWorld(world.getRegistryKey().getValue());
                state.handle.delete();
                try {
                    Fantasy.get(server).tickDeleteWorld(world);
                } catch (Exception e) {
                    DungeonMod.LOGGER.warn("[DungeonWorld] Suppression immédiate impossible: {}", e.getMessage());
                }
            }
            state.handle = null;
            state.worldId = null;
        }
        DungeonMod.removeDungeonsInWorld(DUNGEON_WORLD_ID);
        DungeonMod.clearDungeonRuntimeState();
        DungeonPlacer.clearActiveDungeonState();
        DungeonPlacer.saveToDisk(server);
    }

    public static void close(MinecraftServer server) {
        ServerState state = state(server);
        if (state.handle == null) return;
        ServerWorld world = server.getWorld(state.handle.getRegistryKey());
        if (world != null) {
            DungeonMod.removeDungeonsInWorld(world.getRegistryKey().getValue());
            state.handle.delete();
        }
        state.handle = null;
        state.worldId = null;
    }

    private static RuntimeWorldConfig buildConfig(MinecraftServer server, long seed) {
        return new RuntimeWorldConfig()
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
    }
}
