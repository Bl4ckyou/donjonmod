package com.dungeonmod;

import com.dungeonmod.entity.DungeonSkeletonEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Cohérence des six squelettes (modèles, textures 256 px, animations, portraits, règles). */
class SkeletonAssetsTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");

    private record Model(String geo, String anim, String texture, String[] animations) {}

    private static final Model[] MODELS = {
        new Model("geo/squelette.geo.json", "animations/squelette.animation.json",
            "textures/entity/squelette.png", new String[]{"idle", "walk", "attack", "death"}),
        new Model("geo/squelette_mini.geo.json", "animations/squelette_mini.animation.json",
            "textures/entity/squelette_mini.png", new String[]{"idle", "walk", "fuse", "death"}),
        new Model("geo/squelette_lieutenant.geo.json", "animations/squelette_lieutenant.animation.json",
            "textures/entity/squelette_lieutenant.png",
            new String[]{"idle", "walk", "attack", "parry", "disarm", "disarmed", "death"}),
        new Model("geo/squelette_lancier.geo.json", "animations/squelette_lancier.animation.json",
            "textures/entity/squelette_lancier.png", new String[]{"idle", "walk", "thrust", "death"}),
        new Model("geo/squelette_archer.geo.json", "animations/squelette_archer.animation.json",
            "textures/entity/squelette_archer.png", new String[]{"idle", "walk", "shoot", "death"}),
        new Model("geo/squelette_general.geo.json", "animations/squelette_general.animation.json",
            "textures/entity/squelette_general.png",
            new String[]{"idle", "walk", "smash", "slam", "death"}),
    };

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void skeletonModelsAnimationsAndTexturesAreConsistent() throws IOException {
        for (Model m : MODELS) {
            Path geoPath = ASSETS.resolve(m.geo());
            Path animPath = ASSETS.resolve(m.anim());
            assertTrue(Files.exists(geoPath), "modèle absent : " + m.geo());
            assertTrue(Files.exists(animPath), "animation absente : " + m.anim());
            JsonObject anims = parse(animPath).getAsJsonObject("animations");
            Set<String> bones = new HashSet<>();
            var bonesArr = parse(geoPath).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
                .getAsJsonArray("bones");
            assertNotNull(bonesArr);
            for (var b : bonesArr) bones.add(b.getAsJsonObject().get("name").getAsString());
            for (String expected : m.animations()) {
                assertTrue(anims.has(expected), m.anim() + " ne contient pas " + expected);
                for (String bone : anims.getAsJsonObject(expected).getAsJsonObject("bones").keySet()) {
                    assertTrue(bones.contains(bone), m.anim() + "/" + expected + " os absent : " + bone);
                }
            }
            Path texPath = ASSETS.resolve(m.texture());
            assertTrue(Files.exists(texPath), "texture absente : " + m.texture());
            BufferedImage img = ImageIO.read(texPath.toFile());
            assertNotNull(img);
            assertEquals(256, img.getWidth());
            assertEquals(256, img.getHeight());
        }
    }

    @Test
    void generalHasNoCrown() throws IOException {
        JsonObject geo = parse(ASSETS.resolve("geo/squelette_general.geo.json"));
        var bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        boolean plume = false;
        for (var b : bones) {
            if (!b.getAsJsonObject().has("cubes")) continue;
            for (var c : b.getAsJsonObject().getAsJsonArray("cubes")) {
                String name = c.getAsJsonObject().get("name").getAsString();
                assertFalse(name.toLowerCase().contains("crown"), "le général ne porte pas de couronne");
                if (name.contains("helm_plume")) plume = true;
            }
        }
        assertTrue(plume, "le général porte un casque à plumet");
    }

    @Test
    void skeletonDesignConstantsMatchDesign() {
        assertEquals(8.0f, DungeonSkeletonEntity.MINI_EXPLOSION_DAMAGE, 1e-6, "explosion = 4 cœurs");
        assertEquals(3, DungeonSkeletonEntity.SHIELD_HITS_TO_DISARM);
        assertEquals(40, DungeonSkeletonEntity.DISARM_TICKS);
        assertEquals(1.0f, DungeonSkeletonEntity.Variant.MINI.height);
        assertEquals(1.5f, DungeonSkeletonEntity.Variant.NORMAL.height);
        assertEquals(1.5f, DungeonSkeletonEntity.Variant.LIEUTENANT.height);
        assertEquals(2.0f, DungeonSkeletonEntity.Variant.SPEARMAN.height);
        assertEquals(2.5f, DungeonSkeletonEntity.Variant.GENERAL.height);
        // P3 est plus dur que les gobelins de base P1/P2 (10 PV, 2 dégâts)
        for (var v : DungeonSkeletonEntity.Variant.values()) {
            if (v == DungeonSkeletonEntity.Variant.MINI) continue;
            assertTrue(v.maxHealth > 10.0, v.id + " doit avoir plus de PV qu'un gobelin P1");
            assertTrue(v.attackDamage > 2.0f, v.id + " doit frapper plus fort qu'un gobelin P1");
        }
        assertEquals(3, com.dungeonmod.worldgen.SkeletonCampEncounter.CAMP_PORTRAIT_VARIANTS.length);
        for (String name : new String[]{"lieutenant", "mini", "archer"}) {
            assertTrue(Files.exists(ASSETS.resolve("textures/gui/squelette_portrait_" + name + ".png")));
        }
    }
}
