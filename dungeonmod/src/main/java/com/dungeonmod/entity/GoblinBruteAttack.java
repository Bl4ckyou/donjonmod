package com.dungeonmod.entity;

import software.bernie.geckolib.animation.RawAnimation;

/**
 * Animations des miniboss gobelins (Grand Gobelin et Roi Gobelin).
 * Les timings (durée + tick d'impact) correspondent aux animations Blockbench
 * exportées dans goblin_big/goblin_king.animation.json.
 */
public enum GoblinBruteAttack {
    IDLE("idle", true, 0, 0),
    WALK("walk", true, 0, 0),
    ROAR("roar", false, 30, 9),
    SMASH("smash", false, 28, 14),
    SLAM("slam", false, 36, 17),
    STOMP("stomp", false, 21, 10),
    SUMMON("summon", false, 28, 14),
    THRONE_RISE("throne_rise", false, 60, 48),
    DEATH("death", false, 20, 20);

    private final String anim;
    private final boolean loop;
    private final int durationTicks;
    private final int impactTick;

    GoblinBruteAttack(String anim, boolean loop, int durationTicks, int impactTick) {
        this.anim = anim;
        this.loop = loop;
        this.durationTicks = durationTicks;
        this.impactTick = impactTick;
    }

    public String anim() { return anim; }
    public boolean loop() { return loop; }
    public int durationTicks() { return durationTicks; }
    public int impactTick() { return impactTick; }

    public RawAnimation raw() {
        return loop ? RawAnimation.begin().thenLoop(anim) : RawAnimation.begin().thenPlay(anim);
    }

    public int code() {
        return switch (this) {
            case ROAR -> 1;
            case SMASH -> 2;
            case SLAM -> 3;
            case STOMP -> 4;
            case SUMMON -> 5;
            case THRONE_RISE -> 6;
            default -> 0;
        };
    }

    public static GoblinBruteAttack fromCode(int code) {
        return switch (code) {
            case 1 -> ROAR;
            case 2 -> SMASH;
            case 3 -> SLAM;
            case 4 -> STOMP;
            case 5 -> SUMMON;
            case 6 -> THRONE_RISE;
            default -> null;
        };
    }
}
