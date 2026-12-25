package com.dungeonmod.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.dungeonmod.ModItems;
import com.dungeonmod.TestBootstrap;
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

/** Cohérence de l'Araignée de l'Intendant, de ses minis et de leur coffre. */
class AraigneeAssetsTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");

    @BeforeAll
    static void boot() {
        TestBootstrap.ensure();
        assertNotNull(AraigneeEntity.TYPE);
        assertNotNull(AraigneeMiniEntity.TYPE);
    }

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void bossModelAnimationsAndTexturesAreConsistent() throws IOException {
        Path geo = ASSETS.resolve("geo/araignee.geo.json");
        Path anim = ASSETS.resolve("animations/araignee.animation.json");
        Path tex = ASSETS.resolve("textures/entity/araignee.png");
        Path glow = ASSETS.resolve("textures/entity/araignee_glowmask.png");
        for (Path p : List.of(geo, anim, tex, glow)) assertTrue(Files.exists(p), "asset manquant : " + p);

        JsonObject model = parse(geo);
        var bones = model.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
            .getAsJsonArray("bones");
        Set<String> names = new HashSet<>();
        Set<String> cubes = new HashSet<>();
        int segments = 0, hourglass = 0, eyes = 0;
        for (var b : bones) {
            var bone = b.getAsJsonObject();
            String name = bone.get("name").getAsString();
            names.add(name);
            if (name.startsWith("leg_") && (name.endsWith("_a") || name.endsWith("_b") || name.endsWith("_c"))) {
                segments++;
            }
            if (bone.has("cubes")) {
                for (var c : bone.getAsJsonArray("cubes")) {
                    String cn = c.getAsJsonObject().get("name").getAsString();
                    cubes.add(cn);
                    if (cn.startsWith("hourglass")) hourglass++;
                    if (cn.startsWith("eye_")) eyes++;
                }
            }
        }
        assertTrue(cubes.containsAll(java.util.List.of(
            "masque_plat_a", "masque_oeil", "masque_larme", "masque_or_bord", "masque_fissure_a",
            "cle_socle", "cle_tige", "cle_anneau_g", "ruban_queue_a", "ruban_lisere",
            "fleche_tige_a", "fleche2_tige_a", "lame_eclat_a", "thorax_cicatrice_a", "abdomen_balafre",
            "fil_a_1", "fil_d_2")),
            "traces d'histoire du modèle (masque, clé de remontoir, rubans, flèches, cicatrices)");
        assertEquals(24, segments, "8 pattes en 3 segments (fémur, tibia, tarse)");
        assertTrue(names.containsAll(List.of("body", "head", "abdomen", "spinneret", "sac",
            "fang_l", "fang_r", "palp_l", "palp_r", "masque", "cle_lation",
            "fil_a", "fil_b", "fil_c", "fil_d")));
        assertTrue(hourglass >= 5, "sablier dorsal en plusieurs paliers");
        assertEquals(8, eyes, "huit yeux luisants (dont l'œil du masque)");
        for (String side : List.of("l", "r")) {
            assertTrue(names.contains("fang_" + side));
            for (String seg : List.of("a", "b", "c")) {
                for (int i = 0; i < 4; i++) assertTrue(names.contains("leg_" + side + i + "_" + seg));
            }
        }

        JsonObject anims = parse(anim).getAsJsonObject("animations");
        for (String expected : new String[]{"idle", "walk", "descend", "bite", "pounce", "web", "spawn", "rage", "death"}) {
            assertTrue(anims.has(expected), "animation manquante : " + expected);
            for (String bone : anims.getAsJsonObject(expected).getAsJsonObject("bones").keySet()) {
                assertTrue(names.contains(bone), expected + " référence un os absent : " + bone);
            }
        }
        for (AraigneeAttack atk : AraigneeAttack.values()) {
            assertTrue(anims.has(atk.getName()), "animation d'attaque absente : " + atk.getName());
        }
        assertTrue(anims.getAsJsonObject("descend").getAsJsonObject("bones").has("fil_a"),
            "le fil de soie doit être animé pendant la descente");
        assertTrue(anims.getAsJsonObject("descend").getAsJsonObject("bones").getAsJsonObject("fil_a").has("scale"));
        assertFalse(anims.getAsJsonObject("walk").getAsJsonObject("bones").getAsJsonObject("fil_a")
            .getAsJsonObject("scale").isEmpty(), "le fil doit être masqué en marche");

        BufferedImage img = ImageIO.read(tex.toFile());
        assertNotNull(img);
        assertEquals(256, img.getWidth());
        assertEquals(256, img.getHeight());
        BufferedImage g = ImageIO.read(glow.toFile());
        assertNotNull(g);
        assertEquals(256, g.getWidth());
        assertEquals(256, g.getHeight());
        int lit = 0;
        for (int y = 0; y < g.getHeight(); y++) {
            for (int x = 0; x < g.getWidth(); x++) {
                if ((g.getRGB(x, y) >>> 24) > 0) lit++;
            }
        }
        assertTrue(lit > 0, "le glowmask (yeux, sablier, venin, œufs) ne doit pas être vide");
    }

    @Test
    void miniModelAnimationsAndTexturesAreConsistent() throws IOException {
        Path geo = ASSETS.resolve("geo/araignee_mini.geo.json");
        Path anim = ASSETS.resolve("animations/araignee_mini.animation.json");
        Path tex = ASSETS.resolve("textures/entity/araignee_mini.png");
        Path glow = ASSETS.resolve("textures/entity/araignee_mini_glowmask.png");
        for (Path p : List.of(geo, anim, tex, glow)) assertTrue(Files.exists(p), "asset manquant : " + p);
        var bones = parse(geo).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
            .getAsJsonArray("bones");
        Set<String> names = new HashSet<>();
        int legs = 0;
        for (var b : bones) {
            String n = b.getAsJsonObject().get("name").getAsString();
            names.add(n);
            if (n.startsWith("leg_") && n.endsWith("_b")) legs++;
        }
        assertEquals(8, legs, "8 pattes de mini-araignée");
        JsonObject anims = parse(anim).getAsJsonObject("animations");
        for (String expected : new String[]{"idle", "walk", "attack", "death"}) {
            assertTrue(anims.has(expected), "animation mini manquante : " + expected);
            for (String bone : anims.getAsJsonObject(expected).getAsJsonObject("bones").keySet()) {
                assertTrue(names.contains(bone), expected + " référence un os absent : " + bone);
            }
        }
        BufferedImage img = ImageIO.read(tex.toFile());
        assertNotNull(img);
        assertEquals(128, img.getWidth());
        assertEquals(128, img.getHeight());
    }

    @Test
    void spiderModelsHaveNoVisibleCoplanarZfighting() throws IOException {
        for (String name : List.of("araignee", "araignee_mini")) {
            JsonObject geo = parse(ASSETS.resolve("geo/" + name + ".geo.json"));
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
                    double[] box = {o.get(0).getAsDouble(), o.get(1).getAsDouble(), o.get(2).getAsDouble(),
                        sz.get(0).getAsDouble(), sz.get(1).getAsDouble(), sz.get(2).getAsDouble()};
                    boxes.add(box);
                }
            }
            assertFalse(boxes.isEmpty());
            List<String> conflicts = new ArrayList<>();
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
                            if (!hidden) conflicts.add(name + ": " + names.get(a) + " / " + names.get(b)
                                + " axe " + axis + " plan " + plane);
                        }
                    }
                }
            }
            assertTrue(conflicts.isEmpty(), "faces coplanaires visibles : " + conflicts.subList(0,
                Math.min(6, conflicts.size())));
        }
    }

    @Test
    void designConstantsMatchRequest() {
        assertEquals(200.0, AraigneeEntity.MAX_HEALTH, 1e-9);
        // Dégâts entre 2 et 4 cœurs (4 à 8 PV).
        for (float dmg : new float[]{AraigneeCombat.BITE_DAMAGE, AraigneeCombat.POUNCE_DAMAGE,
                AraigneeCombat.WEB_DAMAGE, AraigneeCombat.RAGE_DAMAGE}) {
            assertTrue(dmg >= 4.0f && dmg <= 8.0f, "dégâts hors 2–4 cœurs : " + dmg);
        }
        assertEquals(6.0f, AraigneeCombat.BITE_DAMAGE, 1e-6);
        assertEquals(8.0f, AraigneeCombat.POUNCE_DAMAGE, 1e-6);
        assertEquals(4.0f, AraigneeCombat.WEB_DAMAGE, 1e-6);
        assertTrue(AraigneeEntity.TRIGGER_DISTANCE > 1.5 && AraigneeEntity.TRIGGER_DISTANCE < 4.0);
        assertTrue(AraigneeEntity.PIANO_HEAR_DISTANCE > AraigneeEntity.TRIGGER_DISTANCE);
        assertEquals(96, AraigneePiano.TOTAL_STEPS, "16 mesures de 6 croches (3/4)");
        assertEquals(8.0, AraigneeMiniEntity.MAX_HEALTH, 1e-9);
        assertEquals(2.0f, AraigneeMiniEntity.ATTACK_DAMAGE, 1e-6);
        assertEquals(0.92f, AraigneeEntity.TYPE.getHeight(), 1e-6);
        assertNotNull(ModItems.get("ancre"), "le coffre doit donner l'Ancre");
        assertNull(ModItems.get("croc_araignee"), "l'ancien croc ne doit plus exister");
        assertTrue(Files.exists(ASSETS.resolve("textures/block/coffre_araignee.png")));
        assertTrue(Files.exists(ASSETS.resolve("blockstates/coffre_araignee.json")));
        for (int i = 1; i <= 3; i++) {
            assertTrue(Files.exists(ASSETS.resolve("sounds/music/boss_araignee_" + i + ".ogg")),
                "palier orchestral " + i + " manquant");
        }
    }
}
