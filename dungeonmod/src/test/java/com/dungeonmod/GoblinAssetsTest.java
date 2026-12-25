package com.dungeonmod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.*;

/** Vérifie la cohérence des modèles, animations et textures Blockbench des gobelins. */
class GoblinAssetsTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");

    private record Model(String geo, String anim, String texture, String glow, String[] animations) {}

    private static final Model[] MODELS = {
        new Model("geo/goblin.geo.json", "animations/goblin.animation.json",
            "textures/entity/goblin_1.png", null, new String[]{"idle", "walk", "attack"}),
        new Model("geo/goblin_thrower.geo.json", "animations/goblin_thrower.animation.json",
            "textures/entity/goblin_2.png", null, new String[]{"idle", "walk", "throw"}),
        new Model("geo/goblin_big.geo.json", "animations/goblin_big.animation.json",
            "textures/entity/goblin_big.png", "textures/entity/goblin_big_glowmask.png",
            new String[]{"idle", "walk", "roar", "smash", "slam", "stomp", "death"}),
        new Model("geo/goblin_king.geo.json", "animations/goblin_king.animation.json",
            "textures/entity/goblin_king.png", "textures/entity/goblin_king_glowmask.png",
            new String[]{"idle", "walk", "roar", "smash", "slam", "stomp", "death",
                "throne_sit", "throne_rise", "summon"}),
    };

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void goblinModelsAnimationsAndTexturesAreConsistent() throws IOException {
        for (Model m : MODELS) {
            Path geoPath = ASSETS.resolve(m.geo());
            Path animPath = ASSETS.resolve(m.anim());
            assertTrue(Files.exists(geoPath), "modèle absent : " + m.geo());
            assertTrue(Files.exists(animPath), "animation absente : " + m.anim());
            JsonObject geo = parse(geoPath);
            JsonObject anims = parse(animPath).getAsJsonObject("animations");
            assertNotNull(anims, "animations manquantes dans " + m.anim());

            Set<String> bones = new HashSet<>();
            var bonesArr = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
                .getAsJsonArray("bones");
            assertNotNull(bonesArr, "bones manquants dans " + m.geo());
            for (var b : bonesArr) bones.add(b.getAsJsonObject().get("name").getAsString());

            for (String expected : m.animations()) {
                assertTrue(anims.has(expected), m.anim() + " ne contient pas l'animation " + expected);
                JsonObject animBones = anims.getAsJsonObject(expected).getAsJsonObject("bones");
                for (String bone : animBones.keySet()) {
                    assertTrue(bones.contains(bone),
                        m.anim() + " (" + expected + ") référence un os absent du modèle : " + bone);
                }
            }

            Path texPath = ASSETS.resolve(m.texture());
            assertTrue(Files.exists(texPath), "texture absente : " + m.texture());
            BufferedImage img = ImageIO.read(texPath.toFile());
            assertNotNull(img, "texture illisible : " + m.texture());
            assertEquals(256, img.getWidth(), m.texture() + " doit faire 256 px de large");
            assertEquals(256, img.getHeight(), m.texture() + " doit faire 256 px de haut");

            if (m.glow() != null) {
                Path glowPath = ASSETS.resolve(m.glow());
                assertTrue(Files.exists(glowPath), "glowmask absente : " + m.glow());
                BufferedImage glow = ImageIO.read(glowPath.toFile());
                assertNotNull(glow, "glowmask illisible : " + m.glow());
                int lit = 0;
                for (int y = 0; y < glow.getHeight(); y++) {
                    for (int x = 0; x < glow.getWidth(); x++) {
                        if ((glow.getRGB(x, y) >>> 24) > 0) lit++;
                    }
                }
                assertTrue(lit > 0, "glowmask vide : " + m.glow());
            }
        }
    }

    @Test
    void goblinBruteAttackTimingsFitAnimations() {
        for (var atk : com.dungeonmod.entity.GoblinBruteAttack.values()) {
            if (atk.loop()) continue;
            assertTrue(atk.impactTick() > 0 && atk.impactTick() <= atk.durationTicks(),
                "timing d'impact invalide pour " + atk);
        }
        assertEquals(com.dungeonmod.entity.GoblinBruteAttack.SMASH,
            com.dungeonmod.entity.GoblinBruteAttack.fromCode(
                com.dungeonmod.entity.GoblinBruteAttack.SMASH.code()));
        assertNull(com.dungeonmod.entity.GoblinBruteAttack.fromCode(0));
    }

    @Test
    void grandGobelinStatsMatchDesign() {
        assertEquals(50.0, com.dungeonmod.entity.GoblinMinibossEntity.GRAND_GOBELIN_MAX_HEALTH);
        assertEquals(3.0f, com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SMASH_DAMAGE, 1e-6f);
        assertEquals(5.0f, com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SLAM_DAMAGE, 1e-6f);
        assertEquals(4.0f, com.dungeonmod.entity.GoblinMinibossEntity.GRAND_STOMP_DAMAGE, 1e-6f);
        for (float dmg : new float[]{com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SMASH_DAMAGE,
                com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SLAM_DAMAGE,
                com.dungeonmod.entity.GoblinMinibossEntity.GRAND_STOMP_DAMAGE}) {
            assertTrue(dmg >= 3.0f && dmg <= 5.0f, "Grand Gobelin : 1,5 à 2,5 cœurs");
        }
        assertEquals(4.0f, com.dungeonmod.entity.GoblinKingEntity.KING_HEIGHT,
            "le Roi Gobelin doit mesurer 4 blocs de haut");
        assertEquals(5.0, com.dungeonmod.entity.GoblinEntity.BASE_MAX_HEALTH);
        assertEquals(1.0, com.dungeonmod.entity.GoblinEntity.BASE_ATTACK_DAMAGE);
        assertEquals(4.0, com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_MAX_HEALTH);
        assertEquals(1.0, com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_ATTACK_DAMAGE);
    }

    @Test
    void m5CellsAreClassifiedIntoOnlyOnePart() {
        long[] seeds = {224237267600147L, 827324799543570426L, 519199442500868570L};
        for (long seed : seeds) {
            var res = com.dungeonmod.worldgen.DungeonGenerator.generateDungeon(seed);
            assertNotNull(res, "génération impossible pour seed " + seed);
            int m5 = 0;
            for (var e : res.labels.entrySet()) {
                if (e.getValue() != com.dungeonmod.worldgen.RoomType.MONSTER_5) continue;
                m5++;
                boolean inP1 = res.p1MonsterCells.contains(e.getKey());
                boolean inP2 = res.p2MonsterCells.contains(e.getKey());
                boolean inP2M5 = res.p2Monster5Cells.contains(e.getKey());
                assertNotEquals(inP1, inP2, "M5 doit être P1 ou P2, pas les deux (seed " + seed + ")");
                if (inP2) {
                    assertTrue(inP2M5, "M5 P2 doit être dans p2Monster5Cells (seed " + seed + ")");
                } else {
                    assertFalse(inP2M5, "M5 P1 ne doit pas être dans p2Monster5Cells (seed " + seed + ")");
                }
            }
            assertTrue(m5 >= 1, "au moins un M5 attendu (seed " + seed + ")");
        }
    }
}
