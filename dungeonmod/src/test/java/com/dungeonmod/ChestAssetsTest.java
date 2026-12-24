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
import java.util.HashSet;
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
        "coffre_monstre", "coffre_miniboss", "coffre_minotaure", "coffre_roi_gobelin"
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
            com.dungeonmod.block.RewardChests.COFFRE_ROI_GOBELIN);
        for (var block : blocks) {
            assertTrue(net.minecraft.registry.Registries.BLOCK.containsId(
                    net.minecraft.registry.Registries.BLOCK.getId(block)), "bloc enregistré");
            assertTrue(com.dungeonmod.block.RewardChests.BLOCK_ENTITY_TYPE.supports(block.getDefaultState()),
                "BlockEntityType doit supporter " + block);
            assertTrue(com.dungeonmod.block.RewardChests.isRewardChest(block));
        }
    }
}
