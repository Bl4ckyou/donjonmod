package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossAnimation;

/** Attaques, postures et cinématiques de l'Araignée de l'Intendant. */
public enum AraigneeAttack implements BossAnimation {
    IDLE   ("idle",    AnimType.LOOP, 0),
    WALK   ("walk",    AnimType.LOOP, 0),
    DESCEND("descend", AnimType.LOOP, 0),
    BITE   ("bite",    AnimType.PLAY, 16),
    POUNCE ("pounce",  AnimType.PLAY, 18),
    WEB    ("web",     AnimType.PLAY, 20),
    SPAWN  ("spawn",   AnimType.PLAY, 24),
    RAGE   ("rage",    AnimType.PLAY, 26),
    DEATH  ("death",   AnimType.PLAY, 32);

    private final String name;
    private final AnimType type;
    private final int durationTicks;

    AraigneeAttack(String name, AnimType type, int durationTicks) {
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
            case BITE -> 1;
            case POUNCE -> 2;
            case WEB -> 3;
            case SPAWN -> 4;
            case RAGE -> 5;
            default -> 0;
        };
    }

    public static AraigneeAttack fromCode(int code) {
        return switch (code) {
            case 1 -> BITE;
            case 2 -> POUNCE;
            case 3 -> WEB;
            case 4 -> SPAWN;
            case 5 -> RAGE;
            default -> null;
        };
    }
}
