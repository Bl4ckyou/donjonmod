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
            new String[]{"idle", "walk", "roar", "smash", "slam", "stomp", "death"}),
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
        assertTrue(com.dungeonmod.entity.GoblinMinibossEntity.GRAND_GOBELIN_MAX_HEALTH == 50.0);
        assertTrue(com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SMASH_DAMAGE <= 2.0f);
        assertTrue(com.dungeonmod.entity.GoblinMinibossEntity.GRAND_SLAM_DAMAGE <= 2.0f);
        assertTrue(com.dungeonmod.entity.GoblinMinibossEntity.GRAND_STOMP_DAMAGE <= 2.0f);
    }
}
