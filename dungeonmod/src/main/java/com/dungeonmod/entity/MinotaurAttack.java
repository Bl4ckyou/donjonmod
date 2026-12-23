package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossAnimation;

/** Attaques et postures du Minotaure (animations GeckoLib + timings de combat). */
public enum MinotaurAttack implements BossAnimation {
    IDLE   ("idle",    AnimType.LOOP, 0),
    WALK   ("walk",    AnimType.LOOP, 0),
    WELCOME("welcome", AnimType.PLAY, 0),
    DEAD   ("dead",    AnimType.PLAY, 0),
    GORE   ("gore",    AnimType.PLAY, 24),
    CLEAVE ("cleave",  AnimType.PLAY, 28),
    STOMP  ("stomp",   AnimType.PLAY, 24),
    BELLOW ("bellow",  AnimType.PLAY, 34);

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
            default -> 0;
        };
    }

    public static MinotaurAttack fromCode(int code) {
        return switch (code) {
            case 1 -> GORE;
            case 2 -> CLEAVE;
            case 3 -> STOMP;
            case 4 -> BELLOW;
            default -> null;
        };
    }
}
