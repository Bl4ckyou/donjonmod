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

/** Cohérence des six squelettes (modèles, textures 256 px, animations, composition du campement, règles). */
class SkeletonAssetsTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");

    private record Model(String geo, String anim, String texture, String glow, String[] animations) {}

    private static final Model[] MODELS = {
        new Model("geo/squelette.geo.json", "animations/squelette.animation.json",
            "textures/entity/squelette.png", "textures/entity/squelette_glowmask.png",
            new String[]{"idle", "walk", "attack", "death"}),
        new Model("geo/squelette_mini.geo.json", "animations/squelette_mini.animation.json",
            "textures/entity/squelette_mini.png", "textures/entity/squelette_mini_glowmask.png",
            new String[]{"idle", "walk", "fuse", "death"}),
        new Model("geo/squelette_lieutenant.geo.json", "animations/squelette_lieutenant.animation.json",
            "textures/entity/squelette_lieutenant.png", "textures/entity/squelette_lieutenant_glowmask.png",
            new String[]{"idle", "walk", "attack", "parry", "disarm", "disarmed", "death"}),
        new Model("geo/squelette_lancier.geo.json", "animations/squelette_lancier.animation.json",
            "textures/entity/squelette_lancier.png", "textures/entity/squelette_lancier_glowmask.png",
            new String[]{"idle", "walk", "thrust", "death"}),
        new Model("geo/squelette_archer.geo.json", "animations/squelette_archer.animation.json",
            "textures/entity/squelette_archer.png", "textures/entity/squelette_archer_glowmask.png",
            new String[]{"idle", "walk", "shoot", "death"}),
        new Model("geo/squelette_general.geo.json", "animations/squelette_general.animation.json",
            "textures/entity/squelette_general.png", "textures/entity/squelette_general_glowmask.png",
            new String[]{"idle", "walk", "smash", "slam", "sweep", "death"}),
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
            Path glowPath = ASSETS.resolve(m.glow());
            assertTrue(Files.exists(glowPath), "glowmask absente : " + m.glow());
            BufferedImage glow = ImageIO.read(glowPath.toFile());
            assertNotNull(glow);
            int lit = 0;
            for (int y = 0; y < glow.getHeight(); y++) {
                for (int x = 0; x < glow.getWidth(); x++) {
                    if ((glow.getRGB(x, y) >>> 24) > 0) lit++;
                }
            }
            assertTrue(lit > 0, "glowmask vide : " + m.glow());
        }
    }

    @Test
    void skeletonModelsHaveNoVisibleCoplanarZfighting() throws IOException {
        for (Model m : MODELS) {
            JsonObject geo = parse(ASSETS.resolve(m.geo()));
            var geoObj = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            java.util.List<String> names = new java.util.ArrayList<>();
            java.util.List<double[]> boxes = new java.util.ArrayList<>();
            for (var b : geoObj.getAsJsonArray("bones")) {
                var bone = b.getAsJsonObject();
                if (!bone.has("cubes")) continue;
                for (var c : bone.getAsJsonArray("cubes")) {
                    var cube = c.getAsJsonObject();
                    var o = cube.getAsJsonArray("origin");
                    var sz = cube.getAsJsonArray("size");
                    names.add(bone.get("name").getAsString() + "/" + cube.get("name").getAsString());
                    boxes.add(new double[]{o.get(0).getAsDouble(), o.get(1).getAsDouble(), o.get(2).getAsDouble(),
                        sz.get(0).getAsDouble(), sz.get(1).getAsDouble(), sz.get(2).getAsDouble()});
                }
            }
            assertFalse(boxes.isEmpty());
            for (int a = 0; a < boxes.size(); a++) {
                double[] ba = boxes.get(a);
                for (int b = a + 1; b < boxes.size(); b++) {
                    double[] bb = boxes.get(b);
                    for (int axis = 0; axis < 3; axis++) {
                        int o1 = (axis + 1) % 3, o2 = (axis + 2) % 3;
                        double lo1 = Math.max(ba[o1], bb[o1]);
                        double hi1 = Math.min(ba[o1] + ba[o1 + 3], bb[o1] + bb[o1 + 3]);
                        double lo2 = Math.max(ba[o2], bb[o2]);
                        double hi2 = Math.min(ba[o2] + ba[o2 + 3], bb[o2] + bb[o2 + 3]);
                        if (lo1 + 1e-6 >= hi1 || lo2 + 1e-6 >= hi2) continue;
                        double aMin = ba[axis], aMax = ba[axis] + ba[axis + 3];
                        double bMin = bb[axis], bMax = bb[axis] + bb[axis + 3];
                        for (double plane : new double[]{aMin, aMax}) {
                            if (Math.abs(plane - bMin) > 1e-6 && Math.abs(plane - bMax) > 1e-6) continue;
                            boolean hidden = false;
                            for (int c = 0; c < boxes.size(); c++) {
                                if (c == a || c == b) continue;
                                double[] bc = boxes.get(c);
                                double cMin = bc[axis], cMax = bc[axis] + bc[axis + 3];
                                if (cMin < plane - 1e-6 && plane < cMax - 1e-6
                                        && bc[o1] <= lo1 + 1e-6 && bc[o1] + bc[o1 + 3] >= hi1 - 1e-6
                                        && bc[o2] <= lo2 + 1e-6 && bc[o2] + bc[o2 + 3] >= hi2 - 1e-6) {
                                    hidden = true;
                                    break;
                                }
                            }
                            assertTrue(hidden, m.geo() + " : faces coplanaires visibles entre "
                                + names.get(a) + " et " + names.get(b) + " (axe " + axis + ", plan " + plane + ")");
                        }
                    }
                }
            }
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
                if (name.contains("plume")) plume = true;
            }
        }
        assertTrue(plume, "le général porte un casque à plumet");
    }

    @Test
    void skeletonDesignConstantsMatchDesign() {
        assertEquals(6.0f, DungeonSkeletonEntity.MINI_EXPLOSION_DAMAGE, 1e-6, "explosion = 3 cœurs");
        assertEquals(3, DungeonSkeletonEntity.SHIELD_HITS_TO_DISARM);
        assertEquals(40, DungeonSkeletonEntity.DISARM_TICKS);
        var mini = DungeonSkeletonEntity.Variant.MINI;
        var normal = DungeonSkeletonEntity.Variant.NORMAL;
        var lieutenant = DungeonSkeletonEntity.Variant.LIEUTENANT;
        var spearman = DungeonSkeletonEntity.Variant.SPEARMAN;
        var archer = DungeonSkeletonEntity.Variant.ARCHER;
        var general = DungeonSkeletonEntity.Variant.GENERAL;
        assertEquals(1.0f, mini.height);
        assertEquals(3.0, mini.maxHealth, 1e-6);
        assertEquals(2.5f, normal.height);
        assertEquals(10.0, normal.maxHealth, 1e-6);
        assertEquals(2.0f, normal.attackDamage, 1e-6);
        assertEquals(2.0f, lieutenant.height);
        assertEquals(30.0, lieutenant.maxHealth, 1e-6);
        assertEquals(4.0f, lieutenant.attackDamage, 1e-6);
        assertEquals(2.0f, spearman.height);
        assertEquals(13.0, spearman.maxHealth, 1e-6);
        assertEquals(2.0f, spearman.attackDamage, 1e-6);
        assertEquals(2.5f, archer.height);
        assertEquals(10.0, archer.maxHealth, 1e-6);
        assertEquals(3.0f, archer.attackDamage, 1e-6);
        assertEquals(2.5f, general.height);
        assertEquals(150.0, general.maxHealth, 1e-6);
        assertEquals(5.0f, general.attackDamage, 1e-6);
        // Vision alignée sur les gobelins : 7 blocs au repos, 16 en poursuite (-2 blocs).
        assertEquals(7.0, com.dungeonmod.gameplay.StealthEffects.BASE_IDLE_RANGE, 1e-9);
        assertEquals(16.0, com.dungeonmod.gameplay.StealthEffects.BASE_CHASE_RANGE, 1e-9);
        for (var v : DungeonSkeletonEntity.Variant.values()) {
            assertEquals(7.0, v.followRange, 1e-9, v.id + " doit avoir la même vision de base qu'un gobelin");
        }
        var camp = com.dungeonmod.worldgen.SkeletonCampEncounter.CAMP_SPAWN_VARIANTS;
        assertEquals(7, camp.length, "campement : 1 lieutenant + 2 normaux + 2 lanciers + 2 minis");
        int lieutenants = 0, normals = 0, spearmen = 0, minis = 0;
        for (var v : camp) {
            switch (v) {
                case LIEUTENANT -> lieutenants++;
                case NORMAL -> normals++;
                case SPEARMAN -> spearmen++;
                case MINI -> minis++;
                default -> fail("variante inattendue dans le campement : " + v);
            }
        }
        assertEquals(1, lieutenants);
        assertEquals(2, normals);
        assertEquals(2, spearmen);
        assertEquals(2, minis);
        // La présentation ne montre qu'un seul représentant de chaque type.
        var present = com.dungeonmod.worldgen.SkeletonCampEncounter.CAMP_PRESENTATION_VARIANTS;
        assertEquals(4, present.length, "présentation : 1 lieutenant, 1 normal, 1 lancier, 1 mini");
        assertEquals(com.dungeonmod.entity.DungeonSkeletonEntity.Variant.LIEUTENANT, present[0]);
        assertEquals(com.dungeonmod.entity.DungeonSkeletonEntity.Variant.NORMAL, present[1]);
        assertEquals(com.dungeonmod.entity.DungeonSkeletonEntity.Variant.SPEARMAN, present[2]);
        assertEquals(com.dungeonmod.entity.DungeonSkeletonEntity.Variant.MINI, present[3]);
    }
}
