// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * One settings file with a section per feature. A missing section is filled from the old per-feature file when there is one (which
 * is then renamed to .old), else from the defaults. Nothing that cannot be parsed is ever overwritten. No Minecraft classes.
 */
public final class ConfigStore {
    public static final String FILE = "artillery_optics.json";

    public record Loaded(JsonObject root, Set<String> broken) {}

    private ConfigStore() {}

    public static Loaded load(Path directory, JsonObject defaults) {
        try {
            Files.createDirectories(directory);
            Path file = directory.resolve(FILE);
            JsonObject root = Files.exists(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : new JsonObject();
            Set<String> broken = new HashSet<>();
            List<Path> migrated = new ArrayList<>();
            boolean changed = false;
            for (Map.Entry<String, JsonElement> section : defaults.entrySet()) {
                if (root.has(section.getKey())) continue;
                Path old = directory.resolve(section.getKey() + ".json");
                JsonElement value = section.getValue();
                if (Files.exists(old)) {
                    try {
                        JsonObject legacy = JsonParser.parseString(Files.readString(old)).getAsJsonObject();
                        // The old reference format would double the launch speed: drop its values.
                        if (!(legacy.has("shell_blocks") && !legacy.has("charges"))) value = legacy;
                        migrated.add(old);
                    } catch (JsonParseException | IllegalStateException e) {
                        broken.add(section.getKey()); // leave the file for its owner to fix
                        continue;
                    }
                }
                root.add(section.getKey(), value);
                changed = true;
            }
            if (changed) Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
            for (Path old : migrated) Files.move(old, old.resolveSibling(old.getFileName() + ".old"), StandardCopyOption.REPLACE_EXISTING);
            return new Loaded(root, broken);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
