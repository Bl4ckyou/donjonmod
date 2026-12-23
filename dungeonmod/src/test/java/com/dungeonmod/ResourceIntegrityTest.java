package com.dungeonmod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Vérifie l'intégrité des ressources JSON (modèles, définitions d'items, sons). */
class ResourceIntegrityTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/dungeonmod");

    private static JsonObject parse(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void allResourceJsonFilesAreValid() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                try {
                    JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
                } catch (Exception e) {
                    bad.add(p + " -> " + e.getMessage());
                }
            }
        }
        assertTrue(bad.isEmpty(), "JSON invalides : " + bad);
    }

    @Test
    void itemDefinitionsReferenceExistingModelsAndTextures() throws IOException {
        List<String> problems = new ArrayList<>();
        // 1. Chaque items/*.json doit pointer sur un modèle existant.
        try (Stream<Path> files = Files.list(ASSETS.resolve("items"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                collectModelRefs(parse(p), p.getFileName().toString(), problems);
            }
        }
        // 2. Chaque modèle doit référencer des textures existantes.
        try (Stream<Path> files = Files.walk(ASSETS.resolve("models"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String json = Files.readString(p, StandardCharsets.UTF_8);
                var obj = JsonParser.parseString(json).getAsJsonObject();
                collectTextureRefs(obj, p.getFileName().toString(), problems);
            }
        }
        assertTrue(problems.isEmpty(), "Ressources d'items manquantes : " + problems);
    }

    private static void collectModelRefs(Object node, String file, List<String> problems) {
        if (node instanceof JsonObject obj) {
            for (Map.Entry<String, ?> e : obj.entrySet()) {
                if (e.getKey().equals("model") && e.getValue() instanceof com.google.gson.JsonPrimitive prim) {
                    String id = prim.getAsString();
                    if (id.startsWith("dungeonmod:")) {
                        Path model = ASSETS.resolve("models").resolve(id.substring("dungeonmod:".length()) + ".json");
                        if (!Files.exists(model)) problems.add(file + " -> modèle absent " + id);
                    }
                } else {
                    collectModelRefs(e.getValue(), file, problems);
                }
            }
        } else if (node instanceof com.google.gson.JsonArray arr) {
            for (Object e : arr) collectModelRefs(e, file, problems);
        }
    }

    private static void collectTextureRefs(JsonObject obj, String file, List<String> problems) {
        for (Map.Entry<String, ?> e : obj.entrySet()) {
            String key = e.getKey();
            if ((key.equals("texture") || key.startsWith("layer") || key.equals("particle"))
                    && e.getValue() instanceof com.google.gson.JsonPrimitive prim) {
                String id = prim.getAsString();
                if (id.startsWith("dungeonmod:")) {
                    Path tex = ASSETS.resolve("textures").resolve(id.substring("dungeonmod:".length()) + ".png");
                    if (!Files.exists(tex)) problems.add(file + " -> texture absente " + id);
                }
            }
        }
    }

    @Test
    void soundsJsonEntriesHaveOggFiles() throws IOException {
        JsonObject sounds = parse(ASSETS.resolve("sounds.json"));
        List<String> missing = new ArrayList<>();
        for (var entry : sounds.entrySet()) {
            for (var element : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = element.isJsonPrimitive() ? element.getAsString()
                    : element.getAsJsonObject().get("name").getAsString();
                if (name.startsWith("dungeonmod:")) {
                    Path ogg = ASSETS.resolve("sounds").resolve(name.substring("dungeonmod:".length()) + ".ogg");
                    if (!Files.exists(ogg)) missing.add(entry.getKey() + " -> " + name);
                }
            }
        }
        assertTrue(missing.isEmpty(), "Sons manquants : " + missing);
    }
}
