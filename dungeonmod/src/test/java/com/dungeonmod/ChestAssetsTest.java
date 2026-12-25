package com.dungeonmod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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

/** Cohérence des 4 coffres de récompense (modèles Blockbench, textures, animations, blockstates). */
class ChestAssetsTest {

    @BeforeAll
    static void boot() {
        TestBootstrap.ensure();
    }

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");
    private static final String[] CHESTS = {
        "coffre_monstre", "coffre_miniboss", "coffre_minotaure", "coffre_roi_gobelin", "coffre_araignee"
    };

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void chestModelsAnimationsAndTexturesAreConsistent() throws IOException {
        for (String name : CHESTS) {
            Path geoPath = ASSETS.resolve("geo/" + name + ".geo.json");
            Path animPath = ASSETS.resolve("animations/" + name + ".animation.json");
            Path texPath = ASSETS.resolve("textures/block/" + name + ".png");
            Path javaPath = ASSETS.resolve("models/block/" + name + "_display.json");
            Path statePath = ASSETS.resolve("blockstates/" + name + ".json");

            assertTrue(Files.exists(geoPath), "geo manquant: " + name);
            assertTrue(Files.exists(animPath), "animation manquante: " + name);
            assertTrue(Files.exists(texPath), "texture manquante: " + name);
            assertTrue(Files.exists(javaPath), "modèle Java display manquant: " + name);
            assertTrue(Files.exists(statePath), "blockstate manquant: " + name);

            JsonObject geo = parse(geoPath);
            var geometry = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            Set<String> bones = new HashSet<>();
            for (var b : geometry.getAsJsonArray("bones")) {
                bones.add(b.getAsJsonObject().get("name").getAsString());
            }
            assertTrue(bones.contains("base"), name + " doit avoir l'os base");
            assertTrue(bones.contains("lid"), name + " doit avoir l'os lid (couvercle animé)");

            JsonObject anims = parse(animPath).getAsJsonObject("animations");
            for (String a : new String[]{"idle", "open", "close"}) {
                assertTrue(anims.has(a), name + " animation manquante: " + a);
                assertTrue(anims.getAsJsonObject(a).getAsJsonObject("bones").has("lid"),
                    name + "/" + a + " doit animer l'os lid");
            }

            BufferedImage img = ImageIO.read(texPath.toFile());
            assertNotNull(img, "texture illisible: " + name);
            assertEquals(128, img.getWidth(), name + " texture 128 px");
            assertEquals(128, img.getHeight(), name + " texture 128 px");
            int painted = 0;
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    if ((img.getRGB(x, y) >>> 24) > 0) painted++;
                }
            }
            assertTrue(painted > 1500, name + " texture presque vide");

            JsonObject javaModel = parse(javaPath);
            var textures = javaModel.getAsJsonObject("textures");
            assertNotNull(textures, name + " textures Java manquantes");
            assertEquals("dungeonmod:block/" + name, textures.get("0").getAsString());
            var elements = javaModel.getAsJsonArray("elements");
            assertNotNull(elements);
            assertTrue(elements.size() >= 10, name + " doit avoir plusieurs cubes");
            for (var el : elements) {
                var faces = el.getAsJsonObject().getAsJsonObject("faces");
                assertNotNull(faces);
                for (var f : faces.entrySet()) {
                    var uv = f.getValue().getAsJsonObject().getAsJsonArray("uv");
                    for (var v : uv) {
                        float n = v.getAsFloat();
                        assertTrue(n >= 0f && n <= 16f, name + " UV Java hors 0..16: " + n);
                    }
                }
            }

            JsonObject state = parse(statePath).getAsJsonObject("variants");
            for (String disp : new String[]{"false", "true"}) {
                for (String facing : new String[]{"north", "east", "south", "west"}) {
                    assertTrue(state.has("display=" + disp + ",facing=" + facing),
                        name + " variant manquant display=" + disp + " facing=" + facing);
                }
            }
        }
    }

    @Test
    void rewardChestsAreRegisteredWithTheirBlockEntityType() {
        var blocks = java.util.List.of(
            com.dungeonmod.block.RewardChests.COFFRE_MONSTRE,
            com.dungeonmod.block.RewardChests.COFFRE_MINIBOSS,
            com.dungeonmod.block.RewardChests.COFFRE_MINOTAURE,
            com.dungeonmod.block.RewardChests.COFFRE_ROI_GOBELIN,
            com.dungeonmod.block.RewardChests.COFFRE_ARAIGNEE);
        for (var block : blocks) {
            assertTrue(net.minecraft.registry.Registries.BLOCK.containsId(
                    net.minecraft.registry.Registries.BLOCK.getId(block)), "bloc enregistré");
            assertTrue(com.dungeonmod.block.RewardChests.BLOCK_ENTITY_TYPE.supports(block.getDefaultState()),
                "BlockEntityType doit supporter " + block);
            assertTrue(com.dungeonmod.block.RewardChests.isRewardChest(block));
        }
    }

    @Test
    void chestModelsHaveNoVisibleCoplanarZfighting() throws IOException {
        for (String name : CHESTS) {
            JsonObject geo = parse(ASSETS.resolve("geo/" + name + ".geo.json"));
            var geoObj = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            List<String> names = new ArrayList<>();
            List<double[]> boxes = new ArrayList<>();
            for (var b : geoObj.getAsJsonArray("bones")) {
                var bone = b.getAsJsonObject();
                if (!bone.has("cubes")) continue;
                for (var c : bone.getAsJsonArray("cubes")) {
                    var cube = c.getAsJsonObject();
                    var o = cube.getAsJsonArray("origin");
                    var sz = cube.getAsJsonArray("size");
                    names.add(bone.get("name").getAsString() + "/" + cube.get("name").getAsString());
                    boxes.add(new double[]{
                        o.get(0).getAsDouble(), o.get(1).getAsDouble(), o.get(2).getAsDouble(),
                        sz.get(0).getAsDouble(), sz.get(1).getAsDouble(), sz.get(2).getAsDouble()
                    });
                }
            }
            assertFalse(boxes.isEmpty(), name + " sans cubes");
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
                            assertTrue(hidden, name + " : faces coplanaires visibles entre "
                                + names.get(a) + " et " + names.get(b) + " (axe " + axis + ", plan " + plane + ")");
                        }
                    }
                }
            }
        }
    }

}
