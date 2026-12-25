package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossRoom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BossLogicTest {

    @Test
    void bossRoomStrictContainsAndNegativeCoords() {
        BossRoom r = new BossRoom(-30, -21, -40, -31, 90f);
        assertTrue(r.isDefined(), "une salle aux coordonnées négatives doit être définie");
        assertEquals(-25, r.centerX());
        assertEquals(-35, r.centerZ());
        assertTrue(r.contains(-30, -40));
        assertTrue(r.contains(-22, -32)); // max exclusif : -21/-31 sont le mur/le couloir
        assertFalse(r.contains(-31, -40), "pas de marge dans le couloir à l'ouest");
        assertFalse(r.contains(-21, -40), "la borne max est exclusive");
        assertFalse(r.contains(-20, -40), "pas de marge dans le couloir à l'est");
        assertFalse(r.contains(-30, -41), "pas de marge dans le couloir au nord");
        assertFalse(r.contains(-30, -31), "la borne max est exclusive");
        assertFalse(r.contains(-30, -30), "pas de marge dans le couloir au sud");
        assertFalse(new BossRoom(0, 0, 0, 0, 0f).isDefined());
    }


    @Test
    void bossAndMinibossStatsMatchDesign() {
        assertEquals(200.0, OgreEntity.MAX_HEALTH, 1e-6, "Cyclope : 200 PV");
        assertEquals(450.0, GoblinKingEntity.MAX_HEALTH, 1e-6, "Roi Gobelin : 450 PV");
        assertEquals(300.0, MinotaurEntity.MAX_HEALTH, 1e-6, "Minotaure : 300 PV");
        assertEquals(7.0f, CyclopsCombat.STONE_DAMAGE, 1e-6f);

        assertTrue(CyclopsCombat.CLAP_DAMAGE >= 3.0f && CyclopsCombat.CLAP_DAMAGE <= 7.0f);
        assertTrue(CyclopsCombat.CHARGE_DAMAGE >= 3.0f && CyclopsCombat.CHARGE_DAMAGE <= 7.0f);
        assertTrue(CyclopsCombat.HEADBUTT_DAMAGE >= 3.0f && CyclopsCombat.HEADBUTT_DAMAGE <= 7.0f);
        assertTrue(CyclopsCombat.STONE_DAMAGE >= 3.0f && CyclopsCombat.STONE_DAMAGE <= 7.0f);

        for (float dmg : new float[]{MinotaurCombat.GORE_DAMAGE, MinotaurCombat.CLEAVE_DAMAGE,
                MinotaurCombat.STOMP_DAMAGE, MinotaurCombat.WHIRL_PULSE_DAMAGE,
                MinotaurCombat.WHIRL_FINAL_DAMAGE, MinotaurCombat.BELLOW_DAMAGE}) {
            assertTrue(dmg >= 4.0f && dmg <= 7.0f, "Minotaure : 2 à 3,5 cœurs");
        }
        for (float dmg : new float[]{GoblinKingEntity.SMASH_DAMAGE, GoblinKingEntity.SLAM_DAMAGE,
                GoblinKingEntity.STOMP_DAMAGE}) {
            assertTrue(dmg >= 4.0f && dmg <= 10.0f, "Roi Gobelin : 2 à 5 cœurs");
        }
    }

    @Test
    void cyclopsAttacksRoundTrip() {
        for (CyclopsAttack a : new CyclopsAttack[]{
                CyclopsAttack.LANCER, CyclopsAttack.CLAP, CyclopsAttack.HEADBUTT,
                CyclopsAttack.EYE_HIDDEN, CyclopsAttack.CHARGE}) {
            int code = a.code();
            assertTrue(code >= 1 && code <= 5, a.name());
            assertSame(a, CyclopsAttack.fromCode(code));
        }
        assertNull(CyclopsAttack.fromCode(0));
        assertNull(CyclopsAttack.fromCode(6));
        assertNull(CyclopsAttack.fromCode(-1));
        assertEquals(0, CyclopsAttack.IDLE.code());
        assertEquals(0, CyclopsAttack.DEAD.code());
    }

    @Test
    void cyclopsIsSlowedBy1_25() {
        assertEquals(1.25f, OgreEntity.SPEED_SCALE);
        assertEquals(0.8f, OgreEntity.ANIM_SPEED, 1e-6f);
        assertEquals(23, CyclopsCombat.S(18));
        assertEquals(38, CyclopsCombat.S(30));
        assertEquals(28, CyclopsCombat.S(22));
        assertEquals(55, CyclopsCombat.S(44));
        assertEquals(29, CyclopsCombat.S(23));
        assertEquals(50, CyclopsCombat.S(40));
        assertEquals(44, CyclopsCombat.S(35));
        assertEquals(250, CyclopsCombat.S(200));
        assertEquals(10, CyclopsCombat.S(8));
    }

    @Test
    void minotaurAttacksRoundTrip() {
        for (MinotaurAttack a : MinotaurAttack.values()) {
            int code = a.code();
            if (code == 0) continue;
            assertSame(a, MinotaurAttack.fromCode(code), a.name());
        }
        assertNull(MinotaurAttack.fromCode(0));
        assertNull(MinotaurAttack.fromCode(99));
    }
}
