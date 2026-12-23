package com.dungeonmod.worldgen;

/** Cellule de salle positionnée relativement au point de départ du donjon. */
final class RoomCell {

    final int cx, cz, rot, corrIdx, level;
    final String typeKey;
    /** Variante ouverte d'une salle transformable (passage P5) : null sinon. */
    final String openTypeKey;
    final int openRot;
    /** Zone cartographique réelle (phase : CAVE, DUNGEON, SANCTUARY, GOBLIN, FIN). */
    final String zone;

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx) {
        this(cx, cz, typeKey, rot, corrIdx, 0, null, -1, "CAVE");
    }

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx, int level) {
        this(cx, cz, typeKey, rot, corrIdx, level, null, -1, level != 0 ? "SANCTUARY" : "CAVE");
    }

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx, int level,
             String openTypeKey, int openRot, String zone) {
        this.cx = cx; this.cz = cz; this.typeKey = typeKey; this.rot = rot;
        this.corrIdx = corrIdx; this.level = level;
        this.openTypeKey = openTypeKey; this.openRot = openRot;
        this.zone = zone != null ? zone : (level != 0 ? "SANCTUARY" : "CAVE");
    }
}
