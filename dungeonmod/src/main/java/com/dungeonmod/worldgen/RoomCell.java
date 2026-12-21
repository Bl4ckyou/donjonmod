package com.dungeonmod.worldgen;

/** Cellule de salle positionnée relativement au point de départ du donjon. */
final class RoomCell {

    final int cx, cz, rot, corrIdx, level;
    final String typeKey;

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx) {
        this(cx, cz, typeKey, rot, corrIdx, 0);
    }

    RoomCell(int cx, int cz, String typeKey, int rot, int corrIdx, int level) {
        this.cx = cx; this.cz = cz; this.typeKey = typeKey; this.rot = rot;
        this.corrIdx = corrIdx; this.level = level;
    }
}
