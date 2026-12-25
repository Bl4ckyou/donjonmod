package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;

import java.util.Collection;
import java.util.UUID;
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

    /** Téléporte un joueur au spawn/lobby de l'overworld et nettoie son ancre de donjon. */
    public static void teleportPlayerToLobby(ServerPlayerEntity player) {
        if (player == null || player.getServer() == null) return;
        ServerWorld overworld = player.getServer().getOverworld();
        BlockPos spawn = overworld.getSpawnPos();
        float angle = overworld.getSpawnAngle();
        player.teleportTo(new TeleportTarget(overworld,
            new Vec3d(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5),
            Vec3d.ZERO, angle, 0.0f, TeleportTarget.NO_OP));
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        state.anchorSpawn = null;
        player.setSpawnPoint(RegistryKey.of(RegistryKeys.WORLD, overworld.getRegistryKey().getValue()),
            spawn, angle, true, false);
        player.sendMessage(Text.literal("§7Retour au lobby."), false);
    }

    /**
     * Avant une nouvelle génération : vide l'ancien donjon et tous les joueurs
     * qui s'y trouvent (surtout utile en multi), puis supprime la dimension.
     */
    public static void resetForNewGeneration(MinecraftServer server) {
        ServerWorld current = getCurrentDungeonWorld(server);
        if (current != null) {
            for (ServerPlayerEntity player : new java.util.ArrayList<>(current.getPlayers())) {
                teleportPlayerToLobby(player);
            }
        }
        if (state(server).handle != null || DungeonPlacer.hasGeneratedDungeon()) {
            endRun(server);
        }
    }

    /** Fin de run : supprime la dimension et remet le donjon à l'état inactif. */
    public static void endRun(MinecraftServer server) {
        ServerState state = state(server);
        if (state.handle != null) {
            ServerWorld world = server.getWorld(state.handle.getRegistryKey());
            if (world != null) {
                // En multi, ne pas laisser les autres joueurs dans un monde supprimé.
                for (ServerPlayerEntity player : new java.util.ArrayList<>(world.getPlayers())) {
                    teleportPlayerToLobby(player);
                }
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

    /** Applique les règles de jeu du donjon (monde déjà créé). */
    public static void applyDungeonRules(ServerWorld world) {
        GameRules rules = world.getGameRules();
        rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
        rules.get(GameRules.DO_MOB_LOOT).set(false, null);
        rules.get(GameRules.DO_TILE_DROPS).set(false, null);
        rules.get(GameRules.DO_ENTITY_DROPS).set(false, null);
        rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
        rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
        rules.get(GameRules.DO_INSOMNIA).set(false, null);
        rules.get(GameRules.DO_MOB_GRIEFING).set(false, null);
        rules.get(GameRules.DO_FIRE_TICK).set(false, null);
        rules.get(GameRules.DO_VINES_SPREAD).set(false, null);
        rules.get(GameRules.DROWNING_DAMAGE).set(false, null);
        rules.get(GameRules.FALL_DAMAGE).set(true, null);
        rules.get(GameRules.FIRE_DAMAGE).set(true, null);
        rules.get(GameRules.FREEZE_DAMAGE).set(false, null);
        rules.get(GameRules.KEEP_INVENTORY).set(false, null);
        rules.get(GameRules.NATURAL_REGENERATION).set(false, null);
        rules.get(GameRules.DISABLE_RAIDS).set(true, null);
        rules.get(GameRules.DO_PATROL_SPAWNING).set(false, null);
        rules.get(GameRules.DO_TRADER_SPAWNING).set(false, null);
        rules.get(GameRules.DO_WARDEN_SPAWNING).set(false, null);
        world.setTimeOfDay(18000);
        world.setWeather(0, 0, false, false);
    }

    /** Prépare un joueur qui entre dans un donjon (PV max 10, vie pleine, PV normaux mémorisés). */
    public static void resetPlayerForDungeon(ServerPlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        var maxHealth = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            if (state.dungeonSavedMaxHealth == null) state.dungeonSavedMaxHealth = maxHealth.getBaseValue();
            maxHealth.setBaseValue(10.0);
        }
        player.setHealth(10.0f);
    }

    /** Téléporte un joueur au point de départ du donjon courant. */
    public static void teleportToDeparture(ServerPlayerEntity player, ServerWorld world) {
        double x = DungeonPlacer.getLastDepartX() + 0.5;
        double z = DungeonPlacer.getLastDepartZ() + 0.5;
        player.teleportTo(new TeleportTarget(world,
            new Vec3d(x, DungeonPlacer.getLastOriginY() + 4.0, z),
            Vec3d.ZERO, 0.0f, 0.0f, TeleportTarget.NO_OP));
        // Le point de respawn du donjon est la salle départ (et non le lobby).
        BlockPos spawn = com.dungeonmod.DungeonMod.lastDepartPos;
        if (spawn == null) {
            spawn = new BlockPos((int) Math.floor(x), DungeonPlacer.getLastOriginY() + 4, (int) Math.floor(z));
        }
        player.setSpawnPoint(RegistryKey.of(RegistryKeys.WORLD, world.getRegistryKey().getValue()),
            spawn, 0.0f, true, false);
    }

    /** Prépare un joueur qui repart dans un nouveau donjon après la fin de la run précédente. */
    public static void enterFreshDungeonStart(ServerPlayerEntity player, ServerWorld world, double savedNormalMax) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        state.anchorSpawn = null;
        state.dungeonSavedMaxHealth = savedNormalMax;
        state.tetralameSavedHealth = null;
        state.inDungeon = true;
        var attr = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null) attr.setBaseValue(10.0);
        player.setHealth(10.0f);
        teleportToDeparture(player, world);
    }

    /**
     * Crée une nouvelle instance et y génère un donjon neuf (graine aléatoire).
     * L'appelant doit avoir supprimé l'ancienne instance (ou utiliser
     * {@link #startNewDungeonForPlayers} qui s'en occupe).
     */
    public static ServerWorld createFreshDungeon(MinecraftServer server, int maxRooms) {
        ServerWorld world = getOrCreateDungeonWorld(server, 0);
        BlockPos origin = defaultOrigin();
        if (!DungeonPlacer.generateRandomCave(world, origin, maxRooms, 0)) return null;
        applyDungeonRules(world);
        return world;
    }

    /**
     * Fin de run (ex. tout le monde est mort dans le donjon) : supprime
     * l'ancienne instance et génère un nouveau donjon (nouvelle graine).
     * Les joueurs restent au lobby (ils n'y sont pas téléportés).
     */
    public static boolean createFreshDungeonForNextRun(MinecraftServer server, int maxRooms) {
        resetForNewGeneration(server);
        return createFreshDungeon(server, maxRooms) != null;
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
