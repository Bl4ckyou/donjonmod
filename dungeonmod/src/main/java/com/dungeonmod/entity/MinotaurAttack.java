package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossAnimation;

/** Attaques et postures du Minotaure (animations GeckoLib + timings de combat). */
public enum MinotaurAttack implements BossAnimation {
    IDLE   ("idle",    AnimType.LOOP, 0),
    WALK   ("walk",    AnimType.LOOP, 0),
    WELCOME("intro",   AnimType.PLAY, 80),
    DEAD   ("dead",    AnimType.PLAY, 44),
    GORE   ("gore",    AnimType.PLAY, 26),
    CLEAVE ("cleave",  AnimType.PLAY, 30),
    STOMP  ("stomp",   AnimType.PLAY, 28),
    BELLOW ("bellow",  AnimType.PLAY, 38),
    WHIRL  ("whirl",   AnimType.PLAY, 44),
    DRAW   ("draw",    AnimType.PLAY, 12),
    SHEATH ("sheath",  AnimType.PLAY, 12),
    DECOMPOSE("decompose", AnimType.PLAY, 44);

    private final String name;
    private final AnimType type;
    private final int durationTicks;

    MinotaurAttack(String name, AnimType type, int durationTicks) {
        this.name = name;
        this.type = type;
        this.durationTicks = durationTicks;
    }

    @Override public String getName() { return name; }
    @Override public AnimType getType() { return type; }
    public int durationTicks() { return durationTicks; }

    /** Code 1-based stocké dans ATTACK_STATE (0 = aucune attaque). */
    public int code() {
        return switch (this) {
            case GORE -> 1;
            case CLEAVE -> 2;
            case STOMP -> 3;
            case BELLOW -> 4;
            case WHIRL -> 5;
            case DRAW -> 6;
            case SHEATH -> 7;
            case DECOMPOSE -> 8;
            default -> 0;
        };
    }

    public static MinotaurAttack fromCode(int code) {
        return switch (code) {
            case 1 -> GORE;
            case 2 -> CLEAVE;
            case 3 -> STOMP;
            case 4 -> BELLOW;
            case 5 -> WHIRL;
            case 6 -> DRAW;
            case 7 -> SHEATH;
            case 8 -> DECOMPOSE;
            default -> null;
        };
    }
}
