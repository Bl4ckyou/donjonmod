package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.BarmanEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.OgreEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Musique d'ambiance côté client (flux OGG, catégorie MUSIC) adaptée à la zone :
 * lobby/taverne, exploration, grotte sombre et combat de boss.
 */
public final class MusicController {
    private MusicController() {}

    private enum Zone { LOBBY, EXPLORATION, DARK, BOSS }

    private static final Map<Zone, List<Identifier>> PLAYLISTS = new EnumMap<>(Zone.class);
    static {
        PLAYLISTS.put(Zone.LOBBY, List.of(
            track("tavern_teller"), track("tavern_village"), track("tavern_luth")));
        PLAYLISTS.put(Zone.EXPLORATION, List.of(
            track("explore_sovereign"), track("explore_lost_time"), track("explore_deeper")));
        PLAYLISTS.put(Zone.DARK, List.of(
            track("dark_ossuary_begin"), track("dark_ossuary_rest"), track("dark_shadowlands")));
        PLAYLISTS.put(Zone.BOSS, List.of(
            track("boss_clash"), track("boss_volatile"), track("boss_descent")));
    }

    private static final int ZONE_CHECK_INTERVAL = 10;
    private static final int ZONE_CONFIRM_CHECKS = 12; // ~6 s pour éviter les changements trop fréquents
    private static final int BOSS_CONFIRM_CHECKS = 2;  // entrée en combat plus réactive
    private static final int INITIAL_DELAY = 40;
    private static final int BETWEEN_TRACKS_DELAY = 100;
    private static final double BOSS_RANGE = 40.0;

    private static final Map<Zone, List<Identifier>> ORDER = new EnumMap<>(Zone.class);
    private static final Map<Zone, Integer> CURSOR = new EnumMap<>(Zone.class);
    private static final Random RNG = new Random();

    private static SoundInstance current;
    private static Zone currentZone;
    private static Zone candidateZone;
    private static int candidateChecks;
    private static int delayTicks;
    private static int tickCounter;

    private static Identifier track(String name) {
        return Identifier.of(DungeonMod.MOD_ID, "music." + name);
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            stop();
            return;
        }

        boolean checkZone = (tickCounter++ % ZONE_CHECK_INTERVAL) == 0;
        if (checkZone) {
            Zone zone = detectZone(client);
            if (zone == currentZone) {
                candidateZone = null;
                candidateChecks = 0;
            } else if (zone == candidateZone) {
                candidateChecks++;
                int needed = zone == Zone.BOSS ? BOSS_CONFIRM_CHECKS : ZONE_CONFIRM_CHECKS;
                if (candidateChecks >= needed) {
                    boolean wasNull = currentZone == null;
                    stopSound(client);
                    currentZone = zone;
                    candidateZone = null;
                    candidateChecks = 0;
                    delayTicks = wasNull ? INITIAL_DELAY : 20;
                }
            } else {
                candidateZone = zone;
                candidateChecks = 1;
                if (currentZone == null) {
                    // Première détection à la connexion : on démarre tout de suite.
                    stopSound(client);
                    currentZone = zone;
                    candidateZone = null;
                    candidateChecks = 0;
                    delayTicks = INITIAL_DELAY;
                }
            }
        }

        if (current != null && !client.getSoundManager().isPlaying(current)) {
            current = null;
            delayTicks = BETWEEN_TRACKS_DELAY;
        }

        if (current == null) {
            if (delayTicks > 0) {
                delayTicks--;
                return;
            }
            if (currentZone != null) playNext(client, currentZone);
        }
    }

    private static Zone detectZone(MinecraftClient client) {
        Identifier dim = client.world.getRegistryKey().getValue();
        boolean inDungeon = DungeonMod.MOD_ID.equals(dim.getNamespace()) && dim.getPath().startsWith("dungeon");
        if (!inDungeon) return Zone.LOBBY;

        var player = client.player;
        boolean nearTavern = false;
        boolean nearBoss = false;
        for (Entity e : client.world.getEntities()) {
            if (!e.isAlive()) continue;
            double distSq = e.squaredDistanceTo(player);
            if (e instanceof BarmanEntity && distSq < 16.0 * 16.0) {
                nearTavern = true;
                break;
            }
            if ((e instanceof OgreEntity || e instanceof GoblinMinibossEntity)
                && distSq < BOSS_RANGE * BOSS_RANGE) {
                nearBoss = true;
            }
        }
        if (nearBoss) return Zone.BOSS;
        if (nearTavern) return Zone.LOBBY;

        int light = client.world.getLightLevel(player.getBlockPos());
        return light <= 4 ? Zone.DARK : Zone.EXPLORATION;
    }

    private static void playNext(MinecraftClient client, Zone zone) {
        List<Identifier> order = ORDER.computeIfAbsent(zone, z -> {
            List<Identifier> copy = new ArrayList<>(PLAYLISTS.get(z));
            Collections.shuffle(copy, RNG);
            return copy;
        });
        int index = CURSOR.getOrDefault(zone, 0);
        if (index >= order.size()) {
            Collections.shuffle(order, RNG);
            index = 0;
        }
        CURSOR.put(zone, index + 1);

        SoundEvent event = SoundEvent.of(order.get(index));
        current = PositionedSoundInstance.music(event);
        client.getSoundManager().play(current);
    }

    private static void stopSound(MinecraftClient client) {
        if (current != null) {
            client.getSoundManager().stop(current);
            current = null;
        }
    }

    public static void stop() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) stopSound(client);
        current = null;
        currentZone = null;
        candidateZone = null;
        candidateChecks = 0;
        delayTicks = 0;
        tickCounter = 0;
    }
}
