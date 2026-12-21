package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.BaseNpcEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.Random;

/**
 * Bruitages d'ambiance ponctuels (gobelins au loin, gouttes d'eau, craquements,
 * vaisselle de taverne, souffles de vent/grotte) joués à volume discret et
 * positionnés autour du joueur. Complète les silences entre les musiques.
 */
public final class AmbientSoundController {
    private AmbientSoundController() {}

    private static final int MIN_DELAY = 140; // 7 s
    private static final int MAX_DELAY = 360; // 18 s
    private static final int INITIAL_DELAY = 120;
    private static final double GOBLIN_RANGE = 20.0;

    private static final Random RNG = new Random();
    private static int nextTicks = INITIAL_DELAY;

    private static final Identifier GOBLIN = ambient("goblin");
    private static final Identifier WATER_DRIP = ambient("water_drip");
    private static final Identifier CREAK = ambient("creak");
    private static final Identifier WOOD_CRACK = ambient("wood_crack");
    private static final Identifier TAVERN_DISH = ambient("tavern_dish");
    private static final Identifier TAVERN_COINS = ambient("tavern_coins");
    private static final Identifier TAVERN_BOOK = ambient("tavern_book");
    private static final Identifier WIND = ambient("wind");
    private static final Identifier CAVE = ambient("cave");
    private static final Identifier FIRE = ambient("fire");

    private static Identifier ambient(String name) {
        return Identifier.of(DungeonMod.MOD_ID, "ambient." + name);
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(AmbientSoundController::tick);
    }

    public static void reset() {
        nextTicks = INITIAL_DELAY;
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            nextTicks = INITIAL_DELAY;
            return;
        }
        if (nextTicks > 0) {
            nextTicks--;
            return;
        }
        nextTicks = MIN_DELAY + RNG.nextInt(MAX_DELAY - MIN_DELAY + 1);

        MusicController.Zone zone = MusicController.getCurrentZone();
        if (zone == null || zone == MusicController.Zone.BOSS) return;

        boolean goblinsNearby = hasGoblinsNearby(client);
        Identifier event = pickEvent(zone, goblinsNearby);
        if (event == null) return;

        var player = client.player;
        double angle = RNG.nextDouble() * Math.PI * 2.0;
        double distance = 4.0 + RNG.nextDouble() * 7.0;
        double x = player.getX() + Math.cos(angle) * distance;
        double z = player.getZ() + Math.sin(angle) * distance;
        double y = player.getY() + (RNG.nextDouble() * 4.0 - 2.0);
        float volume = 0.28f + RNG.nextFloat() * 0.22f;
        float pitch = 0.9f + RNG.nextFloat() * 0.18f;

        SoundInstance sound = new PositionedSoundInstance(
            SoundEvent.of(event), SoundCategory.AMBIENT, volume, pitch,
            SoundInstance.createRandom(), x, y, z);
        client.getSoundManager().play(sound);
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

    private static Identifier pickEvent(MusicController.Zone zone, boolean goblinsNearby) {
        return switch (zone) {
            case LOBBY -> pickWeighted(
                new Identifier[] {FIRE, TAVERN_DISH, CREAK, TAVERN_COINS, TAVERN_BOOK, WOOD_CRACK},
                new int[] {25, 25, 15, 15, 10, 10});
            case EXPLORATION -> goblinsNearby
                ? pickWeighted(
                    new Identifier[] {GOBLIN, CREAK, WOOD_CRACK, WIND, WATER_DRIP, CAVE},
                    new int[] {40, 15, 10, 15, 10, 10})
                : pickWeighted(
                    new Identifier[] {GOBLIN, CREAK, WOOD_CRACK, WIND, WATER_DRIP, CAVE},
                    new int[] {15, 20, 15, 25, 10, 15});
            case DARK -> goblinsNearby
                ? pickWeighted(
                    new Identifier[] {GOBLIN, WATER_DRIP, CAVE, CREAK, WOOD_CRACK},
                    new int[] {40, 25, 15, 10, 10})
                : pickWeighted(
                    new Identifier[] {GOBLIN, WATER_DRIP, CAVE, CREAK, WOOD_CRACK},
                    new int[] {15, 35, 25, 10, 15});
            case BOSS -> null;
        };
    }

    private static Identifier pickWeighted(Identifier[] ids, int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        int roll = RNG.nextInt(total);
        for (int i = 0; i < ids.length; i++) {
            roll -= weights[i];
            if (roll < 0) return ids[i];
        }
        return ids[0];
    }
}
