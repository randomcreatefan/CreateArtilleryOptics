// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.punchcard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Punch cards as files in one folder (the Minecraft layer will pass config/artillery_optics/punch_cards). Saving never overwrites
 * an existing card; loading accepts only a plain file name inside the folder and revalidates, so a card file edited by hand or
 * received from someone else cannot be loaded unchecked and cannot reach outside the folder. Files over 1 MB are refused.
 */
public final class PunchCardFiles {
    public static final String EXTENSION = ".json";
    public static final long MAX_FILE_BYTES = 1_000_000L;
    private static final Pattern SAFE_FILE = Pattern.compile("[A-Za-z0-9_-]{1,48}\\.json");

    private final Path dir;

    public PunchCardFiles(Path dir) { this.dir = dir; }

    /** File-safe stem for a card name: letters, digits, '_' and '-', everything else becomes '_'. */
    public static String stem(String name) {
        String s = name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
        if (s.isEmpty()) s = "card";
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    /** Saves the card under its name; "-2", "-3" ... is added if the file exists. Refuses an invalid card. Returns the file name. */
    public String save(PunchCard card) throws IOException {
        List<String> problems = card.problems();
        if (!problems.isEmpty()) throw new IOException("card is not valid: " + problems);
        Files.createDirectories(dir);
        String stem = stem(card.name());
        String file = stem + EXTENSION;
        for (int n = 2; Files.exists(dir.resolve(file)); n++) file = stem + "-" + n + EXTENSION;
        Files.writeString(dir.resolve(file), PunchCardCodec.toJson(card), StandardCharsets.UTF_8);
        return file;
    }

    /** Plain file names of the cards in the folder, sorted. */
    public List<String> list() throws IOException {
        if (!Files.isDirectory(dir)) return List.of();
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.map(p -> p.getFileName().toString()).filter(n -> SAFE_FILE.matcher(n).matches()).forEach(names::add);
        }
        names.sort(String::compareTo);
        return names;
    }

    public PunchCardCodec.Result load(String fileName) throws IOException {
        if (!SAFE_FILE.matcher(fileName).matches()) return new PunchCardCodec.Result(null, List.of("not a plain card file name"));
        Path file = dir.resolve(fileName);
        if (!Files.isRegularFile(file)) return new PunchCardCodec.Result(null, List.of("no such card"));
        if (Files.size(file) > MAX_FILE_BYTES) return new PunchCardCodec.Result(null, List.of("file is larger than 1 MB"));
        return PunchCardCodec.fromJson(Files.readString(file, StandardCharsets.UTF_8));
    }
}
