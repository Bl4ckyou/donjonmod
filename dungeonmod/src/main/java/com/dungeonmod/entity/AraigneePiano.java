package com.dungeonmod.entity;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Partition du piano de la salle de l'Intendant : une valse lente en ré mineur
 * (16 mesures à 3/4) que l'Araignée joue elle-même pour attirer les intrus.
 *
 * <p>La même mélodie est reprise par les trois paliers orchestraux
 * {@code boss_araignee_1/2/3.ogg} pendant le combat. En approche, le piano
 * devient plus net et plus complet à mesure que le joueur s'approche
 * (notes éparses et sourdes de loin, partition complète au pupitre).</p>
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

    /**
     * Joue la croche {@code step} (0..95) du piano.
     *
     * @param clarity 0 (joueur loin / notes rares et sourdes) à 1 (au piano,
     *                partition complète, basse et arpèges nets)
     */
    public static void playStep(ServerWorld world, Vec3d piano, int step, float clarity) {
        if (world == null || piano == null) return;
        step = Math.floorMod(step, TOTAL_STEPS);
        clarity = Math.max(0f, Math.min(1f, clarity));
        boolean mid = clarity >= 0.34f;
        boolean full = clarity >= 0.66f;
        float volume = 0.20f + 0.72f * clarity;
        float detune = 0.955f + 0.045f * clarity;

        for (int[] event : MELODY) {
            if (event[0] != step) continue;
            // Loin : seules les noires ; très loin : temps forts seulement.
            if (!mid && (step % 3 != 0)) continue;
            if (mid && !full && (step % 2 != 0)) continue;
            float pitch = noteBlockPitch(event[1], detune);
            world.playSound(null, piano.x, piano.y, piano.z,
                SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), SoundCategory.RECORDS, volume, pitch);
        }

        int bar = step / STEPS_PER_BAR;
        int inBar = step % STEPS_PER_BAR;
        if (inBar == 0 && clarity >= 0.48f) {
            float pitch = noteBlockPitch(BASS[bar], detune);
            world.playSound(null, piano.x, piano.y, piano.z,
                SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), SoundCategory.RECORDS, volume * 0.80f, pitch);
        }
        if (full && clarity >= 0.80f && inBar % 2 == 0) {
            float pitch = noteBlockPitch(ARPEGGIO[bar][inBar], detune);
            world.playSound(null, piano.x, piano.y, piano.z,
                SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), SoundCategory.RECORDS, volume * 0.30f, pitch);
        }
        if (clarity > 0.40f && step % 3 == 0) {
            double ox = (world.random.nextDouble() - 0.5) * 0.9;
            double oz = (world.random.nextDouble() - 0.5) * 0.9;
            world.spawnParticles(ParticleTypes.NOTE, piano.x + ox, piano.y + 0.35, piano.z + oz,
                1, 0.0, 0.35, 0.0, 0.0);
        }
    }
}
