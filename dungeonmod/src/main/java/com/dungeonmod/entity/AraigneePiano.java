package com.dungeonmod.entity;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Partition du piano de la salle de l'Intendant : une valse lente en ré mineur
 * (16 mesures à 3/4) que l'Araignée joue elle-même pour attirer les intrus.
 *
 * <p>La même mélodie est reprise par les trois paliers orchestraux
 * {@code boss_araignee_1/2/3.ogg} pendant le combat. En approche, le piano
 * s'entend de loin (notes éparses, douces) et se remplit à mesure que le
 * joueur s'approche : d'abord les temps forts, puis la mélodie complète, la
 * basse et enfin les arpèges.</p>
 */
public final class AraigneePiano {
    private AraigneePiano() {}

    /** Une croche = 6 ticks (≈ 100 BPM pour le note-block, proche des 76 BPM de la piste). */
    public static final int EIGHTH_TICKS = 6;
    public static final int STEPS_PER_BAR = 6;
    public static final int BARS = 16;
    public static final int TOTAL_STEPS = BARS * STEPS_PER_BAR;

    /** Mélodie : {croche, note MIDI} (identique à generer_musique_araignee.py). */
    private static final int[][] MELODY = {
        {0, 65}, {2, 69}, {4, 74}, {6, 72},
        {9, 70}, {10, 69}, {12, 70}, {14, 74},
        {16, 77}, {18, 76}, {20, 74}, {22, 70},
        {24, 69}, {27, 67}, {28, 65}, {30, 64},
        {32, 67}, {34, 73}, {36, 74}, {40, 69},
        {42, 65}, {44, 64}, {46, 62}, {48, 74},
        {51, 72}, {52, 70}, {54, 69}, {56, 72},
        {58, 77}, {60, 67}, {62, 70}, {64, 74},
        {66, 72}, {68, 69}, {70, 65}, {72, 70},
        {74, 74}, {76, 77}, {78, 76}, {80, 74},
        {82, 70}, {84, 69}, {86, 73}, {88, 76},
        {90, 74},
    };

    /** Fondamentale de basse par mesure. */
    private static final int[] BASS = {
        50, 50, 46, 43, 50, 45, 50, 50,
        46, 41, 43, 50, 46, 43, 45, 50,
    };

    /** Arpège d'accompagnement en croches (6 notes par mesure). */
    private static final int[][] ARPEGGIO = {
        {62, 65, 69, 74, 69, 65}, {62, 65, 69, 74, 69, 65},
        {62, 65, 70, 74, 70, 65}, {58, 62, 67, 70, 67, 62},
        {62, 65, 69, 74, 69, 65}, {57, 61, 64, 69, 64, 61},
        {62, 65, 69, 74, 69, 65}, {62, 65, 69, 74, 69, 65},
        {62, 65, 70, 74, 70, 65}, {57, 60, 65, 69, 65, 60},
        {58, 62, 67, 70, 67, 62}, {62, 65, 69, 74, 69, 65},
        {62, 65, 70, 74, 70, 65}, {58, 62, 67, 70, 67, 62},
        {57, 61, 64, 69, 64, 61}, {62, 65, 69, 74, 69, 65},
    };

    /** Hauteur de note-block (0,5 à 2,0) pour une note MIDI. */
    public static float noteBlockPitch(int midi, float detune) {
        double p = Math.pow(2.0, (midi - 60) / 12.0) * detune;
        return (float) Math.max(0.5, Math.min(2.0, p));
    }

    /** Clarté d'écoute (0 au loin, 1 au piano) pour une distance en blocs. */
    public static float clarityAt(double distance) {
        double span = Math.max(1.0, AraigneeEntity.PIANO_HEAR_DISTANCE - AraigneeEntity.TRIGGER_DISTANCE);
        return (float) MathHelper.clamp(
            (AraigneeEntity.PIANO_HEAR_DISTANCE - distance) / span, 0.0, 1.0);
    }

    /**
     * Joue la croche {@code step} (0..95) pour chaque joueur qui l'entend.
     * Chaque note est envoyée localisée au piano avec un volume corrigé de la
     * distance : audible de loin sans devenir assourdissante au pupitre.
     */
    public static void playStep(ServerWorld world, Vec3d piano, int step) {
        if (world == null || piano == null) return;
        step = Math.floorMod(step, TOTAL_STEPS);
        boolean anyClose = false;
        float maxClarity = 0.0f;

        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            Vec3d ear = p.getEyePos();
            double d = Math.sqrt(ear.squaredDistanceTo(piano));
            if (d > AraigneeEntity.PIANO_HEAR_DISTANCE) continue;
            float clarity = clarityAt(d);
            if (clarity >= 0.40f) anyClose = true;
            maxClarity = Math.max(maxClarity, clarity);
            playForPlayer(p, step, clarity);
        }

        if (anyClose && step % 3 == 0) {
            double ox = (world.random.nextDouble() - 0.5) * 0.7;
            double oz = (world.random.nextDouble() - 0.5) * 0.7;
            world.spawnParticles(ParticleTypes.NOTE, piano.x + ox, piano.y + 0.4, piano.z + oz,
                1, 0.0, 0.3, 0.0, 0.0);
        }
    }

    private static void playForPlayer(ServerPlayerEntity player, int step, float clarity) {
        float detune = 0.955f + 0.045f * clarity;
        // Volume effectif voulu à l'oreille du joueur : doux de loin, plein au pupitre.
        float effective = 0.34f + 0.52f * clarity;

        int bar = step / STEPS_PER_BAR;
        int inBar = step % STEPS_PER_BAR;
        boolean beat = (inBar % 2 == 0);
        boolean strongBeat = (inBar == 0 || inBar == 4);

        for (int[] event : MELODY) {
            if (event[0] != step) continue;
            boolean present = clarity >= 0.72f
                || (clarity >= 0.38f && beat)
                || strongBeat;
            if (!present) continue;
            float pitch = noteBlockPitch(event[1], detune);
            float accent = (inBar == 0) ? 1.0f : 0.88f;
            play(player, SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), effective * accent, pitch);
        }

        if (inBar == 0 && clarity >= 0.28f) {
            float pitch = noteBlockPitch(BASS[bar], detune);
            play(player, SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), effective * 0.72f, pitch);
        }
        if (clarity >= 0.82f && inBar % 2 == 0) {
            float pitch = noteBlockPitch(ARPEGGIO[bar][inBar], detune);
            play(player, SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), effective * 0.30f, pitch);
        }
        // Une seconde voix très douce une octave au-dessus, seulement au pupitre.
        if (clarity >= 0.92f && inBar == 0) {
            float pitch = noteBlockPitch(BASS[bar] + 12, detune);
            play(player, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), effective * 0.22f, pitch);
        }
    }

    private static void play(ServerPlayerEntity player,
                             net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
        player.playSoundToPlayer(sound, SoundCategory.RECORDS, volume, pitch);
    }
}
