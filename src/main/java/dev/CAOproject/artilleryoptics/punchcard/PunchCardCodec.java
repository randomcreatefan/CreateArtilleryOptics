// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.punchcard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

/**
 * Card to JSON and back. Reading is strict and always revalidates: a card that does not parse, has a wrong type anywhere, or fails
 * {@link PunchCard#problems()} is refused with every reason. Unknown extra fields are ignored. The cannon is stored as structured
 * fields (the real key); the text identity is written too for humans and is never read back.
 */
public final class PunchCardCodec {
    private PunchCardCodec() {}

    /** A loaded card, or the reasons it was refused. */
    public record Result(PunchCard card, List<String> problems) {
        public boolean ok() { return card != null; }
    }

    public static String toJson(PunchCard card) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", card.schema());
        root.put("name", card.name());
        root.put("created_utc", card.createdUtc());
        root.put("timing", card.timing().name());
        List<Object> entries = new ArrayList<>();
        for (PunchCard.Entry e : card.entries()) {
            Map<String, Object> m = new LinkedHashMap<>();
            Map<String, Object> cannon = new LinkedHashMap<>();
            cannon.put("dimension", e.cannon().dimension());
            cannon.put("x", e.cannon().x());
            cannon.put("y", e.cannon().y());
            cannon.put("z", e.cannon().z());
            cannon.put("generation", e.cannon().generation());
            cannon.put("label", e.cannon().format());
            m.put("cannon", cannon);
            Map<String, Object> target = new LinkedHashMap<>();
            target.put("x", e.x());
            target.put("y", e.y());
            target.put("z", e.z());
            m.put("target", target);
            m.put("branch", e.branch().name());
            entries.add(m);
        }
        root.put("entries", entries);
        return Json.write(root);
    }

    public static Result fromJson(String text) {
        List<String> problems = new ArrayList<>();
        Object root;
        try {
            root = Json.parse(text);
        } catch (Json.JsonException e) {
            return new Result(null, List.of("not valid JSON: " + e.getMessage()));
        }
        if (!(root instanceof Map<?, ?> map)) return new Result(null, List.of("the top level must be an object"));
        int schema = integer(map.get("schema"), "schema", problems);
        String name = string(map.get("name"), "name", problems);
        String created = string(map.get("created_utc"), "created_utc", problems);
        PunchCard.Timing timing = null;
        try { timing = PunchCard.Timing.valueOf(string(map.get("timing"), "timing", problems)); }
        catch (RuntimeException e) { problems.add("timing must be SIMULTANEOUS_FIRE or SYNCHRONIZED_IMPACT"); }
        List<PunchCard.Entry> entries = new ArrayList<>();
        if (!(map.get("entries") instanceof List<?> list)) problems.add("entries must be a list");
        else for (int i = 0; i < Math.min(list.size(), PunchCard.MAX_ENTRIES + 1); i++) {
            String at = "entry " + (i + 1) + ": ";
            if (!(list.get(i) instanceof Map<?, ?> e) || !(e.get("cannon") instanceof Map<?, ?> c) || !(e.get("target") instanceof Map<?, ?> t)) {
                problems.add(at + "needs cannon and target objects");
                continue;
            }
            List<String> local = new ArrayList<>();
            CannonIdentity cannon = new CannonIdentity(string(c.get("dimension"), at + "cannon dimension", local),
                integer(c.get("x"), at + "cannon x", local), integer(c.get("y"), at + "cannon y", local),
                integer(c.get("z"), at + "cannon z", local), integer(c.get("generation"), at + "cannon generation", local));
            double x = number(t.get("x"), at + "target x", local);
            double y = number(t.get("y"), at + "target y", local);
            double z = number(t.get("z"), at + "target z", local);
            PunchCard.Branch branch = null;
            try { branch = PunchCard.Branch.valueOf(string(e.get("branch"), at + "branch", local)); }
            catch (RuntimeException ex) { local.add(at + "branch must be LOW or HIGH"); }
            problems.addAll(local);
            if (local.isEmpty()) entries.add(new PunchCard.Entry(cannon, x, y, z, branch));
        }
        if (!problems.isEmpty()) return new Result(null, problems);
        PunchCard card = new PunchCard(schema, name, created, timing, entries);
        List<String> invalid = card.problems();
        return invalid.isEmpty() ? new Result(card, List.of()) : new Result(null, invalid);
    }

    private static double number(Object v, String what, List<String> problems) {
        if (v instanceof Double d) return d;
        problems.add(what + " must be a number");
        return 0.0;
    }

    /** A whole number that fits an int; a fraction or a huge value is refused, never rounded or wrapped. */
    private static int integer(Object v, String what, List<String> problems) {
        if (v instanceof Double d && d == Math.rint(d) && Math.abs(d) <= Integer.MAX_VALUE) return (int) (double) d;
        problems.add(what + " must be a whole number");
        return 0;
    }

    private static String string(Object v, String what, List<String> problems) {
        if (v instanceof String s) return s;
        problems.add(what + " must be text");
        return "";
    }
}
