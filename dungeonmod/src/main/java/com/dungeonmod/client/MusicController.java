package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.worldgen.DungeonZone;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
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

    enum Zone { LOBBY, EXPLORATION, DARK, GARDEN, SACRED, GOBLIN, BOSS, SPIDER, SILENT }

    private static final Map<Zone, List<Identifier>> PLAYLISTS = new EnumMap<>(Zone.class);
    static {
        PLAYLISTS.put(Zone.LOBBY, List.of(
            track("tavern_bonfire"), track("tavern_rest"), track("tavern_magic")));
        PLAYLISTS.put(Zone.EXPLORATION, List.of(
            track("explore_long_dark"), track("explore_katabasis"), track("explore_solitude")));
        PLAYLISTS.put(Zone.DARK, List.of(
            track("dark_nightfall"), track("dark_depths"), track("dark_vetur")));
        PLAYLISTS.put(Zone.GARDEN, List.of(
            track("garden_solace"), track("garden_lake"), track("garden_wildflowers")));
        PLAYLISTS.put(Zone.SACRED, List.of(
            track("sacred_organ"), track("sacred_desperation"),
            track("sacred_sanctuary"), track("sacred_dead_marshes")));
        PLAYLISTS.put(Zone.GOBLIN, List.of(
            track("goblin_dungeons"), track("goblin_loop"), track("goblin_dance")));
        PLAYLISTS.put(Zone.BOSS, List.of(
            track("boss_goliath"), track("boss_simulacra"), track("boss_thunder")));
        // Paliers orchestraux de la valse de l'Araignée (choisis dynamiquement).
        PLAYLISTS.put(Zone.SPIDER, List.of(
            track("boss_araignee_1"), track("boss_araignee_2"), track("boss_araignee_3")));
        PLAYLISTS.put(Zone.SILENT, List.of());
    }

    private static final int ZONE_CHECK_INTERVAL = 5;  // 0,25 s : on reagit vite au changement de salle
    private static final int ZONE_CONFIRM_CHECKS = 3;  // ~0,5 s de confirmation anti-clignotement
    private static final int BOSS_CONFIRM_CHECKS = 2;  // ~0,25 s pour le combat
    private static final int INITIAL_DELAY = 40;
    private static final int SILENCE_MIN_TICKS = 200; // 10 s
    private static final int SILENCE_MAX_TICKS = 500; // 25 s
    private static final int FADE_TICKS = 30; // ~1,5 s de fondu enchaîné
    private static final float FADE_STEP = 1.0f / FADE_TICKS;

    private static final Map<Identifier, String> TITLES = new java.util.HashMap<>();
    static {
        TITLES.put(track("tavern_bonfire"), "Light the Bonfire");
        TITLES.put(track("tavern_rest"), "And Then We Rest");
        TITLES.put(track("tavern_magic"), "Magic Tavern");
        TITLES.put(track("explore_long_dark"), "The Long Dark");
        TITLES.put(track("explore_katabasis"), "The Weight of Air \u2013 Katabasis I");
        TITLES.put(track("explore_solitude"), "Hiding in Solitude");
        TITLES.put(track("dark_nightfall"), "Nightfall");
        TITLES.put(track("dark_depths"), "Into the Depths");
        TITLES.put(track("dark_vetur"), "Vetur Frosti");
        TITLES.put(track("garden_solace"), "Solace");
        TITLES.put(track("garden_lake"), "Lake of Light");
        TITLES.put(track("garden_wildflowers"), "Wildflowers");
        TITLES.put(track("sacred_organ"), "Organ Gorgon");
        TITLES.put(track("sacred_desperation"), "Desperation");
        TITLES.put(track("sacred_sanctuary"), "Sanctuary");
        TITLES.put(track("sacred_dead_marshes"), "The Dead Marshes");
        TITLES.put(track("goblin_dungeons"), "Dungeons and Dragons");
        TITLES.put(track("goblin_loop"), "Tavern Loop One");
        TITLES.put(track("goblin_dance"), "Phantom's Dance");
        TITLES.put(track("boss_goliath"), "Goliath");
        TITLES.put(track("boss_simulacra"), "Simulacra");
        TITLES.put(track("boss_thunder"), "Heart of Thunder");
        TITLES.put(track("boss_araignee_1"), "La Valse de l'Intendant \u2014 I. Souvenir");
        TITLES.put(track("boss_araignee_2"), "La Valse de l'Intendant \u2014 II. Traque");
        TITLES.put(track("boss_araignee_3"), "La Valse de l'Intendant \u2014 III. Col\u00e8re");
    }

    private static final Map<Zone, List<Identifier>> ORDER = new EnumMap<>(Zone.class);
    private static final Map<Zone, Integer> CURSOR = new EnumMap<>(Zone.class);
    private static final Random RNG = new Random();

    private static final class FadingSound {
        final SoundInstance sound;
        float volume;
        FadingSound(SoundInstance sound, float volume) {
            this.sound = sound;
            this.volume = volume;
        }
    }

    private static SoundInstance current;
    private static Identifier currentId;
    private static String currentTitle;
    private static float currentVolume = 1.0f;
    private static final List<FadingSound> FADING_OUT = new ArrayList<>();
    /** Les 3 couches additives de la valse de l'Araignée, jouées en boucle et synchronisées. */
    private static final List<SoundInstance> SPIDER_STEMS = new ArrayList<>();
    private static final float[] SPIDER_VOLUME = new float[3];
    private static final float[] SPIDER_TARGET = new float[3];
    private static int spiderTier = 0;
    private static Zone currentZone;
    private static Zone candidateZone;
    private static int candidateChecks;
    private static int delayTicks;
    private static int tickCounter;
    private static boolean combatActive;
    private static DungeonZone syncedDungeonZone = DungeonZone.LOBBY;

    private static Identifier track(String name) {
        return Identifier.of(DungeonMod.MOD_ID, "music." + name);
    }

    /** Enregistre le tick + l'overlay HUD (piste en cours en haut à droite). */
    public static void init() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(MusicController::tick);
        HudLayers.registerOnTop("music", MusicController::renderHud);
    }

    static Zone getCurrentZone() {
        return currentZone;
    }

    static DungeonZone getDungeonZone() {
        return syncedDungeonZone;
    }

    /** Zone réelle du donjon (taverne, grotte, village gobelin, crypte, prison...) synchronisée par le serveur. */
    public static void setDungeonZone(DungeonZone zone) {
        syncedDungeonZone = zone != null ? zone : DungeonZone.LOBBY;
    }

    private static int nextSilenceDelay(Zone zone) {
        if (zone == Zone.BOSS || zone == Zone.SPIDER) return 0; // enchaînement direct en combat
        return SILENCE_MIN_TICKS + RNG.nextInt(SILENCE_MAX_TICKS - SILENCE_MIN_TICKS + 1);
    }

    /** Vrai quand le mod gère la musique : utilisé pour bloquer le MusicTracker vanilla. */
    public static boolean isSuppressingVanilla() {
        return currentZone != null || current != null;
    }

    /** État de combat réel synchronisé par le serveur (aggro/dégâts récents). */
    public static void setCombatActive(boolean active) {
        combatActive = active;
    }

    public static boolean isCombatActive() {
        return combatActive;
    }

    private static void renderHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || currentTitle == null) return;
        String label = "\u266a " + currentTitle;
        var renderer = client.textRenderer;
        int sw = client.getWindow().getScaledWidth();
        int textW = renderer.getWidth(label);
        int boxW = textW + 10;
        int boxH = 15;
        int x = sw - boxW - 6;
        int y = 6;
        context.fill(x, y, x + boxW, y + boxH, 0x99000000);
        context.fill(x, y, x + boxW, y + 1, 0x66FFFFFF);
        context.fill(x, y + boxH - 1, x + boxW, y + boxH, 0x66FFFFFF);
        context.drawText(renderer, label, x + 5, y + 4, 0xFFFFFFFF, true);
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
                int needed = (zone == Zone.BOSS || currentZone == Zone.BOSS
                    || zone == Zone.SPIDER || currentZone == Zone.SPIDER)
                    ? BOSS_CONFIRM_CHECKS : ZONE_CONFIRM_CHECKS;
                if (candidateChecks >= needed) {
                    boolean wasNull = currentZone == null;
                    if (!wasNull) fadeOutCurrent(client);
                    currentZone = zone;
                    candidateZone = null;
                    candidateChecks = 0;
                    // Changement de zone : le nouveau morceau demarre immediatement en
                    // fondu entre avec l'ancien (plus de silence artificiel de 1 s).
                    delayTicks = wasNull ? INITIAL_DELAY : 0;
                }
            } else {
                candidateZone = zone;
                candidateChecks = 1;
                if (currentZone == null) {
                    // Première détection à la connexion : on démarre tout de suite.
                    currentZone = zone;
                    candidateZone = null;
                    candidateChecks = 0;
                    delayTicks = INITIAL_DELAY;
                }
            }
        }

        updateFades(client);

        // Valse de l'Araignée : trois couches additives bouclées et synchronisées
        // dont on ouvre les volumes au fil du combat (plus d'instruments, plus épique).
        if (currentZone == Zone.SPIDER) {
            tickSpider(client);
            return;
        }
        if (!SPIDER_STEMS.isEmpty()) stopSpiderStems(client, false);

        if (current == null) {
            if (currentZone == Zone.SILENT) {
                delayTicks = 0;
                return;
            }
            if (delayTicks > 0) {
                delayTicks--;
                return;
            }
            if (currentZone != null) playNext(client, currentZone);
        }
    }

    /** Gère le fondu entrant de la piste courante et le fondu sortant des anciennes. */
    private static void updateFades(MinecraftClient client) {
        var soundManager = client.getSoundManager();
        if (current != null) {
            if (!soundManager.isPlaying(current)) {
                current = null;
                currentId = null;
                currentTitle = null;
                currentVolume = 1.0f;
                delayTicks = nextSilenceDelay(currentZone);
            } else if (currentVolume < 1.0f) {
                currentVolume = Math.min(1.0f, currentVolume + FADE_STEP);
                soundManager.setVolume(current, currentVolume);
            }
        }
        var it = FADING_OUT.iterator();
        while (it.hasNext()) {
            FadingSound fading = it.next();
            if (!soundManager.isPlaying(fading.sound)) {
                it.remove();
                continue;
            }
            fading.volume -= FADE_STEP;
            if (fading.volume <= 0.0f) {
                soundManager.stop(fading.sound);
                it.remove();
            } else {
                soundManager.setVolume(fading.sound, fading.volume);
            }
        }
    }

    private static Zone detectZone(MinecraftClient client) {
        // Pendant la cinématique de l'Araignée (intro, POV, défaite), sa valse reste
        // jouée en continu, même quand le boss n'existe plus côté serveur.
        if (CyclopsCutsceneClient.isSpiderScene()) return Zone.SPIDER;
        // Musique de combat uniquement quand un mob nous cible/attaques réellement.
        if (combatActive) {
            // L'Araignée de l'Intendant a sa propre valse de piano (même mélodie
            // que celle jouée au piano avant la rencontre).
            if (client.player != null && client.world != null) {
                var near = client.world.getEntitiesByClass(
                    com.dungeonmod.entity.AraigneeEntity.class,
                    client.player.getBoundingBox().expand(48.0),
                    e -> true);
                if (!near.isEmpty() || CyclopsCutsceneClient.isSpiderScene()) return Zone.SPIDER;
            }
            return Zone.BOSS;
        }

        DungeonZone dz = syncedDungeonZone;
        if (dz == DungeonZone.LOBBY) {
            Identifier dim = client.world.getRegistryKey().getValue();
            boolean inDungeon = DungeonMod.MOD_ID.equals(dim.getNamespace()) && dim.getPath().startsWith("dungeon");
            if (!inDungeon) return Zone.LOBBY;
            // En attendant la premiere synchronisation serveur dans le donjon.
            return Zone.DARK;
        }

        return switch (dz) {
            case TAVERN -> Zone.LOBBY;
            case PRISON -> Zone.DARK;
            case CHAPEL, CRYPT -> Zone.SACRED;
            case GARDEN -> Zone.GARDEN;
            case GOBLIN_VILLAGE -> Zone.GOBLIN;
            // P1/P2 : exploration ; P3 + P4 + chemin P5 : sombre.
            case CAVE -> Zone.EXPLORATION;
            case DEEP_CAVE, DUNGEON -> Zone.DARK;
            case SILENT -> Zone.SILENT;
            case LOBBY -> Zone.LOBBY;
        };
    }

    /** Palier de la valse de l'Araignée selon sa vie restante / sa phase. */
    private static int computeSpiderTier(MinecraftClient client) {
        if (client.player == null || client.world == null) return 1;
        var bosses = client.world.getEntitiesByClass(com.dungeonmod.entity.AraigneeEntity.class,
            client.player.getBoundingBox().expand(48.0), e -> true);
        boolean scene = CyclopsCutsceneClient.isSpiderScene();
        if (bosses.isEmpty()) return scene ? 3 : 1;
        com.dungeonmod.entity.AraigneeEntity boss = bosses.get(0);
        if (boss.getPhase() == com.dungeonmod.entity.boss.BossPhase.DEAD || boss.getHealth() <= 0f) return 3;
        float max = boss.getMaxHealth();
        float frac = max > 0 ? boss.getHealth() / max : 1f;
        if (frac <= 0.36f) return 3;
        if (frac <= 0.70f || boss.isPhaseTwo()) return 2;
        return 1;
    }

    private static void startSpiderStems(MinecraftClient client) {
        client.getMusicTracker().stop();
        for (int i = 1; i <= 3; i++) {
            Identifier id = track("boss_araignee_" + i);
            SoundInstance inst = new PositionedSoundInstance(id, SoundCategory.MUSIC,
                0.80f, 1.0f, SoundInstance.createRandom(), true, 0,
                SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true);
            SPIDER_STEMS.add(inst);
            SPIDER_VOLUME[i - 1] = 0.0f;
            SPIDER_TARGET[i - 1] = 0.0f;
            client.getSoundManager().play(inst);
            client.getSoundManager().setVolume(inst, 0.0f);
        }
        spiderTier = 1;
    }

    private static void tickSpider(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (SPIDER_STEMS.isEmpty()) startSpiderStems(client);
        int tier = computeSpiderTier(client);
        if (tier != spiderTier) spiderTier = tier;
        SPIDER_TARGET[0] = 0.86f;
        SPIDER_TARGET[1] = tier >= 2 ? 0.78f : 0.0f;
        SPIDER_TARGET[2] = tier >= 3 ? 0.82f : 0.0f;
        var sm = client.getSoundManager();
        for (int i = 0; i < 3; i++) {
            float cur = SPIDER_VOLUME[i];
            float tgt = SPIDER_TARGET[i];
            if (cur < tgt) cur = Math.min(tgt, cur + 0.032f);
            else if (cur > tgt) cur = Math.max(tgt, cur - 0.032f);
            if (cur != SPIDER_VOLUME[i]) {
                SPIDER_VOLUME[i] = cur;
                sm.setVolume(SPIDER_STEMS.get(i), cur);
            }
        }
        currentId = track("boss_araignee_" + tier);
        currentTitle = TITLES.getOrDefault(currentId, currentId.getPath());
        currentVolume = 1.0f;
    }

    private static void stopSpiderStems(MinecraftClient client, boolean fade) {
        if (SPIDER_STEMS.isEmpty()) return;
        var sm = client.getSoundManager();
        for (int i = 0; i < SPIDER_STEMS.size(); i++) {
            SoundInstance inst = SPIDER_STEMS.get(i);
            float v = SPIDER_VOLUME[i];
            if (!sm.isPlaying(inst)) continue;
            if (fade && v > 0.01f) FADING_OUT.add(new FadingSound(inst, v));
            else sm.stop(inst);
        }
        SPIDER_STEMS.clear();
        for (int i = 0; i < 3; i++) { SPIDER_VOLUME[i] = 0f; SPIDER_TARGET[i] = 0f; }
        spiderTier = 0;
    }

    private static void playNext(MinecraftClient client, Zone zone) {
        Identifier id;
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
        id = order.get(index);
        // Coupe une éventuelle musique vanilla avant de lancer la nôtre.
        client.getMusicTracker().stop();
        SoundEvent event = SoundEvent.of(id);
        current = PositionedSoundInstance.music(event);
        currentId = id;
        currentTitle = TITLES.getOrDefault(id, id.getPath());
        currentVolume = 0.0f;
        client.getSoundManager().play(current);
        client.getSoundManager().setVolume(current, 0.0f);
    }

    /** Démarre le fondu sortant de la piste courante (sans la couper brutalement). */
    private static void fadeOutCurrent(MinecraftClient client) {
        if (!SPIDER_STEMS.isEmpty()) stopSpiderStems(client, true);
        if (current != null) {
            if (client.getSoundManager().isPlaying(current) && currentVolume > 0.01f) {
                FADING_OUT.add(new FadingSound(current, currentVolume));
            } else if (client.getSoundManager().isPlaying(current)) {
                client.getSoundManager().stop(current);
            }
            current = null;
        }
        currentId = null;
        currentTitle = null;
        currentVolume = 1.0f;
    }

    private static void stopAllSounds(MinecraftClient client) {
        if (!SPIDER_STEMS.isEmpty()) stopSpiderStems(client, false);
        if (current != null) {
            client.getSoundManager().stop(current);
            current = null;
        }
        for (FadingSound fading : FADING_OUT) {
            client.getSoundManager().stop(fading.sound);
        }
        FADING_OUT.clear();
        currentTitle = null;
        currentVolume = 1.0f;
    }

    public static void stop() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) stopAllSounds(client);
        current = null;
        currentId = null;
        currentTitle = null;
        currentVolume = 1.0f;
        SPIDER_STEMS.clear();
        for (int i = 0; i < 3; i++) { SPIDER_VOLUME[i] = 0f; SPIDER_TARGET[i] = 0f; }
        spiderTier = 0;
        FADING_OUT.clear();
        combatActive = false;
        syncedDungeonZone = DungeonZone.LOBBY;
        currentZone = null;
        candidateZone = null;
        candidateChecks = 0;
        delayTicks = 0;
        tickCounter = 0;
    }
}
