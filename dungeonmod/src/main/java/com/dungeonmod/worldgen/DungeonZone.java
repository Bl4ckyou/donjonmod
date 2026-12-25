package com.dungeonmod.worldgen;

import java.util.Locale;

/** Zones logiques du donjon, utilisées pour la musique et les bruitages d'ambiance. */
public enum DungeonZone {
    LOBBY,
    TAVERN,
    /** Grottes P1/P2 (exploration). */
    CAVE,
    /** Grottes profondes P4 et chemin secret P5 (musique sombre). */
    DEEP_CAVE,
    DUNGEON,
    GOBLIN_VILLAGE,
    CHAPEL,
    CRYPT,
    PRISON,
    GARDEN,
    /** Salle du piano de l'Intendant : silence avant que la valse ne commence. */
    SILENT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static DungeonZone fromId(String id) {
        if (id == null) return LOBBY;
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return LOBBY;
        }
    }

    /** Convertit un type de salle généré (RoomType.id) en zone d'ambiance. */
    public static DungeonZone fromRoomType(String typeKey) {
        if (typeKey == null) return CAVE;
        return switch (typeKey) {
            // Refuges : taverne, camps, boutique, bibliothèque
            case "T1", "T2", "T3", "T4",
                 "Ca1", "Ca2", "Ca3", "Ca4",
                 "Shop", "Bib1", "Bib2",
                 "CC1", "CC2", "CC3", "CC4", "Int1", "Int2" -> TAVERN;
            // Dernière salle de l'Intendant : seul le piano joue sa valse.
            case "Int3" -> SILENT;

            // Village gobelin (étage supérieur)
            case "PorteGob", "CG1", "GI2", "GI3", "GI4", "CDG",
                 "PuitG", "MarchG", "ArmG", "MG1", "MG2", "MG3", "TresorG",
                 "TroneG1", "TroneG2" -> GOBLIN_VILLAGE;

            case "Chapelle1", "Chapelle2" -> CHAPEL;
            case "Crypte1", "Crypte2" -> CRYPT;
            case "Prison", "PrisonC1", "PrisonC2", "PrisonC3", "PrisonC4" -> PRISON;
            case "Jardin", "Arbre" -> GARDEN;
            case "Temple" -> CHAPEL;
            case "Orc", "PorteDonjon" -> CAVE;

            // Donjon de pierre (P3/P4 hors village gobelin)
            case "CJ1", "CJ2", "CJ3", "IJ2", "IJ3", "IJ4", "culDJ",
                 "MJ1", "MJ2", "MJ3", "MJ4", "MJ5",
                 "Lootdj1", "Lootdj2", "Lootdj3", "PuitDJ",
                 "Statue", "Centrale",
                 "Fin1", "Fin2" -> DUNGEON;

            // Grottes (P1/P2 et salles communes)
            case "D", "porte", "porte2", "Loot1", "GardeManger",
                 "M1", "M2", "M3", "M4", "M5", "puit", "fontaine", "Ogre", "MarchandNoir",
                 "C1", "C2", "C3", "I2", "I3", "I4", "cul" -> CAVE;

            default -> CAVE;
        };
    }
}
