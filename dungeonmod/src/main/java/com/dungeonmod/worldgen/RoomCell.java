package com.dungeonmod.worldgen;

/** Cellule de salle positionnée relativement au point de départ du donjon. */
final class RoomCell {

    final int cx, cz, rot, corrIdx, level;
    final String typeKey;
    /** Variante ouverte d'une salle transformable (passage P5) : null sinon. */
    final String openTypeKey;
    final int openRot;

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx) {
        this(cx, cz, typeKey, rot, corrIdx, 0, null, -1);
    }

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx, int level) {
        this(cx, cz, typeKey, rot, corrIdx, level, null, -1);
    }

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx, int level,
             String openTypeKey, int openRot) {
        this.cx = cx; this.cz = cz; this.typeKey = typeKey; this.rot = rot;
        this.corrIdx = corrIdx; this.level = level;
        this.openTypeKey = openTypeKey; this.openRot = openRot;
    }
}
