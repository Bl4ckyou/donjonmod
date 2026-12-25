package com.dungeonmod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.dungeonmod.entity.TerrifieurEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Cohérence du Terrifieur : modèle Blockbench, fourche, textures, animations et règles. */
class TerrifieurAssetsTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");
    private static final Path GEO = ASSETS.resolve("geo/terrifieur.geo.json");
    private static final Path ANIM = ASSETS.resolve("animations/terrifieur.animation.json");
    private static final Path TEX = ASSETS.resolve("textures/entity/terrifieur.png");
    private static final Path GLOW = ASSETS.resolve("textures/entity/terrifieur_glowmask.png");

    @BeforeAll
    static void boot() {
        TestBootstrap.ensure();
        // Force l'initialisation du registre d'entité.
        assertNotNull(TerrifieurEntity.TYPE);
    }

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void modelAnimationsAndTexturesAreConsistent() throws IOException {
        assertTrue(Files.exists(GEO), "modèle absent : " + GEO);
        assertTrue(Files.exists(ANIM), "animation absente : " + ANIM);
        assertTrue(Files.exists(TEX), "texture absente : " + TEX);
        assertTrue(Files.exists(GLOW), "glowmask absente : " + GLOW);

        JsonObject geo = parse(GEO);
        var bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
            .getAsJsonArray("bones");
        assertNotNull(bones);
        Set<String> boneNames = new HashSet<>();
        boolean hasFork = false;
        int tines = 0;
        for (var b : bones) {
            var bone = b.getAsJsonObject();
            String name = bone.get("name").getAsString();
            boneNames.add(name);
            if ("fourche".equals(name)) {
                hasFork = true;
                assertTrue(bone.has("rotation"), "la fourche doit être inclinée vers le sol");
                for (var c : bone.getAsJsonArray("cubes")) {
                    String cn = c.getAsJsonObject().get("name").getAsString();
                    if (cn.startsWith("fourche_tine_") && !cn.contains("barb")) tines++;
                }
            }
        }
        assertTrue(boneNames.contains("fourche"), "la fourche est l'élément distinctif du Terrifieur");
        assertTrue(hasFork);
        assertTrue(tines >= 3, "la fourche doit avoir au moins trois dents");

        JsonObject anims = parse(ANIM).getAsJsonObject("animations");
        for (String expected : new String[]{"idle", "fly", "drain", "death"}) {
            assertTrue(anims.has(expected), "animation manquante : " + expected);
            for (String bone : anims.getAsJsonObject(expected).getAsJsonObject("bones").keySet()) {
                assertTrue(boneNames.contains(bone), expected + " référence un os absent : " + bone);
            }
        }

        BufferedImage img = ImageIO.read(TEX.toFile());
        assertNotNull(img);
        assertEquals(256, img.getWidth());
        assertEquals(256, img.getHeight());
        BufferedImage glow = ImageIO.read(GLOW.toFile());
        assertNotNull(glow);
        assertEquals(256, glow.getWidth());
        assertEquals(256, glow.getHeight());
        int lit = 0;
        for (int y = 0; y < glow.getHeight(); y++) {
            for (int x = 0; x < glow.getWidth(); x++) {
                if ((glow.getRGB(x, y) >>> 24) > 0) lit++;
            }
        }
        assertTrue(lit > 0, "le glowmask des yeux/gemmes/runes ne doit pas être vide");
    }

    @Test
    void modelHasNoVisibleCoplanarZfighting() throws IOException {
        JsonObject geo = parse(GEO);
        var bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        List<String> names = new ArrayList<>();
        List<double[]> boxes = new ArrayList<>();
        for (var b : bones) {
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
                        assertTrue(hidden, "faces coplanaires visibles entre " + names.get(a)
                            + " et " + names.get(b) + " (axe " + axis + ", plan " + plane + ")");
                    }
                }
            }
        }
    }

    @Test
    void designConstantsMatchRequest() {
        assertEquals(300.0, TerrifieurEntity.MAX_HEALTH);
        assertEquals(5.0, TerrifieurEntity.VISION_RADIUS);
        assertEquals(1.0f, TerrifieurEntity.DRAIN_DAMAGE_PER_SECOND, 1e-6);
        assertEquals(0.5f, TerrifieurEntity.DRAIN_HEARTS_PER_SECOND, 1e-6);
        assertEquals(20, TerrifieurEntity.DRAIN_INTERVAL_TICKS);
        assertEquals(0.25, TerrifieurEntity.CORRIDOR_SPAWN_CHANCE, 1e-9);
        assertTrue(TerrifieurEntity.PLAYER_LOOK_DOT > 0.8, "le joueur doit vraiment le regarder dans les yeux");
        assertTrue(TerrifieurEntity.HUNT_SPEED > TerrifieurEntity.FLY_SPEED * 3.0,
            "le Terrifieur doit foncer très vite sur le joueur repéré");
        assertEquals(3.0, TerrifieurEntity.DRAIN_RANGE, 1e-6);
        assertEquals(2, TerrifieurEntity.DRAIN_SLOWNESS_AMPLIFIER);
        // Le modèle mesure 3,5 blocs de haut (plus grand que les squelettes de 2,5 blocs).
        assertEquals(3.5f, TerrifieurEntity.TYPE.getHeight(), 1e-6);
    }
}
