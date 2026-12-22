package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.BaseNpcEntity;
import com.dungeonmod.worldgen.DungeonZone;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Bruitages d'ambiance ponctuels joues autour du joueur : gouttes d'eau avec
 * echo, souffles de grotte, pas isoles, cailloux, grondements de roche, scenes
 * de taverne ou de village gobelin.
 *
 * Les evenements sont regroupes en PETITES SCENES coherentes (plusieurs cues
 * espaces dans le temps et positionnes dans la meme zone autour du joueur)
 * plutot que tires independamment les uns des autres.
 */
public final class AmbientSoundController {
    private AmbientSoundController() {}

    private static final int MIN_DELAY = 140; // 7 s
    private static final int MAX_DELAY = 360; // 18 s
    private static final int INITIAL_DELAY = 120;
    private static final double GOBLIN_RANGE = 20.0;

    private static final Random RNG = new Random();
    private static int nextTicks = INITIAL_DELAY;

    private static Identifier ambient(String name) {
        return Identifier.of(DungeonMod.MOD_ID, "ambient." + name);
    }

    private static final Identifier GOBLIN = ambient("goblin");
    private static final Identifier WATER_DRIP = ambient("water_drip");
    private static final Identifier DRIP_ECHO = ambient("drip_echo");
    private static final Identifier CREAK = ambient("creak");
    private static final Identifier WOOD_CRACK = ambient("wood_crack");
    private static final Identifier TAVERN_DISH = ambient("tavern_dish");
    private static final Identifier TAVERN_COINS = ambient("tavern_coins");
    private static final Identifier TAVERN_BOOK = ambient("tavern_book");
    private static final Identifier WIND = ambient("wind");
    private static final Identifier CAVE = ambient("cave");
    private static final Identifier FIRE = ambient("fire");
    private static final Identifier METAL = ambient("metal");
    private static final Identifier FOREST = ambient("forest");
    private static final Identifier STEP_STONE = ambient("step_stone");
    private static final Identifier BREATH_LOW = ambient("breath_low");
    private static final Identifier BREATH_SOFT = ambient("breath_soft");
    private static final Identifier CAVE_GROAN = ambient("cave_groan");
    private static final Identifier PEBBLE_TRICKLE = ambient("pebble_trickle");

    private static final class Cue {
        int delayTicks;
        final Identifier sound;
        final double x, y, z;
        final float volume, pitch;
        Cue(int delayTicks, Identifier sound, double x, double y, double z, float volume, float pitch) {
            this.delayTicks = delayTicks;
            this.sound = sound;
            this.x = x; this.y = y; this.z = z;
            this.volume = volume; this.pitch = pitch;
        }
    }

    private enum SceneKind {
        DRIPS, BREATH, STEPS, PEBBLES, CAVE_SETTLE, DUNGEON_ECHO, PRISON_CHAIN,
        GOBLIN_CHAT, TAVERN_ACTIVITY, SACRED, WIND, FOREST, CREAK
    }

    /** Cues en attente (triee par delai decroissant, petite file). */
    private static final List<Cue> PENDING = new ArrayList<>();

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(AmbientSoundController::tick);
    }

    public static void reset() {
        nextTicks = INITIAL_DELAY;
        PENDING.clear();
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            nextTicks = INITIAL_DELAY;
            PENDING.clear();
            return;
        }
        if (MusicController.getCurrentZone() == MusicController.Zone.BOSS) {
            PENDING.clear();
            nextTicks = INITIAL_DELAY;
            return;
        }

        playPendingCues(client);
        if (nextTicks > 0) {
            nextTicks--;
            return;
        }

        DungeonZone zone = MusicController.getDungeonZone();
        boolean goblinsNearby = hasGoblinsNearby(client);
        List<Cue> scene = pickScene(client.player, zone, goblinsNearby);
        if (scene.isEmpty()) {
            nextTicks = MIN_DELAY;
            return;
        }
        int maxDelay = 0;
        for (Cue cue : scene) {
            PENDING.add(cue);
            maxDelay = Math.max(maxDelay, cue.delayTicks);
        }
        nextTicks = maxDelay + MIN_DELAY + RNG.nextInt(MAX_DELAY - MIN_DELAY + 1);
    }

    private static void playPendingCues(MinecraftClient client) {
        if (PENDING.isEmpty()) return;
        Iterator<Cue> it = PENDING.iterator();
        while (it.hasNext()) {
            Cue cue = it.next();
            if (cue.delayTicks > 0) {
                cue.delayTicks--;
                continue;
            }
            SoundInstance sound = new PositionedSoundInstance(
                    SoundEvent.of(cue.sound), SoundCategory.AMBIENT, cue.volume, cue.pitch,
                    SoundInstance.createRandom(), cue.x, cue.y, cue.z);
            client.getSoundManager().play(sound);
            it.remove();
        }
    }

    private static boolean hasGoblinsNearby(MinecraftClient client) {
        for (Entity e : client.world.getEntities()) {
            if (e instanceof ZombieEntity && !(e instanceof BaseNpcEntity)
                    && e.isAlive() && e.squaredDistanceTo(client.player) < GOBLIN_RANGE * GOBLIN_RANGE) {
                return true;
            }
        }
        return false;
    }

    // ===================== Selection par zone =====================

    private static List<Cue> pickScene(ClientPlayerEntity player, DungeonZone zone, boolean goblinsNearby) {
        SceneKind[] kinds;
        int[] weights;
        switch (zone) {
            case LOBBY -> {
                kinds = new SceneKind[]{SceneKind.WIND, SceneKind.FOREST, SceneKind.TAVERN_ACTIVITY,
                        SceneKind.STEPS, SceneKind.CREAK, SceneKind.PEBBLES};
                weights = new int[]{26, 26, 12, 10, 14, 12};
            }
            case TAVERN -> {
                kinds = new SceneKind[]{SceneKind.TAVERN_ACTIVITY, SceneKind.CREAK,
                        SceneKind.DRIPS, SceneKind.WIND};
                weights = new int[]{56, 18, 14, 12};
            }
            case CAVE -> {
                kinds = new SceneKind[]{SceneKind.DRIPS, SceneKind.BREATH, SceneKind.STEPS,
                        SceneKind.PEBBLES, SceneKind.CAVE_SETTLE, SceneKind.WIND, SceneKind.CREAK};
                weights = new int[]{24, 14, 13, 16, 12, 13, 8};
            }
            case DEEP_CAVE -> {
                kinds = new SceneKind[]{SceneKind.DRIPS, SceneKind.BREATH, SceneKind.STEPS,
                        SceneKind.PEBBLES, SceneKind.CAVE_SETTLE, SceneKind.DUNGEON_ECHO, SceneKind.WIND};
                weights = new int[]{19, 20, 10, 12, 19, 12, 8};
            }
            case DUNGEON -> {
                kinds = new SceneKind[]{SceneKind.DRIPS, SceneKind.BREATH, SceneKind.STEPS,
                        SceneKind.PEBBLES, SceneKind.CAVE_SETTLE, SceneKind.DUNGEON_ECHO,
                        SceneKind.PRISON_CHAIN};
                weights = new int[]{18, 12, 15, 8, 12, 20, 15};
            }
            case PRISON -> {
                kinds = new SceneKind[]{SceneKind.DRIPS, SceneKind.STEPS, SceneKind.PRISON_CHAIN,
                        SceneKind.BREATH, SceneKind.PEBBLES};
                weights = new int[]{24, 14, 28, 20, 14};
            }
            case CHAPEL, CRYPT -> {
                kinds = new SceneKind[]{SceneKind.DRIPS, SceneKind.BREATH, SceneKind.SACRED,
                        SceneKind.STEPS, SceneKind.PEBBLES};
                weights = new int[]{20, 16, 26, 20, 18};
            }
            case GOBLIN_VILLAGE -> {
                kinds = new SceneKind[]{SceneKind.GOBLIN_CHAT, SceneKind.TAVERN_ACTIVITY,
                        SceneKind.STEPS, SceneKind.CREAK, SceneKind.DRIPS};
                weights = goblinsNearby ? new int[]{78, 8, 4, 4, 6} : new int[]{58, 14, 10, 10, 8};
            }
            case GARDEN -> {
                kinds = new SceneKind[]{SceneKind.WIND, SceneKind.FOREST, SceneKind.STEPS,
                        SceneKind.PEBBLES, SceneKind.DRIPS, SceneKind.BREATH};
                weights = new int[]{28, 28, 10, 12, 12, 10};
            }
            default -> {
                kinds = new SceneKind[]{SceneKind.WIND, SceneKind.DRIPS};
                weights = new int[]{50, 50};
            }
        }
        SceneKind kind = kinds[pickWeightedIndex(weights)];
        return switch (kind) {
            case DRIPS -> sceneDrips(player);
            case BREATH -> sceneBreath(player, zone == DungeonZone.DEEP_CAVE);
            case STEPS -> sceneSteps(player);
            case PEBBLES -> scenePebbles(player);
            case CAVE_SETTLE -> sceneCaveSettle(player, zone == DungeonZone.DEEP_CAVE);
            case DUNGEON_ECHO -> sceneDungeonEcho(player);
            case PRISON_CHAIN -> scenePrisonChain(player);
            case GOBLIN_CHAT -> sceneGoblinChat(player, goblinsNearby);
            case TAVERN_ACTIVITY -> sceneTavern(player);
            case SACRED -> sceneSacred(player);
            case WIND -> sceneWind(player);
            case FOREST -> sceneForest(player);
            case CREAK -> sceneCreaks(player);
        };
    }

    private static int pickWeightedIndex(int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        int roll = RNG.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) return i;
        }
        return 0;
    }

    // ===================== Construction des scenes =====================

    private static double[] pointAround(ClientPlayerEntity player, double minDist, double maxDist,
                                        double minDy, double maxDy) {
        double angle = RNG.nextDouble() * Math.PI * 2.0;
        double dist = minDist + RNG.nextDouble() * (maxDist - minDist);
        return new double[]{
                player.getX() + Math.cos(angle) * dist,
                player.getY() + minDy + RNG.nextDouble() * (maxDy - minDy),
                player.getZ() + Math.sin(angle) * dist
        };
    }

    private static double[] jitter(double[] base, double radius) {
        return new double[]{
                base[0] + (RNG.nextDouble() * 2.0 - 1.0) * radius,
                base[1] + (RNG.nextDouble() * 2.0 - 1.0) * radius * 0.4,
                base[2] + (RNG.nextDouble() * 2.0 - 1.0) * radius
        };
    }

    private static void addCue(List<Cue> cues, int delay, Identifier sound, double[] pos,
                               float volume, float pitch) {
        cues.add(new Cue(delay, sound, pos[0], pos[1], pos[2], volume, pitch));
    }

    private static List<Cue> sceneDrips(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 4.0, 8.0, 1.0, 3.0);
        int count = 2 + RNG.nextInt(3);
        int delay = 0;
        for (int i = 0; i < count; i++) {
            double[] pos = i == 0 ? anchor : jitter(anchor, 0.5);
            Identifier sound = (i == 0 || RNG.nextBoolean()) ? DRIP_ECHO : WATER_DRIP;
            float volume = i == 0 ? 0.34f : 0.17f + RNG.nextFloat() * 0.10f;
            addCue(cues, delay, sound, pos, volume, 0.92f + RNG.nextFloat() * 0.16f);
            delay += 8 + RNG.nextInt(11);
        }
        return cues;
    }

    private static List<Cue> sceneBreath(ClientPlayerEntity player, boolean deep) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 5.0, 10.0, 0.0, 2.5);
        Identifier sound = deep ? BREATH_LOW : BREATH_SOFT;
        addCue(cues, 0, sound, anchor, 0.34f + RNG.nextFloat() * 0.10f, 0.90f + RNG.nextFloat() * 0.12f);
        if (RNG.nextFloat() < 0.55f) {
            addCue(cues, 28 + RNG.nextInt(18), sound, jitter(anchor, 0.4),
                    0.22f + RNG.nextFloat() * 0.08f, 0.86f + RNG.nextFloat() * 0.10f);
        }
        return cues;
    }

    private static List<Cue> sceneSteps(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double angle = RNG.nextDouble() * Math.PI * 2.0;
        double dist = 6.5 + RNG.nextDouble() * 3.5;
        double sx = player.getX() + Math.cos(angle) * dist;
        double sy = player.getY() + 0.2;
        double sz = player.getZ() + Math.sin(angle) * dist;
        double heading = angle + Math.PI * 2.0 * (RNG.nextBoolean() ? 0.25 : -0.25);
        double dx = Math.cos(heading), dz = Math.sin(heading);
        int steps = 3 + RNG.nextInt(3);
        int delay = 0;
        for (int i = 0; i < steps; i++) {
            double[] pos = new double[]{
                    sx + dx * i * 1.05,
                    sy + RNG.nextDouble() * 0.3,
                    sz + dz * i * 1.05
            };
            float volume = (0.34f + RNG.nextFloat() * 0.10f) * (1.0f - i * 0.06f);
            addCue(cues, delay, STEP_STONE, pos, volume, 0.86f + RNG.nextFloat() * 0.16f);
            delay += 10 + RNG.nextInt(5);
        }
        return cues;
    }

    private static List<Cue> scenePebbles(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 5.0, 8.0, 0.0, 1.5);
        addCue(cues, 0, PEBBLE_TRICKLE, anchor, 0.36f + RNG.nextFloat() * 0.10f, 0.88f + RNG.nextFloat() * 0.16f);
        if (RNG.nextBoolean()) {
            addCue(cues, 18 + RNG.nextInt(14), DRIP_ECHO, jitter(anchor, 0.8),
                    0.20f + RNG.nextFloat() * 0.08f, 0.95f + RNG.nextFloat() * 0.10f);
        }
        return cues;
    }

    private static List<Cue> sceneCaveSettle(ClientPlayerEntity player, boolean deep) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 8.0, 12.0, 0.0, 2.0);
        addCue(cues, 0, CAVE_GROAN, anchor, deep ? 0.46f : 0.38f + RNG.nextFloat() * 0.08f,
                0.88f + RNG.nextFloat() * 0.12f);
        addCue(cues, 16 + RNG.nextInt(12), PEBBLE_TRICKLE, jitter(anchor, 1.4),
                0.30f + RNG.nextFloat() * 0.08f, 0.86f + RNG.nextFloat() * 0.18f);
        addCue(cues, 34 + RNG.nextInt(14), BREATH_LOW, jitter(anchor, 0.8),
                0.24f + RNG.nextFloat() * 0.08f, 0.82f + RNG.nextFloat() * 0.10f);
        return cues;
    }

    private static List<Cue> sceneDungeonEcho(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 7.0, 11.0, 0.0, 2.0);
        addCue(cues, 0, CREAK, anchor, 0.28f + RNG.nextFloat() * 0.08f, 0.88f + RNG.nextFloat() * 0.12f);
        addCue(cues, 8 + RNG.nextInt(10), METAL, jitter(anchor, 0.5),
                0.24f + RNG.nextFloat() * 0.08f, 0.90f + RNG.nextFloat() * 0.14f);
        int steps = 2 + RNG.nextInt(2);
        int delay = 26 + RNG.nextInt(10);
        for (int i = 0; i < steps; i++) {
            double[] pos = new double[]{anchor[0] + i * 0.9, anchor[1], anchor[2] + i * 0.35};
            addCue(cues, delay, STEP_STONE, pos, 0.30f + RNG.nextFloat() * 0.08f,
                    0.84f + RNG.nextFloat() * 0.12f);
            delay += 12 + RNG.nextInt(5);
        }
        return cues;
    }

    private static List<Cue> scenePrisonChain(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 6.0, 9.0, 0.0, 1.8);
        addCue(cues, 0, METAL, anchor, 0.32f + RNG.nextFloat() * 0.08f, 0.88f + RNG.nextFloat() * 0.12f);
        addCue(cues, 6 + RNG.nextInt(10), CREAK, jitter(anchor, 0.4),
                0.26f + RNG.nextFloat() * 0.08f, 0.82f + RNG.nextFloat() * 0.12f);
        addCue(cues, 22 + RNG.nextInt(14), DRIP_ECHO, jitter(anchor, 1.0),
                0.20f + RNG.nextFloat() * 0.08f, 0.92f + RNG.nextFloat() * 0.12f);
        return cues;
    }

    private static List<Cue> sceneGoblinChat(ClientPlayerEntity player, boolean nearby) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = nearby ? pointAround(player, 4.0, 7.0, 0.0, 2.0)
                : pointAround(player, 7.0, 12.0, 0.0, 2.0);
        int count = 2 + RNG.nextInt(3);
        int delay = 0;
        for (int i = 0; i < count; i++) {
            double[] pos = jitter(anchor, 0.6);
            float volume = (nearby ? 0.42f : 0.32f) + RNG.nextFloat() * 0.10f;
            addCue(cues, delay, GOBLIN, pos, volume, 0.82f + RNG.nextFloat() * 0.30f);
            delay += 7 + RNG.nextInt(10);
        }
        if (RNG.nextFloat() < 0.65f) {
            addCue(cues, delay + 6 + RNG.nextInt(10), RNG.nextBoolean() ? METAL : TAVERN_COINS,
                    jitter(anchor, 0.7), 0.20f + RNG.nextFloat() * 0.08f, 0.9f + RNG.nextFloat() * 0.15f);
        }
        return cues;
    }

    private static List<Cue> sceneTavern(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 3.0, 6.0, 0.0, 1.5);
        Identifier[] pool = {TAVERN_DISH, TAVERN_COINS, TAVERN_BOOK, CREAK, FIRE};
        int count = 2 + RNG.nextInt(2);
        int delay = 0;
        for (int i = 0; i < count; i++) {
            Identifier sound = pool[RNG.nextInt(pool.length)];
            addCue(cues, delay, sound, jitter(anchor, 0.8),
                    0.24f + RNG.nextFloat() * 0.10f, 0.88f + RNG.nextFloat() * 0.18f);
            delay += 10 + RNG.nextInt(15);
        }
        return cues;
    }

    private static List<Cue> sceneSacred(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 5.0, 9.0, 0.0, 2.0);
        addCue(cues, 0, BREATH_SOFT, anchor, 0.34f + RNG.nextFloat() * 0.08f, 0.86f + RNG.nextFloat() * 0.10f);
        addCue(cues, 14 + RNG.nextInt(12), DRIP_ECHO, jitter(anchor, 0.8),
                0.24f + RNG.nextFloat() * 0.08f, 0.90f + RNG.nextFloat() * 0.10f);
        addCue(cues, 36 + RNG.nextInt(16), CREAK, jitter(anchor, 0.6),
                0.20f + RNG.nextFloat() * 0.06f, 0.85f + RNG.nextFloat() * 0.10f);
        return cues;
    }

    private static List<Cue> sceneWind(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 8.0, 12.0, 0.0, 3.0);
        addCue(cues, 0, WIND, anchor, 0.24f + RNG.nextFloat() * 0.08f, 0.88f + RNG.nextFloat() * 0.12f);
        if (RNG.nextFloat() < 0.5f) {
            addCue(cues, 40 + RNG.nextInt(30), CREAK, jitter(anchor, 1.5),
                    0.18f + RNG.nextFloat() * 0.06f, 0.86f + RNG.nextFloat() * 0.12f);
        }
        return cues;
    }

    private static List<Cue> sceneForest(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 8.0, 12.0, 0.0, 3.0);
        addCue(cues, 0, FOREST, anchor, 0.26f + RNG.nextFloat() * 0.08f, 0.90f + RNG.nextFloat() * 0.10f);
        if (RNG.nextBoolean()) {
            addCue(cues, 30 + RNG.nextInt(25), WOOD_CRACK, jitter(anchor, 1.5),
                    0.18f + RNG.nextFloat() * 0.06f, 0.86f + RNG.nextFloat() * 0.12f);
        }
        return cues;
    }

    private static List<Cue> sceneCreaks(ClientPlayerEntity player) {
        List<Cue> cues = new ArrayList<>();
        double[] anchor = pointAround(player, 4.0, 8.0, 0.0, 2.0);
        addCue(cues, 0, CREAK, anchor, 0.28f + RNG.nextFloat() * 0.08f, 0.88f + RNG.nextFloat() * 0.12f);
        addCue(cues, 10 + RNG.nextInt(12), RNG.nextBoolean() ? WOOD_CRACK : CREAK,
                jitter(anchor, 0.5), 0.22f + RNG.nextFloat() * 0.08f, 0.86f + RNG.nextFloat() * 0.14f);
        return cues;
    }
}
