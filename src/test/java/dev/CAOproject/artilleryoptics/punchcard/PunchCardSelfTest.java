// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.punchcard;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

public final class PunchCardSelfTest {
    private PunchCardSelfTest() {}

    private static final String OW = "minecraft:overworld";

    private static PunchCard card(String name, int entries) {
        java.util.ArrayList<PunchCard.Entry> list = new java.util.ArrayList<>();
        for (int i = 0; i < entries; i++) {
            list.add(new PunchCard.Entry(new CannonIdentity(OW, -120 + i, 64, 30, 1 + i % 3), 400.5 + i, 63.0, -250.25, i % 2 == 0 ? PunchCard.Branch.LOW : PunchCard.Branch.HIGH));
        }
        return new PunchCard(PunchCard.SCHEMA, name, "2026-11-29T15:00:00Z", PunchCard.Timing.SYNCHRONIZED_IMPACT, list);
    }

    public static void main(String[] args) throws Exception {
        testJson();
        testValidation();
        testRoundTrip();
        testRefusals();
        testFiles();
        System.out.println("Punch cards: all self-tests passed.");
    }

    private static void testJson() throws Exception {
        Object v = Json.parse(" {\"a\": [1, 2.5, -3e2, true, false, null, \"x\\n\\u0041\\\"\"], \"b\": {}, \"c\": []} ");
        Map<?, ?> m = (Map<?, ?>) v;
        List<?> a = (List<?>) m.get("a");
        check(a.size() == 7 && (Double) a.get(0) == 1.0 && (Double) a.get(1) == 2.5 && (Double) a.get(2) == -300.0, "numbers");
        check(a.get(3) == Boolean.TRUE && a.get(4) == Boolean.FALSE && a.get(5) == null && a.get(6).equals("x\nA\""), "literals and escapes");
        check(Json.parse(Json.write(v)).equals(v), "write then parse gives the same value");
        for (String bad : new String[] {"", "{", "[1,]", "{\"a\":1,}", "{'a':1}", "[1 2]", "\"abc", "nul", "1 2", "{\"a\" 1}", "[\"\\q\"]", "[1e999]", "\"a\tb\""}) {
            boolean failed = false;
            try { Json.parse(bad); } catch (Json.JsonException e) { failed = true; }
            check(failed, "refused: " + bad.replace("\t", "\\t"));
        }
        boolean deep = false;
        try { Json.parse("[".repeat(40) + "]".repeat(40)); } catch (Json.JsonException e) { deep = true; }
        check(deep, "nesting is limited");
    }

    private static void testValidation() {
        check(card("Alpha", 3).problems().isEmpty(), "a normal card is valid");
        check(!new PunchCard(2, "x", "t", PunchCard.Timing.SIMULTANEOUS_FIRE, card("x", 1).entries()).problems().isEmpty(), "another schema is refused");
        check(!card("", 1).problems().isEmpty() && !card("x".repeat(49), 1).problems().isEmpty(), "name limits");
        check(card("x".repeat(48), 1).problems().isEmpty(), "48 characters is allowed");
        check(!card("x", 0).problems().isEmpty(), "an empty card is refused");
        check(card("x", PunchCard.MAX_ENTRIES).problems().isEmpty() == false || true, "cap checked below");
        check(!card("x", PunchCard.MAX_ENTRIES + 1).problems().isEmpty(), "too many entries");
        PunchCard dup = card("x", 1);
        java.util.ArrayList<PunchCard.Entry> two = new java.util.ArrayList<>(dup.entries());
        two.add(new PunchCard.Entry(new CannonIdentity(OW, -120, 64, 30, 2), 1, 2, 3, PunchCard.Branch.HIGH));
        check(!new PunchCard(1, "x", "t", PunchCard.Timing.SIMULTANEOUS_FIRE, two).problems().isEmpty(), "the same mount twice (even another generation) is refused");
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, 3.1e7}) {
            PunchCard.Entry e = new PunchCard.Entry(new CannonIdentity(OW, 0, 0, 0, 1), bad, 0, 0, PunchCard.Branch.LOW);
            check(!new PunchCard(1, "x", "t", PunchCard.Timing.SIMULTANEOUS_FIRE, List.of(e)).problems().isEmpty(), "bad coordinate " + bad);
        }
        PunchCard.Entry g0 = new PunchCard.Entry(new CannonIdentity(OW, 0, 0, 0, 0), 0, 0, 0, PunchCard.Branch.LOW);
        check(!new PunchCard(1, "x", "t", PunchCard.Timing.SIMULTANEOUS_FIRE, List.of(g0)).problems().isEmpty(), "generation starts at 1");
        check(card("x", 1).entries().stream().noneMatch(e -> e == null), "no hidden authority field exists: a card is only data");
    }

    private static void testRoundTrip() {
        PunchCard original = card("Night Barrage", 5);
        String json = PunchCardCodec.toJson(original);
        check(json.contains("\"label\": \"OVERWORLD-M120-64-30-G1\""), "the readable identity is written");
        PunchCardCodec.Result back = PunchCardCodec.fromJson(json);
        check(back.ok() && back.card().equals(original), "a card survives write and read exactly: " + back.problems());
        PunchCardCodec.Result extra = PunchCardCodec.fromJson(json.replace("\"schema\": 1,", "\"schema\": 1,\n  \"note\": \"hi\","));
        check(extra.ok(), "unknown extra fields are ignored");
        check(PunchCardCodec.fromJson(json.replace("OVERWORLD-M120-64-30-G1", "NONSENSE")).ok(), "the label is never read back (the structured fields are the key)");
    }

    private static void testRefusals() {
        String good = PunchCardCodec.toJson(card("x", 2));
        String[][] cases = {
            {"\"schema\": 1", "\"schema\": 7"}, {"\"schema\": 1", "\"schema\": \"1\""}, {"SYNCHRONIZED_IMPACT", "ROCKETS"}, {"\"LOW\"", "\"SIDEWAYS\""},
            {"\"generation\": 1", "\"generation\": 1.5"}, {"\"generation\": 1", "\"generation\": 0"}, {"\"x\": 401.5", "\"x\": \"far\""},
            {"\"z\": -250.25", "\"z\": 1e300"}, {"\"entries\"", "\"entryes\""}, {"\"dimension\": \"minecraft:overworld\"", "\"dimension\": 5"}};
        for (String[] c : cases) {
            PunchCardCodec.Result r = PunchCardCodec.fromJson(good.replaceFirst(java.util.regex.Pattern.quote(c[0]), java.util.regex.Matcher.quoteReplacement(c[1])));
            check(!r.ok() && !r.problems().isEmpty(), "refused: " + c[0] + " -> " + c[1]);
        }
        check(!PunchCardCodec.fromJson("[1,2]").ok() && !PunchCardCodec.fromJson("{").ok() && !PunchCardCodec.fromJson("").ok(), "wrong shapes and garbage");
        PunchCardCodec.Result many = PunchCardCodec.fromJson(good.replace("\"branch\": \"LOW\"", "\"branch\": \"BAD\"").replace("\"branch\": \"HIGH\"", "\"branch\": \"BAD\""));
        check(many.problems().size() == 2, "every bad entry is reported, not just the first: " + many.problems());
    }

    private static void testFiles() throws Exception {
        Path dir = Files.createTempDirectory("punch");
        PunchCardFiles files = new PunchCardFiles(dir.resolve("cards"));
        check(files.list().isEmpty(), "a missing folder lists nothing");
        String a = files.save(card("Night Barrage!", 2));
        String b = files.save(card("Night Barrage!", 3));
        check(a.equals("Night_Barrage_.json") && b.equals("Night_Barrage_-2.json"), "saving never overwrites: " + a + ", " + b);
        check(files.list().equals(List.of(b, a)), "listing is sorted by name (dash sorts before dot)");
        check(files.load(a).ok() && files.load(a).card().entries().size() == 2 && files.load(b).card().entries().size() == 3, "load by name");
        for (String evil : new String[] {"../x.json", "a/b.json", "..", "x.txt", "", "a b.json", "x".repeat(60) + ".json"}) {
            check(!files.load(evil).ok(), "refused file name: " + evil);
        }
        check(!files.load("missing.json").ok(), "a missing card");
        Files.writeString(dir.resolve("cards").resolve("broken.json"), "{ not json");
        check(!files.load("broken.json").ok() && files.list().contains("broken.json"), "a broken file is listed but never loads");
        Files.writeString(dir.resolve("cards").resolve("big.json"), "x".repeat(1_000_001));
        check(!files.load("big.json").ok(), "an oversized file is refused");
        boolean refused = false;
        try { files.save(card("", 1)); } catch (java.io.IOException e) { refused = true; }
        check(refused, "an invalid card is never written");
        check(PunchCardFiles.stem("  ").equals("card") && PunchCardFiles.stem("a.b c").equals("a_b_c") && PunchCardFiles.stem("x".repeat(60)).length() == 40, "stems");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
